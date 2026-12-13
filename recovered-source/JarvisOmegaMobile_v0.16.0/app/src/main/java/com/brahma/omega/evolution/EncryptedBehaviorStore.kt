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

/** Encrypted version history for owner-approved behaviour profiles and evaluation artifacts. */
class EncryptedBehaviorStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    @Synchronized fun load(): BehaviorSnapshot {
        val encoded = prefs.getString(STORAGE_KEY, null) ?: return BehaviorSnapshot()
        try {
            val packed = Base64.decode(encoded, Base64.NO_WRAP)
            require(packed.size in (IV_BYTES + TAG_BYTES + 1)..MAX_PACKED_BYTES)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, packed.copyOfRange(0, IV_BYTES)))
            cipher.updateAAD(AAD)
            val plain = cipher.doFinal(packed.copyOfRange(IV_BYTES, packed.size))
            require(plain.size <= MAX_PLAINTEXT_BYTES)
            val root = JSONObject(String(plain, Charsets.UTF_8))
            require(root.getInt("schemaVersion") == SCHEMA_VERSION)
            val profilesJson = root.getJSONArray("profiles")
            require(profilesJson.length() <= BehaviorPolicy.MAX_PROFILES)
            val profiles = (0 until profilesJson.length()).map { parseProfile(profilesJson.getJSONObject(it)) }
            val candidate = root.optJSONObject("candidate")?.let(::parseCandidate)
            val snapshot = BehaviorSnapshot(root.optString("activeProfileId").takeIf(String::isNotBlank), profiles, candidate)
            validate(snapshot)
            return snapshot
        } catch (e: Exception) {
            throw IllegalStateException("Behaviour history could not be decrypted or validated. Existing data was preserved.", e)
        }
    }

    @Synchronized fun save(snapshot: BehaviorSnapshot) {
        validate(snapshot)
        val root = JSONObject()
            .put("schemaVersion", SCHEMA_VERSION)
            .put("activeProfileId", snapshot.activeProfileId ?: "")
            .put("profiles", JSONArray().also { a -> snapshot.profiles.forEach { a.put(serializeProfile(it)) } })
            .put("candidate", snapshot.candidate?.let(::serializeCandidate) ?: JSONObject.NULL)
        val plain = root.toString().toByteArray(Charsets.UTF_8)
        require(plain.size <= MAX_PLAINTEXT_BYTES) { "Behaviour history is too large." }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        cipher.updateAAD(AAD)
        val packed = cipher.iv + cipher.doFinal(plain)
        require(packed.size <= MAX_PACKED_BYTES)
        check(prefs.edit().putString(STORAGE_KEY, Base64.encodeToString(packed, Base64.NO_WRAP)).commit()) {
            "Could not persist encrypted behaviour history."
        }
    }

    private fun validate(snapshot: BehaviorSnapshot) {
        require(snapshot.profiles.size <= BehaviorPolicy.MAX_PROFILES)
        require(snapshot.profiles.map { it.id }.distinct().size == snapshot.profiles.size)
        require(snapshot.profiles.map { it.version }.distinct().size == snapshot.profiles.size)
        require(snapshot.profiles.all { it.version >= 2 && it.instructions == BehaviorPolicy.validateInstructions(it.instructions) })
        require(snapshot.activeProfileId == null || snapshot.profiles.any { it.id == snapshot.activeProfileId })
        snapshot.candidate?.let(BehaviorPolicy::validateCandidate)
    }

    private fun serializeProfile(p: BehaviorProfile) = JSONObject()
        .put("id", p.id).put("version", p.version).put("title", p.title)
        .put("instructions", p.instructions).put("createdAt", p.createdAt).put("parentId", p.parentId ?: "")

    private fun parseProfile(o: JSONObject) = BehaviorProfile(
        o.getString("id"), o.getInt("version"), o.getString("title"), o.getString("instructions"),
        o.getLong("createdAt"), o.optString("parentId").takeIf(String::isNotBlank)
    )

    private fun serializeCandidate(c: BehaviorCandidate) = JSONObject()
        .put("id", c.id).put("request", c.request).put("successCriteria", c.successCriteria)
        .put("testPrompts", JSONArray(c.testPrompts)).put("instructionDraft", c.instructionDraft)
        .put("createdAt", c.createdAt).put("status", c.status.name)
        .put("results", JSONArray().also { a -> c.results.forEach { r ->
            a.put(JSONObject().put("prompt", r.prompt).put("baselineOutput", r.baselineOutput)
                .put("candidateOutput", r.candidateOutput).put("ownerPassed", r.ownerPassed ?: JSONObject.NULL))
        } }).put("evaluatorCritique", c.evaluatorCritique)

    private fun parseCandidate(o: JSONObject): BehaviorCandidate {
        val prompts = o.getJSONArray("testPrompts").let { a -> (0 until a.length()).map { a.getString(it) } }
        val results = o.getJSONArray("results").let { a -> (0 until a.length()).map { i ->
            val r = a.getJSONObject(i)
            val pass = r.opt("ownerPassed")
            BehaviorTestResult(r.getString("prompt"), r.getString("baselineOutput"), r.getString("candidateOutput"),
                if (pass == JSONObject.NULL || pass == null) null else r.getBoolean("ownerPassed"))
        } }
        return BehaviorCandidate(o.getString("id"), o.getString("request"), o.getString("successCriteria"), prompts,
            o.getString("instructionDraft"), o.getLong("createdAt"), BehaviorCandidateStatus.valueOf(o.getString("status")),
            results, o.optString("evaluatorCritique", ""))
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
        const val PREFERENCES = "brahma_behavior_v1"
        const val STORAGE_KEY = "encrypted_behavior_snapshot"
        const val KEY_ALIAS = "brahma_omega_behavior_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BYTES = 16
        const val TAG_BITS = 128
        const val SCHEMA_VERSION = 1
        const val MAX_PLAINTEXT_BYTES = 256 * 1024
        const val MAX_PACKED_BYTES = 260 * 1024
        val AAD = "JARVIS_OMEGA_BEHAVIOR_V1".toByteArray(Charsets.UTF_8)
    }
}
