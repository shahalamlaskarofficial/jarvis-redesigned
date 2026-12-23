package com.jarvis.redesigned.core.brain

import com.jarvis.redesigned.core.briefing.DailyBriefingEngine
import com.jarvis.redesigned.core.comms.CommunicationsHelper
import com.jarvis.redesigned.core.engine.CommandResult
import com.jarvis.redesigned.core.engine.NativeCommandEngine
import com.jarvis.redesigned.core.modes.ContextModeManager
import com.jarvis.redesigned.core.research.ResearchEngine
import com.jarvis.redesigned.core.security.SecureVault
import com.jarvis.redesigned.core.smarthome.SmartHomeManager
import com.jarvis.redesigned.core.tasks.AutonomousTaskEngine
import com.jarvis.redesigned.core.telemetry.DeviceTelemetryProvider
import com.jarvis.redesigned.data.local.dao.MemoryDao
import com.jarvis.redesigned.data.local.entity.MemoryEntity
import com.jarvis.redesigned.data.preferences.AssistantMode
import com.jarvis.redesigned.data.preferences.JarvisPreferences
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class ExecutedToolPill(
    val toolName: String,
    val label: String,
    val success: Boolean
)

data class ToolExecutionResult(
    val toolName: String,
    val pillLabel: String,
    val success: Boolean,
    val output: String,
    val permissionId: String? = null
)

data class LocalToolCall(
    val name: String,
    val args: JSONObject
)

/**
 * Pure Kotlin schema builder & JSON tool-call extractor (100% JVM unit-testable).
 */
object JarvisToolSchemas {

    private val toolStartRegex = Regex("\\{\\s*\"tool\"\\s*:")

    fun buildGeminiToolsPayload(): JSONArray {
        val declarations = JSONArray().apply {
            put(decl("open_app", "Launch an installed Android app by name (e.g. YouTube, WhatsApp, Spotify, Camera, Settings).", mapOf("app_name" to ("string" to "Exact or partial app name")), listOf("app_name")))
            put(decl("set_flashlight", "Turn the rear camera flashlight on, off, or toggle it.", mapOf("state" to ("string" to "on, off, or toggle")), listOf("state")))
            put(decl("set_volume", "Adjust device media volume.", mapOf("action" to ("string" to "up, down, mute, max, or set"), "percent" to ("integer" to "0 to 100 when action is set")), listOf("action")))
            put(decl("set_brightness", "Set screen brightness percentage (5 to 100).", mapOf("percent" to ("integer" to "Brightness level 5-100")), listOf("percent")))
            put(decl("set_timer", "Start an Android countdown timer.", mapOf("seconds" to ("integer" to "Duration in seconds"), "label" to ("string" to "Short timer label")), listOf("seconds")))
            put(decl("set_alarm", "Schedule an Android alarm using 24-hour time.", mapOf("hour" to ("integer" to "Hour 0-23"), "minute" to ("integer" to "Minute 0-59"), "label" to ("string" to "Alarm label")), listOf("hour", "minute")))
            put(decl("schedule_reminder", "Schedule a background notification reminder.", mapOf("title" to ("string" to "Reminder text"), "delay_minutes" to ("integer" to "Minutes from now")), listOf("title", "delay_minutes")))
            put(decl("save_memory", "Save an important personal fact, exam date, preference, or schedule note to the user's encrypted memory vault.", mapOf("key" to ("string" to "Short label e.g. Physics Exam, Name, City"), "value" to ("string" to "The fact to remember"), "category" to ("string" to "Personal, Schedule, or General")), listOf("key", "value")))
            put(decl("recall_memory", "Search the user's local memory vault.", mapOf("query" to ("string" to "Keyword to search")), listOf("query")))
            put(decl("device_diagnostics", "Read live battery %, temperature, RAM, storage, and network telemetry.", emptyMap(), emptyList()))
            put(decl("daily_briefing", "Generate today's briefing with time, weather, battery, schedule, and alerts.", emptyMap(), emptyList()))
            put(decl("media_control", "Control active music or video playback.", mapOf("action" to ("string" to "play_pause, next, or previous")), listOf("action")))
            put(decl("set_mode", "Switch JARVIS context mode.", mapOf("mode" to ("string" to "standard, developer, gaming, study, driving, or night")), listOf("mode")))
            put(decl("control_smart_home", "Turn a configured smart home device on or off.", mapOf("device" to ("string" to "Device name e.g. bedroom light"), "turn_on" to ("boolean" to "true to turn on, false to turn off")), listOf("device", "turn_on")))
            put(decl("web_search", "Open a Google, YouTube, or Image search on the phone.", mapOf("query" to ("string" to "Search query"), "target" to ("string" to "google, youtube, or images")), listOf("query")))
            put(decl("deep_research", "Run keyless Wikipedia + DuckDuckGo knowledge lookup on a topic.", mapOf("topic" to ("string" to "Topic to research")), listOf("topic")))
            put(decl("create_calendar_event", "Open Android Calendar pre-filled with an event title.", mapOf("title" to ("string" to "Event title")), listOf("title")))
            put(decl("plan_goal", "Break a multi-step goal into prioritized tasks in JARVIS.", mapOf("goal" to ("string" to "The goal to plan")), listOf("goal")))
        }
        return JSONArray().put(JSONObject().put("functionDeclarations", declarations))
    }

