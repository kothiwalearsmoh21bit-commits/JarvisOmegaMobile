package com.brahma.omega.evolution

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Encrypted, bounded store for evolution proposals and declarative skills. */
class EncryptedEvolutionStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    @Synchronized fun load(): EvolutionSnapshot {
        val encoded = prefs.getString(STORAGE_KEY, null) ?: return EvolutionSnapshot()
        try {
            val packed = Base64.decode(encoded, Base64.NO_WRAP)
            require(packed.size in (IV_BYTES + TAG_BYTES + 1)..MAX_PACKED_BYTES) { "Invalid evolution store size." }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, packed.copyOfRange(0, IV_BYTES)))
            cipher.updateAAD(AAD)
            val plain = cipher.doFinal(packed.copyOfRange(IV_BYTES, packed.size))
            require(plain.size <= MAX_PLAINTEXT_BYTES) { "Evolution store is too large." }
            val root = JSONObject(String(plain, Charsets.UTF_8))
            val schemaVersion = root.getInt("schemaVersion")
            require(schemaVersion in 1..SCHEMA_VERSION) { "Unsupported evolution data version." }
            val proposalsJson = root.getJSONArray("proposals")
            val skillsJson = root.getJSONArray("skills")
            require(proposalsJson.length() <= MAX_PROPOSALS && skillsJson.length() <= EvolutionPolicy.MAX_SKILLS)
            val proposals = (0 until proposalsJson.length()).map { parseProposal(proposalsJson.getJSONObject(it)) }
            val skills = (0 until skillsJson.length()).map { parseSkill(skillsJson.getJSONObject(it), schemaVersion) }
            validateSnapshot(EvolutionSnapshot(proposals, skills))
            return EvolutionSnapshot(proposals, skills)
        } catch (e: Exception) {
            throw IllegalStateException("Evolution data could not be decrypted or validated. Existing data was preserved.", e)
        }
    }

    @Synchronized fun save(snapshot: EvolutionSnapshot) {
        require(snapshot.proposals.size <= MAX_PROPOSALS) { "Too many evolution proposals." }
        require(snapshot.skills.size <= EvolutionPolicy.MAX_SKILLS) { "Too many saved skills." }
        validateSnapshot(snapshot)
        val root = JSONObject()
            .put("schemaVersion", SCHEMA_VERSION)
            .put("proposals", JSONArray().also { array -> snapshot.proposals.forEach { array.put(serializeProposal(it)) } })
            .put("skills", JSONArray().also { array -> snapshot.skills.forEach { array.put(serializeSkill(it)) } })
        val plain = root.toString().toByteArray(Charsets.UTF_8)
        require(plain.size <= MAX_PLAINTEXT_BYTES) { "Evolution data exceeds the storage limit." }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        cipher.updateAAD(AAD)
        val packed = cipher.iv + cipher.doFinal(plain)
        require(packed.size <= MAX_PACKED_BYTES) { "Encrypted evolution data exceeds the storage limit." }
        check(prefs.edit().putString(STORAGE_KEY, Base64.encodeToString(packed, Base64.NO_WRAP)).commit()) {
            "Could not persist encrypted evolution data."
        }
    }


    private fun validateSnapshot(snapshot: EvolutionSnapshot) {
        require(snapshot.proposals.map { it.id }.distinct().size == snapshot.proposals.size) { "Duplicate proposal IDs." }
        require(snapshot.skills.map { it.id }.distinct().size == snapshot.skills.size) { "Duplicate skill IDs." }
        snapshot.proposals.forEach(EvolutionPolicy::validateProposal)
        snapshot.skills.forEach { skill ->
            EvolutionPolicy.validateSkill(skill)
            val proposal = snapshot.proposals.firstOrNull { it.id == skill.proposalId }
                ?: error("Skill is missing its originating proposal.")
            require(proposal.kind == EvolutionKind.SKILL && proposal.ownerApproved && proposal.stage in setOf(
                EvolutionStage.SKILL_CREATED, EvolutionStage.ACTIVE
            )) { "Skill approval record is invalid." }
        }
    }

    private fun serializeProposal(p: EvolutionProposal) = JSONObject()
        .put("id", p.id).put("kind", p.kind.name).put("request", p.request)
        .put("createdAt", p.createdAt).put("updatedAt", p.updatedAt)
        .put("stage", p.stage.name).put("researchQuery", p.researchQuery)
        .put("sourceUrls", JSONArray(p.sourceUrls)).put("researchNotes", p.researchNotes)
        .put("plan", p.plan).put("ownerApproved", p.ownerApproved).put("outcome", p.outcome)

    private fun parseProposal(o: JSONObject) = EvolutionProposal(
        id = o.getString("id"), kind = EvolutionKind.valueOf(o.getString("kind")),
        request = o.getString("request"), createdAt = o.getLong("createdAt"), updatedAt = o.getLong("updatedAt"),
        stage = EvolutionStage.valueOf(o.getString("stage")), researchQuery = o.getString("researchQuery"),
        sourceUrls = o.getJSONArray("sourceUrls").let { a -> (0 until a.length()).map { a.getString(it) } },
        researchNotes = o.optString("researchNotes", ""), plan = o.optString("plan", ""),
        ownerApproved = o.optBoolean("ownerApproved", false), outcome = o.optString("outcome", "")
    )

    private fun serializeSkill(s: BrahmaSkill) = JSONObject()
        .put("id", s.id).put("proposalId", s.proposalId).put("name", s.name).put("description", s.description)
        .put("steps", JSONArray().also { a -> s.steps.forEach { a.put(JSONObject().put("action", it.action.name).put("argument", it.argument)) } })
        .put("createdAt", s.createdAt).put("enabled", s.enabled)
        .put("lastRunAt", s.lastRunAt).put("lastRunResult", s.lastRunResult)

    private fun parseSkill(o: JSONObject, schemaVersion: Int): BrahmaSkill {
        val stepsJson = o.getJSONArray("steps")
        val steps = (0 until stepsJson.length()).map { index ->
            val step = stepsJson.getJSONObject(index)
            SkillStep(SkillAction.valueOf(step.getString("action")), if (schemaVersion == 1) step.getString("appLabel") else step.getString("argument"))
        }
        return BrahmaSkill(o.getString("id"), o.getString("proposalId"), o.getString("name"), o.optString("description", ""), steps,
            o.getLong("createdAt"), o.optBoolean("enabled", false), o.optLong("lastRunAt", 0L), o.optString("lastRunResult", ""))
    }

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    private companion object {
        const val PREFERENCES = "brahma_evolution_v1"
        const val STORAGE_KEY = "encrypted_evolution_snapshot"
        const val KEY_ALIAS = "brahma_omega_evolution_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BYTES = 16
        const val TAG_BITS = 128
        const val SCHEMA_VERSION = 2
        const val MAX_PROPOSALS = 50
        const val MAX_PLAINTEXT_BYTES = 512 * 1024
        const val MAX_PACKED_BYTES = 520 * 1024
        val AAD = "JARVIS_OMEGA_EVOLUTION_V1".toByteArray(Charsets.UTF_8)
    }
}
