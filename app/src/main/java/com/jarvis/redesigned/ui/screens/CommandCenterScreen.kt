package com.jarvis.redesigned.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.jarvis.redesigned.ui.components.GlassActionPill
import com.jarvis.redesigned.ui.components.GlassCard
import com.jarvis.redesigned.ui.components.HolographicCore
import com.jarvis.redesigned.ui.components.SectionHeader
import com.jarvis.redesigned.ui.components.StatusPill
import com.jarvis.redesigned.ui.theme.LocalJarvisColors
import com.jarvis.redesigned.ui.viewmodel.JarvisUiState

@Composable
fun CommandCenterScreen(
    state: JarvisUiState,
    onExecuteCommand: (String) -> Unit,
    onGrantPermission: (String) -> Unit,
    onOpenSkills: () -> Unit,
    onOpenStudio: () -> Unit
) {
    val colors = LocalJarvisColors.current
    var commandText by rememberSaveable { mutableStateOf("") }

    fun sendCurrent() {
        val cmd = commandText.trim()
        if (cmd.isNotEmpty()) {
            onExecuteCommand(cmd)
            commandText = ""
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Active Layer & Online/Offline Transparency Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = state.activeEngineSummary,
                    dotColor = if (state.settings.emergencyDisableActive) colors.danger else colors.accent
                )
                StatusPill(
                    text = state.telemetry.networkLabel,
                    dotColor = if (state.telemetry.isOnline) colors.success else colors.warning
                )
            }
        }

        // Holographic Core Centerpiece
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                padding = PaddingValues(vertical = 18.dp, horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HolographicCore(
                        coreState = state.coreVisualState,
                        animationQuality = state.settings.animationQuality,
                        isLowRamDevice = state.telemetry.isLowRamDevice,
                        statusLabel = when {
                            state.settings.emergencyDisableActive -> "HALTED"
                            state.isProcessing -> "EXECUTING"
                            else -> "NATIVE READY"
                        },
                        onCoreTap = { onExecuteCommand("system diagnostics") }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Tap Core for live hardware diagnostics",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }
            }
        }

        // Live Output Feedback Card
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (state.pendingPermissionId != null) colors.warning else colors.glassBorder
            ) {
                SectionHeader(title = "Command Output")
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = state.latestReply,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary
                )
                state.pendingPermissionId?.let { permId ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onGrantPermission(permId) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.warning),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Grant Required Permission")
                    }
                }
            }
        }

        // Direct Command Bar
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                padding = PaddingValues(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = commandText,
                        onValueChange = { commandText = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text(
                                "Command (e.g. Open YouTube, Timer 5 min)",
                                color = colors.textSecondary
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.glassBorder,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendCurrent() })
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(onClick = { sendCurrent() }) {
                        Icon(
                            imageVector = Icons.Rounded.Send,
                            contentDescription = "Execute",
                            tint = colors.accent
                        )
                    }
                }
            }
        }

        // Quick Native Hardware Controls
        item {
            SectionHeader(
                title = "Instant Native Controls",
                subtitle = "Zero-latency offline Android actions"
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    GlassActionPill(
                        label = "Flashlight",
                        icon = Icons.Rounded.FlashlightOn,
                        onClick = { onExecuteCommand("flashlight") }
                    )
                }
                item {
                    GlassActionPill(
                        label = "5m Timer",
                        icon = Icons.Rounded.Timer,
                        onClick = { onExecuteCommand("set timer 5 minutes") }
                    )
                }
                item {
                    GlassActionPill(
                        label = "Diagnostics",
                        icon = Icons.Rounded.MonitorHeart,
                        onClick = { onExecuteCommand("system diagnostics") }
                    )
                }
                item {
                    GlassActionPill(
                        label = "Wi-Fi Panel",
                        icon = Icons.Rounded.Wifi,
                        onClick = { onExecuteCommand("open wifi") }
                    )
                }
                item {
                    GlassActionPill(
                        label = "Mute Audio",
                        icon = Icons.Rounded.VolumeUp,
                        onClick = { onExecuteCommand("volume mute") }
                    )
                }
                item {
                    GlassActionPill(
                        label = "7 AM Alarm",
                        icon = Icons.Rounded.Alarm,
                        onClick = { onExecuteCommand("set alarm 7:00 am") }
                    )
                }
            }
        }

        // Module Shortcuts (Skills & Automation)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassCard(
                    modifier = Modifier.weight(1f),
                    onClick = onOpenSkills
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Extension,
                        contentDescription = null,
                        tint = colors.accent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Skills",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "7 Native Active",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }
                GlassCard(
                    modifier = Modifier.weight(1f),
                    onClick = onOpenStudio
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountTree,
                        contentDescription = null,
                        tint = colors.accentSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Studio",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Quick Routines",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }
            }
        }

        // Recent Action Audit Preview
        if (state.actionLogs.isNotEmpty()) {
            item {
                SectionHeader(title = "Recent Executions")
            }
            items(state.actionLogs.take(4), key = { it.id }) { log ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    padding = PaddingValues(12.dp),
                    cornerRadius = 14.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = log.commandInput,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = log.status,
                            style = MaterialTheme.typography.labelMedium,
                            color = when (log.status) {
                                "SUCCESS" -> colors.success
                                "NEEDS_PERMISSION" -> colors.warning
                                else -> colors.danger
                            }
                        )
                    }
                    Text(
                        text = log.actionType,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}
