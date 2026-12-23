package com.jarvis.redesigned.core.engine

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.view.KeyEvent
import com.jarvis.redesigned.core.comms.CommunicationsHelper
import com.jarvis.redesigned.core.permissions.PermissionManager
import com.jarvis.redesigned.core.research.ResearchEngine
import com.jarvis.redesigned.core.security.SecureVault
import com.jarvis.redesigned.core.smarthome.SmartHomeManager
import com.jarvis.redesigned.core.tasks.AutonomousTaskEngine
import com.jarvis.redesigned.core.telemetry.DeviceTelemetryProvider
import com.jarvis.redesigned.data.local.dao.MemoryDao
import com.jarvis.redesigned.data.local.entity.MemoryEntity
import com.jarvis.redesigned.data.preferences.JarvisPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NativeCommandEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissionManager: PermissionManager,
    private val memoryDao: MemoryDao,
    private val secureVault: SecureVault,
    private val preferences: JarvisPreferences,
    private val commsHelper: CommunicationsHelper,
    private val telemetryProvider: DeviceTelemetryProvider,
    private val researchEngine: ResearchEngine,
    private val taskEngine: AutonomousTaskEngine,
    private val smartHomeManager: SmartHomeManager
) {
    private var torchEnabled = false

    suspend fun execute(rawInput: String): CommandResult {
        val settings = preferences.settingsFlow.first()
        return when (val cmd = CommandParser.parse(rawInput)) {
            is ParsedCommand.OpenApp -> launchInstalledApp(cmd.appQuery)
            is ParsedCommand.Flashlight -> toggleFlashlight(cmd.turnOn)
            is ParsedCommand.Volume -> adjustVolume(cmd.action, cmd.percent)
            is ParsedCommand.Brightness -> setBrightness(cmd.percent)
            is ParsedCommand.SetTimer -> startTimer(cmd.durationSeconds, cmd.label)
            is ParsedCommand.SetAlarm -> setAlarm(cmd.hour24, cmd.minute, cmd.label)
            is ParsedCommand.OpenSystemPanel -> openSystemPanel(cmd.panel)
            is ParsedCommand.WebSearch -> openWebSearch(cmd.target, cmd.query)
            is ParsedCommand.ShareText -> shareText(cmd.text)
            is ParsedCommand.RememberFact -> storeMemory(cmd.key, cmd.value, settings.activeProfileId, settings.encryptNewMemories)
            is ParsedCommand.RecallFact -> recallMemory(cmd.query, rawInput, settings.activeProfileId)
            is ParsedCommand.MediaControl -> handleMedia(cmd.type)
            ParsedCommand.ReadClipboard -> readClipboard()
            is ParsedCommand.CreateCalendarEvent -> if (commsHelper.openCalendarEventCreator(cmd.title)) CommandResult.Success("Opened Calendar for \"${cmd.title}\".", "CALENDAR") else CommandResult.Failure("No Calendar app found.", "CALENDAR")
            is ParsedCommand.LookupContact -> lookupContact(cmd.query)
            is ParsedCommand.ComposeEmail -> if (commsHelper.openEmailComposer(cmd.to, cmd.subject, "")) CommandResult.Success("Opened Email composer for ${cmd.to}.", "EMAIL") else CommandResult.Failure("No email app available.", "EMAIL")
            is ParsedCommand.DeepResearch -> CommandResult.Success(researchEngine.deepResearch(cmd.topic), "DEEP_RESEARCH")
            is ParsedCommand.AnalyzeWebsite -> CommandResult.Success(researchEngine.analyzeWebsite(cmd.url), "WEBSITE_ANALYSIS")
            is ParsedCommand.VerifyClaim -> CommandResult.Success(researchEngine.verifyInformation(cmd.claim), "INFO_VERIFY")
            is ParsedCommand.FetchNews -> fetchNewsSummary(cmd.topic)
            is ParsedCommand.PlanGoal -> {
                val tasks = taskEngine.planMultiStepGoal(cmd.goal, settings.activeProfileId)
                val summary = buildString {
                    appendLine("Planned ${tasks.size} prioritized tasks for \"${cmd.goal}\":")
                    tasks.forEachIndexed { idx, t -> appendLine("${idx + 1}. [${t.priority}] ${t.title}") }
                }.trim()
                CommandResult.Success(summary, "TASK_PLAN")
            }
            is ParsedCommand.AddReminder -> {
                val task = taskEngine.scheduleReminder(cmd.title, cmd.minutes, "HIGH", settings.activeProfileId)
                CommandResult.Success("Scheduled background reminder: \"${task.title}\" in ${cmd.minutes} min.", "REMINDER")
            }
            is ParsedCommand.ControlSmartDevice -> {
                val reply = smartHomeManager.controlByVoiceQuery(cmd.deviceQuery, cmd.turnOn)
                if (reply != null) CommandResult.Success(reply, "SMART_HOME")
                else CommandResult.Failure("No smart home device matching \"${cmd.deviceQuery}\". Add it under Tools → Home.", "SMART_HOME")
            }
            ParsedCommand.RunSpeedTest -> CommandResult.Success("Internet Speed Test: ${telemetryProvider.runSpeedTest().status}", "SPEED_TEST")
            is ParsedCommand.SensitiveRequest -> CommandResult.ConfirmationRequired("Safety Guard: \"${cmd.actionSummary}\" requires explicit confirmation.", "SENSITIVE_ACTION_GATE", cmd.actionSummary)
            ParsedCommand.SystemDiagnostics -> readDiagnostics()
            ParsedCommand.TimeAndDate -> readTimeAndDate()
            ParsedCommand.Help -> CommandResult.Success(
                buildString {
                    appendLine("JARVIS v5.0 Complete Command Suite:")
                    appendLine("• Device: Open [app], Torch on/off, Volume 60%, Dim screen, Play/Pause/Next track, Clipboard")
                    appendLine("• Comms & Schedule: Remind me to [task] in 15 mins, Add calendar event [title], Find contact [name], Email [addr]")
                    appendLine("• Research & News: Research [topic], Verify [claim], Analyze website [url], News about [topic], Speed test")
                    appendLine("• Smart Math & Units: 18% of 2450, sqrt(144), Convert 5 km to miles")
                    appendLine("• Automation & Home: Good morning, Plan [goal], Turn on [bedroom light], Daily briefing")
                    append("• Plus Vision/OCR, PDF Gen, GitHub/API Dev Lab & Multi-Agent AI in the Tools tab.")
                },
                "HELP"
            )
            is ParsedCommand.Unmatched -> CommandResult.HandOffToAi(cmd.rawText)
        }
    }

    private fun handleMedia(type: MediaCommandType): CommandResult {
        val code = when (type) {
            MediaCommandType.PLAY_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            MediaCommandType.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
            MediaCommandType.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
        }
        return CommandResult.Success(commsHelper.dispatchMediaControl(code), "MEDIA_CONTROL")
    }

    private fun readClipboard(): CommandResult {
        val clip = commsHelper.readClipboard()
        return CommandResult.Success(if (clip.isBlank()) "Clipboard is empty." else "Clipboard:\n${clip.take(600)}", "CLIPBOARD")
    }

    private fun lookupContact(query: String): CommandResult {
        if (!permissionManager.hasContactsPermission()) {
            return CommandResult.PermissionRequired("Grant Contacts permission to search your phonebook.", "READ_CONTACTS", "CONTACT_LOOKUP")
        }
        val matches = commsHelper.searchContacts(query)
        return if (matches.isEmpty()) CommandResult.Failure("No contact matching \"$query\".", "CONTACT_LOOKUP")
        else CommandResult.Success("Matching Contacts:\n${matches.joinToString("\n") { "• ${it.name}: ${it.phoneNumber}" }}", "CONTACT_LOOKUP")
    }

    private suspend fun fetchNewsSummary(topic: String): CommandResult {
        val items = researchEngine.fetchLiveNews(topic)
        return if (items.isEmpty()) CommandResult.Failure("Could not fetch live news right now.", "NEWS")
        else CommandResult.Success(buildString {
            appendLine("Live Headlines ($topic):")
            items.take(5).forEach { appendLine("• ${it.title} (${it.source})") }
        }.trim(), "NEWS")
    }

    private fun launchInstalledApp(query: String): CommandResult {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        else @Suppress("DEPRECATION") pm.queryIntentActivities(mainIntent, 0)

        val normalizedQuery = query.lowercase(Locale.ROOT).trim()
        val match = apps.firstOrNull { it.loadLabel(pm).toString().lowercase(Locale.ROOT) == normalizedQuery }
            ?: apps.firstOrNull { it.loadLabel(pm).toString().lowercase(Locale.ROOT).contains(normalizedQuery) }
            ?: return CommandResult.Failure("No installed app matching \"$query\" was found.", "OPEN_APP")

        val label = match.loadLabel(pm).toString()
        val launchIntent = pm.getLaunchIntentForPackage(match.activityInfo.packageName)?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            ?: return CommandResult.Failure("Android blocked launching $label directly.", "OPEN_APP")

        context.startActivity(launchIntent)
        return CommandResult.Success("Launching $label.", "OPEN_APP")
    }

    private fun toggleFlashlight(turnOn: Boolean?): CommandResult {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true && chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: return CommandResult.Failure("No rear flashlight hardware detected.", "FLASHLIGHT")
            val targetState = turnOn ?: !torchEnabled
            cameraManager.setTorchMode(cameraId, targetState)
            torchEnabled = targetState
            CommandResult.Success(if (targetState) "Flashlight turned on." else "Flashlight turned off.", "FLASHLIGHT")
        } catch (e: Exception) {
            CommandResult.Failure("Could not control flashlight: ${e.localizedMessage ?: "hardware busy"}", "FLASHLIGHT")
        }
    }

    private fun adjustVolume(action: VolumeAction, percent: Int?): CommandResult {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val stream = AudioManager.STREAM_MUSIC
        val maxVol = audio.getStreamMaxVolume(stream).coerceAtLeast(1)
        val reply = when (action) {
            VolumeAction.UP -> { audio.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI); "Media volume increased." }
            VolumeAction.DOWN -> { audio.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI); "Media volume decreased." }
            VolumeAction.MUTE -> { audio.setStreamVolume(stream, 0, AudioManager.FLAG_SHOW_UI); "Media volume muted." }
            VolumeAction.MAX -> { audio.setStreamVolume(stream, maxVol, AudioManager.FLAG_SHOW_UI); "Media volume set to maximum." }
            VolumeAction.SET_PERCENT -> {
                val pct = (percent ?: 50).coerceIn(0, 100)
                audio.setStreamVolume(stream, ((pct / 100f) * maxVol).toInt().coerceIn(0, maxVol), AudioManager.FLAG_SHOW_UI)
                "Media volume set to $pct%."
            }
        }
        return CommandResult.Success(reply, "VOLUME")
    }

    private fun setBrightness(percent: Int): CommandResult {
        if (!permissionManager.canWriteSystemSettings()) {
            return CommandResult.PermissionRequired("Android requires \"Modify System Settings\" permission to adjust brightness.", "WRITE_SETTINGS", "BRIGHTNESS")
        }
        return try {
            val resolver = context.contentResolver
            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, ((percent.coerceIn(5, 100) / 100f) * 255).toInt().coerceIn(12, 255))
            CommandResult.Success("Screen brightness set to $percent%.", "BRIGHTNESS")
        } catch (e: Exception) {
            CommandResult.Failure("Brightness update failed: ${e.localizedMessage}", "BRIGHTNESS")
        }
    }

    private fun startTimer(seconds: Int, label: String): CommandResult {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            val display = if (seconds >= 60) "${seconds / 60}m ${seconds % 60}s" else "${seconds}s"
            CommandResult.Success("Timer configured for $display ($label).", "SET_TIMER")
        } catch (_: Exception) { CommandResult.Failure("No compatible Clock app found.", "SET_TIMER") }
    }

    private fun setAlarm(hour24: Int, minute: Int, label: String): CommandResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour24)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            CommandResult.Success("Alarm scheduled for ${String.format(Locale.ROOT, "%02d:%02d", hour24, minute)} ($label).", "SET_ALARM")
        } catch (_: Exception) { CommandResult.Failure("No compatible Clock app found.", "SET_ALARM") }
    }

    private fun openSystemPanel(panel: SystemPanel): CommandResult {
        val intent = when (panel) {
            SystemPanel.WIFI -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY) else Intent(Settings.ACTION_WIFI_SETTINGS)
            SystemPanel.BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            SystemPanel.SETTINGS -> Intent(Settings.ACTION_SETTINGS)
            SystemPanel.BATTERY -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
        }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        return try {
            context.startActivity(intent)
            CommandResult.Success("Opened ${panel.name.lowercase(Locale.ROOT)} panel.", "SYSTEM_PANEL")
        } catch (_: Exception) { CommandResult.Failure("Could not open panel.", "SYSTEM_PANEL") }
    }

    private fun openWebSearch(target: SearchEngineTarget, query: String): CommandResult {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = when (target) {
            SearchEngineTarget.GOOGLE -> "https://www.google.com/search?q=$encoded"
            SearchEngineTarget.YOUTUBE -> "https://www.youtube.com/results?search_query=$encoded"
            SearchEngineTarget.IMAGES -> "https://www.google.com/search?tbm=isch&q=$encoded"
        }
        return try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            CommandResult.Success("Opening ${target.name} search for \"$query\".", "WEB_SEARCH")
        } catch (_: Exception) { CommandResult.Failure("No browser app found.", "WEB_SEARCH") }
    }

    private fun shareText(text: String): CommandResult {
        val sendIntent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
        return try {
            context.startActivity(Intent.createChooser(sendIntent, "Share via JARVIS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            CommandResult.Success("Opened Android Share sheet.", "SHARE_TEXT")
        } catch (_: Exception) { CommandResult.Failure("Could not open Share sheet.", "SHARE_TEXT") }
    }

    private suspend fun storeMemory(key: String, value: String, profileId: String, encrypt: Boolean): CommandResult {
        val existing = memoryDao.findByKey(key, profileId)
        val shouldEncrypt = encrypt && secureVault.isKeystoreReady()
        val storedVal = if (shouldEncrypt) secureVault.encryptString(value) else value
        val entity = existing?.copy(value = storedVal, isEncrypted = shouldEncrypt, updatedAt = System.currentTimeMillis())
            ?: MemoryEntity(profileId = profileId, key = key, value = storedVal, category = "Personal", isEncrypted = shouldEncrypt)
        memoryDao.upsert(entity)
        return CommandResult.Success("Saved to memory${if (shouldEncrypt) " (AES-256 Encrypted)" else ""}: \"$key\" → \"$value\".", "MEMORY_SAVE")
    }

    private suspend fun recallMemory(query: String, rawInput: String, profileId: String): CommandResult {
        val matches = memoryDao.searchByProfile(profileId, query).first()
        return if (matches.isNotEmpty()) {
            val summary = matches.take(3).joinToString("\n") { m ->
                "• ${m.key}: ${if (m.isEncrypted) secureVault.decryptString(m.value) else m.value}"
            }
            CommandResult.Success("Found in local memory:\n$summary", "MEMORY_RECALL")
        } else CommandResult.HandOffToAi(rawInput)
    }

    private fun readDiagnostics(): CommandResult {
        val t = telemetryProvider.snapshot()
        return CommandResult.Success(
            buildString {
                appendLine("Live Device Health Diagnostics:")
                appendLine("• Battery: ${t.batteryPercent}% (${if (t.isCharging) "Charging" else "On battery"}) · Temp: ${String.format(Locale.ROOT, "%.1f", t.batteryTempC)}°C")
                appendLine("• RAM Free: ${t.availableRamMb} MB / ${t.totalRamMb} MB · Heap: ${t.appHeapMb} MB")
                appendLine("• Storage Free: ${String.format(Locale.ROOT, "%.1f", t.freeStorageGb)} GB / ${String.format(Locale.ROOT, "%.1f", t.totalStorageGb)} GB")
                append("• Network: ${t.networkLabel} · Tier: ${t.performanceTier.displayName}")
            },
            "DIAGNOSTICS"
        )
    }

    private fun readTimeAndDate(): CommandResult {
        val now = Date()
        return CommandResult.Success("It is ${SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)} — ${SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault()).format(now)}.", "TIME_DATE")
    }
}
