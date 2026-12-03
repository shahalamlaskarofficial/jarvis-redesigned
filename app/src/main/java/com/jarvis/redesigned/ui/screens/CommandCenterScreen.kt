package com.jarvis.redesigned.ui.screens

import android.Manifest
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
    onToggleVoice: () -> Unit,
    onStopSpeaking: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onApproveCloudConsent: (Boolean) -> Unit,
    onDismissCloudConsent: () -> Unit,
    onApproveActionProposal: () -> Unit,
    onDismissActionProposal: () -> Unit,
    onGrantPermission: (String) -> Unit,
    onRefreshPermissions: () -> Unit,
    onOpenSkills: () -> Unit,
    onOpenStudio: () -> Unit
) {
    val colors = LocalJarvisColors.current
    var commandText by rememberSaveable { mutableStateOf("") }
    var pendingMicAction by rememberSaveable { mutableStateOf("") }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (granted) {
            if (pendingMicAction == "WAKE") onToggleWakeWord(true) else onToggleVoice()
        }
        pendingMicAction = ""
    }

    val hasMicPerm = state.permissions.firstOrNull { it.id == "RECORD_AUDIO" }?.isGranted == true

    fun triggerVoiceSafely() {
        if (hasMicPerm || state.voiceState.isListening) {
            onToggleVoice()
        } else {
            pendingMicAction = "VOICE"
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun triggerWakeWordSafely() {
        val next = !state.voiceState.wakeWordActive
        if (!next || hasMicPerm) {
            onToggleWakeWord(next)
        } else {
            pendingMicAction = "WAKE"
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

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
        // Active Provider, Network & Language Status
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    StatusPill(
                        text = state.activeEngineSummary,
                        dotColor = if (state.settings.emergencyDisableActive) colors.danger else colors.accent
                    )
                }
                item {
                    StatusPill(
                        text = state.telemetry.networkLabel,
                        dotColor = if (state.telemetry.isOnline) colors.success else colors.warning
                    )
                }
                item {
                    StatusPill(
                        text = "LANG: ${state.lastDetectedLanguage.code}",
                        dotColor = colors.accentSecondary
                    )
                }
            }
        }

        // Holographic Core + Live Voice Bar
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
                        statusLabel = state.coreStatusLabel,
                        onCoreTap = { triggerVoiceSafely() }
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    val subText = when {
                        state.voiceState.partialTranscript.isNotBlank() -> "\"${state.voiceState.partialTranscript}\""
                        state.voiceState.voiceStatusMessage != null -> state.voiceState.voiceStatusMessage
                        else -> "Tap Core to Speak · EN / HI / AS / BN"
                    }
                    Text(
                        text = subText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.voiceState.isListening) colors.success else colors.textSecondary
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassActionPill(
                            label = if (state.voiceState.isListening) "Stop Mic" else "Speak",
                            icon = if (state.voiceState.isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            highlight = state.voiceState.isListening,
                            onClick = { triggerVoiceSafely() }
                        )
                        GlassActionPill(
                            label = if (state.voiceState.wakeWordActive) "Wake ON" else "Wake OFF",
                            icon = Icons.Rounded.Hearing,
                            highlight = state.voiceState.wakeWordActive,
                            onClick = { triggerWakeWordSafely() }
                        )
                        if (state.voiceState.isSpeaking) {
                            GlassActionPill(
                                label = "Mute",
                                icon = Icons.Rounded.Stop,
                                highlight = true,
                                onClick = onStopSpeaking
                            )
                        }
                    }
                }
            }
        }

        // Explicit Cloud API Consent Gate
        state.pendingCloudConsent?.let { consent ->
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = colors.warning
                ) {
                    SectionHeader(
                        title = "Explicit Cloud AI Consent",
                        subtitle = "${consent.providerName} · ${consent.modelName}"
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (consent.isFreeTierDeclared) {
                            "This request will be sent online to your configured free-tier cloud provider. Free quotas may change—confirm before sending."
                        } else {
                            "Warning: This custom provider is NOT marked as free-tier and may incur API charges. Confirm before sending."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onApproveCloudConsent(false) },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Allow Once")
                        }
                        if (consent.isFreeTierDeclared) {
                            OutlinedButton(
                                onClick = { onApproveCloudConsent(true) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Always Allow")
                            }
                        }
                        OutlinedButton(
                            onClick = onDismissCloudConsent,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }

        // Safe Cloud Action Proposal Approval Card
        state.pendingActionProposal?.let { proposed ->
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = colors.accent
                ) {
                    SectionHeader(
                        title = "Proposed Device Action",
                        subtitle = "AI never executes Android commands without validation"
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Proposed native command: \"$proposed\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onApproveActionProposal,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Execute")
                        }
                        OutlinedButton(
                            onClick = onDismissActionProposal,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Dismiss")
                        }
                    }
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
                        onClick = {
                            if (permId == "RECORD_AUDIO") {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                onGrantPermission(permId)
                            }
                        },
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

        // Direct Command & Chat Bar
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
                                "Ask JARVIS or run command...",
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
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(onClick = { triggerVoiceSafely() }) {
                        Icon(
                            imageVector = if (state.voiceState.isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = "Voice input",
                            tint = if (state.voiceState.isListening) colors.success else colors.accentSecondary
                        )
                    }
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

        // Module Shortcuts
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
                                "NEEDS_PERMISSION", "NEEDS_CONFIRMATION" -> colors.warning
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
