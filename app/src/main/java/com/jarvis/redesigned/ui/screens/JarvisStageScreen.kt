package com.jarvis.redesigned.ui.screens

import android.Manifest
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.jarvis.redesigned.ui.components.ExecutedToolPillRow
import com.jarvis.redesigned.ui.components.GlassActionPill
import com.jarvis.redesigned.ui.components.GlassCard
import com.jarvis.redesigned.ui.components.JarvisParticleOrb
import com.jarvis.redesigned.ui.components.PowerLevelHudBar
import com.jarvis.redesigned.ui.components.SectionHeader
import com.jarvis.redesigned.ui.components.VoiceWaveform
import com.jarvis.redesigned.ui.theme.LocalJarvisColors
import com.jarvis.redesigned.ui.viewmodel.JarvisUiState

/**
 * The Streamlined Iron Man JARVIS Main Stage.
 * Zero clutter: One Cinematic Particle-Wave Orb, Stark Power Level HUD,
 * Live Conversational Stream with inline Executed Tool Pills, and a Floating Command Capsule.
 */
@Composable
fun JarvisStageScreen(
    state: JarvisUiState,
    onSubmitCommand: (String) -> Unit,
    onToggleVoice: () -> Unit,
    onSpeakMessage: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onAnalyzeCameraBitmap: (Bitmap) -> Unit,
    onAnalyzeImageUri: (Uri) -> Unit,
    onAskVisualQuestion: (String) -> Unit,
    onExportOcrToPdf: () -> Unit,
    onClearVision: () -> Unit,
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
    onClearConversation: () -> Unit,
    onDismissSetupBanner: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = LocalJarvisColors.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    var input by rememberSaveable { mutableStateOf("") }
    var showAttachTray by rememberSaveable { mutableStateOf(false) }
    var pendingMicAction by rememberSaveable { mutableStateOf("") }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onRefreshPermissions()
        if (granted) {
            if (pendingMicAction == "WAKE") onToggleWakeWord(true) else onToggleVoice()
        }
        pendingMicAction = ""
    }
    val cameraPreviewLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) onAnalyzeCameraBitmap(bmp)
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onRefreshPermissions()
        if (granted) cameraPreviewLauncher.launch(null)
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onAnalyzeImageUri(uri)
    }
    val docLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onAnalyzeDocument(uri)
    }

    val hasMicPerm = state.permissions.firstOrNull { it.id == "RECORD_AUDIO" }?.isGranted == true
    val hasCamPerm = state.permissions.firstOrNull { it.id == "CAMERA" }?.isGranted == true

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    fun triggerVoiceSafely() {
        if (hasMicPerm || state.voiceState.isListening) onToggleVoice()
        else { pendingMicAction = "VOICE"; micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
    }

    fun triggerWakeSafely() {
        val next = !state.voiceState.wakeWordActive
        if (!next || hasMicPerm) onToggleWakeWord(next)
        else { pendingMicAction = "WAKE"; micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
    }

    fun sendCurrent() {
        val text = input.trim()
        if (text.isNotEmpty()) {
            showAttachTray = false
            onSubmitCommand(text)
            input = ""
        }
    }

    val starterPrompts = listOf(
        "Dim screen, mute audio & set alarm 6:30 am",
        "Daily briefing",
        "My physics exam is next Monday",
        "What is 18% of 2450?",
        "Turn on flashlight"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        // HERO STAGE: Iron Man 3 Organic Particle-Wave Orb + Power Level HUD
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            JarvisParticleOrb(
                coreState = state.coreVisualState,
                animationQuality = state.settings.animationQuality,
                performanceTier = state.telemetry.performanceTier,
                rmsAmplitude = state.voiceState.rmsAmplitude,
                statusLabel = state.coreStatusLabel,
                onCoreTap = { triggerVoiceSafely() },
                size = if (state.messages.isEmpty()) 218.dp else 156.dp
            )

            if (state.voiceState.isListening || state.voiceState.isSpeaking) {
                VoiceWaveform(
                    isListening = state.voiceState.isListening,
                    isSpeaking = state.voiceState.isSpeaking,
                    amplitude = state.voiceState.rmsAmplitude,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp)
                )
            }

            val liveCaption = when {
                state.voiceState.partialTranscript.isNotBlank() -> "\"${state.voiceState.partialTranscript}\""
                state.voiceState.voiceStatusMessage != null -> state.voiceState.voiceStatusMessage
                state.isBooting -> "Importing preferences... Systems initializing."
                else -> null
            }
            if (liveCaption != null) {
                Text(
                    text = liveCaption,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.voiceState.isListening) colors.success else colors.accentSecondary,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            // Stark HUD Telemetry Strip (POWER LEVEL + Brain + Online/Offline)
            PowerLevelHudBar(
                batteryPercent = state.telemetry.batteryPercent,
                tempC = state.telemetry.batteryTempC,
                brainLabel = state.brainModeLabel,
                isOnline = state.telemetry.isOnline
            )

            // Compact inline voice/overlay controls row
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassActionPill(
                    label = if (state.voiceState.wakeWordActive) "Wake ON" else "Wake",
                    icon = Icons.Rounded.Hearing,
                    highlight = state.voiceState.wakeWordActive,
                    onClick = { triggerWakeSafely() },
                    modifier = Modifier.weight(1f)
                )
                GlassActionPill(
                    label = if (state.overlayRunning) "Orb ON" else "Float Orb",
                    icon = Icons.Rounded.Layers,
                    highlight = state.overlayRunning,
                    onClick = { onToggleOverlay(!state.overlayRunning) },
                    modifier = Modifier.weight(1f)
                )
                if (state.voiceState.isSpeaking) {
                    GlassActionPill(
                        label = "Stop",
                        icon = Icons.Rounded.Stop,
                        highlight = true,
                        onClick = onStopSpeaking,
                        modifier = Modifier.weight(1f)
                    )
                } else if (state.messages.isNotEmpty()) {
                    GlassActionPill(
                        label = "Clear",
                        icon = Icons.Rounded.Delete,
                        onClick = onClearConversation,
                        modifier = Modifier.weight(0.85f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Dismissible 1-Time Quick Free Brain Setup Card
        if (state.needsBrainOnboardingHint) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                cornerRadius = 16.dp,
                borderColor = colors.accent.copy(alpha = 0.55f),
                padding = PaddingValues(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Offline Multi-Action Brain Active", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text("Add a free Gemini 3.8 Flash key or Local .task model in Settings → Brain for unlimited natural AI.", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    }
                    IconButton(onClick = onDismissSetupBanner, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onOpenSettings, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                        Text("Connect Free Brain")
                    }
                }
            }
        }

        // Inline Executed Tool Pills from the most recent turn
        if (state.latestExecutedTools.isNotEmpty()) {
            ExecutedToolPillRow(
                pills = state.latestExecutedTools,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        // Inline Vision Preview Card (if user just snapped a photo or picked a screenshot)
        state.tools.visionResult?.let { vr ->
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                cornerRadius = 16.dp,
                padding = PaddingValues(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    vr.bitmapPreview?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Scan",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(vr.sourceLabel, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(
                            text = if (vr.objectLabels.isNotEmpty()) vr.objectLabels.take(3).joinToString(" · ") else "Ready for visual questions",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent
                        )
                    }
                    if (vr.ocrText.isNotBlank()) {
                        IconButton(onClick = onExportOcrToPdf) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Save PDF", tint = colors.accent)
                        }
                    }
                    IconButton(onClick = onClearVision) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = colors.textSecondary)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = { onAskVisualQuestion("Describe what you see and explain any important text or details concisely.") },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ask Vision AI")
                }
            }
        }

        // Inline Document Card
        state.analyzedDocument?.let { doc ->
            GlassCard(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), cornerRadius = 16.dp, padding = PaddingValues(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Description, contentDescription = null, tint = colors.accent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(doc.fileName, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text("${doc.formatLabel} · ${doc.wordCount} words", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    }
                    Button(onClick = onAskAiAboutDocument, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("Summarize")
                    }
                    IconButton(onClick = onClearDocument) { Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.textSecondary) }
                }
            }
        }

        // LIVE CONVERSATION STREAM OR NATURAL STARTER SUGGESTIONS
        if (state.messages.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.Center
            ) {
                SectionHeader(
                    title = "Try Speaking Naturally (Works Offline Too)",
                    subtitle = "Tap the orb above or try a multi-action prompt below"
                )
                Spacer(modifier = Modifier.height(10.dp))
                starterPrompts.forEach { prompt ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.glassSurfaceStrong)
                            .border(1.dp, colors.glassBorder, RoundedCornerShape(14.dp))
                            .clickable { onSubmitCommand(prompt) }
                            .padding(horizontal = 14.dp, vertical = 11.dp)
                    ) {
                        Text(
                            text = "\"$prompt\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.messages, key = { it.id }) { msg ->
                    val isUser = msg.isFromUser
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                    ) {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(if (isUser) 0.82f else 0.94f),
                            cornerRadius = 18.dp,
                            borderColor = if (isUser) colors.accent.copy(alpha = 0.55f) else null,
                            padding = PaddingValues(13.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isUser) "YOU" else msg.providerName.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isUser) colors.accent else colors.accentSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!isUser) {
                                    IconButton(onClick = { onSpeakMessage(msg.content) }, modifier = Modifier.size(26.dp)) {
                                        Icon(Icons.Rounded.VolumeUp, contentDescription = "Speak", tint = colors.accent, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(onClick = { clipboard.setText(AnnotatedString(msg.content)) }, modifier = Modifier.size(26.dp)) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = colors.textSecondary, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(msg.content, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                        }
                    }
                }
            }
        }

        // Contextual Gates (Only visible when needed)
        state.pendingSensitiveAction?.let { act ->
            GlassCard(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), borderColor = colors.warning, padding = PaddingValues(12.dp)) {
                Text("Authorize sensitive action: \"$act\"?", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onConfirmSensitiveAction(true) }, shape = RoundedCornerShape(10.dp)) { Text("Authorize") }
                    OutlinedButton(onClick = { onConfirmSensitiveAction(false) }, shape = RoundedCornerShape(10.dp)) { Text("Cancel") }
                }
            }
        }

        state.pendingWorkflowConfirmation?.let { pending ->
            val nextStep = pending.remainingSteps.firstOrNull()
            if (nextStep != null) {
                GlassCard(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), borderColor = colors.warning, padding = PaddingValues(12.dp)) {
                    Text("${pending.workflowName} — Run \"${nextStep.actionCommand}\"?", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onConfirmWorkflowStep(true) }, shape = RoundedCornerShape(10.dp)) { Text("Run") }
                        OutlinedButton(onClick = { onConfirmWorkflowStep(false) }, shape = RoundedCornerShape(10.dp)) { Text("Skip") }
                    }
                }
            }
        }

        state.pendingCloudConsent?.let { consent ->
            GlassCard(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), borderColor = colors.warning, padding = PaddingValues(12.dp)) {
                Text("Allow request to ${consent.providerName} (${consent.modelName})?", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onApproveCloudConsent(false) }, shape = RoundedCornerShape(10.dp)) { Text("Allow Once") }
                    if (consent.isFreeTierDeclared) OutlinedButton(onClick = { onApproveCloudConsent(true) }, shape = RoundedCornerShape(10.dp)) { Text("Always") }
                    OutlinedButton(onClick = onDismissCloudConsent, shape = RoundedCornerShape(10.dp)) { Text("Cancel") }
                }
            }
        }

        state.pendingActionProposal?.let { proposed ->
            GlassCard(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), borderColor = colors.accent, padding = PaddingValues(12.dp)) {
                Text("Confirm action: \"$proposed\"", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onApproveActionProposal, shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Run")
                    }
                    OutlinedButton(onClick = onDismissActionProposal, shape = RoundedCornerShape(10.dp)) { Text("Dismiss") }
                }
            }
        }

        if (state.quickWebSearchQuery != null) {
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassActionPill("Search Web", Icons.Rounded.Search, highlight = true, onClick = onQuickWebSearch)
                GlassActionPill("Setup Free AI", Icons.Rounded.Settings, onClick = onOpenSettings)
            }
        }

        state.pendingPermissionId?.let { permId ->
            Button(
                onClick = {
                    if (permId == "RECORD_AUDIO") micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    else onGrantPermission(permId)
                },
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.warning),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Grant Required Permission")
            }
        }

        // Expandable Inline Attach Tray (Camera / Screenshot / Document)
        if (showAttachTray) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassActionPill(
                    label = "Camera",
                    icon = Icons.Rounded.CameraAlt,
                    highlight = true,
                    onClick = {
                        showAttachTray = false
                        if (hasCamPerm) cameraPreviewLauncher.launch(null)
                        else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                    },
                    modifier = Modifier.weight(1f)
                )
                GlassActionPill(
                    label = "Photo",
                    icon = Icons.Rounded.PhotoLibrary,
                    onClick = { showAttachTray = false; galleryLauncher.launch("image/*") },
                    modifier = Modifier.weight(1f)
                )
                GlassActionPill(
                    label = "File/PDF",
                    icon = Icons.Rounded.Description,
                    onClick = { showAttachTray = false; docLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // PINNED FLOATING COMMAND CAPSULE (Attach + Natural Text + Mic/Send)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 10.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(colors.glassSurfaceStrong)
                .border(1.dp, colors.glassHighlight, RoundedCornerShape(28.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { showAttachTray = !showAttachTray },
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (showAttachTray) colors.accent.copy(alpha = 0.22f) else colors.glassSurface)
            ) {
                Icon(
                    imageVector = if (showAttachTray) Icons.Rounded.Close else Icons.Rounded.Add,
                    contentDescription = "Attach camera or file",
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (input.isEmpty()) {
                    Text(
                        text = if (state.voiceState.isListening) "Listening..." else "Talk or command JARVIS...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted
                    )
                }
                BasicTextField(
                    value = input,
                    onValueChange = { input = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { sendCurrent() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            if (input.isBlank()) {
                IconButton(
                    onClick = { triggerVoiceSafely() },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (state.voiceState.isListening) colors.success else colors.accent)
                ) {
                    Icon(
                        imageVector = if (state.voiceState.isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = "Speak",
                        tint = colors.onAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = { sendCurrent() },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = "Send",
                        tint = colors.onAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
