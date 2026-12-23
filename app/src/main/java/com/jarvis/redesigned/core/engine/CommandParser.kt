package com.jarvis.redesigned.core.engine

import com.jarvis.redesigned.core.language.LanguageDetector
import java.util.Locale

/**
 * Upgraded Phase 4 Natural-Language Deterministic Parser for Layer A.
 * Strips polite/conversational fillers and supports English, Hindi, Assamese, and Bengali offline.
 */
object CommandParser {

    private val leadingFillerRegex = Regex(
        "^(?:(?:hey|hi|ok|okay)\\s+)?(?:jarvis\\s*,?\\s*)?(?:(?:please|kindly|bro|buddy)\\s+)*(?:(?:can you|could you|would you|will you|i want you to|i need you to|go ahead and)\\s+)?(?:(?:please|kindly)\\s+)*",
        RegexOption.IGNORE_CASE
    )
    private val trailingFillerRegex = Regex(
        "\\s+(?:please|for me|right now|now|now please|thanks|thank you)[!?.]*$",
        RegexOption.IGNORE_CASE
    )

    private val openAppRegex = Regex("^(?:open|launch|start|run)\\s+(?:the\\s+)?(.+?)(?:\\s+app)?$", RegexOption.IGNORE_CASE)
    private val flashlightOnRegex = Regex(".*\\b(flashlight|torch|flash)\\b.*\\b(on|enable|start)\\b.*|^(?:turn on|switch on|enable)\\s+(?:the\\s+)?(flashlight|torch|flash)$", RegexOption.IGNORE_CASE)
    private val flashlightOffRegex = Regex(".*\\b(flashlight|torch|flash)\\b.*\\b(off|disable|stop)\\b.*|^(?:turn off|switch off|disable)\\s+(?:the\\s+)?(flashlight|torch|flash)$", RegexOption.IGNORE_CASE)
    private val flashlightToggleRegex = Regex("^(?:toggle\\s+)?(flashlight|torch)$", RegexOption.IGNORE_CASE)

    private val volumeSetRegex = Regex(".*\\b(?:volume|sound)\\b.*?(\\d{1,3})\\s*%?.*", RegexOption.IGNORE_CASE)
    private val brightnessSetRegex = Regex(".*\\bbrightness\\b.*?(\\d{1,3})\\s*%?.*", RegexOption.IGNORE_CASE)

    private val timerRegex = Regex(
        ".*\\b(?:timer|countdown|remind me in)\\b.*?(\\d+)\\s*(seconds?|secs?|s|minutes?|mins?|m|hours?|hrs?|h)\\b(?:\\s+(?:for|named|to)\\s+(.+))?",
        RegexOption.IGNORE_CASE
    )
    private val alarmRegex = Regex(
        ".*\\b(?:alarm|wake me(?: up)?)\\b.*?(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?(?:\\s+(?:for|named)\\s+(.+))?",
        RegexOption.IGNORE_CASE
    )
    private val rememberRegex = Regex(
        "^remember\\s+(?:that\\s+)?(.+?)\\s+(?:is|=)\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val myNameRegex = Regex(
        "^(?:my name is|call me)\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val iLiveInRegex = Regex(
        "^(?:i live in|my city is|my location is)\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val recallRegex = Regex(
        "^(?:what is|what's|recall)\\s+(?:my\\s+)?(.+?)\\??$",
        RegexOption.IGNORE_CASE
    )
    private val youtubeSearchRegex = Regex(
        "^(?:search\\s+youtube\\s+(?:for\\s+)?|play\\s+)(.+?)(?:\\s+on\\s+youtube)?$",
        RegexOption.IGNORE_CASE
    )
    private val googleSearchRegex = Regex(
        "^(?:search\\s+(?:google\\s+)?(?:for\\s+)?|google\\s+|look up\\s+)(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val shareRegex = Regex(
        "^share\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val sensitiveExternalRegex = Regex(
        "^(?:send\\s+(?:a\\s+)?(?:message|sms|whatsapp|email)|delete\\s+(?:file|all|my)|call\\s+|dial\\s+|buy\\s+|purchase\\s+).+$",
        RegexOption.IGNORE_CASE
    )

    fun stripFillers(raw: String): String {
        var s = raw.trim()
        s = leadingFillerRegex.replace(s, "").trim()
        s = trailingFillerRegex.replace(s, "").trim()
        return s.ifEmpty { raw.trim() }
    }

