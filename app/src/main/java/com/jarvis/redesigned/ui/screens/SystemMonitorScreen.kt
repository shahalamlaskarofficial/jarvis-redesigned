package com.jarvis.redesigned.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jarvis.redesigned.ui.components.GlassActionPill
import com.jarvis.redesigned.ui.components.GlassCard
import com.jarvis.redesigned.ui.components.SectionHeader
import com.jarvis.redesigned.ui.theme.LocalJarvisColors
import com.jarvis.redesigned.ui.viewmodel.JarvisUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SystemMonitorScreen(
    state: JarvisUiState,
    onRefresh: () -> Unit,
    onOpenPermission: (String) -> Unit,
    onToggleEmergencyDisable: (Boolean) -> Unit,
    onClearNotifications: () -> Unit,
    onAskAiAboutScreen: () -> Unit,
    onClearScreenSnapshot: () -> Unit,
    onExportAuditLogs: () -> String,
    onClearLogs: () -> Unit
) {
    val colors = LocalJarvisColors.current
    val clipboard = LocalClipboardManager.current
    val runtimePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onRefresh()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Phase 4 Security Posture & Emergency Kill Switch
        item {
            SectionHeader(
                title = "Security Posture & Kill Switch",
                subtitle = "Android Keystore AES-256-GCM · Biometric Guard · Adaptive Profiler"
            )
            Spacer(modifier = Modifier.height(8.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (state.settings.emergencyDisableActive) colors.danger else colors.glassBorder
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricBlock(
                        "KEYSTORE",
                        if (state.settings.keystoreEncrypted) "AES-256" else "UNAVAILABLE",
                        "Hardware Vault"
                    )
                    MetricBlock(
                        "BIOMETRICS",
                        if (state.settings.biometricLockEnabled) "LOCKED" else "OPTIONAL",
                        state.biometricCapability.label.take(18)
                    )
                    MetricBlock(
                        "TIER",
                        state.telemetry.performanceTier.name.replace("_", " "),
                        "${state.telemetry.cpuCores} Cores"
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { onToggleEmergencyDisable(!state.settings.emergencyDisableActive) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.settings.emergencyDisableActive) colors.success else colors.danger
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (state.settings.emergencyDisableActive) {
                            "Resume JARVIS Assistant"
                        } else {
                            "Emergency Disable Assistant"
                        }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "Live Hardware Telemetry",
                    subtitle = state.telemetry.deviceModel
                )
                GlassActionPill(label = "Refresh", icon = Icons.Rounded.Refresh, onClick = onRefresh)
            }
        }

        item {
            val t = state.telemetry
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricBlock(
                        "BATTERY",
                        "${t.batteryPercent}%",
                        when {
                            t.isPowerSaveMode -> "Power Saver"
                            t.isCharging -> "Charging"
                            else -> "On Battery"
                        }
                    )
                    MetricBlock("JVM HEAP", "${t.appHeapMb} MB", t.performanceTier.displayName)
                    MetricBlock("NETWORK", if (t.isOnline) "ONLINE" else "OFFLINE", t.networkLabel)
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Device RAM Free: ${t.availableRamMb} MB / ${t.totalRamMb} MB",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { t.usedRamPercent },
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.accent,
                    trackColor = colors.glassSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = t.androidVersion,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
            }
        }

        item {
            val grantedCount = state.permissions.count { it.isGranted }
            SectionHeader(
                title = "Android Permission Dashboard ($grantedCount/${state.permissions.size})",
                subtitle = "Explicit, transparent OS controls — zero hidden access"
            )
        }

        items(state.permissions, key = { it.id }) { perm ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (perm.isGranted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = if (perm.isGranted) colors.success else colors.warning
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = perm.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(text = perm.description, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    }
                    if (!perm.isGranted) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                when {
                                    perm.id == "RECORD_AUDIO" ->
                                        runtimePermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    perm.id == "NOTIFICATIONS" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                                        runtimePermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    else -> onOpenPermission(perm.id)
                                }
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Grant")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "Smart Notifications Buffer",
                    subtitle = "${state.smartNotifications.size} in-memory alert(s) · OTPs redacted"
                )
                if (state.smartNotifications.isNotEmpty()) {
                    GlassActionPill(label = "Clear", icon = Icons.Rounded.Delete, onClick = onClearNotifications)
                }
            }
        }

        if (state.smartNotifications.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No captured alerts. Enable Smart Notification Access above to include active notifications in your Daily Briefing.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }
        } else {
            items(state.smartNotifications.take(6), key = { it.key }) { item ->
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, padding = PaddingValues(12.dp)) {
                    Text(
                        text = "${item.appPackage.substringAfterLast('.').uppercase()} · ${item.title}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accent
                    )
                    Text(text = item.text, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                }
            }
        }

        item {
            SectionHeader(
                title = "Authorized Screen Understanding",
                subtitle = "On-demand only · password fields strictly excluded"
            )
            Spacer(modifier = Modifier.height(8.dp))
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                val snap = state.screenSnapshot
                if (snap.extractedText.isBlank()) {
                    Text(
                        text = "No external screen captured yet. Grant Screen Understanding above, open an app, and trigger Read Screen via the Floating Orb or Command Center.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                } else {
                    Text(
                        text = "Source App: ${snap.packageName.substringAfterLast('.')}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accent
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = snap.extractedText.take(360), style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onAskAiAboutScreen, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ask AI About Screen")
                        }
                        OutlinedButton(onClick = onClearScreenSnapshot, shape = RoundedCornerShape(10.dp)) {
                            Text("Clear")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "Activity & Security Audit Log",
                    subtitle = "${state.actionLogs.size} recorded events"
                )
                if (state.actionLogs.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlassActionPill(
                            label = "Copy",
                            icon = Icons.Rounded.ContentCopy,
                            onClick = { clipboard.setText(AnnotatedString(onExportAuditLogs())) }
                        )
                        GlassActionPill(label = "Clear", icon = Icons.Rounded.Delete, onClick = onClearLogs)
                    }
                }
            }
        }

        if (state.actionLogs.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No actions executed yet. Every command, workflow, biometric check, and AI route is logged here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }
        } else {
            val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
            items(state.actionLogs, key = { it.id }) { log ->
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, padding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${log.actionType} · ${log.status}",
                            style = MaterialTheme.typography.labelMedium,
                            color = when (log.status) {
                                "SUCCESS" -> colors.success
                                "NEEDS_PERMISSION", "NEEDS_CONFIRMATION" -> colors.warning
                                else -> colors.danger
                            }
                        )
                        Text(
                            text = timeFmt.format(Date(log.timestamp)),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = log.commandInput,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(text = log.detail, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun MetricBlock(label: String, value: String, sub: String) {
    val colors = LocalJarvisColors.current
    Column {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = colors.accent)
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            fontWeight = FontWeight.Bold
        )
        Text(text = sub, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
    }
}
