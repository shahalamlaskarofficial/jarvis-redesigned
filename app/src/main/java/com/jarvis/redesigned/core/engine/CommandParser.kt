package com.jarvis.redesigned.core.engine

import com.jarvis.redesigned.core.language.LanguageDetector
import java.util.Locale

/**
 * Pure Kotlin deterministic parser for Layer A native commands.
 * Supports English, Hindi, Assamese, and Bengali aliases offline with zero LLM latency.
 */
object CommandParser {

    private val openAppRegex = Regex("^(?:open|launch|start)\\s+(.+)$", RegexOption.IGNORE_CASE)
    private val flashlightOnRegex = Regex(".*\\b(flashlight|torch)\\b.*\\b(on|enable)\\b.*|^(?:turn on|enable)\\s+(?:the\\s+)?(flashlight|torch)$", RegexOption.IGNORE_CASE)
    private val flashlightOffRegex = Regex(".*\\b(flashlight|torch)\\b.*\\b(off|disable)\\b.*|^(?:turn off|disable)\\s+(?:the\\s+)?(flashlight|torch)$", RegexOption.IGNORE_CASE)
    private val flashlightToggleRegex = Regex("^(?:toggle\\s+)?(flashlight|torch)$", RegexOption.IGNORE_CASE)

    private val volumeSetRegex = Regex(".*\\bvolume\\b.*?(\\d{1,3})\\s*%?.*", RegexOption.IGNORE_CASE)
    private val brightnessSetRegex = Regex(".*\\bbrightness\\b.*?(\\d{1,3})\\s*%?.*", RegexOption.IGNORE_CASE)

    private val timerRegex = Regex(
        ".*\\btimer\\b.*?(\\d+)\\s*(seconds?|secs?|s|minutes?|mins?|m|hours?|hrs?|h)\\b(?:\\s+(?:for|named)\\s+(.+))?",
        RegexOption.IGNORE_CASE
    )
    private val alarmRegex = Regex(
        ".*\\balarm\\b.*?(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?(?:\\s+(?:for|named)\\s+(.+))?",
        RegexOption.IGNORE_CASE
    )
    private val rememberRegex = Regex(
        "^remember\\s+(?:that\\s+)?(.+?)\\s+(?:is|=)\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val recallRegex = Regex(
        "^(?:what is|what's|recall)\\s+(?:my\\s+)?(.+?)\\??$",
        RegexOption.IGNORE_CASE
    )

    fun parse(input: String): ParsedCommand {
        val rawTrimmed = input.trim()
        if (rawTrimmed.isEmpty()) return ParsedCommand.Unmatched(rawTrimmed)

        val text = LanguageDetector.normalizeToNativeCommand(rawTrimmed)
        val lower = text.lowercase(Locale.ROOT)

        if (lower == "help" || lower == "commands" || lower == "what can you do") {
            return ParsedCommand.Help
        }

        // Memory shortcuts
        rememberRegex.matchEntire(text)?.let { m ->
            return ParsedCommand.RememberFact(
                key = m.groupValues[1].trim(),
                value = m.groupValues[2].trim()
            )
        }

        // Flashlight
        if (flashlightOnRegex.matches(lower)) return ParsedCommand.Flashlight(turnOn = true)
        if (flashlightOffRegex.matches(lower)) return ParsedCommand.Flashlight(turnOn = false)
        if (flashlightToggleRegex.matches(lower)) return ParsedCommand.Flashlight(turnOn = null)

        // Timers
        timerRegex.find(text)?.let { m ->
            val value = m.groupValues[1].toIntOrNull() ?: 0
            val unit = m.groupValues[2].lowercase(Locale.ROOT)
            val label = m.groupValues[3].trim().ifEmpty { "JARVIS Timer" }
            val seconds = when {
                unit.startsWith("h") -> value * 3600
                unit.startsWith("m") -> value * 60
                else -> value
            }
            if (seconds > 0) return ParsedCommand.SetTimer(seconds, label)
        }

        // Alarms
        alarmRegex.find(text)?.let { m ->
            var hour = m.groupValues[1].toIntOrNull() ?: -1
            val minute = m.groupValues[2].toIntOrNull() ?: 0
            val meridiem = m.groupValues[3].lowercase(Locale.ROOT)
            val label = m.groupValues[4].trim().ifEmpty { "JARVIS Alarm" }
            if (hour in 0..23 && minute in 0..59) {
                if (meridiem == "pm" && hour in 1..11) hour += 12
                if (meridiem == "am" && hour == 12) hour = 0
                return ParsedCommand.SetAlarm(hour, minute, label)
            }
        }

        // Volume
        if (lower.contains("volume")) {
            volumeSetRegex.matchEntire(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { pct ->
                return ParsedCommand.Volume(VolumeAction.SET_PERCENT, pct.coerceIn(0, 100))
            }
            return when {
                lower.contains("mute") || lower.contains("silent") -> ParsedCommand.Volume(VolumeAction.MUTE)
                lower.contains("max") || lower.contains("full") -> ParsedCommand.Volume(VolumeAction.MAX)
                lower.contains("up") || lower.contains("increase") || lower.contains("louder") -> ParsedCommand.Volume(VolumeAction.UP)
                lower.contains("down") || lower.contains("decrease") || lower.contains("lower") -> ParsedCommand.Volume(VolumeAction.DOWN)
                else -> ParsedCommand.Unmatched(rawTrimmed)
            }
        }

        // Brightness
        if (lower.contains("brightness")) {
            brightnessSetRegex.matchEntire(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { pct ->
                return ParsedCommand.Brightness(pct.coerceIn(5, 100))
            }
            if (lower.contains("max") || lower.contains("full")) return ParsedCommand.Brightness(100)
            if (lower.contains("low") || lower.contains("min") || lower.contains("dim")) return ParsedCommand.Brightness(15)
            if (lower.contains("half") || lower.contains("medium")) return ParsedCommand.Brightness(50)
        }

        // System panels
        if (lower.contains("wi-fi") || lower.contains("wifi")) {
            return ParsedCommand.OpenSystemPanel(SystemPanel.WIFI)
        }
        if (lower.contains("bluetooth")) {
            return ParsedCommand.OpenSystemPanel(SystemPanel.BLUETOOTH)
        }
        if (lower == "open settings" || lower == "device settings") {
            return ParsedCommand.OpenSystemPanel(SystemPanel.SETTINGS)
        }

        // Diagnostics & Clock
        if (lower.contains("battery") || lower.contains("system status") || lower.contains("diagnostics") || lower.contains("ram")) {
            return ParsedCommand.SystemDiagnostics
        }
        if (lower == "time" || lower == "what time is it" || lower == "date" || lower == "what is today's date") {
            return ParsedCommand.TimeAndDate
        }

        // Open installed app
        openAppRegex.matchEntire(text)?.let { m ->
            return ParsedCommand.OpenApp(m.groupValues[1].trim())
        }

        // Memory recall check
        recallRegex.matchEntire(text)?.let { m ->
            return ParsedCommand.RecallFact(m.groupValues[1].trim())
        }

        return ParsedCommand.Unmatched(rawTrimmed)
    }
}
