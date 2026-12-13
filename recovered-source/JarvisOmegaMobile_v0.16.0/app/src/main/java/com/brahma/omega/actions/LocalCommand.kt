package com.brahma.omega.actions

/** Only an explicit, local command is routed here. Model output is never parsed as an action. */
object LocalCommandParser {
    private val openAppPattern = Regex("(?i)^\\s*(?:please\\s+)?open\\s+app\\s+(.+?)\\s*$")

    fun parseOpenApp(input: String): String? {
        val match = openAppPattern.matchEntire(input) ?: return null
        return match.groupValues[1].trim().takeIf { it.isNotEmpty() && it.length <= 80 }
    }
}
