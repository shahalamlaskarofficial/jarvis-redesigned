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
            description = "Required for native screen brightness adjustment.",
            isGranted = canWriteSystemSettings(),
            isSpecialSetting = true
        ),
        PermissionStatusItem(
            id = "NOTIFICATIONS",
            title = "Notifications",
            description = "Displays foreground voice service indicator, timers, and alerts.",
            isGranted = hasNotificationPermission(),
            isSpecialSetting = false
        ),
        PermissionStatusItem(
            id = "OVERLAY",
            title = "Display Over Other Apps",
            description = "Prepares floating assistant overlay access (Phase 3).",
            isGranted = canDrawOverlays(),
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

    fun openAppDetailsSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
