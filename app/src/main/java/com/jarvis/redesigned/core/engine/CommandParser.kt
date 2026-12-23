package com.jarvis.redesigned.core.engine

import com.jarvis.redesigned.core.language.LanguageDetector
import java.util.Locale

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
        ".*\\b(?:timer|countdown)\\b.*?(\\d+)\\s*(seconds?|secs?|s|minutes?|mins?|m|hours?|hrs?|h)\\b(?:\\s+(?:for|named|to)\\s+(.+))?",
        RegexOption.IGNORE_CASE
    )
    private val reminderRegex = Regex(
        "^remind me(?:\\s+to)?\\s+(.+?)\\s+in\\s+(\\d+)\\s*(minutes?|mins?|m|hours?|hrs?|h)$",
        RegexOption.IGNORE_CASE
    )
    private val alarmRegex = Regex(
        ".*\\b(?:alarm|wake me(?: up)?)\\b.*?(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?(?:\\s+(?:for|named)\\s+(.+))?",
        RegexOption.IGNORE_CASE
    )
    private val rememberRegex = Regex("^remember\\s+(?:that\\s+)?(.+?)\\s+(?:is|=)\\s+(.+)$", RegexOption.IGNORE_CASE)
    private val myNameRegex = Regex("^(?:my name is|call me)\\s+(.+)$", RegexOption.IGNORE_CASE)
    private val iLiveInRegex = Regex("^(?:i live in|my city is|my location is)\\s+(.+)$", RegexOption.IGNORE_CASE)
    private val recallRegex = Regex("^(?:what is|what's|recall)\\s+(?:my\\s+)?(.+?)\\??$", RegexOption.IGNORE_CASE)

    private val imageSearchRegex = Regex("^(?:search\\s+images?\\s+(?:for\\s+|of\\s+)?|image\\s+search\\s+)(.+)$", RegexOption.IGNORE_CASE)
    private val youtubeSearchRegex = Regex("^(?:search\\s+(?:youtube|videos?)\\s+(?:for\\s+)?|play\\s+)(.+?)(?:\\s+on\\s+youtube)?$", RegexOption.IGNORE_CASE)
    private val googleSearchRegex = Regex("^(?:search\\s+(?:google\\s+|web\\s+)?(?:for\\s+)?|google\\s+|look up\\s+)(.+)$", RegexOption.IGNORE_CASE)
    private val shareRegex = Regex("^share\\s+(.+)$", RegexOption.IGNORE_CASE)

    private val researchRegex = Regex("^(?:research|deep research|investigate)\\s+(?:about\\s+|on\\s+)?(.+)$", RegexOption.IGNORE_CASE)
    private val websiteRegex = Regex("^(?:analyze|inspect|summarize)\\s+(?:website\\s+|url\\s+|site\\s+)?(https?://\\S+|[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}\\S*)$", RegexOption.IGNORE_CASE)
    private val verifyRegex = Regex("^(?:verify|fact[- ]?check)\\s+(.+)$", RegexOption.IGNORE_CASE)
    private val newsRegex = Regex("^(?:news|latest news|headlines)(?:\\s+(?:about|on|for)\\s+(.+))?$", RegexOption.IGNORE_CASE)
    private val planGoalRegex = Regex("^(?:plan|create plan for|break down)\\s+(.+)$", RegexOption.IGNORE_CASE)
    private val calendarRegex = Regex("^(?:add calendar event|schedule event|create event|add to calendar)\\s+(.+)$", RegexOption.IGNORE_CASE)
    private val contactRegex = Regex("^(?:find contact|contact|lookup contact)\\s+(.+)$", RegexOption.IGNORE_CASE)
    private val emailRegex = Regex("^(?:email|send email to|compose email to)\\s+(\\S+)(?:\\s+(?:about|subject)\\s+(.+))?$", RegexOption.IGNORE_CASE)
    private val smartHomeOnRegex = Regex("^(?:turn on|switch on)\\s+(?:the\\s+)?(.+?\\b(?:light|lights|lamp|fan|plug|ac|heater|tv|scene)\\b.*)$", RegexOption.IGNORE_CASE)
    private val smartHomeOffRegex = Regex("^(?:turn off|switch off)\\s+(?:the\\s+)?(.+?\\b(?:light|lights|lamp|fan|plug|ac|heater|tv|scene)\\b.*)$", RegexOption.IGNORE_CASE)
    private val sensitiveExternalRegex = Regex("^(?:send\\s+(?:a\\s+)?(?:message|sms|whatsapp)|delete\\s+(?:file|all|my)|call\\s+|dial\\s+|buy\\s+|purchase\\s+).+$", RegexOption.IGNORE_CASE)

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

        if (lower in setOf("help", "commands", "what can you do", "show commands")) return ParsedCommand.Help

        if (lower in setOf("play music", "pause music", "pause media", "play pause", "resume music")) return ParsedCommand.MediaControl(MediaCommandType.PLAY_PAUSE)
        if (lower in setOf("next track", "next song", "skip song", "skip track")) return ParsedCommand.MediaControl(MediaCommandType.NEXT)
        if (lower in setOf("previous track", "previous song", "last song")) return ParsedCommand.MediaControl(MediaCommandType.PREVIOUS)

        if (lower in setOf("read clipboard", "what is on my clipboard", "clipboard", "paste clipboard")) return ParsedCommand.ReadClipboard
        if (lower.contains("speed test") || lower.contains("internet speed") || lower == "test speed") return ParsedCommand.RunSpeedTest

        if (flashlightOnRegex.matches(lower)) return ParsedCommand.Flashlight(true)
        if (flashlightOffRegex.matches(lower)) return ParsedCommand.Flashlight(false)
        if (flashlightToggleRegex.matches(lower)) return ParsedCommand.Flashlight(null)

        smartHomeOnRegex.matchEntire(text)?.let { return ParsedCommand.ControlSmartDevice(it.groupValues[1].trim(), true) }
        smartHomeOffRegex.matchEntire(text)?.let { return ParsedCommand.ControlSmartDevice(it.groupValues[1].trim(), false) }

        if (sensitiveExternalRegex.matches(lower)) return ParsedCommand.SensitiveRequest(cleaned, rawTrimmed)

        calendarRegex.matchEntire(text)?.let { return ParsedCommand.CreateCalendarEvent(it.groupValues[1].trim()) }
        contactRegex.matchEntire(text)?.let { return ParsedCommand.LookupContact(it.groupValues[1].trim()) }
        emailRegex.matchEntire(text)?.let { return ParsedCommand.ComposeEmail(it.groupValues[1].trim(), it.groupValues[2].trim().ifEmpty { "Message via JARVIS" }) }

        websiteRegex.matchEntire(text)?.let { return ParsedCommand.AnalyzeWebsite(it.groupValues[1].trim()) }
        verifyRegex.matchEntire(text)?.let { return ParsedCommand.VerifyClaim(it.groupValues[1].trim()) }
        researchRegex.matchEntire(text)?.let { return ParsedCommand.DeepResearch(it.groupValues[1].trim()) }
        newsRegex.matchEntire(text)?.let { return ParsedCommand.FetchNews(it.groupValues[1].trim().ifEmpty { "technology" }) }
        planGoalRegex.matchEntire(text)?.let { return ParsedCommand.PlanGoal(it.groupValues[1].trim()) }

        reminderRegex.matchEntire(text)?.let { m ->
            val v = m.groupValues[2].toLongOrNull() ?: 5L
            val mins = if (m.groupValues[3].lowercase(Locale.ROOT).startsWith("h")) v * 60L else v
            return ParsedCommand.AddReminder(m.groupValues[1].trim(), mins)
        }

        myNameRegex.matchEntire(text)?.let { return ParsedCommand.RememberFact("Name", it.groupValues[1].trim()) }
        iLiveInRegex.matchEntire(text)?.let { return ParsedCommand.RememberFact("City", it.groupValues[1].trim()) }
        rememberRegex.matchEntire(text)?.let { return ParsedCommand.RememberFact(it.groupValues[1].trim(), it.groupValues[2].trim()) }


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

        if (lower.contains("brightness") || lower.contains("dim screen") || lower.contains("dim the screen") || lower.contains("make screen brighter")) {
            brightnessSetRegex.matchEntire(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { pct ->
                return ParsedCommand.Brightness(pct.coerceIn(5, 100))
            }
            if (lower.contains("max") || lower.contains("full") || lower.contains("brighter")) return ParsedCommand.Brightness(90)
            if (lower.contains("low") || lower.contains("min") || lower.contains("dim")) return ParsedCommand.Brightness(15)
            if (lower.contains("half") || lower.contains("medium")) return ParsedCommand.Brightness(50)
        }

        imageSearchRegex.matchEntire(text)?.let { m ->
            val q = m.groupValues[1].trim()
            if (q.isNotEmpty()) return ParsedCommand.WebSearch(SearchEngineTarget.IMAGES, q)
        }
        if ((lower.contains("youtube") || lower.startsWith("search video")) && (lower.startsWith("search") || lower.startsWith("play"))) {
            youtubeSearchRegex.matchEntire(text)?.let { m ->
                val q = m.groupValues[1].trim()
                if (q.isNotEmpty()) return ParsedCommand.WebSearch(SearchEngineTarget.YOUTUBE, q)
            }
        }
        googleSearchRegex.matchEntire(text)?.let { m ->
            val q = m.groupValues[1].trim()
            if (q.isNotEmpty()) return ParsedCommand.WebSearch(SearchEngineTarget.GOOGLE, q)
        }

        shareRegex.matchEntire(text)?.let { m ->
            val payload = m.groupValues[1].trim()
            if (payload.isNotEmpty()) return ParsedCommand.ShareText(payload)
        }

        if (lower.contains("wi-fi") || lower.contains("wifi")) return ParsedCommand.OpenSystemPanel(SystemPanel.WIFI)
        if (lower.contains("bluetooth")) return ParsedCommand.OpenSystemPanel(SystemPanel.BLUETOOTH)
        if (lower == "open settings" || lower == "device settings" || lower == "settings") return ParsedCommand.OpenSystemPanel(SystemPanel.SETTINGS)

        if (lower.contains("battery") || lower.contains("system status") || lower.contains("diagnostics") || lower.contains("ram usage") || lower == "ram" || lower.contains("storage") || lower.contains("temperature")) {
            return ParsedCommand.SystemDiagnostics
        }
        if (lower in setOf("time", "what time is it", "what's the time", "date", "what is today's date", "today's date")) {
            return ParsedCommand.TimeAndDate
        }

        openAppRegex.matchEntire(text)?.let { return ParsedCommand.OpenApp(it.groupValues[1].trim()) }

        recallRegex.matchEntire(text)?.let { m ->
            val query = m.groupValues[1].trim()
            if (!query.any { it.isDigit() } && query.length <= 30) return ParsedCommand.RecallFact(query)
        }

        return ParsedCommand.Unmatched(rawTrimmed)
    }
}
