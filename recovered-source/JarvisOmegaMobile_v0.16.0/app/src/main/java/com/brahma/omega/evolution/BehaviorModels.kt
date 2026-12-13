package com.brahma.omega.evolution

data class BehaviorProfile(
    val id: String,
    val version: Int,
    val title: String,
    val instructions: String,
    val createdAt: Long,
    val parentId: String?
)

data class BehaviorTestResult(
    val prompt: String,
    val baselineOutput: String,
    val candidateOutput: String,
    val ownerPassed: Boolean? = null
)

enum class BehaviorCandidateStatus { DRAFT, EVALUATED, ACTIVE, REJECTED }

data class BehaviorCandidate(
    val id: String,
    val request: String,
    val successCriteria: String,
    val testPrompts: List<String>,
    val instructionDraft: String,
    val createdAt: Long,
    val status: BehaviorCandidateStatus = BehaviorCandidateStatus.DRAFT,
    val results: List<BehaviorTestResult> = emptyList(),
    val evaluatorCritique: String = ""
)

data class BehaviorSnapshot(
    val activeProfileId: String? = null,
    val profiles: List<BehaviorProfile> = emptyList(),
    val candidate: BehaviorCandidate? = null
) {
    fun activeProfile(): BehaviorProfile? = profiles.firstOrNull { it.id == activeProfileId }
    fun activeInstructions(): String = activeProfile()?.instructions ?: BehaviorPolicy.DEFAULT_INSTRUCTIONS
    fun activeVersion(): Int = activeProfile()?.version ?: 1
}
