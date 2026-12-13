package com.brahma.omega

import com.brahma.omega.evolution.*
import org.junit.Assert.*
import org.junit.Test

class WhiteboxReviewTest {
    @Test fun editableArtifactsMapToReadableLogicalPaths() {
        assertEquals("agent/prompts/assistant.txt", WhiteboxReview.logicalPath(AgentArtifactType.SYSTEM_PROMPT, "assistant"))
        assertEquals("agent/tools/mobile-tools.json", WhiteboxReview.logicalPath(AgentArtifactType.TOOL_SCHEMA, "mobile tools"))
        assertTrue(WhiteboxReview.logicalPath(AgentArtifactType.SOURCE_PATCH_PROPOSAL, "change-1").startsWith("exports/source-proposals/"))
    }

    @Test fun reviewIncludesReasonBaselineAndHashes() {
        val baselineContent = "Be helpful.\\nAsk before sensitive actions."
        val baseline = AgentArtifact("a1", AgentArtifactType.SYSTEM_PROMPT, "assistant", 1, baselineContent, 1L,
            null, true, AgentHarnessPolicy.digest(baselineContent))
        val candidate = "Be concise.\\nAsk before sensitive actions.\\nVerify important claims."
        val review = WhiteboxReview.review(AgentArtifactType.SYSTEM_PROMPT, "assistant",
            "Improve concise answers while preserving approvals.", baseline, candidate)
        assertEquals(1, review.baselineVersion)
        assertEquals(AgentHarnessPolicy.digest(candidate), review.candidateSha256)
        assertTrue(review.unifiedDiff.contains("-Be helpful."))
        assertTrue(review.unifiedDiff.contains("+Be concise."))
        assertEquals(2, review.additions)
        assertEquals(1, review.removals)
        assertFalse(review.executable)
    }

    @Test fun diffIsDeterministicAndBounded() {
        val diff = WhiteboxReview.unifiedDiff("a\\nb", "a\\nc")
        assertEquals(diff, WhiteboxReview.unifiedDiff("a\\nb", "a\\nc"))
        assertTrue(diff.contains("-b"))
        assertTrue(diff.contains("+c"))
        val huge = (1..250).joinToString("\\n") { "line$it" }
        assertTrue(WhiteboxReview.unifiedDiff(huge, huge + "\\nextra").contains("full replacement"))
    }

    @Test fun auditChainDetectsTampering() {
        val first = AgentHarnessPolicy.event(AgentEventType.PROMPT, "chat", "success", "redacted")
        val firstHash = AgentHarnessPolicy.auditDigest(first, AgentHarnessPolicy.ZERO_HASH)
        val chainedFirst = first.copy(previousHash = AgentHarnessPolicy.ZERO_HASH, eventHash = firstHash)
        val second = AgentHarnessPolicy.event(AgentEventType.TOOL_CALL, "tool", "success", "opened app")
        val secondHash = AgentHarnessPolicy.auditDigest(second, firstHash)
        val chainedSecond = second.copy(previousHash = firstHash, eventHash = secondHash)
        assertTrue(AgentHarnessPolicy.verifyAuditChain(listOf(chainedFirst, chainedSecond)))
        assertFalse(AgentHarnessPolicy.verifyAuditChain(listOf(chainedFirst, chainedSecond.copy(redactedSummary = "tampered"))))
    }

    @Test fun protectedSystemBoundariesHaveNoEditableLogicalPath() {
        assertTrue(WhiteboxReview.protectedPaths().contains("core/permission-gate"))
        assertTrue(WhiteboxReview.protectedPaths().contains("core/credential-store"))
        assertTrue(WhiteboxReview.protectedPaths().contains("core/evaluator-tests"))
    }
}
