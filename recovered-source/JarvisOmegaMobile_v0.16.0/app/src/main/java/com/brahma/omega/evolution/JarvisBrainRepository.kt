package com.brahma.omega.evolution

import android.content.Context
import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

/** Owner-controlled long-lived memory record. Content is encrypted before it reaches Room. */
data class JarvisMemoryFact(
    val id: String,
    val content: String,
    val sourceType: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class BrainMigrationResult(
    val migrated: Boolean,
    val verified: Boolean,
    val archiveSha256: String,
    val artifactCount: Int,
    val proposalCount: Int,
    val eventCount: Int,
    val message: String
)

class JarvisBrainRepository(context: Context) {
    private val db = JarvisBrainDatabase.get(context)
    private val dao = db.dao()
    private val cipher = BrainPayloadCipher()

    /** Idempotent import. The encrypted SharedPreferences archive is never modified or deleted. */
    suspend fun migrateLegacyArchive(snapshot: AgentHarnessSnapshot): BrainMigrationResult {
        require(snapshot.artifacts.size <= AgentHarnessPolicy.MAX_ARTIFACTS)
        require(snapshot.proposals.size <= AgentHarnessPolicy.MAX_PROPOSALS)
        require(snapshot.events.size <= AgentHarnessPolicy.MAX_EVENTS)
        require(AgentHarnessPolicy.verifyAuditChain(snapshot.events)) { "Legacy audit chain failed verification; import stopped." }

        val archiveHash = snapshotDigest(snapshot)
        val oldState = dao.migrationState()
        if (oldState?.verified == true && oldState.archiveSha256 == archiveHash) {
            val countsMatch = dao.artifactCount() == oldState.artifactCount &&
                dao.proposalCount() == oldState.proposalCount && dao.eventCount() == oldState.eventCount &&
                dao.approvalReceiptCount() == snapshot.proposals.count { it.ownerApprovedAt != null } &&
                dao.rejectedCandidateCount() == snapshot.rejectedDigests.size
            val payloadsMatch = countsMatch && verifyExistingPayloads(snapshot)
            if (payloadsMatch) return BrainMigrationResult(false, true, archiveHash,
                oldState.artifactCount, oldState.proposalCount, oldState.eventCount, "Existing encrypted Room records re-verified.")
        }

        val artifactRows = snapshot.artifacts.map { artifact ->
            ArtifactRecordEntity(artifact.id, artifact.type.name, artifact.version, artifact.createdAt,
                artifact.active, artifact.sha256, cipher.encrypt(artifactJson(artifact).toByteArray(), "artifact:${artifact.id}"))
        }
        val proposalRows = snapshot.proposals.map { proposal ->
            ProposalRecordEntity(proposal.id, proposal.status.name, proposal.createdAt,
                cipher.encrypt(proposalJson(proposal).toByteArray(), "proposal:${proposal.id}"))
        }
        val eventRows = snapshot.events.map { event ->
            TelemetryRecordEntity(event.id, event.type.name, event.timestamp, event.traceId,
                cipher.encrypt(eventJson(event).toByteArray(), "event:${event.id}"))
        }
        val approvalRows = snapshot.proposals.filter { it.ownerApprovedAt != null }.map { proposal ->
            val approvedAt = proposal.ownerApprovedAt!!
            val receipt = JSONObject().put("proposalId", proposal.id).put("approvedAt", approvedAt)
                .put("candidateSha256", AgentHarnessPolicy.digest(proposal.candidateContent)).toString()
            ApprovalReceiptEntity(proposal.id, proposal.id, approvedAt,
                AgentHarnessPolicy.digest(proposal.candidateContent),
                cipher.encrypt(receipt.toByteArray(), "approval:${proposal.id}"))
        }
        val rejectedRows = snapshot.rejectedDigests.map { RejectedCandidateEntity(it, System.currentTimeMillis()) }

        db.withTransaction {
            dao.clearArtifacts()
            dao.clearProposals()
            dao.clearEvents()
            dao.clearApprovalReceipts()
            dao.clearRejectedCandidates()
            if (artifactRows.isNotEmpty()) dao.putArtifacts(artifactRows)
            if (proposalRows.isNotEmpty()) dao.putProposals(proposalRows)
            if (eventRows.isNotEmpty()) dao.putEvents(eventRows)
            if (approvalRows.isNotEmpty()) dao.putApprovalReceipts(approvalRows)
            if (rejectedRows.isNotEmpty()) dao.putRejectedCandidates(rejectedRows)
            val artifactsVerified = dao.allArtifacts().all { row ->
                val original = snapshot.artifacts.first { it.id == row.id }
                String(cipher.decrypt(row.encryptedPayload, "artifact:${row.id}"), Charsets.UTF_8) == artifactJson(original)
            }
            val proposalsVerified = dao.allProposals().all { row ->
                val original = snapshot.proposals.first { it.id == row.id }
                String(cipher.decrypt(row.encryptedPayload, "proposal:${row.id}"), Charsets.UTF_8) == proposalJson(original)
            }
            val eventsVerified = dao.allEvents().all { row ->
                val original = snapshot.events.first { it.id == row.id }
                String(cipher.decrypt(row.encryptedPayload, "event:${row.id}"), Charsets.UTF_8) == eventJson(original)
            }
            val approvalsVerified = dao.allApprovalReceipts().all { row ->
                val original = snapshot.proposals.first { it.id == row.proposalId }
                val expected = JSONObject().put("proposalId", original.id)
                    .put("approvedAt", original.ownerApprovedAt)
                    .put("candidateSha256", AgentHarnessPolicy.digest(original.candidateContent)).toString()
                String(cipher.decrypt(row.encryptedPayload, "approval:${row.proposalId}"), Charsets.UTF_8) == expected
            }
            val rejectedVerified = dao.allRejectedCandidates().map { it.digest }.toSet() == snapshot.rejectedDigests.toSet()
            val verified = artifactsVerified && proposalsVerified && eventsVerified && approvalsVerified && rejectedVerified &&
                dao.artifactCount() == snapshot.artifacts.size &&
                dao.proposalCount() == snapshot.proposals.size && dao.eventCount() == snapshot.events.size &&
                dao.approvalReceiptCount() == approvalRows.size &&
                dao.rejectedCandidateCount() == rejectedRows.size
            check(verified) { "Room payload/count verification failed; transaction rolled back." }
            dao.putMigrationState(BrainMigrationStateEntity(
                id = 1, sourceSchema = 1, targetSchema = 1, archiveSha256 = archiveHash,
                completedAt = System.currentTimeMillis(), artifactCount = artifactRows.size,
                proposalCount = proposalRows.size, eventCount = eventRows.size, verified = true
            ))
        }
        val state = dao.migrationState() ?: error("Migration receipt missing after commit.")
        val finalCounts = dao.artifactCount() == state.artifactCount &&
            dao.proposalCount() == state.proposalCount && dao.eventCount() == state.eventCount
        check(state.verified && finalCounts && state.archiveSha256 == archiveHash) { "Post-commit migration verification failed." }
        return BrainMigrationResult(true, true, archiveHash, state.artifactCount, state.proposalCount,
            state.eventCount, "Encrypted archive imported; original archive preserved.")
    }

    /** Memory writes require an explicit owner approval flag at the call boundary. */
    suspend fun saveMemoryFact(content: String, sourceType: String, ownerApproved: Boolean): JarvisMemoryFact {
        require(ownerApproved) { "Owner approval is required before saving a memory fact." }
        val clean = content.trim()
        require(clean.length in 3..4000) { "Memory fact must contain 3–4,000 characters." }
        val source = sourceType.trim().lowercase()
        require(source in setOf("manual", "owner_confirmed", "conversation_context", "imported")) {
            "Use a supported memory source label."
        }
        require(!Regex("(?i)(api[_ -]?key|password|bearer\\s+[a-z0-9._-]+|private\\s+key)\\s*[:=]?").containsMatchIn(clean)) {
            "Credentials and authentication secrets must never be stored as memory facts."
        }
        val now = System.currentTimeMillis()
        val fact = JarvisMemoryFact(UUID.randomUUID().toString(), clean, source, now, now)
        val json = JSONObject().put("content", fact.content).put("sourceType", fact.sourceType)
            .put("createdAt", now).put("updatedAt", now).toString()
        dao.putMemoryFact(MemoryFactEntity(fact.id, now, now, source,
            null, cipher.encrypt(json.toByteArray(), "memory:${fact.id}")))
        return fact
    }

    suspend fun listMemoryFacts(): List<JarvisMemoryFact> = dao.activeMemoryFacts().map { row ->
        val json = JSONObject(String(cipher.decrypt(row.encryptedPayload, "memory:${row.id}"), Charsets.UTF_8))
        JarvisMemoryFact(row.id, json.getString("content"), json.getString("sourceType"),
            json.getLong("createdAt"), json.getLong("updatedAt"))
    }

    suspend fun deleteMemoryFact(id: String) {
        require(id.isNotBlank())
        dao.softDeleteMemoryFact(id, System.currentTimeMillis())
    }

    suspend fun recordSkillExecution(
        id: String,
        skillId: String,
        status: String,
        startedAt: Long,
        finishedAt: Long?,
        executionSummary: String
    ) {
        require(id.isNotBlank() && skillId.isNotBlank())
        require(status in setOf("DISPATCHED", "FAILED", "CANCELLED"))
        require(executionSummary.length <= 4000)
        val payload = JSONObject().put("summary", executionSummary)
            .put("startedAt", startedAt).put("finishedAt", finishedAt ?: JSONObject.NULL).toString()
        dao.putSkillExecution(SkillExecutionEntity(id, skillId, status, startedAt, finishedAt,
            cipher.encrypt(payload.toByteArray(), "skill-execution:$id")))
    }

    suspend fun migrationState(): BrainMigrationStateEntity? = dao.migrationState()

    private suspend fun verifyExistingPayloads(snapshot: AgentHarnessSnapshot): Boolean = runCatching {
        val artifacts = dao.allArtifacts()
        val proposals = dao.allProposals()
        val events = dao.allEvents()
        val approvals = dao.allApprovalReceipts()
        val rejected = dao.allRejectedCandidates().map { it.digest }.toSet()
        artifacts.size == snapshot.artifacts.size && artifacts.all { row ->
            val original = snapshot.artifacts.first { it.id == row.id }
            String(cipher.decrypt(row.encryptedPayload, "artifact:${row.id}"), Charsets.UTF_8) == artifactJson(original)
        } && proposals.size == snapshot.proposals.size && proposals.all { row ->
            val original = snapshot.proposals.first { it.id == row.id }
            String(cipher.decrypt(row.encryptedPayload, "proposal:${row.id}"), Charsets.UTF_8) == proposalJson(original)
        } && events.size == snapshot.events.size && events.all { row ->
            val original = snapshot.events.first { it.id == row.id }
            String(cipher.decrypt(row.encryptedPayload, "event:${row.id}"), Charsets.UTF_8) == eventJson(original)
        } && approvals.size == snapshot.proposals.count { it.ownerApprovedAt != null } && approvals.all { row ->
            val original = snapshot.proposals.first { it.id == row.proposalId }
            val expected = JSONObject().put("proposalId", original.id).put("approvedAt", original.ownerApprovedAt)
                .put("candidateSha256", AgentHarnessPolicy.digest(original.candidateContent)).toString()
            String(cipher.decrypt(row.encryptedPayload, "approval:${row.proposalId}"), Charsets.UTF_8) == expected
        } && rejected == snapshot.rejectedDigests.toSet()
    }.getOrDefault(false)

    private fun snapshotDigest(s: AgentHarnessSnapshot): String {
        val canonical = buildString {
            s.artifacts.sortedBy { it.id }.forEach { append("A|").append(it.id).append('|').append(it.sha256).append('|').append(it.version).append('\n') }
            s.proposals.sortedBy { it.id }.forEach { append("P|").append(it.id).append('|').append(AgentHarnessPolicy.digest(proposalJson(it))).append('\n') }
            s.events.forEach { append("E|").append(it.id).append('|').append(it.eventHash).append('\n') }
            s.rejectedDigests.sorted().forEach { append("R|").append(it).append('\n') }
        }
        return sha256(canonical)
    }

    private fun artifactJson(a: AgentArtifact) = JSONObject().put("id", a.id).put("type", a.type.name)
        .put("name", a.name).put("version", a.version).put("content", a.content).put("createdAt", a.createdAt)
        .put("parentVersion", a.parentVersion ?: JSONObject.NULL).put("active", a.active).put("sha256", a.sha256).toString()

    private fun proposalJson(p: AgentChangeProposal) = JSONObject().put("id", p.id).put("type", p.artifactType.name)
        .put("name", p.artifactName).put("rationale", p.rationale).put("candidateContent", p.candidateContent)
        .put("createdAt", p.createdAt).put("status", p.status.name).put("successCriteria", p.successCriteria)
        .put("scorecard", JSONObject().put("maxContentChars", p.scorecard.maxContentChars)
            .put("maxLatencyMs", p.scorecard.maxLatencyMs).put("maxCostMicros", p.scorecard.maxCostMicros)
            .put("requireOwnerApproval", p.scorecard.requireOwnerApproval).put("requireBaselineVersion", p.scorecard.requireBaselineVersion))
        .put("evaluation", p.evaluation?.let { JSONObject().put("passed", it.passed).put("checks", JSONArray(it.checks))
            .put("failures", JSONArray(it.failures)).put("contentChars", it.contentChars).put("evaluatedAt", it.evaluatedAt)
            .put("observedLatencyMs", it.observedLatencyMs ?: JSONObject.NULL)
            .put("observedCostMicros", it.observedCostMicros ?: JSONObject.NULL) } ?: JSONObject.NULL)
        .put("ownerApprovedAt", p.ownerApprovedAt ?: JSONObject.NULL)
        .put("generationLatencyMs", p.generationLatencyMs ?: JSONObject.NULL)
        .put("generationCostMicros", p.generationCostMicros ?: JSONObject.NULL).toString()

    private fun eventJson(e: AgentTelemetryEvent) = JSONObject().put("id", e.id).put("traceId", e.traceId)
        .put("type", e.type.name).put("timestamp", e.timestamp).put("component", e.component)
        .put("outcome", e.outcome).put("durationMs", e.durationMs ?: JSONObject.NULL)
        .put("costMicros", e.costMicros ?: JSONObject.NULL).put("summary", e.redactedSummary)
        .put("previousHash", e.previousHash).put("eventHash", e.eventHash).toString()

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
}