    fun parse(input: String): ParsedCommand {
        val rawTrimmed = input.trim()
        if (rawTrimmed.isEmpty()) return ParsedCommand.Unmatched(rawTrimmed)

        val cleaned = stripFillers(rawTrimmed)
        val text = LanguageDetector.normalizeToNativeCommand(cleaned)
        val lower = text.lowercase(Locale.ROOT)

        if (lower == "help" || lower == "commands" || lower == "what can you do" || lower == "show commands") {
            return ParsedCommand.Help
        }

        // Guard sensitive external operations (never auto-executed silently)
        if (sensitiveExternalRegex.matches(lower)) {
            return ParsedCommand.SensitiveRequest(
                actionSummary = cleaned,
                rawText = rawTrimmed
            )
        }

        // Natural memory shortcuts
        myNameRegex.matchEntire(text)?.let { m ->
            return ParsedCommand.RememberFact(key = "Name", value = m.groupValues[1].trim())
        }
        iLiveInRegex.matchEntire(text)?.let { m ->
            return ParsedCommand.RememberFact(key = "City", value = m.groupValues[1].trim())
        }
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

        // Volume / Sound
        if (lower.contains("volume") || lower.contains("sound") || lower == "mute" || lower == "silent") {
            volumeSetRegex.matchEntire(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { pct ->
                return ParsedCommand.Volume(VolumeAction.SET_PERCENT, pct.coerceIn(0, 100))
            }
            return when {
                lower.contains("mute") || lower.contains("silent") || lower.contains("quiet") -> ParsedCommand.Volume(VolumeAction.MUTE)
                lower.contains("max") || lower.contains("full") -> ParsedCommand.Volume(VolumeAction.MAX)
                lower.contains("up") || lower.contains("increase") || lower.contains("louder") || lower.contains("raise") -> ParsedCommand.Volume(VolumeAction.UP)
                lower.contains("down") || lower.contains("decrease") || lower.contains("lower") || lower.contains("reduce") -> ParsedCommand.Volume(VolumeAction.DOWN)
                else -> ParsedCommand.Unmatched(rawTrimmed)
            }
        }

        // Brightness
        if (lower.contains("brightness") || lower.contains("dim screen") || lower.contains("dim the screen") || lower.contains("make screen brighter")) {
            brightnessSetRegex.matchEntire(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { pct ->
                return ParsedCommand.Brightness(pct.coerceIn(5, 100))
            }
            if (lower.contains("max") || lower.contains("full") || lower.contains("brighter")) return ParsedCommand.Brightness(90)
            if (lower.contains("low") || lower.contains("min") || lower.contains("dim")) return ParsedCommand.Brightness(15)
            if (lower.contains("half") || lower.contains("medium")) return ParsedCommand.Brightness(50)
        }

        // Web & YouTube Search via Android Intents
        if (lower.contains("youtube") && (lower.startsWith("search") || lower.startsWith("play"))) {
            youtubeSearchRegex.matchEntire(text)?.let { m ->
                val q = m.groupValues[1].trim()
                if (q.isNotEmpty()) return ParsedCommand.WebSearch(SearchEngineTarget.YOUTUBE, q)
            }
        }
        googleSearchRegex.matchEntire(text)?.let { m ->
            val q = m.groupValues[1].trim()
            if (q.isNotEmpty()) return ParsedCommand.WebSearch(SearchEngineTarget.GOOGLE, q)
        }

        // Share Text
        shareRegex.matchEntire(text)?.let { m ->
            val payload = m.groupValues[1].trim()
            if (payload.isNotEmpty()) return ParsedCommand.ShareText(payload)
        }

        // System panels
        if (lower.contains("wi-fi") || lower.contains("wifi")) {
            return ParsedCommand.OpenSystemPanel(SystemPanel.WIFI)
        }
        if (lower.contains("bluetooth")) {
            return ParsedCommand.OpenSystemPanel(SystemPanel.BLUETOOTH)
        }
        if (lower == "open settings" || lower == "device settings" || lower == "settings") {
            return ParsedCommand.OpenSystemPanel(SystemPanel.SETTINGS)
        }

        // Diagnostics & Clock
        if (lower.contains("battery") || lower.contains("system status") || lower.contains("diagnostics") || lower.contains("ram usage") || lower == "ram") {
            return ParsedCommand.SystemDiagnostics
        }
        if (lower == "time" || lower == "what time is it" || lower == "what's the time" || lower == "date" || lower == "what is today's date" || lower == "today's date") {
            return ParsedCommand.TimeAndDate
        }

        // Open installed app
        openAppRegex.matchEntire(text)?.let { m ->
            return ParsedCommand.OpenApp(m.groupValues[1].trim())
        }

        // Direct memory recall (avoid hijacking math/unit/science "what is ..." queries)
        recallRegex.matchEntire(text)?.let { m ->
            val query = m.groupValues[1].trim()
            val looksLikeMath = query.any { it.isDigit() }
            if (!looksLikeMath && query.length <= 30) {
                return ParsedCommand.RecallFact(query)
            }
        }

        return ParsedCommand.Unmatched(rawTrimmed)
    }
}
