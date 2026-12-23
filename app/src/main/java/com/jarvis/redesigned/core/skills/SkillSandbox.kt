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
    AUDIO("Adjust Media Volume"),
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

    fun parseDeclaredScopes(csv: String): Set<String> {
        return csv.split(",")
            .map { it.trim().uppercase(Locale.ROOT) }
            .filter { it in allValidScopeNames }
            .toSet()
    }

    fun validateExecution(skill: SkillEntity, argument: String): SkillValidationResult {
        if (!skill.enabled) {
            return SkillValidationResult.Denied("Skill \"${skill.name}\" is disabled.")
        }

        val declared = parseDeclaredScopes(skill.declaredPermissions)
        val rendered = skill.commandTemplate
            .replace("{{arg}}", argument.trim())
            .trim()

        if (rendered.startsWith("say:", ignoreCase = true)) {
            if (SkillPermissionScope.SPEAK_TEXT.name !in declared) {
                return SkillValidationResult.Denied(
                    "Sandbox blocked \"${skill.name}\": missing SPEAK_TEXT permission declaration."
                )
            }
            return SkillValidationResult.Allowed(
                resolvedNativeCommand = null,
                directResponse = rendered.substringAfter(":").trim()
            )
        }

        val parsed = CommandParser.parse(rendered)
        val requiredScope: SkillPermissionScope = when (parsed) {
            is ParsedCommand.OpenApp -> SkillPermissionScope.OPEN_APP
            is ParsedCommand.Flashlight -> SkillPermissionScope.FLASHLIGHT
            is ParsedCommand.Volume -> SkillPermissionScope.AUDIO
            is ParsedCommand.SetTimer, is ParsedCommand.SetAlarm -> SkillPermissionScope.CLOCK
            is ParsedCommand.RecallFact -> SkillPermissionScope.READ_MEMORY
            ParsedCommand.SystemDiagnostics, ParsedCommand.TimeAndDate -> SkillPermissionScope.READ_TELEMETRY
            is ParsedCommand.Brightness,
            is ParsedCommand.OpenSystemPanel,
            is ParsedCommand.RememberFact -> {
                if (skill.skillType == "THIRD_PARTY") {
                    return SkillValidationResult.Denied(
                        "Sandbox blocked third-party skill \"${skill.name}\": system settings & memory writes are restricted."
                    )
                }
                SkillPermissionScope.READ_TELEMETRY
            }
            is ParsedCommand.SensitiveRequest,
            is ParsedCommand.ShareText,
            is ParsedCommand.WebSearch -> {
                return SkillValidationResult.Denied(
                    "Sandbox blocked \"${skill.name}\": external messaging, sharing, and web intents are restricted for sandboxed skills."
                )
            }
            ParsedCommand.Help, is ParsedCommand.Unmatched -> {
                return SkillValidationResult.Denied(
                    "Sandbox rejected \"${skill.name}\": command template \"$rendered\" is not an allowed native action or say: response."
                )
            }
        }

        if (requiredScope.name !in declared) {
            return SkillValidationResult.Denied(
                "Sandbox blocked \"${skill.name}\": attempted ${requiredScope.name} without declaring it in its manifest."
            )
        }

        return SkillValidationResult.Allowed(
            resolvedNativeCommand = rendered,
            directResponse = null
        )
    }

    fun exportToJson(skills: List<SkillEntity>): String {
        val arr = JSONArray()
        skills.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("version", s.version)
                    put("author", s.author)
                    put("description", s.description)
                    put("triggerPrefix", s.triggerPrefix)
                    put("skillType", s.skillType)
                    put("offlineCapable", s.offlineCapable)
                    put("declaredPermissions", s.declaredPermissions)
                    put("commandTemplate", s.commandTemplate)
                }
            )
        }
        return arr.toString(2)
    }

    fun importFromJson(jsonText: String): Result<List<SkillEntity>> {
        return runCatching {
            val trimmed = jsonText.trim()
            val array = if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONArray().put(JSONObject(trimmed))
            val imported = mutableListOf<SkillEntity>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.getString("id").trim()
                val name = obj.getString("name").trim()
                val trigger = obj.getString("triggerPrefix").trim()
                val template = obj.getString("commandTemplate").trim()
                require(id.isNotBlank() && name.isNotBlank() && trigger.isNotBlank() && template.isNotBlank()) {
                    "Skill manifest missing required fields (id, name, triggerPrefix, commandTemplate)."
                }
                val rawPerms = obj.optString("declaredPermissions", SkillPermissionScope.SPEAK_TEXT.name)
                val safePerms = parseDeclaredScopes(rawPerms).joinToString(",")
                imported.add(
                    SkillEntity(
                        id = id,
                        name = name,
                        version = obj.optString("version", "1.0.0"),
                        author = obj.optString("author", "Community"),
                        description = obj.optString("description", "Imported third-party skill"),
                        triggerPrefix = trigger,
                        skillType = if (obj.optString("skillType") == "CUSTOM") "CUSTOM" else "THIRD_PARTY",
                        offlineCapable = obj.optBoolean("offlineCapable", true),
                        declaredPermissions = safePerms.ifEmpty { SkillPermissionScope.SPEAK_TEXT.name },
                        commandTemplate = template,
                        enabled = true
                    )
                )
            }
            imported
        }
    }
}

