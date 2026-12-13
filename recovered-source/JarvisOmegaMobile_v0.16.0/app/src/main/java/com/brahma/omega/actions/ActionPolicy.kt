package com.brahma.omega.actions

enum class ActionRisk { READ_ONLY, REVERSIBLE, SENSITIVE, DANGEROUS }

/** Central policy primitive. No model-generated action is executed directly in v0.1. */
object ActionPolicy {
    fun requiresConfirmation(risk: ActionRisk): Boolean = risk == ActionRisk.SENSITIVE || risk == ActionRisk.DANGEROUS
    fun requiresDeviceUnlock(risk: ActionRisk): Boolean = risk == ActionRisk.DANGEROUS
    fun isAllowedWithoutConfirmation(risk: ActionRisk): Boolean = risk == ActionRisk.READ_ONLY || risk == ActionRisk.REVERSIBLE
}
