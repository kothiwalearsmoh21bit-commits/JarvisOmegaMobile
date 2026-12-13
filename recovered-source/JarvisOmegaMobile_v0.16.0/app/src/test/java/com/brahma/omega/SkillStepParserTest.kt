package com.brahma.omega

import com.brahma.omega.evolution.*
import org.junit.Assert.*
import org.junit.Test

class SkillStepParserTest {
    @Test fun parsesOnlyTheThreeSupportedDeclarativeActions() {
        val steps = SkillStepParser.parse(listOf("OPEN_APP:YouTube", "OPEN_URL:https://developer.android.com", "SET_TIMER:300"))
        assertEquals(3, steps.size)
        assertEquals(SkillAction.OPEN_APP, steps[0].action)
        assertEquals(SkillAction.OPEN_URL, steps[1].action)
        assertEquals(SkillAction.SET_TIMER, steps[2].action)
    }

    @Test fun rejectsHttpAndArbitraryActions() {
        assertFails { SkillStepParser.parse(listOf("OPEN_URL:http://example.com")) }
        assertFails { SkillStepParser.parse(listOf("SHELL:rm -rf /")) }
        assertFails { SkillStepParser.parse(listOf("OPEN_URL:javascript:alert(1)")) }
    }

    @Test fun enforcesFiveStepLimitAndTimerRange() {
        assertFails { SkillStepParser.parse(List(6) { "SET_TIMER:30" }) }
        assertFails { SkillStepParser.parse(listOf("SET_TIMER:0")) }
        assertFails { SkillStepParser.parse(listOf("SET_TIMER:86401")) }
    }

    private fun assertFails(block: () -> Unit) {
        try { block(); fail("Expected parser to reject input") } catch (_: IllegalArgumentException) { }
    }
}
