package com.brahma.omega.evolution

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import com.brahma.omega.actions.InstalledAppLauncher
import java.net.URI

/** A validated, short-lived dispatch plan. Recomputed for every step and every run. */
data class PreparedSkillAction(
    val capabilityId: CapabilityId,
    val step: SkillStep,
    val resolvedPackageName: String? = null
)

data class SkillDispatchResult(
    val capabilityId: CapabilityId,
    val acceptedByAndroid: Boolean,
    val message: String
)

/** Executes only the fixed native actions registered in CapabilityRegistry. */
class SkillExecutionEngine(context: Context) {
    private val appContext = context.applicationContext
    private val launcher = InstalledAppLauncher(appContext)

    /** Run on a worker dispatcher: validates arguments and resolves app labels without launching. */
    fun prepare(step: SkillStep): PreparedSkillAction {
        val spec = CapabilityRegistry.require(step.action)
        require(spec.ownerConfirmationRequired) { "This capability has no valid owner-confirmation policy." }
        return when (step.action) {
            SkillAction.OPEN_APP -> {
                val label = EvolutionPolicy.validateAppLabel(step.argument)
                val matches = launcher.findExactLabel(label)
                require(matches.size == 1) {
                    if (matches.isEmpty()) "Installed app '$label' was not found."
                    else "More than one app matches '$label'."
                }
                PreparedSkillAction(spec.id, step.copy(argument = label), matches.single().packageName)
            }
            SkillAction.OPEN_URL -> {
                val uri = validateHttps(step.argument)
                PreparedSkillAction(spec.id, step.copy(argument = uri.toASCIIString()))
            }
            SkillAction.SET_TIMER -> {
                val seconds = step.argument.toLongOrNull()
                require(seconds != null && seconds in 1..86400) { "Timer duration must be 1–86,400 seconds." }
                PreparedSkillAction(spec.id, step.copy(argument = seconds.toString()))
            }
        }
    }

    /** Must be called only after the UI's explicit run confirmation. Android acceptance is not task completion. */
    fun dispatch(prepared: PreparedSkillAction, ownerConfirmed: Boolean): SkillDispatchResult {
        require(ownerConfirmed) { "Owner confirmation is required for every skill run." }
        val spec = CapabilityRegistry.require(prepared.step.action)
        require(spec.id == prepared.capabilityId && spec.ownerConfirmationRequired)
        when (prepared.capabilityId) {
            CapabilityId.OPEN_INSTALLED_APP -> {
                val packageName = prepared.resolvedPackageName ?: error("App target was not resolved during preflight.")
                require(packageName.length <= 255 && packageName.matches(Regex("[A-Za-z0-9_.]+")))
                launcher.launch(packageName)
            }
            CapabilityId.OPEN_HTTPS_URL -> {
                val uri = validateHttps(prepared.step.argument)
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri.toASCIIString()))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(intent)
            }
            CapabilityId.OPEN_TIMER_UI -> {
                val seconds = prepared.step.argument.toIntOrNull()
                    ?: error("Timer duration is invalid.")
                require(seconds in 1..86400)
                val intent = Intent(AlarmClock.ACTION_SET_TIMER)
                    .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(intent)
            }
        }
        return SkillDispatchResult(prepared.capabilityId, true,
            "Android accepted the dispatch request. Destination state is not independently verified.")
    }

    private fun validateHttps(value: String): URI {
        val uri = runCatching { URI(value) }.getOrNull()
            ?: error("Website address is invalid.")
        require(uri.scheme.equals("https", true) && !uri.host.isNullOrBlank() && uri.userInfo == null && (uri.port == -1 || uri.port in 1..65535)) {
            "Only complete HTTPS URLs without embedded credentials are allowed."
        }
        require(uri.toASCIIString().length <= 2048)
        return uri
    }
}
