package com.brahma.omega.evolution

/** Versioned editable agent artifacts. These are configuration/data, never executable code. */
enum class AgentArtifactType { SYSTEM_PROMPT, FEW_SHOT_EXAMPLES, TOOL_SCHEMA, WORKFLOW, MEMORY_RULES, ROUTING_CONFIG, SKILL_DEFINITION, SOURCE_PATCH_PROPOSAL }
enum class AgentChangeStatus { DRAFT, EVALUATED, APPROVED, ACTIVE, REJECTED }
enum class AgentEventType { PROMPT, TOOL_CALL, ERROR, USER_CORRECTION, COST, CHANGE_PROPOSED, CHANGE_EVALUATED, CHANGE_ACTIVATED, ROLLBACK, SKILL_RUN }

data class AgentArtifact(
    val id: String,
    val type: AgentArtifactType,
    val name: String,
    val version: Int,
    val content: String,
    val createdAt: Long,
    val parentVersion: Int? = null,
    val active: Boolean = false,
    val sha256: String
)

data class AgentScorecard(
    val maxContentChars: Int = 12000,
    val maxLatencyMs: Long = 60000,
    val maxCostMicros: Long = 0,
    val requireOwnerApproval: Boolean = true,
    val requireBaselineVersion: Boolean = true
)

data class AgentChangeProposal(
    val id: String,
    val artifactType: AgentArtifactType,
    val artifactName: String,
    val rationale: String,
    val candidateContent: String,
    val createdAt: Long,
    val status: AgentChangeStatus = AgentChangeStatus.DRAFT,
    val scorecard: AgentScorecard = AgentScorecard(),
    val evaluation: AgentEvaluation? = null,
    val ownerApprovedAt: Long? = null,
    val generationLatencyMs: Long? = null,
    val generationCostMicros: Long? = null,
    val successCriteria: String = "Owner must inspect the candidate against the goal and scorecard."
)

data class AgentEvaluation(
    val passed: Boolean,
    val checks: List<String>,
    val failures: List<String>,
    val contentChars: Int,
    val evaluatedAt: Long,
    val observedLatencyMs: Long? = null,
    val observedCostMicros: Long? = null
)

data class AgentTelemetryEvent(
    val id: String,
    val traceId: String,
    val type: AgentEventType,
    val timestamp: Long,
    val component: String,
    val outcome: String,
    val durationMs: Long? = null,
    val costMicros: Long? = null,
    val redactedSummary: String = "",
    val previousHash: String = "",
    val eventHash: String = ""
)

data class AgentHarnessSnapshot(
    val artifacts: List<AgentArtifact> = emptyList(),
    val proposals: List<AgentChangeProposal> = emptyList(),
    val events: List<AgentTelemetryEvent> = emptyList(),
    val rejectedDigests: List<String> = emptyList()
) {
    fun active(type: AgentArtifactType, name: String): AgentArtifact? = artifacts.firstOrNull { it.active && it.type == type && it.name == name }
}
