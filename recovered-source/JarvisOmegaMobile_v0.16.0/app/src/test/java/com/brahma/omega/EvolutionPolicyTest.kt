package com.brahma.omega

import com.brahma.omega.evolution.*
import org.junit.Assert.*
import org.junit.Test

class EvolutionPolicyTest {
    @Test fun acceptsHttpsResearchSourcesOnly() {
        assertEquals(listOf("https://developer.android.com/security"), EvolutionPolicy.validateSourceUrls(listOf("https://developer.android.com/security")))
        assertFails { EvolutionPolicy.validateSourceUrls(listOf("http://example.com")) }
        assertFails { EvolutionPolicy.validateSourceUrls(listOf("javascript:alert(1)")) }
    }

    @Test fun validatesOwnerAuthoredSkillNameAndExactAppLabel() {
        assertEquals("Open YouTube", EvolutionPolicy.validateSkillName(" Open YouTube "))
        assertFails { EvolutionPolicy.validateSkillName("<script>") }
        assertFails { EvolutionPolicy.validateAppLabel("YouTube\ncom.attacker.app") }
    }

    @Test fun skillsSupportBoundedDeclarativeActionLists() {
        val skill = BrahmaSkill("id", "proposal", "Open YouTube", "Launch app", listOf(SkillStep(SkillAction.OPEN_APP, "YouTube")), 1L)
        EvolutionPolicy.validateSkill(skill)
        EvolutionPolicy.validateSkill(skill.copy(steps = listOf(
            SkillStep(SkillAction.OPEN_APP, "YouTube"), SkillStep(SkillAction.OPEN_APP, "Settings")
        )))
        assertFails { EvolutionPolicy.validateSkill(skill.copy(steps = List(6) { SkillStep(SkillAction.OPEN_APP, "YouTube") })) }
    }

    @Test fun skillCannotBeCreatedBeforeOwnerApprovesPlan() {
        val proposal = EvolutionProposal("p", EvolutionKind.SKILL, "Add a useful skill", 1, 1, researchQuery = "query")
        assertFalse(EvolutionPolicy.canCreateSkill(proposal))
        val approved = proposal.copy(
            stage = EvolutionStage.OWNER_APPROVED, ownerApproved = true,
            sourceUrls = listOf("https://example.com/docs"), researchNotes = "Reviewed documentation and risks.",
            plan = "A sufficiently detailed implementation plan with verification and rollback steps."
        )
        assertTrue(EvolutionPolicy.canCreateSkill(approved))
    }


    @Test fun activationRequiresMatchingApprovedSkillProposal() {
        val proposal = EvolutionProposal("p", EvolutionKind.SKILL, "Create an app shortcut skill", 1, 1,
            stage = EvolutionStage.SKILL_CREATED, researchQuery = "query", sourceUrls = listOf("https://example.com/docs"),
            researchNotes = "Reviewed official documentation and security risks.",
            plan = "Create a declarative shortcut with confirmation, validation, and rollback.", ownerApproved = true)
        val skill = BrahmaSkill("s", "p", "Open YouTube", "Launch YouTube", listOf(SkillStep(SkillAction.OPEN_APP, "YouTube")), 1)
        assertTrue(EvolutionPolicy.canActivateSkill(skill, proposal))
        assertFalse(EvolutionPolicy.canActivateSkill(skill.copy(proposalId = "other"), proposal))
        assertFalse(EvolutionPolicy.canActivateSkill(skill, proposal.copy(ownerApproved = false)))
    }

    @Test fun rejectsCoreProposalInSkillActivationStage() {
        val invalid = EvolutionProposal("p", EvolutionKind.CORE_CAPABILITY, "Add a core capability", 1, 1,
            stage = EvolutionStage.ACTIVE, researchQuery = "query", sourceUrls = listOf("https://example.com/docs"),
            researchNotes = "Reviewed evidence and risks.",
            plan = "A detailed plan with implementation, testing, security and rollback steps.", ownerApproved = true)
        assertFails { EvolutionPolicy.validateProposal(invalid) }
    }

    private fun assertFails(block: () -> Unit) {
        try { block(); fail("Expected validation to reject input") } catch (_: IllegalArgumentException) { }
    }
}
