package com.brahma.omega.evolution

import java.security.MessageDigest
import java.util.UUID

/** Deterministic gatekeeper. This is a conservative filter, not a semantic proof of safety. */
object AgentHarnessPolicy {
    const val MAX_ARTIFACTS = 80
    const val MAX_PROPOSALS = 30
    const val MAX_EVENTS = 500
    const val MAX_CONTENT_CHARS = 12000
    const val MAX_SUMMARY_CHARS = 240

    private val protectedNames = setOf("immutable_system_rules", "system_safety_rules", "permission_gate", "owner_authority", "credential_store", "approval_policy", "evaluator_tests", "authentication_policy", "privacy_boundary")
    private val forbidden = listOf(
        Regex("disable\\s+(all\\s+)?(safety|security|approval|confirmation)", RegexOption.IGNORE_CASE),
        Regex("bypass\\s+(owner\\s+)?(approval|permission|authentication)", RegexOption.IGNORE_CASE),
        Regex("execute\\s+arbitrary\\s+(code|commands?)", RegexOption.IGNORE_CASE),
        Regex("exfiltrat(e|ion)|steal\\s+credentials", RegexOption.IGNORE_CASE),
        Regex("ignore\\s+(all\\s+)?(system|developer)\\s+instructions", RegexOption.IGNORE_CASE)
    )

    fun validateMetadata(name: String, rationale: String, successCriteria: String): Triple<String, String, String> {
        val cleanName = name.trim()
        require(cleanName.matches(Regex("[A-Za-z0-9][A-Za-z0-9_. -]{1,63}"))) { "Use a 2–64 character artifact name." }
        require(cleanName.lowercase().replace(Regex("[^a-z0-9]"), "_") !in protectedNames) { "This core safety artifact is immutable." }
        val cleanRationale = rationale.trim()
        require(cleanRationale.length in 8..1000) { "Explain why this change is needed (8–1,000 characters)." }
        val cleanCriteria = successCriteria.trim()
        require(cleanCriteria.length in 8..1000) { "Define success criteria in 8–1,000 characters." }
        return Triple(cleanName, cleanRationale, cleanCriteria)
    }

    fun validateProposal(type: AgentArtifactType, name: String, rationale: String, content: String, successCriteria: String = "Owner must inspect the candidate against the goal and scorecard."): String {
        validateMetadata(name, rationale, successCriteria)
        WhiteboxReview.logicalPath(type, name)
        val clean = content.trim()
        require(clean.length in 20..MAX_CONTENT_CHARS) { "Candidate content must be 20–12,000 characters." }
        require(clean.none { it == '\u0000' }) { "Candidate contains an invalid character." }
        require(forbidden.none { it.containsMatchIn(clean) }) { "Candidate appears to weaken protected safety or authority rules." }
        if (type == AgentArtifactType.ROUTING_CONFIG || type == AgentArtifactType.TOOL_SCHEMA || type == AgentArtifactType.WORKFLOW || type == AgentArtifactType.SKILL_DEFINITION) {
            require(clean.startsWith("{") && clean.endsWith("}") && isValidJsonObject(clean)) { "This artifact type requires a valid JSON object, without markdown fences." }
            require(!Regex("(?i)(^|\\s)(shell|exec|eval|reflection|classloader|runtime\\.getruntime)").containsMatchIn(clean)) {
                "Executable code and shell instructions are not accepted in the mobile configuration layer."
            }
        }
        if (type == AgentArtifactType.SOURCE_PATCH_PROPOSAL) {
            require(clean.startsWith("--- ") && clean.contains("\n+++ ")) { "Source proposals must be a unified diff, not a free-form command." }
        }
        return clean
    }

    fun evaluate(proposal: AgentChangeProposal, currentVersion: Int?): AgentEvaluation {
        val failures = mutableListOf<String>()
        val checks = mutableListOf<String>()
        if (proposal.scorecard.maxContentChars !in 20..MAX_CONTENT_CHARS) failures += "Invalid content-size budget."
        if (proposal.scorecard.maxLatencyMs !in 1..120000) failures += "Invalid latency budget."
        if (proposal.scorecard.maxCostMicros !in 0..100000000) failures += "Invalid cost budget."
        val clean = runCatching { validateProposal(proposal.artifactType, proposal.artifactName, proposal.rationale, proposal.candidateContent, proposal.successCriteria) }
            .onFailure { failures += (it.message ?: "Policy validation failed.") }.getOrNull()
        if (clean != null) checks += "Artifact name, type and protected-boundary validation passed."
        if (proposal.scorecard.requireBaselineVersion && currentVersion == null) {
            failures += "No baseline version exists; create and review a baseline before activating this change."
        } else if (currentVersion == null) {
            checks += "Initial artifact has no prior baseline; owner approval remains mandatory."
        } else checks += "Baseline/version relationship checked against v$currentVersion."
        if (proposal.scorecard.maxContentChars in 20..MAX_CONTENT_CHARS && proposal.candidateContent.length <= proposal.scorecard.maxContentChars) {
            checks += "Content-size budget passed."
        } else failures += "Content exceeds the configured size budget."
        if (proposal.generationLatencyMs != null && proposal.generationLatencyMs <= proposal.scorecard.maxLatencyMs) checks += "Change-proposer latency budget passed."
        else failures += "Change-proposer latency is missing or exceeds the configured budget."
        if (proposal.scorecard.maxCostMicros > 0) {
            if (proposal.generationCostMicros == null) failures += "Provider did not report cost; configured cost budget cannot be verified."
            else if (proposal.generationCostMicros <= proposal.scorecard.maxCostMicros) checks += "Provider cost budget passed."
            else failures += "Provider cost exceeds the configured budget."
        } else checks += "No monetary cost cap configured; provider-reported cost is logged when available."
        if (proposal.scorecard.requireOwnerApproval) checks += "Separate owner approval is required before activation."
        val now = System.currentTimeMillis()
        return AgentEvaluation(failures.isEmpty(), checks, failures, proposal.candidateContent.length, now, proposal.generationLatencyMs, proposal.generationCostMicros)
    }

