package com.brahma.omega.evolution

import com.brahma.omega.actions.ActionRisk

/** Immutable registry of the only native capabilities available to declarative skills. */
enum class CapabilityId(val wireId: String) {
    OPEN_INSTALLED_APP("android.app.open_exact_label"),
    OPEN_HTTPS_URL("android.web.open_https"),
    OPEN_TIMER_UI("android.clock.open_timer_ui")
}

data class CapabilitySpec(
    val id: CapabilityId,
    val action: SkillAction,
    val risk: ActionRisk,
    val ownerConfirmationRequired: Boolean,
    val description: String
)

object CapabilityRegistry {
    private val fixed = listOf(
        CapabilitySpec(CapabilityId.OPEN_INSTALLED_APP, SkillAction.OPEN_APP, ActionRisk.REVERSIBLE, true,
            "Launch one installed app by exact visible label."),
        CapabilitySpec(CapabilityId.OPEN_HTTPS_URL, SkillAction.OPEN_URL, ActionRisk.SENSITIVE, true,
            "Open a validated HTTPS URL in an external app."),
        CapabilitySpec(CapabilityId.OPEN_TIMER_UI, SkillAction.SET_TIMER, ActionRisk.REVERSIBLE, true,
            "Open Android timer UI with a bounded duration.")
    )
    private val byAction = fixed.associateBy { it.action }

    fun all(): List<CapabilitySpec> = fixed.toList()

    fun require(action: SkillAction): CapabilitySpec =
        byAction[action] ?: error("This action is not in JARVIS's compiled capability registry.")

    fun requireWireId(wireId: String): CapabilitySpec =
        fixed.firstOrNull { it.id.wireId == wireId }
            ?: error("Unknown capability ID. Skills cannot add native capabilities.")
}
