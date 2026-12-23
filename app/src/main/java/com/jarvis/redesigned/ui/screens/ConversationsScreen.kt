package com.jarvis.redesigned.ui.screens

import android.Manifest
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.jarvis.redesigned.ui.components.BentoTile
import com.jarvis.redesigned.ui.components.GlassActionPill
import com.jarvis.redesigned.ui.components.GlassCard
import com.jarvis.redesigned.ui.components.JarvisLogoMark
import com.jarvis.redesigned.ui.components.StatusPill
import com.jarvis.redesigned.ui.theme.LocalJarvisColors
import com.jarvis.redesigned.ui.viewmodel.JarvisUiState

@Composable
fun ConversationsScreen(
    state: JarvisUiState,
    onSendMessage: (String) -> Unit,
    onToggleVoice: () -> Unit,
    onSpeakMessage: (String) -> Unit,
    onQuickWebSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onApproveCloudConsent: (Boolean) -> Unit,
    onDismissCloudConsent: () -> Unit,
    onApproveActionProposal: () -> Unit,
    onDismissActionProposal: () -> Unit,
    onClearHistory: () -> Unit,
    onGrantPermission: (String) -> Unit,
    onRefreshPermissions: () -> Unit
) {
    val colors = LocalJarvisColors.current
    val clipboard = LocalClipboardManager.current
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (granted) onToggleVoice()
    }
    val hasMicPerm = state.permissions.firstOrNull { it.id == "RECORD_AUDIO" }?.isGranted == true

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    fun send() {
        val text = input.trim()
        if (text.isNotEmpty()) {
            onSendMessage(text)
            input = ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                text = state.activeEngineSummary,
                dotColor = if (state.telemetry.isOnline) colors.success else colors.warning
            )
            if (state.messages.isNotEmpty()) {
                IconButton(onClick = onClearHistory) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Clear conversation",
                        tint = colors.textSecondary
                    )
                }
            }
        }

        if (state.messages.isEmpty()) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        JarvisLogoMark(size = 52.dp)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "How can I assist you?",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Offline Native Engine + Optional Local & Cloud AI",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BentoTile(
                            title = "Quick Math",
                            subtitle = "18% of 2450",
                            icon = Icons.Rounded.Calculate,
                            onClick = { onSendMessage("What is 18% of 2450?") },
                            modifier = Modifier.weight(1f)
                        )
                        BentoTile(
                            title = "Unit Convert",
                            subtitle = "12 km to miles",
                            icon = Icons.Rounded.SwapHoriz,
                            onClick = { onSendMessage("Convert 12 km to miles") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BentoTile(
                            title = "Daily Briefing",
                            subtitle = "Status & weather",
                            icon = Icons.Rounded.WbSunny,
                            onClick = { onSendMessage("daily briefing") },
                            modifier = Modifier.weight(1f)
                        )
                        BentoTile(
                            title = "Study Concept",
                            subtitle = "Newton's 2nd law",
                            icon = Icons.Rounded.Psychology,
                            onClick = { onSendMessage("Explain Newton's second law") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.messages, key = { it.id }) { msg ->
                    val isUser = msg.isFromUser
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                    ) {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(if (isUser) 0.84f else 0.92f),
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
                                Text(
                                    text = if (msg.isOffline) "OFFLINE" else "ONLINE",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (msg.isOffline) colors.warning else colors.success
                                )
                                if (!isUser) {
                                    IconButton(
                                        onClick = { onSpeakMessage(msg.content) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Rounded.VolumeUp, contentDescription = "Speak", tint = colors.accent, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { clipboard.setText(AnnotatedString(msg.content)) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = colors.textSecondary, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = msg.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }
        }

        if (state.quickWebSearchQuery != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassActionPill("Search Web", Icons.Rounded.Search, highlight = true, onClick = onQuickWebSearch)
                GlassActionPill("Setup Free AI", Icons.Rounded.Settings, onClick = onOpenSettings)
            }
        }

        state.pendingCloudConsent?.let { consent ->
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                borderColor = colors.warning,
                padding = PaddingValues(12.dp)
            ) {
                Text("Allow sending request to ${consent.providerName} (${consent.modelName})?", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onApproveCloudConsent(false) }, shape = RoundedCornerShape(10.dp)) { Text("Allow Once") }
                    if (consent.isFreeTierDeclared) {
                        OutlinedButton(onClick = { onApproveCloudConsent(true) }, shape = RoundedCornerShape(10.dp)) { Text("Always") }
                    }
                    OutlinedButton(onClick = onDismissCloudConsent, shape = RoundedCornerShape(10.dp)) { Text("Cancel") }
                }
            }
        }

        state.pendingActionProposal?.let { proposed ->
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                borderColor = colors.accent,
                padding = PaddingValues(12.dp)
            ) {
                Text("Confirm proposed action: \"$proposed\"", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onApproveActionProposal, shape = RoundedCornerShape(10.dp)) { Text("Execute") }
                    OutlinedButton(onClick = onDismissActionProposal, shape = RoundedCornerShape(10.dp)) { Text("Dismiss") }
                }
            }
        }

        state.pendingPermissionId?.let { permId ->
            Button(
                onClick = {
                    if (permId == "RECORD_AUDIO") micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    else onGrantPermission(permId)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.warning),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Grant Required Android Permission")
            }
        }

        // Sleek Floating Pill Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp, top = 4.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(colors.glassSurfaceStrong)
                .border(1.dp, colors.glassHighlight, RoundedCornerShape(26.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (hasMicPerm || state.voiceState.isListening) onToggleVoice()
                    else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (state.voiceState.isListening) colors.success.copy(alpha = 0.22f) else colors.glassSurface)
            ) {
                Icon(
                    imageVector = if (state.voiceState.isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = "Voice input",
                    tint = if (state.voiceState.isListening) colors.success else colors.accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (input.isEmpty()) {
                    Text(
                        text = if (state.voiceState.isListening) "Listening..." else "Message JARVIS...",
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
                    keyboardActions = KeyboardActions(onSend = { send() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = { send() },
                modifier = Modifier
                    .size(38.dp)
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
