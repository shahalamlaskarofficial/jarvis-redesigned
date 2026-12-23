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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jarvis.redesigned.ui.components.GlassActionPill
import com.jarvis.redesigned.ui.components.GlassCard
import com.jarvis.redesigned.ui.components.JarvisSegmentedBar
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
    onRunSpeedTest: () -> Unit,
    onOpenPermission: (String) -> Unit,
    onToggleEmergencyDisable: (Boolean) -> Unit,
    onReadClipboard: () -> Unit,
    onQuickSms: () -> Unit,
    onQuickEmail: () -> Unit,
    onQuickDialer: () -> Unit,
    onQuickCalendar: () -> Unit,
    onClearNotifications: () -> Unit,
    onAskAiAboutScreen: () -> Unit,
    onClearScreenSnapshot: () -> Unit,
    onExportAuditLogs: () -> String,
    onClearLogs: () -> Unit
) {
    val colors = LocalJarvisColors.current
    val clipboard = LocalClipboardManager.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val runtimePermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onRefresh() }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(modifier = Modifier.height(6.dp))
        JarvisSegmentedBar(tabs = listOf("Health", "Perms", "Context", "Logs"), selectedIndex = selectedTab, onSelect = { selectedTab = it })
        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (selectedTab) {
                0 -> {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            SectionHeader("Device Health Dashboard", state.telemetry.deviceModel)
                            GlassActionPill("Refresh", Icons.Rounded.Refresh, onClick = onRefresh)
                        }
                    }
                    item {
                        val t = state.telemetry
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                MetricBlock("BATTERY", "${t.batteryPercent}%", if (t.isCharging) "Charging" else "On Battery")
                                MetricBlock("TEMP", "${String.format(Locale.ROOT, "%.1f", t.batteryTempC)}°C", if (t.batteryTempC >= 40f) "Warm" else "Normal")
                                MetricBlock("NETWORK", if (t.isOnline) "ONLINE" else "OFFLINE", t.networkLabel)
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text("RAM Free: ${t.availableRamMb} MB / ${t.totalRamMb} MB · Heap ${t.appHeapMb} MB", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(progress = { t.usedRamPercent }, modifier = Modifier.fillMaxWidth(), color = colors.accent, trackColor = colors.glassSurface)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Storage Free: ${String.format(Locale.ROOT, "%.1f", t.freeStorageGb)} GB / ${String.format(Locale.ROOT, "%.1f", t.totalStorageGb)} GB", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(progress = { t.usedStoragePercent }, modifier = Modifier.fillMaxWidth(), color = colors.accentSecondary, trackColor = colors.glassSurface)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("${t.androidVersion} · ${t.cpuCores} Cores · ${t.performanceTier.displayName}", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                        }
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Internet Speed Test", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                    Text(state.tools.speedTestResult.status, style = MaterialTheme.typography.labelMedium, color = colors.accent)
                                }
                                GlassActionPill("Test", Icons.Rounded.Speed, highlight = true, onClick = onRunSpeedTest)
                            }
                        }
                    }
                    item {
                        val tips = state.telemetry.optimizationSuggestions(state.voiceState.wakeWordActive, state.overlayRunning)
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            SectionHeader("Battery & Thermal Suggestions")
                            Spacer(modifier = Modifier.height(6.dp))
                            tips.forEach { tip -> Text("• $tip", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, modifier = Modifier.padding(vertical = 2.dp)) }
                        }
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            SectionHeader("External Bluetooth Devices (${state.tools.pairedBluetoothDevices.size})", "Grant Bluetooth permission under Perms to inspect")
                            Spacer(modifier = Modifier.height(6.dp))
                            if (state.tools.pairedBluetoothDevices.isEmpty()) {
                                Text("No paired devices listed.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                            } else {
                                state.tools.pairedBluetoothDevices.take(5).forEach { bt ->
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                                        Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = colors.accent)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("${bt.name} (${bt.address})", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = if (state.settings.emergencyDisableActive) colors.danger else null) {
                            Button(
                                onClick = { onToggleEmergencyDisable(!state.settings.emergencyDisableActive) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = if (state.settings.emergencyDisableActive) colors.success else colors.danger),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (state.settings.emergencyDisableActive) "Resume JARVIS Assistant" else "Emergency Lockdown")
                            }
                        }
                    }
                }
                1 -> {
                    val grantedCount = state.permissions.count { it.isGranted }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            SectionHeader("Permission Status ($grantedCount/${state.permissions.size})", "Transparent OS access — zero hidden sensors")
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(progress = { grantedCount.toFloat() / state.permissions.size.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth(), color = colors.accent, trackColor = colors.glassSurface)
                        }
                    }
                    items(state.permissions, key = { it.id }) { perm ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (perm.isGranted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning, contentDescription = null, tint = if (perm.isGranted) colors.success else colors.warning)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(perm.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                    Text(perm.description, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                                }
                                if (!perm.isGranted) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(onClick = {
                                        when {
                                            perm.id == "RECORD_AUDIO" -> runtimePermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            perm.id == "CAMERA" -> runtimePermLauncher.launch(Manifest.permission.CAMERA)
                                            perm.id == "READ_CONTACTS" -> runtimePermLauncher.launch(Manifest.permission.READ_CONTACTS)
                                            perm.id == "BLUETOOTH_CONNECT" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> runtimePermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                            perm.id == "NOTIFICATIONS" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> runtimePermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            else -> onOpenPermission(perm.id)
                                        }
                                    }, shape = RoundedCornerShape(10.dp)) { Text("Grant") }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        SectionHeader("Clipboard & Phone Communications", "Safe native Android intents — zero silent calls/SMS")
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { GlassActionPill("Clipboard", Icons.Rounded.ContentPaste, highlight = true, onClick = onReadClipboard) }
                            item { GlassActionPill("SMS", Icons.Rounded.Sms, onClick = onQuickSms) }
                            item { GlassActionPill("Email", Icons.Rounded.Email, onClick = onQuickEmail) }
                            item { GlassActionPill("Dialer", Icons.Rounded.Call, onClick = onQuickDialer) }
                            item { GlassActionPill("Calendar", Icons.Rounded.Event, onClick = onQuickCalendar) }
                        }
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            SectionHeader("Smart Notifications", "${state.smartNotifications.size} buffered · OTPs auto-redacted")
                            if (state.smartNotifications.isNotEmpty()) GlassActionPill("Clear", Icons.Rounded.Delete, onClick = onClearNotifications)
                        }
                    }
                    if (state.smartNotifications.isEmpty()) {
                        item { GlassCard(modifier = Modifier.fillMaxWidth()) { Text("No captured alerts. Enable Smart Notification Access under Perms to read active alerts.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary) } }
                    } else {
                        items(state.smartNotifications.take(8), key = { it.key }) { item ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, padding = PaddingValues(12.dp)) {
                                Text("${item.appPackage.substringAfterLast('.').uppercase()} · ${item.title}", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                                Text(item.text, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                            }
                        }
                    }
                    item {
                        SectionHeader("Authorized Screen Reader", "On-demand only · password fields skipped")
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            val snap = state.screenSnapshot
                            if (snap.extractedText.isBlank()) {
                                Text("No external screen captured yet. Grant Screen Understanding under Perms and tap Screen on the Floating Orb.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                            } else {
                                Text("App: ${snap.packageName.substringAfterLast('.')}", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(snap.extractedText.take(360), style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = onAskAiAboutScreen, shape = RoundedCornerShape(10.dp)) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Ask AI")
                                    }
                                    OutlinedButton(onClick = onClearScreenSnapshot, shape = RoundedCornerShape(10.dp)) { Text("Clear") }
                                }
                            }
                        }
                    }
                }
                3 -> {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            SectionHeader("Audit Timeline", "${state.actionLogs.size} events")
                            if (state.actionLogs.isNotEmpty()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    GlassActionPill("Copy", Icons.Rounded.ContentCopy, onClick = { clipboard.setText(AnnotatedString(onExportAuditLogs())) })
                                    GlassActionPill("Clear", Icons.Rounded.Delete, onClick = onClearLogs)
                                }
                            }
                        }
                    }
                    if (state.actionLogs.isEmpty()) {
                        item { GlassCard(modifier = Modifier.fillMaxWidth()) { Text("No activity logged yet.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary) } }
                    } else {
                        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                        items(state.actionLogs, key = { it.id }) { log ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, padding = PaddingValues(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${log.actionType} · ${log.status}", style = MaterialTheme.typography.labelMedium, color = when (log.status) { "SUCCESS" -> colors.success; "NEEDS_PERMISSION", "NEEDS_CONFIRMATION" -> colors.warning; else -> colors.danger })
                                    Text(timeFmt.format(Date(log.timestamp)), style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(log.commandInput, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                Text(log.detail, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                            }
                        }
                    }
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
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.Bold)
        Text(text = sub, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
    }
}