    fun buildOpenAiToolsPayload(): JSONArray {
        val geminiDecls = buildGeminiToolsPayload().getJSONObject(0).getJSONArray("functionDeclarations")
        val tools = JSONArray()
        for (i in 0 until geminiDecls.length()) {
            val d = geminiDecls.getJSONObject(i)
            tools.put(
                JSONObject().apply {
                    put("type", "function")
                    put("function", JSONObject().apply {
                        put("name", d.getString("name"))
                        put("description", d.getString("description"))
                        put("parameters", d.getJSONObject("parameters"))
                    })
                }
            )
        }
        return tools
    }

    fun compactLocalToolInstruction(): String = """
If the user asks to perform a phone action, respond ONLY with JSON: {"tool":"<name>","args":{...}}
Tools: open_app(app_name), set_flashlight(state:on|off|toggle), set_volume(action:up|down|mute|max|set, percent), set_brightness(percent), set_timer(seconds, label), set_alarm(hour, minute, label), schedule_reminder(title, delay_minutes), save_memory(key, value), device_diagnostics(), daily_briefing(), media_control(action:play_pause|next|previous), set_mode(mode:standard|developer|gaming|study|driving|night), control_smart_home(device, turn_on).
Otherwise answer naturally as J.A.R.V.I.S. in 1-3 crisp sentences.
""".trim()

    fun extractLocalToolCall(rawOutput: String): LocalToolCall? {
        val startMatch = toolStartRegex.find(rawOutput) ?: return null
        val startIdx = startMatch.range.first
        var depth = 0
        var inString = false
        var escaped = false
        var endIdx = -1

        for (i in startIdx until rawOutput.length) {
            val ch = rawOutput[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            endIdx = i
                            break
                        }
                    }
                }
            }
        }

        if (endIdx <= startIdx) return null
        val jsonSlice = rawOutput.substring(startIdx, endIdx + 1)
        return runCatching {
            val obj = JSONObject(jsonSlice)
            val name = obj.optString("tool").trim()
            if (name.isEmpty()) return@runCatching null
            val args = obj.optJSONObject("args") ?: JSONObject()
            LocalToolCall(name, args)
        }.getOrNull()
    }

    private fun decl(
        name: String,
        description: String,
        props: Map<String, Pair<String, String>>,
        required: List<String>
    ): JSONObject {
        val propObj = JSONObject()
        props.forEach { (k, pair) ->
            propObj.put(k, JSONObject().put("type", pair.first).put("description", pair.second))
        }
        val params = JSONObject().apply {
            put("type", "object")
            put("properties", propObj)
            if (required.isNotEmpty()) put("required", JSONArray(required))
        }
        return JSONObject().apply {
            put("name", name)
            put("description", description)
            put("parameters", params)
        }
    }
}

/**
 * Unified On-Device Tool Executor invoked by Cloud AI Function Calling,
 * Local On-Device LLMs, AND the Offline Multi-Action Neural Brain.
 */
