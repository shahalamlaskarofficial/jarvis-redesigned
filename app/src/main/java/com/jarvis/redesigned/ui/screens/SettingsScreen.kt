package com.jarvis.redesigned.ui.screens

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.jarvis.redesigned.BuildConfig
import com.jarvis.redesigned.core.ai.InstalledLocalModel
import com.jarvis.redesigned.core.ai.ModelTransferState
import com.jarvis.redesigned.core.language.JarvisLanguage
import com.jarvis.redesigned.core.theme.ColorMath
import com.jarvis.redesigned.data.preferences.AccentPreset
import com.jarvis.redesigned.data.preferences.AnimationQuality
import com.jarvis.redesigned.data.preferences.AssistantMode
import com.jarvis.redesigned.data.preferences.AssistantPersonality
import com.jarvis.redesigned.data.preferences.CloudProviderType
import com.jarvis.redesigned.data.preferences.PreferredAiMode
import com.jarvis.redesigned.data.preferences.ThemeMode
import com.jarvis.redesigned.ui.components.CustomColorStudio
import com.jarvis.redesigned.ui.components.GlassActionPill
import com.jarvis.redesigned.ui.components.GlassCard
import com.jarvis.redesigned.ui.components.JarvisLogoMark
import com.jarvis.redesigned.ui.components.JarvisSegmentedBar
import com.jarvis.redesigned.ui.components.SectionHeader
import com.jarvis.redesigned.ui.theme.LocalJarvisColors
import com.jarvis.redesigned.ui.viewmodel.JarvisUiState
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    state: JarvisUiState,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectAccent: (AccentPreset) -> Unit,
    onSaveCustomAccentHex: (String) -> Unit,
    onSelectAnimQuality: (AnimationQuality) -> Unit,
    onSelectMode: (AssistantMode) -> Unit,
    onSelectPersonality: (AssistantPersonality) -> Unit,
    onSaveBriefingConfig: (String, Boolean) -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onSelectAiMode: (PreferredAiMode) -> Unit,
    onToggleCloudEnabled: (Boolean) -> Unit,
    onSelectCloudProviderType: (CloudProviderType) -> Unit,
    onSaveGeminiCredentials: (String, String) -> Unit,
    onSaveCustomProvider: (String, String, String, String, Boolean) -> Unit,
    onTestCloudConnection: () -> Unit,
    onToggleMultiAgent: (Boolean) -> Unit,
    onToggleEmotionIntel: (Boolean) -> Unit,
    onWipeEncryptedVault: () -> Unit,
    onToggleRequireCloudConsent: (Boolean) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onToggleTtsAutoSpeak: (Boolean) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onSaveCustomWakeWord: (String) -> Unit,
    onToggleContinuousConv: (Boolean) -> Unit,
    onSaveVoiceAuth: (Boolean, String) -> Unit,
    onImportLocalModel: (Uri) -> Unit,
    onDownloadLocalModel: (String) -> Unit,
    onSelectLocalModel: (InstalledLocalModel) -> Unit,
    onDeleteLocalModel: (InstalledLocalModel) -> Unit,
    onUnloadLocalModel: () -> Unit,
    onSwitchProfile: (String) -> Unit,
    onCreateProfile: (String, String) -> Unit,
    onToggleEncryptMemories: (Boolean) -> Unit,
    onExportFullBackup: suspend () -> String,
    onImportFullBackup: (String) -> Unit,
    onPushCloudSync: () -> Unit,
    onPullCloudSync: () -> Unit,
    onTogglePersistentNotif: (Boolean) -> Unit,
    onCheckUpdates: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onToggleTrustedAutonomy: (Boolean) -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onToggleEmergencyDisable: (Boolean) -> Unit
) {
    val colors = LocalJarvisColors.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val s = state.settings
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    var briefingCityInput by remember(s.briefingCity) { mutableStateOf(s.briefingCity) }
    var briefingScheduled by remember(s.dailyBriefingScheduled) { mutableStateOf(s.dailyBriefingScheduled) }
    var wakeWordInput by remember(s.customWakeWord) { mutableStateOf(s.customWakeWord) }
    var voicePassInput by remember(s.voicePassphrase) { mutableStateOf(s.voicePassphrase) }

    var geminiKeyInput by remember(s.geminiApiKey) { mutableStateOf(s.geminiApiKey) }
    var geminiModelInput by remember(s.selectedCloudModel) { mutableStateOf(s.selectedCloudModel) }
    var showGeminiKey by rememberSaveable { mutableStateOf(false) }

    var customNameInput by remember(s.customProviderName) { mutableStateOf(s.customProviderName) }
    var customUrlInput by remember(s.customBaseUrl) { mutableStateOf(s.customBaseUrl) }
    var customKeyInput by remember(s.customApiKey) { mutableStateOf(s.customApiKey) }
    var customModelInput by remember(s.customModelId) { mutableStateOf(s.customModelId) }
    var customFreeTier by remember(s.customProviderFreeTier) { mutableStateOf(s.customProviderFreeTier) }
    var showCustomKey by rememberSaveable { mutableStateOf(false) }

    var modelUrlInput by rememberSaveable { mutableStateOf("") }
    var newProfileName by rememberSaveable { mutableStateOf("") }
    var backupImportText by remember { mutableStateOf("") }

    val modelPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onImportLocalModel(uri) }
    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> onRefreshPermissions(); if (granted) onToggleWakeWord(true) }
    val hasMicPerm = state.permissions.firstOrNull { it.id == "RECORD_AUDIO" }?.isGranted == true

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(modifier = Modifier.height(6.dp))
        JarvisSegmentedBar(tabs = listOf("Theme", "AI", "Voice", "Sync", "Safe"), selectedIndex = selectedTab, onSelect = { selectedTab = it })
        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when (selectedTab) {
                0 -> {
                    item { SectionHeader("Surface & Curated Palettes", "Zero-blue Matte Carbon, Obsidian & Alabaster") }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Surface Material", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeMode.entries.forEach { mode ->
                                    GlassActionPill(mode.label, if (s.themeMode == mode) Icons.Rounded.CheckCircle else Icons.Rounded.Tune, highlight = s.themeMode == mode, onClick = { onSelectTheme(mode) }, modifier = Modifier.weight(1f))
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text("Signature Accents", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(AccentPreset.entries) { preset ->
                                    val selected = s.accentPreset == preset
                                    val dotHex = if (preset == AccentPreset.CUSTOM) s.customAccentHex else preset.defaultHex
                                    val dotColor = Color(ColorMath.parseHexToArgb(dotHex).toInt())
                                    Row(
                                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (selected) dotColor.copy(alpha = 0.18f) else colors.glassSurfaceStrong).border(1.dp, if (selected) dotColor else colors.glassBorder, RoundedCornerShape(14.dp)).clickable { onSelectAccent(preset) }.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(dotColor))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(preset.displayName, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text("Animation Budget", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AnimationQuality.entries) { quality ->
                                    GlassActionPill(quality.name.replace("_", " "), if (s.animationQuality == quality) Icons.Rounded.CheckCircle else Icons.Rounded.Tune, highlight = s.animationQuality == quality, onClick = { onSelectAnimQuality(quality) })
                                }
                            }
                        }
                    }
                    item { SectionHeader("Custom Color Studio", "HSL sliders, swatches & #RRGGBB hex picker") }
                    item { GlassCard(modifier = Modifier.fillMaxWidth()) { CustomColorStudio(currentHex = s.activeAccentHex, onApplyHex = onSaveCustomAccentHex) } }
                }
                1 -> {
                    item { SectionHeader("Cognitive AI & Multi-Agent", "Parallel agents, emotional awareness & free-first routing") }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            SettingsSwitchRow("Multi-Agent Orchestration", "Planner + Research/Code + Critic parallel synthesis.", s.multiAgentEnabled, onToggleMultiAgent)
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingsSwitchRow("Emotional Intelligence", "Adapts tone to stressed, urgent, frustrated, or curious input.", s.emotionalIntelligenceEnabled, onToggleEmotionIntel)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Routing Priority", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(PreferredAiMode.entries) { mode ->
                                    GlassActionPill(mode.name.replace("_", " "), if (s.preferredAiMode == mode) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome, highlight = s.preferredAiMode == mode, onClick = { onSelectAiMode(mode) })
                                }
                            }
                        }
                    }
                    item { SectionHeader("Cloud AI Providers (Layer C)", "Encrypted via Android Keystore AES-256-GCM") }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            SettingsSwitchRow("Enable Optional Cloud Provider", "Auto-falls back offline if unreachable or rate-limited.", s.cloudEnabled, onToggleCloudEnabled)
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingsSwitchRow("Ask Consent Before Cloud Requests", "Potentially chargeable endpoints ALWAYS ask consent.", s.requireCloudConsent, onToggleRequireCloudConsent)
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassActionPill("Gemini", if (s.cloudProviderType == CloudProviderType.GEMINI) Icons.Rounded.CheckCircle else Icons.Rounded.Tune, highlight = s.cloudProviderType == CloudProviderType.GEMINI, onClick = { onSelectCloudProviderType(CloudProviderType.GEMINI) }, modifier = Modifier.weight(1f))
                                GlassActionPill("OpenAI-Compatible", if (s.cloudProviderType == CloudProviderType.OPENAI_COMPATIBLE) Icons.Rounded.CheckCircle else Icons.Rounded.Tune, highlight = s.cloudProviderType == CloudProviderType.OPENAI_COMPATIBLE, onClick = { onSelectCloudProviderType(CloudProviderType.OPENAI_COMPATIBLE) }, modifier = Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            if (s.cloudProviderType == CloudProviderType.GEMINI) {
                                OutlinedTextField(
                                    value = geminiKeyInput, onValueChange = { geminiKeyInput = it }, modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Gemini API Key (Free at aistudio.google.com)") }, singleLine = true,
                                    visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = { IconButton(onClick = { showGeminiKey = !showGeminiKey }) { Icon(if (showGeminiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle") } }
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(value = geminiModelInput, onValueChange = { geminiModelInput = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Gemini Model (gemini-2.5-flash)") }, singleLine = true)
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onSaveGeminiCredentials(geminiKeyInput, geminiModelInput) }, shape = RoundedCornerShape(10.dp)) { Text("Encrypt & Save") }
                                    OutlinedButton(onClick = onTestCloudConnection, shape = RoundedCornerShape(10.dp)) { Text("Test") }
                                }
                            } else {
                                OutlinedTextField(value = customNameInput, onValueChange = { customNameInput = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Provider Name") }, singleLine = true)
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(value = customUrlInput, onValueChange = { customUrlInput = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Base URL") }, singleLine = true)
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(value = customModelInput, onValueChange = { customModelInput = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Model ID") }, singleLine = true)
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = customKeyInput, onValueChange = { customKeyInput = it }, modifier = Modifier.fillMaxWidth(),
                                    label = { Text("API Key (Encrypted)") }, singleLine = true,
                                    visualTransformation = if (showCustomKey) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = { IconButton(onClick = { showCustomKey = !showCustomKey }) { Icon(if (showCustomKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle") } }
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                SettingsSwitchRow("Free-Tier Endpoint", "No API charges expected.", customFreeTier) { customFreeTier = it }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onSaveCustomProvider(customNameInput, customUrlInput, customKeyInput, customModelInput, customFreeTier) }, shape = RoundedCornerShape(10.dp)) { Text("Encrypt & Save") }
                                    OutlinedButton(onClick = onTestCloudConnection, shape = RoundedCornerShape(10.dp)) { Text("Test") }
                                }
                            }
                            state.cloudTestStatus?.let { statusMsg ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(statusMsg, style = MaterialTheme.typography.labelMedium, color = if (statusMsg.startsWith("Success") || statusMsg.contains("encrypted")) colors.success else colors.warning)
                            }
                        }
                    }
                    item { SectionHeader("On-Device Local AI (Layer B · LiteRT)", "100% offline .task / .bin models") }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            InfoRow("Active Local Model", s.selectedLocalModel)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassActionPill("Import .task/.bin", Icons.Rounded.UploadFile, highlight = true, onClick = { modelPickerLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f))
                                GlassActionPill("Unload RAM", Icons.Rounded.Memory, onClick = onUnloadLocalModel, modifier = Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(value = modelUrlInput, onValueChange = { modelUrlInput = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Direct HTTPS Model URL") }, singleLine = true)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { if (modelUrlInput.isNotBlank()) { onDownloadLocalModel(modelUrlInput); modelUrlInput = "" } }, enabled = modelUrlInput.startsWith("https://"), shape = RoundedCornerShape(10.dp)) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Download Model")
                            }
                            when (val ts = state.modelTransferState) {
                                is ModelTransferState.InProgress -> {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("${ts.label} (${ts.progressPercent}%)", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                                    LinearProgressIndicator(progress = { ts.progressPercent / 100f }, modifier = Modifier.fillMaxWidth(), color = colors.accent)
                                }
                                is ModelTransferState.Completed -> Text(ts.message, style = MaterialTheme.typography.labelMedium, color = colors.success)
                                is ModelTransferState.Error -> Text(ts.message, style = MaterialTheme.typography.labelMedium, color = colors.danger)
                                ModelTransferState.Idle -> Unit
                            }
                            if (state.installedLocalModels.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                state.installedLocalModels.forEach { model ->
                                    val isSel = model.filePath == s.selectedLocalModelPath
                                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(model.name, style = MaterialTheme.typography.bodyMedium, color = if (isSel) colors.accent else colors.textPrimary)
                                            Text("${model.sizeMb} MB", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                        }
                                        if (!isSel) OutlinedButton(onClick = { onSelectLocalModel(model) }) { Text("Use") }
                                        IconButton(onClick = { onDeleteLocalModel(model) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.danger) }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    item { SectionHeader("Voice, Wake Word & Languages", "Custom wake phrase, continuous loop & voice auth") }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(JarvisLanguage.entries) { lang ->
                                    GlassActionPill(lang.displayName, if (s.languageCode == lang.code) Icons.Rounded.CheckCircle else Icons.Rounded.Language, highlight = s.languageCode == lang.code, onClick = { onSelectLanguage(lang.code) })
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            SettingsSwitchRow("Auto-Speak Replies (TTS)", "Natural speech readback with barge-in.", s.ttsAutoSpeak, onToggleTtsAutoSpeak)
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingsSwitchRow("Continuous Conversation", "Re-opens mic automatically after JARVIS finishes speaking.", s.continuousConversation, onToggleContinuousConv)
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingsSwitchRow("Foreground Wake-Word", "Transparent always-available listener with Stop button.", state.voiceState.wakeWordActive) { enable ->
                                if (!enable || hasMicPerm) onToggleWakeWord(enable) else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = wakeWordInput, onValueChange = { wakeWordInput = it }, modifier = Modifier.weight(1f), label = { Text("Custom Wake Word") }, singleLine = true)
                                Button(onClick = { onSaveCustomWakeWord(wakeWordInput) }, shape = RoundedCornerShape(10.dp)) { Text("Set") }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = colors.glassBorder)
                            Spacer(modifier = Modifier.height(10.dp))
                            SettingsSwitchRow("Voice Passphrase Auth", "Require secret phrase for voice commands.", s.voiceAuthEnabled) { onSaveVoiceAuth(it, voicePassInput) }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = voicePassInput, onValueChange = { voicePassInput = it }, modifier = Modifier.weight(1f), label = { Text("Secret Voice Passphrase") }, singleLine = true)
                                OutlinedButton(onClick = { onSaveVoiceAuth(s.voiceAuthEnabled, voicePassInput) }, shape = RoundedCornerShape(10.dp)) { Text("Save") }
                            }
                        }
                    }
                    item { SectionHeader("Personality, Modes, Overlay & Briefing") }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AssistantPersonality.entries) { p -> GlassActionPill(p.displayName, if (s.personality == p) Icons.Rounded.CheckCircle else Icons.Rounded.Psychology, highlight = s.personality == p, onClick = { onSelectPersonality(p) }) }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AssistantMode.entries) { m -> GlassActionPill(m.displayName, if (s.assistantMode == m) Icons.Rounded.CheckCircle else Icons.Rounded.Tune, highlight = s.assistantMode == m, onClick = { onSelectMode(m) }) }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            SettingsSwitchRow("Floating Assistant Orb", "Draggable overlay over other apps.", state.overlayRunning, onToggleOverlay)
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingsSwitchRow("Persistent / Lock-Screen Notification", "Quick Briefing & Torch actions from shade & lock screen.", s.persistentNotificationEnabled, onTogglePersistentNotif)
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(value = briefingCityInput, onValueChange = { briefingCityInput = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Briefing City (Open-Meteo Weather)") }, singleLine = true)
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingsSwitchRow("Daily Briefing Reminder", "Scheduled via WorkManager.", briefingScheduled) { briefingScheduled = it }
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { onSaveBriefingConfig(briefingCityInput, briefingScheduled) }, shape = RoundedCornerShape(10.dp)) { Text("Save Briefing") }
                        }
                    }
                }
                3 -> {
                    item { SectionHeader("Multiple User Profiles", "Isolates chat history, memories & tasks per profile") }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(state.profiles, key = { it.id }) { prof ->
                                    GlassActionPill(prof.name, if (s.activeProfileId == prof.id) Icons.Rounded.CheckCircle else Icons.Rounded.Person, highlight = s.activeProfileId == prof.id, onClick = { onSwitchProfile(prof.id) })
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = newProfileName, onValueChange = { newProfileName = it }, modifier = Modifier.weight(1f), label = { Text("New Profile Name") }, singleLine = true)
                                Button(onClick = { if (newProfileName.isNotBlank()) { onCreateProfile(newProfileName, "Custom"); newProfileName = "" } }, shape = RoundedCornerShape(10.dp)) { Text("Create") }
                            }
                        }
                    }
                    item { SectionHeader("Encrypted Memory, Backup & Cloud Sync", "AES-256 local encryption + Private GitHub Gist Sync") }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            SettingsSwitchRow("Encrypt New Memories (AES-256)", "Hardware Keystore encryption for personal knowledge.", s.encryptNewMemories, onToggleEncryptMemories)
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassActionPill("Cloud Push", Icons.Rounded.CloudUpload, highlight = true, onClick = onPushCloudSync, modifier = Modifier.weight(1f))
                                GlassActionPill("Cloud Pull", Icons.Rounded.CloudDownload, onClick = onPullCloudSync, modifier = Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { scope.launch { clipboard.setText(AnnotatedString(onExportFullBackup())) } },
                                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy Full Backup JSON")
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(value = backupImportText, onValueChange = { backupImportText = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Paste Backup JSON to Restore") }, minLines = 2, maxLines = 4)
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(onClick = { if (backupImportText.isNotBlank()) { onImportFullBackup(backupImportText); backupImportText = "" } }, enabled = backupImportText.isNotBlank(), shape = RoundedCornerShape(10.dp)) { Text("Restore Backup") }
                            state.tools.syncStatusMessage?.let { msg ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(msg, style = MaterialTheme.typography.labelMedium, color = colors.accent)
                            }
                        }
                    }
                }
                4 -> {
                    item { SectionHeader("Security & Privacy Controls", "Android Keystore AES-256 · Biometrics · Emergency Lockdown") }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = if (s.emergencyDisableActive) colors.danger else null) {
                            InfoRow("Keystore Vault", if (s.keystoreEncrypted) "AES-256-GCM Hardware" else "Unavailable")
                            InfoRow("Biometric Status", state.biometricCapability.label)
                            Spacer(modifier = Modifier.height(10.dp))
                            SettingsSwitchRow("Biometric Guard", "Fingerprint/Face/PIN for sensitive ops & wipes.", s.biometricLockEnabled, onToggleBiometricLock)
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingsSwitchRow("Trusted Autonomy", "Auto-run approved low-risk native actions.", s.trustedAutonomyEnabled, onToggleTrustedAutonomy)
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(onClick = onWipeEncryptedVault, shape = RoundedCornerShape(10.dp)) {
                                Icon(Icons.Rounded.Shield, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Wipe Encrypted Keystore Vault")
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = colors.glassBorder)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Emergency Lockdown", style = MaterialTheme.typography.bodyMedium, color = colors.danger, fontWeight = FontWeight.Bold)
                                    Text("Immediately halts commands, voice, wake-word, overlay & notifications.", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                }
                                Switch(checked = s.emergencyDisableActive, onCheckedChange = onToggleEmergencyDisable, colors = SwitchDefaults.colors(checkedTrackColor = colors.danger))
                            }
                        }
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                JarvisLogoMark(size = 42.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("JARVIS – Redesigned", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                    Text("v${BuildConfig.VERSION_NAME} · Complete 150-Feature Edition", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            GlassActionPill("Check Module Updates", Icons.Rounded.SystemUpdate, highlight = true, onClick = onCheckUpdates)
                            state.tools.updateCheckStatus?.let { st ->
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(st, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = colors.glassBorder)
                            Spacer(modifier = Modifier.height(8.dp))
                            InfoRow("Developer", "Shah Alam Laskar")
                            InfoRow("Contact", "shahalamlaskar.official@gmail.com")
                            InfoRow("Deep Link API", "jarvis://command?q=...")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = LocalJarvisColors.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val colors = LocalJarvisColors.current
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, fontWeight = FontWeight.Medium)
    }
}
