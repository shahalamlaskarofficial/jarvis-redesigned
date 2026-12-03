package com.jarvis.redesigned.core.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class PermissionStatusItem(
    val id: String,
    val title: String,
    val description: String,
    val isGranted: Boolean,
    val isSpecialSetting: Boolean
)

@Singleton
class PermissionManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun canWriteSystemSettings(): Boolean = Settings.System.canWrite(context)

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isNotificationListenerEnabled(): Boolean {
        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        return enabledListeners.contains(context.packageName)
    }

    fun isAccessibilityServiceEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabledServices.contains("${context.packageName}/") &&
            enabledServices.contains("JarvisAccessibilityService")
    }

    fun getAllStatuses(): List<PermissionStatusItem> = listOf(
        PermissionStatusItem(
            id = "RECORD_AUDIO",
            title = "Microphone (Voice & Wake-Word)",
            description = "Required for voice commands and transparent foreground wake-word listening.",
            isGranted = hasRecordAudioPermission(),
            isSpecialSetting = false
        ),
        PermissionStatusItem(
            id = "WRITE_SETTINGS",
            title = "Modify System Settings",
            description = "Required for native screen brightness adjustment and Night mode dimming.",
            isGranted = canWriteSystemSettings(),
            isSpecialSetting = true
        ),
        PermissionStatusItem(
            id = "NOTIFICATIONS",
            title = "Post Notifications",
            description = "Displays foreground voice/overlay indicators and scheduled daily briefings.",
            isGranted = hasNotificationPermission(),
            isSpecialSetting = false
        ),
        PermissionStatusItem(
            id = "OVERLAY",
            title = "Display Over Other Apps",
            description = "Enables the draggable JARVIS floating assistant bubble.",
            isGranted = canDrawOverlays(),
            isSpecialSetting = true
        ),
        PermissionStatusItem(
            id = "NOTIFICATION_LISTENER",
            title = "Smart Notification Access",
            description = "Optional: lets JARVIS summarize active notifications in your Daily Briefing.",
            isGranted = isNotificationListenerEnabled(),
            isSpecialSetting = true
        ),
        PermissionStatusItem(
            id = "ACCESSIBILITY",
            title = "Screen Understanding (Accessibility)",
            description = "Optional: reads non-password on-screen text strictly when you ask JARVIS.",
            isGranted = isAccessibilityServiceEnabled(),
            isSpecialSetting = true
        )
    )

    fun openWriteSettingsScreen() {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openOverlaySettingsScreen() {
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openNotificationListenerSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openAppDetailsSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
