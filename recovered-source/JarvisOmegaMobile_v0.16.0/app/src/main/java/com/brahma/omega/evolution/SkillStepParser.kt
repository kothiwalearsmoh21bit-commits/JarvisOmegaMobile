package com.brahma.omega.evolution

import java.net.URI

/** Parses a deliberately small declarative skill language. No scripts or arbitrary intents. */
object SkillStepParser {
    const val MAX_STEPS = 5

    fun parse(lines: List<String>): List<SkillStep> {
        val commands = lines.map(String::trim).filter(String::isNotEmpty)
        require(commands.isNotEmpty() && commands.size <= MAX_STEPS) { "A skill needs 1–5 steps." }
        return commands.mapIndexed { index, line ->
            val separator = line.indexOf(':')
            require(separator in 1 until line.lastIndex) { "Step ${index + 1}: use ACTION:argument format." }
            val actionName = line.substring(0, separator).trim().uppercase()
            val argument = line.substring(separator + 1).trim()
            require(argument.isNotEmpty() && argument.length <= 512) { "Step ${index + 1}: invalid argument." }
            when (actionName) {
                "OPEN_APP" -> SkillStep(SkillAction.OPEN_APP, EvolutionPolicy.validateAppLabel(argument))
                "OPEN_URL" -> {
                    val uri = runCatching { URI(argument) }.getOrNull()
                    require(uri != null && uri.scheme.equals("https", true) && !uri.host.isNullOrBlank() && uri.userInfo == null) {
                        "Step ${index + 1}: only complete HTTPS URLs are allowed."
                    }
                    SkillStep(SkillAction.OPEN_URL, uri.toASCIIString())
                }
                "SET_TIMER" -> {
                    val seconds = argument.toLongOrNull()
                    require(seconds != null && seconds in 1..86400) { "Step ${index + 1}: timer must be 1–86,400 seconds." }
                    SkillStep(SkillAction.SET_TIMER, seconds.toString())
                }
                else -> throw IllegalArgumentException("Step ${index + 1}: unsupported action '$actionName'.")
            }
        }
    }

    fun describe(step: SkillStep): String = when (step.action) {
        SkillAction.OPEN_APP -> "Open app: ${step.argument}"
        SkillAction.OPEN_URL -> "Open website: ${step.argument}"
        SkillAction.SET_TIMER -> "Open Android timer for ${step.argument} seconds"
    }
}
