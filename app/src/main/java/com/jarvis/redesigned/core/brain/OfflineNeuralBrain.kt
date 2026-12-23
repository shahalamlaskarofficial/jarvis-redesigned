package com.jarvis.redesigned.core.brain

import com.jarvis.redesigned.core.engine.CommandParser
import com.jarvis.redesigned.core.engine.MediaCommandType
import com.jarvis.redesigned.core.engine.OfflineSmartEngine
import com.jarvis.redesigned.core.engine.ParsedCommand
import com.jarvis.redesigned.core.engine.SearchEngineTarget
import com.jarvis.redesigned.core.engine.VolumeAction
import com.jarvis.redesigned.data.local.entity.MemoryEntity
import org.json.JSONObject
import java.util.Locale

data class OfflineBrainPlan(
    val toolCalls: List<LocalToolCall>,
    val directSpokenAnswer: String? = null,
    val autoLearnedMemory: Pair<String, String>? = null
)

/**
 * Pure-Kotlin Offline Multi-Action Semantic Brain.
 * Understands compound natural sentences, passive personal facts, contextual phrases
 * ("it's dark", "it's too loud", "I'm going to sleep", "time to study"),
 * and decomposes them into parallel native device tool calls—100% offline with 0ms LLM delay.
 */
object OfflineNeuralBrain {

    private val clauseSplitter = Regex("\\s*(?:,|\\band\\b|\\bthen\\b|\\balso\\b|;)\\s*", RegexOption.IGNORE_CASE)

    // Passive memory patterns so users can speak naturally without typing "remember X is Y"
    private val passiveExamRegex = Regex("(?:my\\s+)?([a-zA-Z0-9 ]{2,24})\\s+(?:exam|test|class|meeting|interview|deadline)\\s+(?:is\\s+)?(?:on\\s+|at\\s+)?(.+)", RegexOption.IGNORE_CASE)
    private val passivePrefRegex = Regex("(?:my\\s+favorite|my\\s+favourite)\\s+([a-zA-Z ]{2,20})\\s+is\\s+(.+)", RegexOption.IGNORE_CASE)
    private val passiveStudyRegex = Regex("i\\s+(?:study|am)\\s+in\\s+(.+)", RegexOption.IGNORE_CASE)

    fun planOffline(rawInput: String, memories: List<MemoryEntity>, batteryPercent: Int, isOnline: Boolean): OfflineBrainPlan {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return OfflineBrainPlan(emptyList())

        // 1. Check direct deterministic math/units/utilities first on whole sentence
        val directSmart = OfflineSmartEngine.tryAnswer(trimmed, memories, batteryPercent, isOnline)
        if (directSmart != null && !containsActionCue(trimmed)) {
            return OfflineBrainPlan(emptyList(), directSpokenAnswer = directSmart)
        }

        // 2. Decompose compound sentences into clauses
        val clauses = clauseSplitter.split(trimmed).map { it.trim() }.filter { it.isNotEmpty() }
        val calls = mutableListOf<LocalToolCall>()
        var autoMem: Pair<String, String>? = null

        for (clause in clauses) {
            val mapped = mapClauseToToolCall(clause)
            if (mapped != null) {
                calls.add(mapped)
                if (mapped.name == "save_memory") {
                    autoMem = mapped.args.optString("key") to mapped.args.optString("value")
                }
                continue
            }

            // Contextual natural-language inference (no rigid keywords needed!)
            val contextual = inferContextualAction(clause)
            if (contextual.isNotEmpty()) {
                calls.addAll(contextual)
                continue
            }

            // Passive memory extraction
            extractPassiveMemory(clause)?.let { (k, v) ->
                val args = JSONObject().put("key", k).put("value", v).put("category", if (k.contains("Exam") || k.contains("Schedule")) "Schedule" else "Personal")
                calls.add(LocalToolCall("save_memory", args))
                autoMem = k to v
            }
        }

        return OfflineBrainPlan(
            toolCalls = calls.distinctBy { "${it.name}:${it.args}" },
            directSpokenAnswer = if (calls.isEmpty()) directSmart else null,
            autoLearnedMemory = autoMem
        )
    }

    fun formatJarvisButlerReply(results: List<ToolExecutionResult>): String {
        if (results.isEmpty()) return "Standing by, sir."
        val successes = results.filter { it.success }
        val failures = results.filterNot { it.success }

        if (results.size == 1) {
            val single = results.first()
            return if (single.success) {
                when (single.toolName) {
                    "daily_briefing", "device_diagnostics", "deep_research", "plan_goal", "recall_memory" -> single.output
                    "save_memory" -> "Noted, sir. ${single.output}"
                    else -> "Done, sir. ${single.output}"
                }
            } else {
                single.output
            }
        }

        return buildString {
            if (successes.isNotEmpty()) {
                append("All set, sir. ")
                append(successes.joinToString("; ") { it.output.trimEnd('.') })
                append(".")
            }
            if (failures.isNotEmpty()) {
                if (successes.isNotEmpty()) append("\n")
                append("Note: ")
                append(failures.joinToString("; ") { it.output })
            }
        }.trim()
    }

