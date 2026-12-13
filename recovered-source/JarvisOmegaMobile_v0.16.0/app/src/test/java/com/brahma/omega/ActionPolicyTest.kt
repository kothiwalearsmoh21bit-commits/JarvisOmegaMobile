package com.brahma.omega

import com.brahma.omega.actions.ActionPolicy
import com.brahma.omega.actions.ActionRisk
import org.junit.Assert.*
import org.junit.Test

class ActionPolicyTest {
    @Test fun readOnlyDoesNotRequireConfirmation() { assertFalse(ActionPolicy.requiresConfirmation(ActionRisk.READ_ONLY)) }
    @Test fun reversibleDoesNotRequireConfirmation() { assertTrue(ActionPolicy.isAllowedWithoutConfirmation(ActionRisk.REVERSIBLE)) }
    @Test fun sensitiveRequiresConfirmation() { assertTrue(ActionPolicy.requiresConfirmation(ActionRisk.SENSITIVE)) }
    @Test fun dangerousRequiresConfirmationAndUnlock() {
        assertTrue(ActionPolicy.requiresConfirmation(ActionRisk.DANGEROUS))
        assertTrue(ActionPolicy.requiresDeviceUnlock(ActionRisk.DANGEROUS))
    }
}