@Singleton
class JarvisToolRegistry @Inject constructor(
    private val nativeEngine: NativeCommandEngine,
    private val dailyBriefingEngine: DailyBriefingEngine,
    private val contextModeManager: ContextModeManager,
    private val researchEngine: ResearchEngine,
    private val smartHomeManager: SmartHomeManager,
    private val taskEngine: AutonomousTaskEngine,
    private val commsHelper: CommunicationsHelper,
    private val telemetryProvider: DeviceTelemetryProvider,
    private val secureVault: SecureVault,
    private val memoryDao: MemoryDao,
    private val preferences: JarvisPreferences
) {
    suspend fun execute(toolName: String, args: JSONObject): ToolExecutionResult {
        val settings = preferences.settingsFlow.first()
        return when (toolName.lowercase(Locale.ROOT)) {
            "open_app" -> {
                val app = args.optString("app_name").trim()
                wrapNative("open_app", "Open $app", nativeEngine.execute("open $app"))
            }
            "set_flashlight" -> {
                val st = args.optString("state", "toggle").lowercase(Locale.ROOT)
                val cmd = when (st) {
                    "on", "true" -> "flashlight on"
                    "off", "false" -> "flashlight off"
                    else -> "flashlight"
                }
                val label = when (st) {
                    "on", "true" -> "Torch ON"
                    "off", "false" -> "Torch OFF"
                    else -> "Torch Toggled"
                }
                wrapNative("set_flashlight", label, nativeEngine.execute(cmd))
            }
            "set_volume" -> {
                val action = args.optString("action", "up").lowercase(Locale.ROOT)
                val pct = args.optInt("percent", -1)
                val cmd = if (pct in 0..100 || action == "set") "volume ${pct.coerceIn(0, 100)}%" else "volume $action"
                val label = if (pct in 0..100) "Volume $pct%" else "Volume ${action.uppercase(Locale.ROOT)}"
                wrapNative("set_volume", label, nativeEngine.execute(cmd))
            }
            "set_brightness" -> {
                val pct = args.optInt("percent", 50).coerceIn(5, 100)
                wrapNative("set_brightness", "Brightness $pct%", nativeEngine.execute("brightness $pct%"))
            }
            "set_timer" -> {
                val secs = args.optInt("seconds", 60).coerceAtLeast(1)
                val lbl = args.optString("label", "JARVIS Timer").ifBlank { "JARVIS Timer" }
                val cmd = if (secs >= 60 && secs % 60 == 0) "set timer ${secs / 60} minutes for $lbl" else "set timer $secs seconds for $lbl"
                val pill = if (secs >= 60) "Timer ${secs / 60}m" else "Timer ${secs}s"
                wrapNative("set_timer", pill, nativeEngine.execute(cmd))
            }
            "set_alarm" -> {
                val h = args.optInt("hour", 7).coerceIn(0, 23)
                val m = args.optInt("minute", 0).coerceIn(0, 59)
                val lbl = args.optString("label", "JARVIS Alarm").ifBlank { "JARVIS Alarm" }
                val formatted = String.format(Locale.ROOT, "%02d:%02d", h, m)
                wrapNative("set_alarm", "Alarm $formatted", nativeEngine.execute("set alarm $formatted for $lbl"))
            }
            "schedule_reminder" -> {
                val title = args.optString("title").trim().ifBlank { "JARVIS Reminder" }
                val mins = args.optLong("delay_minutes", 15L).coerceIn(1L, 10_080L)
                taskEngine.scheduleReminder(title, mins, "HIGH", settings.activeProfileId)
                ToolExecutionResult("schedule_reminder", "Reminder ${mins}m", true, "Scheduled reminder \"$title\" in $mins minutes.")
            }
            "save_memory" -> {
                val key = args.optString("key").trim()
                val value = args.optString("value").trim()
                val cat = args.optString("category", "Personal").ifBlank { "Personal" }
                if (key.isBlank() || value.isBlank()) {
                    ToolExecutionResult("save_memory", "Memory", false, "Missing key or value.")
                } else {
                    val encrypt = settings.encryptNewMemories && secureVault.isKeystoreReady()
                    val existing = memoryDao.findByKey(key, settings.activeProfileId)
                    val stored = if (encrypt) secureVault.encryptString(value) else value
                    memoryDao.upsert(
                        existing?.copy(value = stored, category = cat, isEncrypted = encrypt, updatedAt = System.currentTimeMillis())
                            ?: MemoryEntity(profileId = settings.activeProfileId, key = key, value = stored, category = cat, isEncrypted = encrypt)
                    )
                    ToolExecutionResult("save_memory", "Saved: $key", true, "Stored \"$key\" = \"$value\" in encrypted memory.")
                }
            }
            "recall_memory" -> {
                val q = args.optString("query").trim()
                val matches = memoryDao.searchByProfile(settings.activeProfileId, q).first()
                if (matches.isEmpty()) {
                    ToolExecutionResult("recall_memory", "Memory Lookup", true, "No stored memory matched \"$q\".")
                } else {
                    val text = matches.take(4).joinToString("; ") { m ->
                        "${m.key}: ${if (m.isEncrypted) secureVault.decryptString(m.value) else m.value}"
                    }
                    ToolExecutionResult("recall_memory", "Memory Recalled", true, text)
                }
            }
            "device_diagnostics" -> {
                val t = telemetryProvider.snapshot()
                val out = "Battery ${t.batteryPercent}% (${if (t.isCharging) "charging" else "on battery"}), ${String.format(Locale.ROOT, "%.1f", t.batteryTempC)}°C, RAM free ${t.availableRamMb}/${t.totalRamMb} MB, Storage free ${String.format(Locale.ROOT, "%.1f", t.freeStorageGb)} GB, ${t.networkLabel}."
                ToolExecutionResult("device_diagnostics", "Diagnostics", true, out)
            }
            "daily_briefing" -> {
                val out = dailyBriefingEngine.generateBriefing()
                ToolExecutionResult("daily_briefing", "Daily Briefing", true, out)
            }
            "media_control" -> {
                val act = args.optString("action", "play_pause").lowercase(Locale.ROOT)
                val cmd = when (act) {
                    "next" -> "next track"
                    "previous" -> "previous track"
                    else -> "play pause"
                }
                wrapNative("media_control", "Media ${act.uppercase(Locale.ROOT)}", nativeEngine.execute(cmd))
            }
            "set_mode" -> {
                val m = when (args.optString("mode", "standard").lowercase(Locale.ROOT)) {
                    "developer", "dev" -> AssistantMode.DEVELOPER
                    "gaming" -> AssistantMode.GAMING
                    "study" -> AssistantMode.STUDY
                    "driving" -> AssistantMode.DRIVING
                    "night" -> AssistantMode.NIGHT
                    else -> AssistantMode.STANDARD
                }
                val out = contextModeManager.applyMode(m)
                ToolExecutionResult("set_mode", "${m.displayName} Mode", true, out)
            }
            "control_smart_home" -> {
                val dev = args.optString("device").trim()
                val on = args.optBoolean("turn_on", true)
                val reply = smartHomeManager.controlByVoiceQuery(dev, on)
                if (reply != null) ToolExecutionResult("control_smart_home", "$dev ${if (on) "ON" else "OFF"}", true, reply)
                else ToolExecutionResult("control_smart_home", "Smart Home", false, "No smart home device matching \"$dev\" configured.")
            }
            "web_search" -> {
                val q = args.optString("query").trim()
                val target = args.optString("target", "google").lowercase(Locale.ROOT)
                val cmd = when (target) {
                    "youtube" -> "search youtube for $q"
                    "images" -> "search images for $q"
                    else -> "search google for $q"
                }
                wrapNative("web_search", "Search: ${q.take(16)}", nativeEngine.execute(cmd))
            }
            "deep_research" -> {
                val topic = args.optString("topic").trim()
                val out = researchEngine.deepResearch(topic)
                ToolExecutionResult("deep_research", "Research: ${topic.take(14)}", true, out)
            }
            "create_calendar_event" -> {
                val title = args.optString("title").trim().ifBlank { "JARVIS Event" }
                val ok = commsHelper.openCalendarEventCreator(title)
                ToolExecutionResult("create_calendar_event", "Calendar", ok, if (ok) "Opened Calendar for \"$title\"." else "No Calendar app found.")
            }
            "plan_goal" -> {
                val goal = args.optString("goal").trim()
                val tasks = taskEngine.planMultiStepGoal(goal, settings.activeProfileId)
                ToolExecutionResult("plan_goal", "Planned ${tasks.size} Tasks", true, tasks.joinToString("\n") { "• [${it.priority}] ${it.title}" })
            }
            "read_clipboard" -> {
                val clip = commsHelper.readClipboard()
                ToolExecutionResult("read_clipboard", "Clipboard", true, clip.ifBlank { "Clipboard is empty." })
            }
            else -> ToolExecutionResult(toolName, toolName, false, "Unknown tool: $toolName")
        }
    }

    private fun wrapNative(toolName: String, pillLabel: String, res: CommandResult): ToolExecutionResult {
        return when (res) {
            is CommandResult.Success -> ToolExecutionResult(toolName, pillLabel, true, res.message)
            is CommandResult.PermissionRequired -> ToolExecutionResult(toolName, "$pillLabel (Perm)", false, res.message, res.permissionId)
            is CommandResult.ConfirmationRequired -> ToolExecutionResult(toolName, "$pillLabel (Confirm)", false, res.message)
            is CommandResult.Failure -> ToolExecutionResult(toolName, pillLabel, false, res.message)
            is CommandResult.HandOffToAi -> ToolExecutionResult(toolName, pillLabel, false, "Not matched natively.")
        }
    }
}
