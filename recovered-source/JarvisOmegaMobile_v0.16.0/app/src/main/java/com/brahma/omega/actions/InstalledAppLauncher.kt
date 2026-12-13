package com.brahma.omega.actions

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.util.Locale

data class AppLaunchCandidate(val packageName: String, val label: String)

/** Resolves only launcher-visible installed apps; it does not inspect or control their screens. */
class InstalledAppLauncher(private val context: Context) {
    fun findExactLabel(query: String): List<AppLaunchCandidate> {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val matches = if (Build.VERSION.SDK_INT >= 33) {
            context.packageManager.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.queryIntentActivities(launcherIntent, 0)
        }
        val wanted = normalize(query)
        return matches.mapNotNull { info ->
            val label = info.loadLabel(context.packageManager)?.toString()?.trim().orEmpty()
            val packageName = info.activityInfo?.packageName ?: return@mapNotNull null
            if (label.isNotEmpty() && normalize(label) == wanted) AppLaunchCandidate(packageName, label) else null
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase(Locale.ROOT) }
    }

    fun launch(packageName: String) {
        require(packageName.isNotBlank() && packageName.length <= 255) { "Invalid application package." }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: error("Android could not find a launch activity for this app.")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
    }

    private fun normalize(value: String): String = value.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
}
