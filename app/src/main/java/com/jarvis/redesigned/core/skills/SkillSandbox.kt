package com.jarvis.redesigned.core.skills

import com.jarvis.redesigned.core.engine.CommandParser
import com.jarvis.redesigned.core.engine.ParsedCommand
import com.jarvis.redesigned.data.local.dao.SkillDao
import com.jarvis.redesigned.data.local.entity.SkillEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class SkillPermissionScope(val label: String) {
    READ_TELEMETRY("Read Battery & RAM Telemetry"),
    READ_MEMORY("Read Local Personal Memory"),
    CLOCK("Set Timers & Alarms"),
    AUDIO("Adjust Media Volume & Media"),
    FLASHLIGHT("Control Rear Flashlight"),
    OPEN_APP("Launch Installed Apps"),
    SPEAK_TEXT("Return Text / Voice Response")
}

sealed class SkillValidationResult {
    data class Allowed(val resolvedNativeCommand: String?, val directResponse: String?) : SkillValidationResult()
    data class Denied(val reason: String) : SkillValidationResult()
}

object SkillSandboxValidator {
    val allValidScopeNames: Set<String> = SkillPermissionScope.entries.map { it.name }.toSet()

    fun parseDeclaredScopes(csv: String): Set<String> =
        csv.split(",").map { it.trim().uppercase(Locale.ROOT) }.filter { it in allValidScopeNames }.toSet()

    fun validateExecution(skill: SkillEntity, argument: String): SkillValidationResult {
        if (!skill.enabled) return SkillValidationResult.Denied("Skill \"${skill.name}\" is disabled.")
        val declared = parseDeclaredScopes(skill.declaredPermissions)
        val rendered = skill.commandTemplate.replace("{{arg}}", argument.trim()).trim()

        if (rendered.startsWith("say:", ignoreCase = true)) {
            if (SkillPermissionScope.SPEAK_TEXT.name !in declared) return SkillValidationResult.Denied("Sandbox blocked \"${skill.name}\": missing SPEAK_TEXT permission.")
            return SkillValidationResult.Allowed(null, rendered.substringAfter(":").trim())
        }

        val requiredScope: SkillPermissionScope = when (CommandParser.parse(rendered)) {
            is ParsedCommand.OpenApp -> SkillPermissionScope.OPEN_APP
            is ParsedCommand.Flashlight -> SkillPermissionScope.FLASHLIGHT
            is ParsedCommand.Volume, is ParsedCommand.MediaControl -> SkillPermissionScope.AUDIO
            is ParsedCommand.SetTimer, is ParsedCommand.SetAlarm, is ParsedCommand.AddReminder -> SkillPermissionScope.CLOCK
            is ParsedCommand.RecallFact -> SkillPermissionScope.READ_MEMORY
            ParsedCommand.SystemDiagnostics, ParsedCommand.TimeAndDate, ParsedCommand.RunSpeedTest -> SkillPermissionScope.READ_TELEMETRY
            is ParsedCommand.Brightness, is ParsedCommand.OpenSystemPanel, is ParsedCommand.RememberFact -> {
                if (skill.skillType == "THIRD_PARTY") return SkillValidationResult.Denied("Sandbox blocked third-party skill \"${skill.name}\": system writes restricted.")
                SkillPermissionScope.READ_TELEMETRY
            }
            is ParsedCommand.SensitiveRequest,
            is ParsedCommand.ShareText,
            is ParsedCommand.WebSearch,
            is ParsedCommand.ComposeEmail,
            is ParsedCommand.LookupContact,
            is ParsedCommand.CreateCalendarEvent,
            is ParsedCommand.ReadClipboard,
            is ParsedCommand.ControlSmartDevice,
            is ParsedCommand.DeepResearch,
            is ParsedCommand.AnalyzeWebsite,
            is ParsedCommand.VerifyClaim,
            is ParsedCommand.FetchNews,
            is ParsedCommand.PlanGoal,
            ParsedCommand.Help,
            is ParsedCommand.Unmatched -> {
                return SkillValidationResult.Denied("Sandbox blocked \"${skill.name}\": restricted or unrecognized skill command \"$rendered\".")
            }
        }

        if (requiredScope.name !in declared) {
            return SkillValidationResult.Denied("Sandbox blocked \"${skill.name}\": attempted ${requiredScope.name} without declaring it.")
        }
        return SkillValidationResult.Allowed(rendered, null)
    }

