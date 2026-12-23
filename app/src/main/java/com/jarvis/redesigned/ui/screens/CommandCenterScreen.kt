package com.jarvis.redesigned.ui.screens

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.jarvis.redesigned.data.preferences.AssistantMode
import com.jarvis.redesigned.ui.components.BentoTile
import com.jarvis.redesigned.ui.components.CompactTile
import com.jarvis.redesigned.ui.components.GlassActionPill
import com.jarvis.redesigned.ui.components.GlassCard
import com.jarvis.redesigned.ui.components.HolographicCore
import com.jarvis.redesigned.ui.components.SectionHeader
import com.jarvis.redesigned.ui.components.StatusPill
import com.jarvis.redesigned.ui.components.VoiceWaveform
import com.jarvis.redesigned.ui.theme.LocalJarvisColors
import com.jarvis.redesigned.ui.viewmodel.JarvisUiState

@Composable
fun CommandCenterScreen(
    state: JarvisUiState,
    onExecuteCommand: (String) -> Unit,
    onToggleVoice: () -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onSelectMode: (AssistantMode) -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onAnalyzeDocument: (Uri) -> Unit,
    onAskAiAboutDocument: () -> Unit,
    onClearDocument: () -> Unit,
    onConfirmWorkflowStep: (Boolean) -> Unit,
    onConfirmSensitiveAction: (Boolean) -> Unit,
    onQuickWebSearch: () -> Unit,
    onApproveCloudConsent: (Boolean) -> Unit,
    onDismissCloudConsent: () -> Unit,
    onApproveActionProposal: () -> Unit,
    onDismissActionProposal: () -> Unit,
    onGrantPermission: (String) -> Unit,
    onRefreshPermissions: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenSkills: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = LocalJarvisColors.current
    val clipboard = LocalClipboardManager.current
    var commandText by rememberSaveable { mutableStateOf("") }
    var pendingMicAction by rememberSaveable { mutableStateOf("") }

    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onRefreshPermissions()
        if (granted) { if (pendingMicAction == "WAKE") onToggleWakeWord(true) else onToggleVoice() }
        pendingMicAction = ""
    }
    val documentPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onAnalyzeDocument(uri) }
    val hasMicPerm = state.permissions.firstOrNull { it.id == "RECORD_AUDIO" }?.isGranted == true

    fun triggerVoiceSafely() {
        if (hasMicPerm || state.voiceState.isListening) onToggleVoice()
        else { pendingMicAction = "VOICE"; micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
    }
    fun triggerWakeWordSafely() {
        val next = !state.voiceState.wakeWordActive
        if (!next || hasMicPerm) onToggleWakeWord(next)
        else { pendingMicAction = "WAKE"; micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
    }
    fun sendCurrent() {
        val cmd = commandText.trim()
        if (cmd.isNotEmpty()) { onExecuteCommand(cmd); commandText = "" }
    }

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 16.dp), contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { StatusPill(state.activeEngineSummary, if (state.settings.emergencyDisableActive) colors.danger else colors.accent) }
                    item { StatusPill("${state.telemetry.batteryPercent}% · ${String.format("%.0f", state.telemetry.batteryTempC)}°C", if (state.telemetry.batteryTempC >= 40f) colors.warning else colors.success) }
                    item { StatusPill(if (state.telemetry.isOnline) "ONLINE" else "OFFLINE", if (state.telemetry.isOnline) colors.success else colors.warning) }
                    item { StatusPill(state.settings.activeProfileId.uppercase(), colors.accentSecondary) }
                }
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp, padding = PaddingValues(vertical = 16.dp, horizontal = 14.dp)) {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        HolographicCore(state.coreVisualState, state.settings.animationQuality, state.telemetry.performanceTier, state.coreStatusLabel, onCoreTap = { triggerVoiceSafely() })
                        Spacer(modifier = Modifier.height(6.dp))
                        VoiceWaveform(state.voiceState.isListening, state.voiceState.isSpeaking, state.voiceState.rmsAmplitude, modifier = Modifier.padding(horizontal = 18.dp))
                        Spacer(modifier = Modifier.height(4.dp))
                        val caption = when {
                            state.voiceState.partialTranscript.isNotBlank() -> "\"${state.voiceState.partialTranscript}\""
                            state.voiceState.voiceStatusMessage != null -> state.voiceState.voiceStatusMessage
                            else -> "${state.settings.personality.displayName} · Tap Core for Voice"
                        }
                        Text(caption, style = MaterialTheme.typography.labelMedium, color = if (state.voiceState.isListening) colors.success else colors.textSecondary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassActionPill(if (state.voiceState.isListening) "Stop" else "Voice", if (state.voiceState.isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic, highlight = state.voiceState.isListening, onClick = { triggerVoiceSafely() }, modifier = Modifier.weight(1f))
                            GlassActionPill(if (state.voiceState.wakeWordActive) "Wake ON" else "Wake", Icons.Rounded.Hearing, highlight = state.voiceState.wakeWordActive, onClick = { triggerWakeWordSafely() }, modifier = Modifier.weight(1f))
                            GlassActionPill(if (state.overlayRunning) "Orb ON" else "Orb", Icons.Rounded.Layers, highlight = state.overlayRunning, onClick = { onToggleOverlay(!state.overlayRunning) }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            item {
                val suggestion = state.proactiveSuggestion
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, padding = PaddingValues(12.dp), onClick = { onExecuteCommand(suggestion.actionCommand) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.TipsAndUpdates, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(suggestion.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text(suggestion.subtitle, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                        }
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Run", tint = colors.accent)
                    }
                }
            }

            state.pendingSensitiveAction?.let { act ->
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = colors.warning) {
                        SectionHeader("Sensitive Action Gate", if (state.settings.biometricLockEnabled) "Biometric lock active" else "Confirmation required")
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Authorize \"$act\"?", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onConfirmSensitiveAction(true) }, shape = RoundedCornerShape(10.dp)) { Text("Authorize") }
                            OutlinedButton(onClick = { onConfirmSensitiveAction(false) }, shape = RoundedCornerShape(10.dp)) { Text("Cancel") }
                        }
                    }
                }
            }

            state.pendingWorkflowConfirmation?.let { pending ->
                val nextStep = pending.remainingSteps.firstOrNull()
                if (nextStep != null) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = colors.warning) {
                            SectionHeader("Workflow Step Gate", pending.workflowName)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Run step: \"${nextStep.actionCommand}\"?", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onConfirmWorkflowStep(true) }, shape = RoundedCornerShape(10.dp)) { Text("Run Step") }
                                OutlinedButton(onClick = { onConfirmWorkflowStep(false) }, shape = RoundedCornerShape(10.dp)) { Text("Skip") }
                            }
                        }
                    }
                }
            }

            state.pendingCloudConsent?.let { consent ->
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = colors.warning) {
                        SectionHeader("Cloud AI Consent", "${consent.providerName} · ${consent.modelName}")
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(if (consent.isFreeTierDeclared) "Send this request online to your free-tier cloud provider?" else "Warning: Custom provider may incur charges.", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onApproveCloudConsent(false) }, shape = RoundedCornerShape(10.dp)) { Text("Allow Once") }
                            if (consent.isFreeTierDeclared) OutlinedButton(onClick = { onApproveCloudConsent(true) }, shape = RoundedCornerShape(10.dp)) { Text("Always") }
                            OutlinedButton(onClick = onDismissCloudConsent, shape = RoundedCornerShape(10.dp)) { Text("Cancel") }
                        }
                    }
                }
            }

            state.pendingActionProposal?.let { proposed ->
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = colors.accent) {
                        SectionHeader("Proposed Device Action", "Validated before execution")
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Command: \"$proposed\"", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onApproveActionProposal, shape = RoundedCornerShape(10.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Execute")
                            }
                            OutlinedButton(onClick = onDismissActionProposal, shape = RoundedCornerShape(10.dp)) { Text("Dismiss") }
                        }
                    }
                }
            }

            state.analyzedDocument?.let { doc ->
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = colors.accentSecondary) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            SectionHeader("Document Ready", "${doc.fileName} · ${doc.formatLabel}")
                            IconButton(onClick = onClearDocument) { Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.textSecondary) }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(doc.offlineSummary, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(onClick = onAskAiAboutDocument, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Analyze with AI")
                        }
                    }
                }
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = if (state.pendingPermissionId != null) colors.warning else null, padding = PaddingValues(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        SectionHeader("Console · Q${state.lastQualityScore}%")
                        Row {
                            if (state.voiceState.isSpeaking) {
                                IconButton(onClick = onStopSpeaking, modifier = Modifier.size(30.dp)) { Icon(Icons.Rounded.Stop, contentDescription = "Stop", tint = colors.warning, modifier = Modifier.size(17.dp)) }
                            } else {
                                IconButton(onClick = { onSpeakText(state.latestReply) }, modifier = Modifier.size(30.dp)) { Icon(Icons.Rounded.VolumeUp, contentDescription = "Speak", tint = colors.textSecondary, modifier = Modifier.size(17.dp)) }
                            }
                            IconButton(onClick = { clipboard.setText(AnnotatedString(state.latestReply)) }, modifier = Modifier.size(30.dp)) { Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = colors.textSecondary, modifier = Modifier.size(16.dp)) }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(state.latestReply, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    if (state.quickWebSearchQuery != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassActionPill("Search Web", Icons.Rounded.Search, highlight = true, onClick = onQuickWebSearch)
                            GlassActionPill("Setup Free AI", Icons.Rounded.Settings, onClick = onOpenSettings)
                        }
                    }
                    state.pendingPermissionId?.let { permId ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                if (permId == "RECORD_AUDIO") micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                else onGrantPermission(permId)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.warning),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Grant Permission")
                        }
                    }
                }
            }

            item {
                SectionHeader("Active Mode")
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AssistantMode.entries) { mode ->
                        GlassActionPill(mode.displayName, if (state.settings.assistantMode == mode) Icons.Rounded.CheckCircle else Icons.Rounded.Tune, highlight = state.settings.assistantMode == mode, onClick = { onSelectMode(mode) })
                    }
                }
            }

            item {
                SectionHeader("Intelligence Hub")
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BentoTile("Daily Briefing", "Weather & tasks", Icons.Rounded.WbSunny, highlight = true, onClick = { onExecuteCommand("daily briefing") }, modifier = Modifier.weight(1f))
                        BentoTile("Vision & Dev", "OCR, PDF, GitHub", Icons.Rounded.CameraAlt, onClick = onOpenTools, modifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BentoTile("Analyze File", "TXT, MD, JSON, PDF", Icons.Rounded.Description, onClick = { documentPickerLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f))
                        BentoTile("Live News", "Keyless headlines", Icons.Rounded.Search, onClick = { onExecuteCommand("latest news") }, modifier = Modifier.weight(1f))
                    }
                }
            }

            item {
                SectionHeader("Quick Controls")
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactTile("Torch", Icons.Rounded.FlashlightOn, onClick = { onExecuteCommand("flashlight") }, modifier = Modifier.weight(1f))
                        CompactTile("5m Timer", Icons.Rounded.Timer, onClick = { onExecuteCommand("set timer 5 minutes") }, modifier = Modifier.weight(1f))
                        CompactTile("Play/Pause", Icons.Rounded.PlayArrow, onClick = { onExecuteCommand("play pause") }, modifier = Modifier.weight(1f))
                        CompactTile("Next", Icons.Rounded.SkipNext, onClick = { onExecuteCommand("next track") }, modifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactTile("Mute", Icons.Rounded.VolumeOff, onClick = { onExecuteCommand("volume mute") }, modifier = Modifier.weight(1f))
                        CompactTile("Wi-Fi", Icons.Rounded.Wifi, onClick = { onExecuteCommand("open wifi") }, modifier = Modifier.weight(1f))
                        CompactTile("7 AM", Icons.Rounded.Alarm, onClick = { onExecuteCommand("set alarm 7:00 am") }, modifier = Modifier.weight(1f))
                        CompactTile("Health", Icons.Rounded.MonitorHeart, onClick = { onExecuteCommand("system diagnostics") }, modifier = Modifier.weight(1f))
                    }
                }
            }

            item {
                val enabledSkills = state.installedSkills.count { it.enabled }
                val enabledWorkflows = state.workflows.count { it.enabled }
                SectionHeader("Automation & Extensions")
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BentoTile("Skills", "$enabledSkills sandboxed", Icons.Rounded.Extension, onClick = onOpenSkills, modifier = Modifier.weight(1f))
                    BentoTile("Studio", "$enabledWorkflows workflows", Icons.Rounded.AccountTree, onClick = onOpenStudio, modifier = Modifier.weight(1f))
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(colors.glassSurfaceStrong).border(1.dp, colors.glassHighlight, RoundedCornerShape(26.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { triggerVoiceSafely() },
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(if (state.voiceState.isListening) colors.success.copy(alpha = 0.22f) else colors.glassSurface)
                ) {
                    Icon(if (state.voiceState.isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic, contentDescription = "Voice", tint = if (state.voiceState.isListening) colors.success else colors.accent, modifier = Modifier.size(19.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (commandText.isEmpty()) Text(if (state.voiceState.isListening) "Listening..." else "Command, research, math, or ask...", style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
                    BasicTextField(
                        value = commandText, onValueChange = { commandText = it }, singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendCurrent() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(onClick = { sendCurrent() }, modifier = Modifier.size(38.dp).clip(CircleShape).background(colors.accent)) {
                    Icon(Icons.Rounded.Send, contentDescription = "Send", tint = colors.onAccent, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