@Singleton
class SkillRegistry @Inject constructor(
    private val skillDao: SkillDao
) {
    private val defaultBuiltInSkills = listOf(
        SkillEntity(
            id = "core.app_launcher",
            name = "App Launcher",
            version = "1.0.0",
            author = "JARVIS Core",
            description = "Launches installed Android apps using scoped intent queries.",
            triggerPrefix = "run app",
            skillType = "BUILT_IN",
            offlineCapable = true,
            declaredPermissions = SkillPermissionScope.OPEN_APP.name,
            commandTemplate = "open {{arg}}"
        ),
        SkillEntity(
            id = "core.torch",
            name = "Flashlight Controller",
            version = "1.0.0",
            author = "JARVIS Core",
            description = "Toggles rear Camera2 LED torch hardware offline.",
            triggerPrefix = "beam",
            skillType = "BUILT_IN",
            offlineCapable = true,
            declaredPermissions = SkillPermissionScope.FLASHLIGHT.name,
            commandTemplate = "flashlight"
        ),
        SkillEntity(
            id = "core.pomodoro",
            name = "Pomodoro Focus Timer",
            version = "1.1.0",
            author = "JARVIS Core",
            description = "Starts a 25-minute Study/Work focus timer in Android Clock.",
            triggerPrefix = "pomodoro",
            skillType = "BUILT_IN",
            offlineCapable = true,
            declaredPermissions = SkillPermissionScope.CLOCK.name,
            commandTemplate = "set timer 25 minutes for Pomodoro Focus"
        ),
        SkillEntity(
            id = "core.quick_mute",
            name = "Instant Silence",
            version = "1.0.0",
            author = "JARVIS Core",
            description = "Mutes media audio stream immediately.",
            triggerPrefix = "silence audio",
            skillType = "BUILT_IN",
            offlineCapable = true,
            declaredPermissions = SkillPermissionScope.AUDIO.name,
            commandTemplate = "volume mute"
        ),
        SkillEntity(
            id = "core.hardware_check",
            name = "Hardware Telemetry",
            version = "1.0.0",
            author = "JARVIS Core",
            description = "Reads battery charge, free RAM, and JVM heap usage.",
            triggerPrefix = "telemetry",
            skillType = "BUILT_IN",
            offlineCapable = true,
            declaredPermissions = SkillPermissionScope.READ_TELEMETRY.name,
            commandTemplate = "system diagnostics"
        )
    )

    val marketplaceCatalog: List<SkillEntity> = listOf(
        SkillEntity(
            id = "market.tea_timer",
            name = "Chai / Tea Timer",
            version = "1.0.0",
            author = "Community Pack",
            description = "One-word 4-minute kitchen timer for making tea.",
            triggerPrefix = "tea timer",
            skillType = "THIRD_PARTY",
            offlineCapable = true,
            declaredPermissions = SkillPermissionScope.CLOCK.name,
            commandTemplate = "set timer 4 minutes for Tea"
        ),
        SkillEntity(
            id = "market.quick_youtube",
            name = "Instant YouTube",
            version = "1.0.0",
            author = "Community Pack",
            description = "Shortcut skill to open YouTube directly.",
            triggerPrefix = "watch video",
            skillType = "THIRD_PARTY",
            offlineCapable = true,
            declaredPermissions = SkillPermissionScope.OPEN_APP.name,
            commandTemplate = "open YouTube"
        ),
        SkillEntity(
            id = "market.exam_sprint",
            name = "Exam Revision Sprint (15m)",
            version = "1.0.0",
            author = "Study Pack",
            description = "Launches a focused 15-minute rapid revision countdown.",
            triggerPrefix = "revision sprint",
            skillType = "THIRD_PARTY",
            offlineCapable = true,
            declaredPermissions = SkillPermissionScope.CLOCK.name,
            commandTemplate = "set timer 15 minutes for Rapid Revision"
        ),
        SkillEntity(
            id = "market.motivate",
            name = "Focus Check-In",
            version = "1.0.0",
            author = "Study Pack",
            description = "Sandboxed zero-permission text skill for a quick focus cue.",
            triggerPrefix = "focus cue",
            skillType = "THIRD_PARTY",
            offlineCapable = true,
            declaredPermissions = SkillPermissionScope.SPEAK_TEXT.name,
            commandTemplate = "say: Lock in for the next 15 minutes—one concept at a time, no distractions."
        )
    )

    suspend fun ensureSeeded() {
        if (skillDao.count() == 0) {
            skillDao.upsertAll(defaultBuiltInSkills)
        }
    }

    suspend fun matchEnabledSkill(rawInput: String): Pair<SkillEntity, String>? {
        ensureSeeded()
        val normalized = rawInput.trim().lowercase(Locale.ROOT)
        val enabled = skillDao.getEnabled()
        for (skill in enabled) {
            val prefix = skill.triggerPrefix.trim().lowercase(Locale.ROOT)
            if (prefix.isEmpty()) continue
            if (normalized == prefix) {
                return skill to ""
            }
            if (normalized.startsWith("$prefix ")) {
                return skill to rawInput.trim().substring(prefix.length).trim()
            }
        }
        return null
    }
}
