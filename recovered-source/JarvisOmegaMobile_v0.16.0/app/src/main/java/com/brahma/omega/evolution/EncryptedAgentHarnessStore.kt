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
import java.util.UUID

/** Encrypted, bounded archive for versioned agent artifacts, proposals and redacted telemetry. */
class EncryptedAgentHarnessStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    @Synchronized fun load(): AgentHarnessSnapshot {
        val encoded = prefs.getString(STORAGE_KEY, null) ?: return AgentHarnessSnapshot()
        return try {
            val packed = Base64.decode(encoded, Base64.NO_WRAP)
            require(packed.size in (IV_BYTES + TAG_BYTES + 1)..MAX_PACKED_BYTES)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, packed.copyOfRange(0, IV_BYTES)))
            cipher.updateAAD(AAD)
            val plain = cipher.doFinal(packed.copyOfRange(IV_BYTES, packed.size))
            require(plain.size <= MAX_PLAINTEXT_BYTES)
            val root = JSONObject(String(plain, Charsets.UTF_8))
            require(root.getInt("schemaVersion") == SCHEMA_VERSION)
            val artifacts = readArray(root, "artifacts", ::parseArtifact)
            val proposals = readArray(root, "proposals", ::parseProposal)
            val events = readArray(root, "events", ::parseEvent)
            val rejected = root.optJSONArray("rejectedDigests")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
            AgentHarnessSnapshot(artifacts, proposals, events, rejected).also(::validate)
        } catch (e: Exception) {
            throw IllegalStateException("Agent harness archive could not be decrypted or validated. Existing data was preserved.", e)
        }
    }

    @Synchronized fun save(snapshot: AgentHarnessSnapshot) {
        var previousHash = AgentHarnessPolicy.ZERO_HASH
        val chainedEvents = snapshot.events.map { event ->
            val unsigned = event.copy(previousHash = previousHash, eventHash = "")
            val chained = unsigned.copy(eventHash = AgentHarnessPolicy.auditDigest(unsigned, previousHash))
            previousHash = chained.eventHash
            chained
        }
        val normalized = snapshot.copy(events = chainedEvents)
        validate(normalized)
        val root = JSONObject().put("schemaVersion", SCHEMA_VERSION)
            .put("artifacts", JSONArray().also { a -> normalized.artifacts.forEach { a.put(artifactJson(it)) } })
            .put("proposals", JSONArray().also { a -> normalized.proposals.forEach { a.put(proposalJson(it)) } })
            .put("events", JSONArray().also { a -> normalized.events.forEach { a.put(eventJson(it)) } })
            .put("rejectedDigests", JSONArray(normalized.rejectedDigests))
        val plain = root.toString().toByteArray(Charsets.UTF_8)
        require(plain.size <= MAX_PLAINTEXT_BYTES) { "Agent harness archive is full. Export or prune old telemetry." }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        cipher.updateAAD(AAD)
        val packed = cipher.iv + cipher.doFinal(plain)
        require(packed.size <= MAX_PACKED_BYTES)
        check(prefs.edit().putString(STORAGE_KEY, Base64.encodeToString(packed, Base64.NO_WRAP)).commit()) {
            "Could not persist encrypted agent harness archive."
        }
        // Do not create plaintext workspace mirrors. The encrypted SharedPreferences archive above
        // remains the sole source of truth. Any legacy files under filesDir/jarvis/agent_brain are
        // deliberately left untouched so this security hardening cannot silently destroy user data.
        // verifyWorkspaceMirror() remains read-only for owners/tools inspecting a legacy installation.
    }


    @Synchronized fun verifyWorkspaceMirror(): Boolean =
        runCatching { AgentBrainWorkspace(appContext).verifyManifest() }.getOrDefault(false)

    @Synchronized fun ensureDefaults(): AgentHarnessSnapshot {
        val current = load()
        if (current.artifacts.isNotEmpty()) return current
        val now = System.currentTimeMillis()
        val defaults = listOf(
            AgentArtifactType.SYSTEM_PROMPT to ("assistant_system_prompt" to BehaviorPolicy.DEFAULT_INSTRUCTIONS),
            AgentArtifactType.FEW_SHOT_EXAMPLES to ("default_examples" to "Example: User asks for an action. Assistant previews the exact action, checks permissions and asks before sensitive operations."),
            AgentArtifactType.TOOL_SCHEMA to ("mobile_tool_registry" to "{\"tools\":[],\"execution\":\"disabled_until_reviewed\"}"),
            AgentArtifactType.WORKFLOW to ("default_workflows" to "{\"workflows\":[],\"execution\":\"owner_confirmation_required\"}"),
            AgentArtifactType.MEMORY_RULES to ("memory_policy" to "Save only user-approved facts. Record source and timestamp. Allow inspect, correct, export and delete. Never store credentials or authentication secrets."),
            AgentArtifactType.ROUTING_CONFIG to ("model_routing" to "{\"routes\":[],\"fallback\":\"ask_owner\"}"),
            AgentArtifactType.SKILL_DEFINITION to ("skill_catalog" to "{\"skills\":[],\"enabled_by_default\":false}")
        ).map { (type, pair) -> AgentArtifact(UUID.randomUUID().toString(), type, pair.first, 1, pair.second, now, null, true, AgentHarnessPolicy.digest(pair.second)) }
        val next = current.copy(artifacts = defaults, events = (current.events + AgentHarnessPolicy.event(AgentEventType.CHANGE_ACTIVATED, "agent_harness", "seeded", "Baseline configuration registry initialized.")).takeLast(AgentHarnessPolicy.MAX_EVENTS))
        save(next)
        return next
    }

    @Synchronized fun appendEvent(event: AgentTelemetryEvent) {
        val current = load()
        save(current.copy(events = (current.events + event.copy(previousHash = "", eventHash = "")).takeLast(AgentHarnessPolicy.MAX_EVENTS)))
    }

    @Synchronized fun propose(proposal: AgentChangeProposal): AgentHarnessSnapshot {
        AgentHarnessPolicy.validateProposal(proposal.artifactType, proposal.artifactName, proposal.rationale, proposal.candidateContent, proposal.successCriteria)
        val current = load()
        require(AgentHarnessPolicy.digest(proposal.candidateContent) !in current.rejectedDigests) { "This exact candidate was rejected previously. Revise it before proposing again." }
        require(current.proposals.size < AgentHarnessPolicy.MAX_PROPOSALS) { "Proposal archive is full." }
        val next = current.copy(proposals = listOf(proposal) + current.proposals,
            events = (current.events + AgentHarnessPolicy.event(AgentEventType.CHANGE_PROPOSED, "agent_harness", "draft", "${proposal.artifactType}:${proposal.artifactName}")).takeLast(AgentHarnessPolicy.MAX_EVENTS))
        save(next)
        return next
    }

    @Synchronized fun evaluate(proposalId: String): AgentHarnessSnapshot {
        val current = load()
        val proposal = current.proposals.firstOrNull { it.id == proposalId } ?: error("Change proposal not found.")
        require(proposal.status == AgentChangeStatus.DRAFT || proposal.status == AgentChangeStatus.EVALUATED) { "This proposal can no longer be evaluated." }
        val activeVersion = current.active(proposal.artifactType, proposal.artifactName)?.version
        val report = AgentHarnessPolicy.evaluate(proposal, activeVersion)
        val updated = proposal.copy(status = AgentChangeStatus.EVALUATED, evaluation = report)
        val next = current.copy(proposals = current.proposals.map { if (it.id == proposalId) updated else it },
            events = (current.events + AgentHarnessPolicy.event(AgentEventType.CHANGE_EVALUATED, "agent_harness", if (report.passed) "passed" else "failed", report.failures.joinToString("; ").ifBlank { "Deterministic checks passed; owner review remains required." })).takeLast(AgentHarnessPolicy.MAX_EVENTS))
        save(next)
        return next
    }

    @Synchronized fun approve(proposalId: String): AgentHarnessSnapshot {
        val current = load()
        val proposal = current.proposals.firstOrNull { it.id == proposalId } ?: error("Change proposal not found.")
        require(proposal.status == AgentChangeStatus.EVALUATED && proposal.evaluation?.passed == true) { "A passing evaluation is required before owner approval." }
        val approvedAt = System.currentTimeMillis()
        val updated = proposal.copy(status = AgentChangeStatus.APPROVED, ownerApprovedAt = approvedAt)
        val next = current.copy(proposals = current.proposals.map { if (it.id == proposalId) updated else it },
            events = (current.events + AgentHarnessPolicy.event(AgentEventType.CHANGE_EVALUATED, "agent_harness", "owner_approved", "Owner explicitly approved ${proposal.artifactType}:${proposal.artifactName}.")).takeLast(AgentHarnessPolicy.MAX_EVENTS))
        save(next)
        return next
    }

    @Synchronized fun activate(proposalId: String): AgentHarnessSnapshot {
        val current = load()
        val proposal = current.proposals.firstOrNull { it.id == proposalId } ?: error("Change proposal not found.")
        require(proposal.artifactType != AgentArtifactType.SOURCE_PATCH_PROPOSAL) { "Source patches are export-only. They must be reviewed and built in the separate source pipeline." }
        require(proposal.status == AgentChangeStatus.APPROVED && proposal.ownerApprovedAt != null) { "Explicit owner approval is required." }
        require(proposal.evaluation?.passed == true) { "The evaluator gate did not pass." }
        val previous = current.active(proposal.artifactType, proposal.artifactName)
        val nextVersion = (current.artifacts.filter { it.type == proposal.artifactType && it.name == proposal.artifactName }.maxOfOrNull { it.version } ?: 0) + 1
        val artifact = AgentArtifact(UUID.randomUUID().toString(), proposal.artifactType, proposal.artifactName, nextVersion,
            proposal.candidateContent, System.currentTimeMillis(), previous?.version,
            active = true, sha256 = AgentHarnessPolicy.digest(proposal.candidateContent))
        val updatedArtifacts = current.artifacts.map { if (it.type == artifact.type && it.name == artifact.name) it.copy(active = false) else it } + artifact
        val updatedProposal = proposal.copy(status = AgentChangeStatus.ACTIVE)
        val next = current.copy(artifacts = updatedArtifacts.takeLast(AgentHarnessPolicy.MAX_ARTIFACTS),
            proposals = current.proposals.map { if (it.id == proposalId) updatedProposal else it },
            events = (current.events + AgentHarnessPolicy.event(AgentEventType.CHANGE_ACTIVATED, "agent_harness", "active", "${artifact.type}:${artifact.name}:v${artifact.version}")).takeLast(AgentHarnessPolicy.MAX_EVENTS))
        save(next)
        return next
    }

    @Synchronized fun rollback(type: AgentArtifactType, name: String): AgentHarnessSnapshot {
        val current = load()
        val active = current.active(type, name) ?: error("No active version exists for this artifact.")
        val previous = current.artifacts.filter { it.type == type && it.name == name && it.version < active.version }.maxByOrNull { it.version }
            ?: error("No earlier version is available to restore.")
        val next = current.copy(artifacts = current.artifacts.map {
            if (it.type == type && it.name == name) it.copy(active = it.id == previous.id) else it
        }, events = (current.events + AgentHarnessPolicy.event(AgentEventType.ROLLBACK, "agent_harness", "restored", "${type}:${name}:v${previous.version}")).takeLast(AgentHarnessPolicy.MAX_EVENTS))
        save(next)
        return next
    }

    @Synchronized fun reject(proposalId: String): AgentHarnessSnapshot {
        val current = load()
        val proposal = current.proposals.firstOrNull { it.id == proposalId } ?: error("Change proposal not found.")
        require(proposal.status != AgentChangeStatus.ACTIVE) { "An active artifact cannot be rejected; roll it back to a previous version instead." }
        val digest = AgentHarnessPolicy.digest(proposal.candidateContent)
        val updated = proposal.copy(status = AgentChangeStatus.REJECTED)
        val next = current.copy(proposals = current.proposals.map { if (it.id == proposalId) updated else it },
            rejectedDigests = (current.rejectedDigests + digest).distinct().takeLast(100),
            events = (current.events + AgentHarnessPolicy.event(AgentEventType.USER_CORRECTION, "agent_harness", "rejected", "Owner rejected ${proposal.artifactType}:${proposal.artifactName}; candidate digest archived.")).takeLast(AgentHarnessPolicy.MAX_EVENTS))
        save(next)
        return next
    }

    private fun validate(s: AgentHarnessSnapshot) {
        require(s.artifacts.size <= AgentHarnessPolicy.MAX_ARTIFACTS && s.proposals.size <= AgentHarnessPolicy.MAX_PROPOSALS && s.events.size <= AgentHarnessPolicy.MAX_EVENTS)
        require(s.artifacts.map { it.id }.distinct().size == s.artifacts.size)
        require(s.proposals.map { it.id }.distinct().size == s.proposals.size)
        require(s.artifacts.all { it.version > 0 && it.content.length in 20..AgentHarnessPolicy.MAX_CONTENT_CHARS && it.sha256 == AgentHarnessPolicy.digest(it.content) })
        require(s.artifacts.groupBy { it.type to it.name }.values.all { group -> group.count { it.active } <= 1 })
        require(s.proposals.all { it.candidateContent.length <= AgentHarnessPolicy.MAX_CONTENT_CHARS })
        require(s.events.all { it.redactedSummary.length <= AgentHarnessPolicy.MAX_SUMMARY_CHARS && (it.durationMs == null || it.durationMs >= 0) && (it.costMicros == null || it.costMicros >= 0) })
        require(AgentHarnessPolicy.verifyAuditChain(s.events)) { "Whitebox audit chain integrity check failed." }
        require(s.rejectedDigests.size <= 100 && s.rejectedDigests.distinct().size == s.rejectedDigests.size && s.rejectedDigests.all { it.matches(Regex("[a-f0-9]{64}")) })
        require(s.proposals.all { proposal ->
            AgentHarnessPolicy.validateProposal(proposal.artifactType, proposal.artifactName, proposal.rationale, proposal.candidateContent, proposal.successCriteria)
            when (proposal.status) {
                AgentChangeStatus.EVALUATED -> proposal.evaluation != null
                AgentChangeStatus.APPROVED, AgentChangeStatus.ACTIVE -> proposal.ownerApprovedAt != null && proposal.evaluation?.passed == true
                AgentChangeStatus.DRAFT, AgentChangeStatus.REJECTED -> true
            }
        })
        require(s.artifacts.all { it.parentVersion == null || it.parentVersion < it.version })
    }

    private fun <T> readArray(root: JSONObject, key: String, parse: (JSONObject) -> T): List<T> {
        val a = root.optJSONArray(key) ?: JSONArray()
        require(a.length() <= when (key) { "artifacts" -> AgentHarnessPolicy.MAX_ARTIFACTS; "proposals" -> AgentHarnessPolicy.MAX_PROPOSALS; else -> AgentHarnessPolicy.MAX_EVENTS })
        return (0 until a.length()).map { parse(a.getJSONObject(it)) }
    }

    private fun artifactJson(a: AgentArtifact) = JSONObject().put("id", a.id).put("type", a.type.name).put("name", a.name)
        .put("version", a.version).put("content", a.content).put("createdAt", a.createdAt)
        .put("parentVersion", a.parentVersion ?: JSONObject.NULL).put("active", a.active).put("sha256", a.sha256)
    private fun parseArtifact(o: JSONObject) = AgentArtifact(o.getString("id"), AgentArtifactType.valueOf(o.getString("type")), o.getString("name"),
        o.getInt("version"), o.getString("content"), o.getLong("createdAt"), o.opt("parentVersion").let { if (it == null || it == JSONObject.NULL) null else (it as Number).toInt() },
        o.getBoolean("active"), o.getString("sha256"))

    private fun proposalJson(p: AgentChangeProposal) = JSONObject().put("id", p.id).put("artifactType", p.artifactType.name)
        .put("artifactName", p.artifactName).put("rationale", p.rationale).put("candidateContent", p.candidateContent).put("successCriteria", p.successCriteria)
        .put("createdAt", p.createdAt).put("status", p.status.name).put("scorecard", JSONObject()
            .put("maxContentChars", p.scorecard.maxContentChars).put("maxLatencyMs", p.scorecard.maxLatencyMs)
            .put("maxCostMicros", p.scorecard.maxCostMicros).put("requireOwnerApproval", p.scorecard.requireOwnerApproval)
            .put("requireBaselineVersion", p.scorecard.requireBaselineVersion))
        .put("evaluation", p.evaluation?.let(::evaluationJson) ?: JSONObject.NULL)
        .put("ownerApprovedAt", p.ownerApprovedAt ?: JSONObject.NULL)
        .put("generationLatencyMs", p.generationLatencyMs ?: JSONObject.NULL).put("generationCostMicros", p.generationCostMicros ?: JSONObject.NULL)
    private fun parseProposal(o: JSONObject): AgentChangeProposal {
        val s = o.getJSONObject("scorecard")
        val ev = o.opt("evaluation")
        val owner = o.opt("ownerApprovedAt")
        return AgentChangeProposal(o.getString("id"), AgentArtifactType.valueOf(o.getString("artifactType")), o.getString("artifactName"),
            o.getString("rationale"), o.getString("candidateContent"), o.getLong("createdAt"), AgentChangeStatus.valueOf(o.getString("status")),
            AgentScorecard(s.getInt("maxContentChars"), s.getLong("maxLatencyMs"), s.getLong("maxCostMicros"), s.getBoolean("requireOwnerApproval"), s.getBoolean("requireBaselineVersion")),
            if (ev == null || ev == JSONObject.NULL) null else parseEvaluation(ev as JSONObject),
            if (owner == null || owner == JSONObject.NULL) null else (owner as Number).toLong(),
            o.opt("generationLatencyMs").let { if (it == null || it == JSONObject.NULL) null else (it as Number).toLong() },
            o.opt("generationCostMicros").let { if (it == null || it == JSONObject.NULL) null else (it as Number).toLong() },
            o.optString("successCriteria", "Owner must inspect the candidate against the goal and scorecard."))
    }
    private fun evaluationJson(e: AgentEvaluation) = JSONObject().put("passed", e.passed).put("checks", JSONArray(e.checks))
        .put("failures", JSONArray(e.failures)).put("contentChars", e.contentChars).put("evaluatedAt", e.evaluatedAt)
        .put("observedLatencyMs", e.observedLatencyMs ?: JSONObject.NULL).put("observedCostMicros", e.observedCostMicros ?: JSONObject.NULL)
    private fun parseEvaluation(o: JSONObject) = AgentEvaluation(o.getBoolean("passed"), strings(o.getJSONArray("checks")), strings(o.getJSONArray("failures")), o.getInt("contentChars"), o.getLong("evaluatedAt"),
        o.opt("observedLatencyMs").let { if (it == null || it == JSONObject.NULL) null else (it as Number).toLong() },
        o.opt("observedCostMicros").let { if (it == null || it == JSONObject.NULL) null else (it as Number).toLong() })
    private fun strings(a: JSONArray) = (0 until a.length()).map { a.getString(it) }

    private fun eventJson(e: AgentTelemetryEvent) = JSONObject().put("id", e.id).put("traceId", e.traceId).put("type", e.type.name)
        .put("timestamp", e.timestamp).put("component", e.component).put("outcome", e.outcome).put("durationMs", e.durationMs ?: JSONObject.NULL)
        .put("costMicros", e.costMicros ?: JSONObject.NULL).put("summary", e.redactedSummary)
        .put("previousHash", e.previousHash).put("eventHash", e.eventHash)
    private fun parseEvent(o: JSONObject) = AgentTelemetryEvent(o.getString("id"), o.getString("traceId"), AgentEventType.valueOf(o.getString("type")),
        o.getLong("timestamp"), o.getString("component"), o.getString("outcome"), o.opt("durationMs").let { if (it == null || it == JSONObject.NULL) null else (it as Number).toLong() },
        o.opt("costMicros").let { if (it == null || it == JSONObject.NULL) null else (it as Number).toLong() }, o.optString("summary"),
        o.optString("previousHash"), o.optString("eventHash"))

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
        const val PREFERENCES = "brahma_agent_harness_v1"
        const val STORAGE_KEY = "encrypted_agent_harness_archive"
        const val KEY_ALIAS = "brahma_omega_agent_harness_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BYTES = 16
        const val TAG_BITS = 128
        const val SCHEMA_VERSION = 1
        const val MAX_PLAINTEXT_BYTES = 512 * 1024
        const val MAX_PACKED_BYTES = 520 * 1024
        val AAD = "JARVIS_OMEGA_AGENT_HARNESS_V1".toByteArray(Charsets.UTF_8)
    }
}