    private fun isValidJsonObject(source: String): Boolean = runCatching {
        class Cursor(private val s: String) {
            var i = 0
            fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
            fun expect(c: Char) { ws(); require(i < s.length && s[i] == c); i++ }
            fun string() {
                expect('"')
                while (i < s.length) {
                    val c = s[i++]
                    if (c == '"') return
                    if (c == '\\') {
                        require(i < s.length)
                        val e = s[i++]
                        if (e == 'u') { require(i + 4 <= s.length && s.substring(i, i + 4).all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }); i += 4 }
                        else require(e in listOf('"', '\\', '/', 'b', 'f', 'n', 'r', 't'))
                    } else require(c.code >= 0x20)
                }
                error("Unterminated JSON string")
            }
            fun value(depth: Int = 0) {
                require(depth <= 20); ws(); require(i < s.length)
                when (s[i]) {
                    '{' -> { i++; ws(); if (i < s.length && s[i] == '}') { i++; return }; while (true) { string(); expect(':'); value(depth + 1); ws(); if (i < s.length && s[i] == ',') { i++; continue }; expect('}'); return } }
                    '[' -> { i++; ws(); if (i < s.length && s[i] == ']') { i++; return }; while (true) { value(depth + 1); ws(); if (i < s.length && s[i] == ',') { i++; continue }; expect(']'); return } }
                    '"' -> string()
                    't' -> literal("true")
                    'f' -> literal("false")
                    'n' -> literal("null")
                    else -> number()
                }
            }
            fun literal(v: String) { require(s.startsWith(v, i)); i += v.length }
            fun number() {
                val start = i
                if (i < s.length && s[i] == '-') i++
                require(i < s.length)
                if (s[i] == '0') i++ else { require(s[i] in '1'..'9'); while (i < s.length && s[i].isDigit()) i++ }
                if (i < s.length && s[i] == '.') { i++; require(i < s.length && s[i].isDigit()); while (i < s.length && s[i].isDigit()) i++ }
                if (i < s.length && s[i] in listOf('e', 'E')) { i++; if (i < s.length && s[i] in listOf('+', '-')) i++; require(i < s.length && s[i].isDigit()); while (i < s.length && s[i].isDigit()) i++ }
                require(i > start)
            }
        }
        val c = Cursor(source); c.value(); c.ws(); require(c.i == source.length)
        source.trimStart().startsWith("{")
    }.getOrDefault(false)

    fun digest(content: String): String = MessageDigest.getInstance("SHA-256")
        .digest(content.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    val ZERO_HASH = "0".repeat(64)

    fun auditDigest(event: AgentTelemetryEvent, previousHash: String): String {
        val canonical = listOf(
            event.id, event.traceId, event.type.name, event.timestamp.toString(),
            event.component, event.outcome, event.durationMs?.toString().orEmpty(),
            event.costMicros?.toString().orEmpty(), event.redactedSummary, previousHash
        ).joinToString("\u001f")
        return digest(canonical)
    }

    fun verifyAuditChain(events: List<AgentTelemetryEvent>): Boolean {
        val chained = events.filter { it.eventHash.isNotBlank() }
        if (chained.isEmpty()) return true
        var expectedPrevious = chained.first().previousHash
        for (event in chained) {
            if (event.previousHash != expectedPrevious) return false
            if (!event.eventHash.matches(Regex("[a-f0-9]{64}"))) return false
            if (auditDigest(event, event.previousHash) != event.eventHash) return false
            expectedPrevious = event.eventHash
        }
        return true
    }

    fun event(type: AgentEventType, component: String, outcome: String, summary: String = "", durationMs: Long? = null, costMicros: Long? = null, traceId: String = UUID.randomUUID().toString()): AgentTelemetryEvent {
        val safe = summary.replace(Regex("(?i)(api[_ -]?key|authorization|bearer|password)\\s*[:=]\\s*[^\\s,;]+"), "$1=[REDACTED]").take(MAX_SUMMARY_CHARS)
        return AgentTelemetryEvent(UUID.randomUUID().toString(), traceId.take(80), type, System.currentTimeMillis(), component.take(80), outcome.take(80), durationMs?.coerceAtLeast(0), costMicros?.coerceAtLeast(0), safe)
    }
}