    fun exportToJson(skills: List<SkillEntity>): String {
        val arr = JSONArray()
        skills.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id); put("name", s.name); put("version", s.version); put("author", s.author)
                put("description", s.description); put("triggerPrefix", s.triggerPrefix); put("skillType", s.skillType)
                put("offlineCapable", s.offlineCapable); put("declaredPermissions", s.declaredPermissions); put("commandTemplate", s.commandTemplate)
            })
        }
        return arr.toString(2)
    }

    fun importFromJson(jsonText: String): Result<List<SkillEntity>> = runCatching {
        val trimmed = jsonText.trim()
        val array = if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONArray().put(JSONObject(trimmed))
        List(array.length()) { i ->
            val obj = array.getJSONObject(i)
            val id = obj.getString("id").trim()
            val name = obj.getString("name").trim()
            val trigger = obj.getString("triggerPrefix").trim()
            val template = obj.getString("commandTemplate").trim()
            require(id.isNotBlank() && name.isNotBlank() && trigger.isNotBlank() && template.isNotBlank()) { "Skill manifest missing required fields." }
            val safePerms = parseDeclaredScopes(obj.optString("declaredPermissions", SkillPermissionScope.SPEAK_TEXT.name)).joinToString(",")
            SkillEntity(
                id = id, name = name, version = obj.optString("version", "1.0.0"), author = obj.optString("author", "Community"),
                description = obj.optString("description", "Imported skill"), triggerPrefix = trigger,
                skillType = if (obj.optString("skillType") == "CUSTOM") "CUSTOM" else "THIRD_PARTY",
                offlineCapable = obj.optBoolean("offlineCapable", true),
                declaredPermissions = safePerms.ifEmpty { SkillPermissionScope.SPEAK_TEXT.name }, commandTemplate = template, enabled = true
            )
        }
    }
}

@Singleton
class SkillRegistry @Inject constructor(private val skillDao: SkillDao) {
    private val defaultBuiltInSkills = listOf(
        SkillEntity("core.app_launcher", "App Launcher", "1.0.0", "JARVIS Core", "Launches installed Android apps cleanly.", "run app", "BUILT_IN", true, SkillPermissionScope.OPEN_APP.name, "open {{arg}}"),
        SkillEntity("core.torch", "Flashlight Controller", "1.0.0", "JARVIS Core", "Toggles rear Camera2 LED torch offline.", "beam", "BUILT_IN", true, SkillPermissionScope.FLASHLIGHT.name, "flashlight"),
        SkillEntity("core.pomodoro", "Pomodoro Focus Timer", "1.1.0", "JARVIS Core", "Starts a 25-minute Study/Work focus timer.", "pomodoro", "BUILT_IN", true, SkillPermissionScope.CLOCK.name, "set timer 25 minutes for Pomodoro Focus"),
        SkillEntity("core.quick_mute", "Instant Silence", "1.0.0", "JARVIS Core", "Mutes media audio stream immediately.", "silence audio", "BUILT_IN", true, SkillPermissionScope.AUDIO.name, "volume mute"),
        SkillEntity("core.hardware_check", "Hardware Telemetry", "1.0.0", "JARVIS Core", "Reads battery, temp, RAM, and storage.", "telemetry", "BUILT_IN", true, SkillPermissionScope.READ_TELEMETRY.name, "system diagnostics")
    )

    val marketplaceCatalog: List<SkillEntity> = listOf(
        SkillEntity("market.tea_timer", "Chai / Tea Timer", "1.0.0", "Community Pack", "One-word 4-minute kitchen timer.", "tea timer", "THIRD_PARTY", true, SkillPermissionScope.CLOCK.name, "set timer 4 minutes for Tea"),
        SkillEntity("market.quick_youtube", "Instant YouTube", "1.0.0", "Community Pack", "Shortcut skill to open YouTube directly.", "watch video", "THIRD_PARTY", true, SkillPermissionScope.OPEN_APP.name, "open YouTube"),
        SkillEntity("market.exam_sprint", "Exam Revision Sprint (15m)", "1.0.0", "Study Pack", "15-minute rapid revision countdown.", "revision sprint", "THIRD_PARTY", true, SkillPermissionScope.CLOCK.name, "set timer 15 minutes for Rapid Revision"),
        SkillEntity("market.motivate", "Focus Check-In", "1.0.0", "Study Pack", "Zero-permission focus cue.", "focus cue", "THIRD_PARTY", true, SkillPermissionScope.SPEAK_TEXT.name, "say: Lock in for the next 15 minutes—one concept at a time.")
    )

    suspend fun ensureSeeded() { if (skillDao.count() == 0) skillDao.upsertAll(defaultBuiltInSkills) }

    suspend fun matchEnabledSkill(rawInput: String): Pair<SkillEntity, String>? {
        ensureSeeded()
        val normalized = rawInput.trim().lowercase(Locale.ROOT)
        for (skill in skillDao.getEnabled()) {
            val prefix = skill.triggerPrefix.trim().lowercase(Locale.ROOT)
            if (prefix.isEmpty()) continue
            if (normalized == prefix) return skill to ""
            if (normalized.startsWith("$prefix ")) return skill to rawInput.trim().substring(prefix.length).trim()
        }
        return null
    }
}
