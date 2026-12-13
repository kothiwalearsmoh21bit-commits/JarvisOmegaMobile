package com.brahma.omega.evolution

/** A proposed change is a reviewed work item, not executable code. */
enum class EvolutionKind { SKILL, CORE_CAPABILITY }
enum class EvolutionStage {
    DRAFT, RESEARCHED, PLANNED, OWNER_APPROVED, SKILL_CREATED,
    ACTIVE, REJECTED, FAILED
}

data class EvolutionProposal(
    val id: String,
    val kind: EvolutionKind,
    val request: String,
    val createdAt: Long,
    val updatedAt: Long,
    val stage: EvolutionStage = EvolutionStage.DRAFT,
    val researchQuery: String,
    val sourceUrls: List<String> = emptyList(),
    val researchNotes: String = "",
    val plan: String = "",
    val ownerApproved: Boolean = false,
    val outcome: String = ""
)

enum class SkillAction { OPEN_APP, OPEN_URL, SET_TIMER }

data class SkillStep(
    val action: SkillAction,
    val argument: String
)

data class BrahmaSkill(
    val id: String,
    val proposalId: String,
    val name: String,
    val description: String,
    val steps: List<SkillStep>,
    val createdAt: Long,
    val enabled: Boolean = false,
    val lastRunAt: Long = 0L,
    val lastRunResult: String = ""
)

data class EvolutionSnapshot(
    val proposals: List<EvolutionProposal> = emptyList(),
    val skills: List<BrahmaSkill> = emptyList()
)