    private fun mapClauseToToolCall(clause: String): LocalToolCall? {
        return when (val cmd = CommandParser.parse(clause)) {
            is ParsedCommand.OpenApp -> LocalToolCall("open_app", JSONObject().put("app_name", cmd.appQuery))
            is ParsedCommand.Flashlight -> {
                val st = when (cmd.turnOn) { true -> "on"; false -> "off"; null -> "toggle" }
                LocalToolCall("set_flashlight", JSONObject().put("state", st))
            }
            is ParsedCommand.Volume -> {
                val args = JSONObject()
                when (cmd.action) {
                    VolumeAction.UP -> args.put("action", "up")
                    VolumeAction.DOWN -> args.put("action", "down")
                    VolumeAction.MUTE -> args.put("action", "mute")
                    VolumeAction.MAX -> args.put("action", "max")
                    VolumeAction.SET_PERCENT -> { args.put("action", "set"); args.put("percent", cmd.percent ?: 50) }
                }
                LocalToolCall("set_volume", args)
            }
            is ParsedCommand.Brightness -> LocalToolCall("set_brightness", JSONObject().put("percent", cmd.percent))
            is ParsedCommand.SetTimer -> LocalToolCall("set_timer", JSONObject().put("seconds", cmd.durationSeconds).put("label", cmd.label))
            is ParsedCommand.SetAlarm -> LocalToolCall("set_alarm", JSONObject().put("hour", cmd.hour24).put("minute", cmd.minute).put("label", cmd.label))
            is ParsedCommand.AddReminder -> LocalToolCall("schedule_reminder", JSONObject().put("title", cmd.title).put("delay_minutes", cmd.minutes))
            is ParsedCommand.RememberFact -> LocalToolCall("save_memory", JSONObject().put("key", cmd.key).put("value", cmd.value))
            is ParsedCommand.RecallFact -> LocalToolCall("recall_memory", JSONObject().put("query", cmd.query))
            is ParsedCommand.MediaControl -> {
                val act = when (cmd.type) {
                    MediaCommandType.PLAY_PAUSE -> "play_pause"
                    MediaCommandType.NEXT -> "next"
                    MediaCommandType.PREVIOUS -> "previous"
                }
                LocalToolCall("media_control", JSONObject().put("action", act))
            }
            is ParsedCommand.ControlSmartDevice -> LocalToolCall("control_smart_home", JSONObject().put("device", cmd.deviceQuery).put("turn_on", cmd.turnOn))
            is ParsedCommand.WebSearch -> {
                val tgt = when (cmd.target) {
                    SearchEngineTarget.YOUTUBE -> "youtube"
                    SearchEngineTarget.IMAGES -> "images"
                    SearchEngineTarget.GOOGLE -> "google"
                }
                LocalToolCall("web_search", JSONObject().put("query", cmd.query).put("target", tgt))
            }
            is ParsedCommand.DeepResearch -> LocalToolCall("deep_research", JSONObject().put("topic", cmd.topic))
            is ParsedCommand.CreateCalendarEvent -> LocalToolCall("create_calendar_event", JSONObject().put("title", cmd.title))
            is ParsedCommand.PlanGoal -> LocalToolCall("plan_goal", JSONObject().put("goal", cmd.goal))
            ParsedCommand.ReadClipboard -> LocalToolCall("read_clipboard", JSONObject())
            ParsedCommand.SystemDiagnostics -> LocalToolCall("device_diagnostics", JSONObject())
            else -> null
        }
    }

    private fun inferContextualAction(clause: String): List<LocalToolCall> {
        val lower = clause.lowercase(Locale.ROOT)
        return when {
            lower.contains("too dark") || lower.contains("can't see") || lower.contains("need light") ->
                listOf(LocalToolCall("set_flashlight", JSONObject().put("state", "on")))
            lower.contains("too bright") || lower.contains("hurting my eyes") || lower.contains("it's late") || lower.contains("its late") ->
                listOf(LocalToolCall("set_brightness", JSONObject().put("percent", 18)))
            lower.contains("too loud") || lower.contains("be quiet") || lower.contains("silence everything") ->
                listOf(LocalToolCall("set_volume", JSONObject().put("action", "mute")))
            lower.contains("going to sleep") || lower.contains("bedtime") ->
                listOf(
                    LocalToolCall("set_mode", JSONObject().put("mode", "night")),
                    LocalToolCall("set_flashlight", JSONObject().put("state", "off"))
                )
            lower.contains("time to study") || lower.contains("focus mode") ->
                listOf(
                    LocalToolCall("set_mode", JSONObject().put("mode", "study")),
                    LocalToolCall("set_timer", JSONObject().put("seconds", 1500).put("label", "Study Focus"))
                )
            lower.contains("time to game") || lower.contains("playing games") ->
                listOf(LocalToolCall("set_mode", JSONObject().put("mode", "gaming")))
            lower.contains("status report") || lower.contains("how is my phone") || lower.contains("check my phone") ->
                listOf(LocalToolCall("device_diagnostics", JSONObject()))
            else -> emptyList()
        }
    }

    private fun extractPassiveMemory(clause: String): Pair<String, String>? {
        passiveExamRegex.matchEntire(clause)?.let { m ->
            val subject = m.groupValues[1].trim().replaceFirstChar { it.uppercase() }
            val whenText = m.groupValues[2].trim()
            if (whenText.isNotEmpty()) return "$subject Exam" to whenText
        }
        passivePrefRegex.matchEntire(clause)?.let { m ->
            val topic = m.groupValues[1].trim().replaceFirstChar { it.uppercase() }
            val value = m.groupValues[2].trim()
            if (value.isNotEmpty()) return "Favorite $topic" to value
        }
        passiveStudyRegex.matchEntire(clause)?.let { m ->
            val detail = m.groupValues[1].trim()
            if (detail.length in 2..40) return "Education" to detail
        }
        return null
    }

    private fun containsActionCue(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        return listOf("open ", "turn on", "turn off", "flashlight", "torch", "volume", "mute", "dim", "brightness", "alarm", "wake me", "timer", "remind me", "play ", "pause", "mode", "briefing").any { lower.contains(it) }
    }
}
