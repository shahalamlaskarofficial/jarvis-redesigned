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
    fun hasRecordAudioPermission(): Boolean = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    fun hasCameraPermission(): Boolean = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    fun hasContactsPermission(): Boolean = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    fun hasBluetoothPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED else true
    fun hasNotificationPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED else true
    fun isNotificationListenerEnabled(): Boolean = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty().contains(context.packageName)
    fun isAccessibilityServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        return enabled.contains("${context.packageName}/") && enabled.contains("JarvisAccessibilityService")
    }

    fun getAllStatuses(): List<PermissionStatusItem> = listOf(
        PermissionStatusItem("RECORD_AUDIO", "Microphone (Voice & Wake-Word)", "Voice commands, continuous conversation & wake-word.", hasRecordAudioPermission(), false),
        PermissionStatusItem("CAMERA", "Camera (Vision, OCR & Scanner)", "On-device ML Kit OCR, object recognition & document scanning.", hasCameraPermission(), false),
        PermissionStatusItem("READ_CONTACTS", "Contacts Lookup", "Find contact numbers for SMS, Dialer, and Call commands.", hasContactsPermission(), false),
        PermissionStatusItem("BLUETOOTH_CONNECT", "Paired Bluetooth Devices", "Inspect connected/paired external Bluetooth devices.", hasBluetoothPermission(), false),
        PermissionStatusItem("WRITE_SETTINGS", "Modify System Settings", "Native screen brightness control and Night mode dimming.", canWriteSystemSettings(), true),
        PermissionStatusItem("NOTIFICATIONS", "Post Notifications", "Reminders, daily briefing alerts & persistent lockscreen controls.", hasNotificationPermission(), false),
        PermissionStatusItem("OVERLAY", "Display Over Other Apps", "Draggable JARVIS floating assistant bubble.", canDrawOverlays(), true),
        PermissionStatusItem("NOTIFICATION_LISTENER", "Smart Notification Access", "Reads & summarizes active notifications (OTPs auto-redacted).", isNotificationListenerEnabled(), true),
        PermissionStatusItem("ACCESSIBILITY", "Screen Understanding & Automation", "On-demand screen reader (password fields always skipped).", isAccessibilityServiceEnabled(), true)
    )

    fun openWriteSettingsScreen() { context.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    fun openOverlaySettingsScreen() { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    fun openNotificationListenerSettings() { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    fun openAccessibilitySettings() { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    fun openAppDetailsSettings() { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
