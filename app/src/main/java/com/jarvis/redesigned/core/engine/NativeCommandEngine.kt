package com.jarvis.redesigned.core.engine

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import com.jarvis.redesigned.core.permissions.PermissionManager
import com.jarvis.redesigned.data.local.dao.MemoryDao
import com.jarvis.redesigned.data.local.entity.MemoryEntity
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
    private val memoryDao: MemoryDao
) {
    private var torchEnabled = false

    suspend fun execute(rawInput: String): CommandResult {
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
            is ParsedCommand.RememberFact -> storeMemory(cmd.key, cmd.value)
            is ParsedCommand.RecallFact -> recallMemory(cmd.query, rawInput)
            is ParsedCommand.SensitiveRequest -> CommandResult.ConfirmationRequired(
                message = "Safety Guard: \"${cmd.actionSummary}\" is a sensitive external action and requires explicit confirmation (and Biometric verification if enabled).",
                actionType = "SENSITIVE_ACTION_GATE",
                proposedAction = cmd.actionSummary
            )
            ParsedCommand.SystemDiagnostics -> readDiagnostics()
            ParsedCommand.TimeAndDate -> readTimeAndDate()
            ParsedCommand.Help -> CommandResult.Success(
                message = buildString {
                    appendLine("Active Offline Commands & Smart Tools:")
                    appendLine("• Natural Device Control: \"Open YouTube\", \"Turn on torch\", \"Volume 60%\", \"Dim screen\", \"Wake me up at 6:30 am\", \"Timer 5 mins\"")
                    appendLine("• Smart Math & Units: \"18% of 2450\", \"(45 + 15) * 3\", \"Convert 5 km to miles\", \"37 C to F\"")
                    appendLine("• Web & Share: \"Search Google for ...\", \"Play lo-fi on YouTube\", \"Share ...\"")
                    appendLine("• Memory & Modes: \"My name is ...\", \"Remember exam is Monday\", \"Daily briefing\", \"Study mode\", \"Gaming mode\"")
                    append("• Deep Reasoning: Add a free Gemini key or Local LiteRT model in Settings.")
                },
                actionType = "HELP"
            )
            is ParsedCommand.Unmatched -> CommandResult.HandOffToAi(cmd.rawText)
        }
    }

    private fun launchInstalledApp(query: String): CommandResult {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val normalizedQuery = query.lowercase(Locale.ROOT).trim()
        val exactMatch = apps.firstOrNull {
            it.loadLabel(pm).toString().lowercase(Locale.ROOT) == normalizedQuery
        }
        val partialMatch = exactMatch ?: apps.firstOrNull {
            it.loadLabel(pm).toString().lowercase(Locale.ROOT).contains(normalizedQuery)
        }

        if (partialMatch == null) {
            return CommandResult.Failure(
                message = "No installed app matching \"$query\" was found.",
                actionType = "OPEN_APP"
            )
        }

        val packageName = partialMatch.activityInfo.packageName
        val label = partialMatch.loadLabel(pm).toString()
        val launchIntent = pm.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return CommandResult.Failure(
            message = "Android blocked launching $label directly.",
            actionType = "OPEN_APP"
        )

        context.startActivity(launchIntent)
        return CommandResult.Success(
            message = "Launching $label.",
            actionType = "OPEN_APP"
        )
    }

    private fun toggleFlashlight(turnOn: Boolean?): CommandResult {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: return CommandResult.Failure(
                message = "No rear flashlight hardware detected on this device.",
                actionType = "FLASHLIGHT"
            )

            val targetState = turnOn ?: !torchEnabled
            cameraManager.setTorchMode(cameraId, targetState)
            torchEnabled = targetState
            CommandResult.Success(
                message = if (targetState) "Flashlight turned on." else "Flashlight turned off.",
                actionType = "FLASHLIGHT"
            )
        } catch (e: Exception) {
            CommandResult.Failure(
                message = "Could not control flashlight: ${e.localizedMessage ?: "hardware busy"}",
                actionType = "FLASHLIGHT"
            )
        }
    }

    private fun adjustVolume(action: VolumeAction, percent: Int?): CommandResult {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val stream = AudioManager.STREAM_MUSIC
        val maxVol = audio.getStreamMaxVolume(stream).coerceAtLeast(1)

        val reply = when (action) {
            VolumeAction.UP -> {
                audio.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                "Media volume increased."
            }
            VolumeAction.DOWN -> {
                audio.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                "Media volume decreased."
            }
            VolumeAction.MUTE -> {
                audio.setStreamVolume(stream, 0, AudioManager.FLAG_SHOW_UI)
                "Media volume muted."
            }
            VolumeAction.MAX -> {
                audio.setStreamVolume(stream, maxVol, AudioManager.FLAG_SHOW_UI)
                "Media volume set to maximum."
            }
            VolumeAction.SET_PERCENT -> {
                val pct = (percent ?: 50).coerceIn(0, 100)
                val targetIndex = ((pct / 100f) * maxVol).toInt().coerceIn(0, maxVol)
                audio.setStreamVolume(stream, targetIndex, AudioManager.FLAG_SHOW_UI)
                "Media volume set to $pct%."
            }
        }
        return CommandResult.Success(message = reply, actionType = "VOLUME")
    }

    private fun setBrightness(percent: Int): CommandResult {
        if (!permissionManager.canWriteSystemSettings()) {
            return CommandResult.PermissionRequired(
                message = "Android requires \"Modify System Settings\" permission to adjust brightness. Tap Grant Permission to enable it.",
                permissionId = "WRITE_SETTINGS",
                actionType = "BRIGHTNESS"
            )
        }
        return try {
            val resolver = context.contentResolver
            Settings.System.putInt(
                resolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            val value = ((percent.coerceIn(5, 100) / 100f) * 255).toInt().coerceIn(12, 255)
            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, value)
            CommandResult.Success(
                message = "Screen brightness set to $percent%.",
                actionType = "BRIGHTNESS"
            )
        } catch (e: Exception) {
            CommandResult.Failure(
                message = "Brightness update failed: ${e.localizedMessage}",
                actionType = "BRIGHTNESS"
            )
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
            CommandResult.Success(
                message = "Timer configured for $display ($label).",
                actionType = "SET_TIMER"
            )
        } catch (e: Exception) {
            CommandResult.Failure(
                message = "No compatible Clock app found to start timer.",
                actionType = "SET_TIMER"
            )
        }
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
            val formatted = String.format(Locale.ROOT, "%02d:%02d", hour24, minute)
            CommandResult.Success(
                message = "Alarm scheduled for $formatted ($label).",
                actionType = "SET_ALARM"
            )
        } catch (e: Exception) {
            CommandResult.Failure(
                message = "No compatible Clock app found to set alarm.",
                actionType = "SET_ALARM"
            )
        }
    }

    private fun openSystemPanel(panel: SystemPanel): CommandResult {
        val intent = when (panel) {
            SystemPanel.WIFI -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            } else {
                Intent(Settings.ACTION_WIFI_SETTINGS)
            }
            SystemPanel.BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            SystemPanel.SETTINGS -> Intent(Settings.ACTION_SETTINGS)
            SystemPanel.BATTERY -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(intent)
            CommandResult.Success(
                message = "Opened ${panel.name.lowercase(Locale.ROOT)} control panel.",
                actionType = "SYSTEM_PANEL"
            )
        } catch (e: Exception) {
            CommandResult.Failure(
                message = "Could not open ${panel.name.lowercase(Locale.ROOT)} panel on this device.",
                actionType = "SYSTEM_PANEL"
            )
        }
    }

    private fun openWebSearch(target: SearchEngineTarget, query: String): CommandResult {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = when (target) {
            SearchEngineTarget.GOOGLE -> "https://www.google.com/search?q=$encoded"
            SearchEngineTarget.YOUTUBE -> "https://www.youtube.com/results?search_query=$encoded"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            val label = if (target == SearchEngineTarget.YOUTUBE) "YouTube" else "Google"
            CommandResult.Success(
                message = "Opening $label search for \"$query\".",
                actionType = "WEB_SEARCH"
            )
        } catch (e: Exception) {
            CommandResult.Failure(
                message = "No browser app found to open search.",
                actionType = "WEB_SEARCH"
            )
        }
    }

    private fun shareText(text: String): CommandResult {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, "Share via JARVIS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(chooser)
            CommandResult.Success(
                message = "Opened Android Share sheet.",
                actionType = "SHARE_TEXT"
            )
        } catch (e: Exception) {
            CommandResult.Failure(
                message = "Could not open Share sheet.",
                actionType = "SHARE_TEXT"
            )
        }
    }

    private suspend fun storeMemory(key: String, value: String): CommandResult {
        val existing = memoryDao.findByKey(key)
        val entity = existing?.copy(value = value, updatedAt = System.currentTimeMillis())
            ?: MemoryEntity(key = key, value = value, category = "Personal")
        memoryDao.upsert(entity)
        return CommandResult.Success(
            message = "Saved to local memory: \"$key\" → \"$value\".",
            actionType = "MEMORY_SAVE"
        )
    }

    private suspend fun recallMemory(query: String, rawInput: String): CommandResult {
        val matches = memoryDao.search(query).first()
        return if (matches.isNotEmpty()) {
            val summary = matches.take(3).joinToString("\n") { "• ${it.key}: ${it.value}" }
            CommandResult.Success(
                message = "Found in local memory:\n$summary",
                actionType = "MEMORY_RECALL"
            )
        } else {
            CommandResult.HandOffToAi(rawInput)
        }
    }

    private fun readDiagnostics(): CommandResult {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val batteryPct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val availMb = memInfo.availMem / (1024 * 1024)
        val totalMb = memInfo.totalMem / (1024 * 1024)
        val appHeapMb = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024 * 1024)

        return CommandResult.Success(
            message = buildString {
                appendLine("System Diagnostics (Live):")
                appendLine("• Battery: $batteryPct%")
                appendLine("• Device RAM Free: ${availMb} MB / ${totalMb} MB")
                appendLine("• JARVIS JVM Heap: ~${appHeapMb} MB")
                append("• Low-Memory Tier: ${if (am.isLowRamDevice) "Enabled" else "Standard"}")
            },
            actionType = "DIAGNOSTICS"
        )
    }

    private fun readTimeAndDate(): CommandResult {
        val now = Date()
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
        val dateFmt = SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault()).format(now)
        return CommandResult.Success(
            message = "It is $timeFmt — $dateFmt.",
            actionType = "TIME_DATE"
        )
    }
}
