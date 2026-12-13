package com.brahma.omega.evolution

import java.net.URI

/** Strict allowlist for owner-authored skills. No scripts, shell, reflection or downloaded code. */
object EvolutionPolicy {
    const val MAX_REQUEST_CHARS = 1000
    const val MAX_NOTES_CHARS = 4000
    const val MAX_PLAN_CHARS = 12000
    const val MAX_SOURCES = 8
    const val MAX_SKILLS = 100
    const val MAX_SKILL_STEPS = 5
    const val MAX_SKILL_NAME_CHARS = 48
    const val MAX_APP_LABEL_CHARS = 80

    fun validateRequest(value: String): String {
        val normalized = value.trim()
        require(normalized.length in 8..MAX_REQUEST_CHARS) { "Describe the requested improvement in 8–1,000 characters." }
        require(normalized.none { it == '\u0000' }) { "Request contains an invalid character." }
        return normalized
    }

    fun validateSourceUrls(lines: List<String>): List<String> {
        val urls = lines.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        require(urls.size <= MAX_SOURCES) { "Add no more than $MAX_SOURCES research sources." }
        urls.forEach { value ->
            require(value.length <= 512) { "A research URL is too long." }
            val uri = runCatching { URI(value) }.getOrElse { throw IllegalArgumentException("Invalid research URL: $value") }
            require(uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank() && uri.userInfo == null) {
                "Only complete HTTPS research URLs are accepted."
            }
        }
        return urls
    }

    fun validateResearchNotes(value: String): String {
        val normalized = value.trim()
        require(normalized.length <= MAX_NOTES_CHARS) { "Research notes exceed the 4,000-character limit." }
        return normalized
    }

    fun validatePlan(value: String): String {
        val normalized = value.trim()
        require(normalized.length in 40..MAX_PLAN_CHARS) { "The plan must contain 40–12,000 characters." }
        return normalized
    }

    fun validateSkillName(value: String): String {
        val normalized = value.trim()
        require(normalized.length in 2..MAX_SKILL_NAME_CHARS) { "Skill name must be 2–48 characters." }
        require(normalized.all { it.isLetterOrDigit() || it == ' ' || it == '-' || it == '_' }) {
            "Use letters, numbers, spaces, hyphens or underscores in the skill name."
        }
        return normalized
    }

    fun validateAppLabel(value: String): String {
        val normalized = value.trim()
        require(normalized.length in 1..MAX_APP_LABEL_CHARS) { "Enter an installed app's exact display name." }
        require(normalized.none { it.isISOControl() }) { "App name contains invalid characters." }
        return normalized
    }

    fun validateSkill(skill: BrahmaSkill) {
        require(skill.id.length in 1..80 && skill.proposalId.length in 1..80) { "Invalid skill or proposal ID." }
        require(skill.createdAt > 0L) { "Invalid skill creation time." }
        validateSkillName(skill.name)
        require(skill.description.length <= 500 && skill.description.none { it == '\u0000' }) { "Skill description is invalid or too long." }
        require(skill.steps.size in 1..MAX_SKILL_STEPS) { "A skill must contain 1–5 steps." }
        skill.steps.forEach { step ->
            when (step.action) {
                SkillAction.OPEN_APP -> validateAppLabel(step.argument)
                SkillAction.OPEN_URL -> {
                    val uri = runCatching { java.net.URI(step.argument) }.getOrNull()
                    require(uri != null && uri.scheme.equals("https", true) && !uri.host.isNullOrBlank() && uri.userInfo == null) {
                        "Only complete HTTPS URLs are allowed in skills."
                    }
                }
                SkillAction.SET_TIMER -> require(step.argument.toLongOrNull()?.let { it in 1L..86400L } == true) {
                    "Timer duration must be 1–86,400 seconds."
                }
            }
        }
    }

    fun canCreateSkill(proposal: EvolutionProposal): Boolean =
        proposal.kind == EvolutionKind.SKILL && proposal.stage == EvolutionStage.OWNER_APPROVED && proposal.ownerApproved

    fun validateProposal(proposal: EvolutionProposal) {
        require(proposal.id.length in 1..80) { "Invalid proposal ID." }
        validateRequest(proposal.request)
        require(proposal.researchQuery.length <= 2000) { "Research query is too long." }
        validateSourceUrls(proposal.sourceUrls)
        validateResearchNotes(proposal.researchNotes)
        if (proposal.plan.isNotBlank()) validatePlan(proposal.plan)
        if (proposal.stage !in setOf(EvolutionStage.DRAFT, EvolutionStage.REJECTED, EvolutionStage.FAILED)) {
            require(proposal.sourceUrls.isNotEmpty() && proposal.researchNotes.isNotBlank()) { "Research evidence is required for this proposal stage." }
        }
        if (proposal.stage in setOf(EvolutionStage.PLANNED, EvolutionStage.OWNER_APPROVED, EvolutionStage.SKILL_CREATED, EvolutionStage.ACTIVE)) {
            require(proposal.plan.isNotBlank()) { "A technical plan is required for this proposal stage." }
        }
        val approvalStages = setOf(EvolutionStage.OWNER_APPROVED, EvolutionStage.SKILL_CREATED, EvolutionStage.ACTIVE)
        require(!proposal.ownerApproved || proposal.stage in approvalStages) { "Proposal approval state is inconsistent." }
        if (proposal.stage in approvalStages) require(proposal.ownerApproved) { "Approved stage is missing owner approval." }
        if (proposal.stage in setOf(EvolutionStage.SKILL_CREATED, EvolutionStage.ACTIVE)) {
            require(proposal.kind == EvolutionKind.SKILL) { "Only skill proposals can create or activate skills." }
        }
    }

    fun canActivateSkill(skill: BrahmaSkill, proposal: EvolutionProposal): Boolean =
        proposal.kind == EvolutionKind.SKILL && proposal.ownerApproved &&
            proposal.stage in setOf(EvolutionStage.SKILL_CREATED, EvolutionStage.ACTIVE) && skill.proposalId == proposal.id && skill.steps.isNotEmpty()
}
