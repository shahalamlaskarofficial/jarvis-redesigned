package com.jarvis.redesigned.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.jarvis.redesigned.ui.components.GlassCard
import com.jarvis.redesigned.ui.components.StatusPill
import com.jarvis.redesigned.ui.theme.LocalJarvisColors
import com.jarvis.redesigned.ui.viewmodel.JarvisUiState

@Composable
fun ConversationsScreen(
    state: JarvisUiState,
    onSendMessage: (String) -> Unit,
    onClearHistory: () -> Unit,
    onGrantPermission: (String) -> Unit
) {
    val colors = LocalJarvisColors.current
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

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
                text = "Provider: ${state.settings.selectedCloudProvider}",
                dotColor = if (state.settings.cloudEnabled) colors.success else colors.accent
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
                    text = "JARVIS Conversation Log",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Messages are persisted locally in Room. Every reply transparently tags the active execution layer (Native, Local AI, or Cloud AI) and offline/online status.\n\nTry: \"help\", \"battery\", \"remember favorite color is cyan\", or \"open settings\".",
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
                        modifier = Modifier.fillMaxWidth(0.88f),
                        cornerRadius = 16.dp,
                        borderColor = if (isUser) colors.accent.copy(alpha = 0.55f) else colors.glassBorder,
                        padding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isUser) "YOU" else "${msg.executionLayer} · ${msg.providerName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isUser) colors.accent else colors.accentSecondary
                            )
                            Text(
                                text = if (msg.isOffline) "OFFLINE" else "ONLINE",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (msg.isOffline) colors.warning else colors.success
                            )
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

        state.pendingPermissionId?.let { permId ->
            Button(
                onClick = { onGrantPermission(permId) },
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
                    placeholder = { Text("Message or command JARVIS...", color = colors.textSecondary) },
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
                Spacer(modifier = Modifier.width(6.dp))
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
