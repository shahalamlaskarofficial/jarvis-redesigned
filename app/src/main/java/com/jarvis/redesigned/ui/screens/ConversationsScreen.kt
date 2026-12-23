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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeUp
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.jarvis.redesigned.ui.components.GlassActionPill
import com.jarvis.redesigned.ui.components.GlassCard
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
            IconButton(onClick = onClearHistory) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Clear conversation",
                    tint = colors.textSecondary
                )
            }
        }

        if (state.messages.isEmpty()) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                Text(
                    text = "JARVIS Smart Conversation",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Try right away (100% offline):\n• \"What is 18% of 2450?\" or \"Convert 12 km to miles\"\n• \"My name is ...\" or \"Newton's first law\"\n• \"Open YouTube\", \"Set alarm 6:30 am\", \"Generate password\"\n• Or add a free Gemini API key in Settings for full AI conversations.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }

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
                        modifier = Modifier.fillMaxWidth(0.90f),
                        cornerRadius = 16.dp,
                        borderColor = if (isUser) colors.accent.copy(alpha = 0.45f) else colors.glassBorder,
                        padding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isUser) "YOU" else "${msg.executionLayer} · ${msg.providerName}",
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
                                    Icon(
                                        imageVector = Icons.Rounded.VolumeUp,
                                        contentDescription = "Speak reply",
                                        tint = colors.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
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

        if (state.quickWebSearchQuery != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassActionPill("Search Web", Icons.Rounded.Search, highlight = true, onClick = onQuickWebSearch)
                GlassActionPill("Connect Free AI", Icons.Rounded.Settings, onClick = onOpenSettings)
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
                Text(
                    text = "Allow sending request to ${consent.providerName} (${consent.modelName})?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onApproveCloudConsent(false) }, shape = RoundedCornerShape(10.dp)) {
                        Text("Allow Once")
                    }
                    if (consent.isFreeTierDeclared) {
                        OutlinedButton(onClick = { onApproveCloudConsent(true) }, shape = RoundedCornerShape(10.dp)) {
                            Text("Always")
                        }
                    }
                    OutlinedButton(onClick = onDismissCloudConsent, shape = RoundedCornerShape(10.dp)) {
                        Text("Cancel")
                    }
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
                Text(
                    text = "Confirm AI proposed action: \"$proposed\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onApproveActionProposal, shape = RoundedCornerShape(10.dp)) {
                        Text("Execute")
                    }
                    OutlinedButton(onClick = onDismissActionProposal, shape = RoundedCornerShape(10.dp)) {
                        Text("Dismiss")
                    }
                }
            }
        }

        state.pendingPermissionId?.let { permId ->
            Button(
                onClick = {
                    if (permId == "RECORD_AUDIO") {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        onGrantPermission(permId)
                    }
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

        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            padding = PaddingValues(8.dp),
            cornerRadius = 18.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(
                            if (state.voiceState.isListening) "Listening..." else "Ask anything or run a command...",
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
                    keyboardActions = KeyboardActions(onSend = { send() })
                )
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(onClick = {
                    if (hasMicPerm || state.voiceState.isListening) {
                        onToggleVoice()
                    } else {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }) {
                    Icon(
                        imageVector = if (state.voiceState.isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = "Voice input",
                        tint = if (state.voiceState.isListening) colors.success else colors.accentSecondary
                    )
                }
                IconButton(onClick = { send() }) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = "Send",
                        tint = colors.accent
                    )
                }
            }
        }
    }
}
