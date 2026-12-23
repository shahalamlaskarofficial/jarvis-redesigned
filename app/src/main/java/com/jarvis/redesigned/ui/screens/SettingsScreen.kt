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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
    onWipeEncryptedVault: () -> Unit,
    onToggleRequireCloudConsent: (Boolean) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onToggleTtsAutoSpeak: (Boolean) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onImportLocalModel: (Uri) -> Unit,
    onDownloadLocalModel: (String) -> Unit,
    onSelectLocalModel: (InstalledLocalModel) -> Unit,
    onDeleteLocalModel: (InstalledLocalModel) -> Unit,
    onUnloadLocalModel: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onToggleTrustedAutonomy: (Boolean) -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onToggleEmergencyDisable: (Boolean) -> Unit
) {
    val colors = LocalJarvisColors.current
    val s = state.settings
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    var briefingCityInput by remember(s.briefingCity) { mutableStateOf(s.briefingCity) }
    var briefingScheduled by remember(s.dailyBriefingScheduled) { mutableStateOf(s.dailyBriefingScheduled) }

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

    val modelPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportLocalModel(uri)
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (granted) onToggleWakeWord(true)
    }
    val hasMicPerm = state.permissions.firstOrNull { it.id == "RECORD_AUDIO" }?.isGranted == true

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        JarvisSegmentedBar(
            tabs = listOf("Theme", "AI Brain", "Assistant", "Security"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selectedTab) {
                // TAB 0: APPEARANCE & CUSTOM COLOR STUDIO
                0 -> {
                    item {
                        SectionHeader(
                            title = "Surface & Curated Palettes",
                            subtitle = "Zero-glare Carbon, Obsidian & Alabaster surfaces"
                        )
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Surface Material", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ThemeMode.entries.forEach { mode ->
                                    GlassActionPill(
                                        label = mode.label,
                                        icon = if (s.themeMode == mode) Icons.Rounded.CheckCircle else Icons.Rounded.Tune,
                                        highlight = s.themeMode == mode,
                                        onClick = { onSelectTheme(mode) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Signature Accents", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(AccentPreset.entries) { preset ->
                                    val selected = s.accentPreset == preset
                                    val dotHex = if (preset == AccentPreset.CUSTOM) s.customAccentHex else preset.defaultHex
                                    val dotColor = Color(ColorMath.parseHexToArgb(dotHex).toInt())
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (selected) dotColor.copy(alpha = 0.18f) else colors.glassSurfaceStrong)
                                            .border(
                                                width = 1.dp,
                                                color = if (selected) dotColor else colors.glassBorder,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable { onSelectAccent(preset) }
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = preset.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textPrimary,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Motion & Frame Budget", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AnimationQuality.entries) { quality ->
                                    GlassActionPill(
                                        label = quality.name.replace("_", " "),
                                        icon = if (s.animationQuality == quality) Icons.Rounded.CheckCircle else Icons.Rounded.Tune,
                                        highlight = s.animationQuality == quality,
                                        onClick = { onSelectAnimQuality(quality) }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = "Custom Color Studio",
                            subtitle = "Dial in any exact accent color with HSL sliders or Hex code"
                        )
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            CustomColorStudio(
                                currentHex = s.activeAccentHex,
                                onApplyHex = onSaveCustomAccentHex
                            )
                        }
                    }
                }

                // TAB 1: AI BRAIN (CLOUD + LOCAL LITERT)
                1 -> {
                    item {
                        SectionHeader(
                            title = "Routing & Cloud AI (Layer C)",
                            subtitle = "Keys encrypted at rest with Android Keystore AES-256-GCM"
                        )
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Routing Priority", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(PreferredAiMode.entries) { mode ->
                                    GlassActionPill(
                                        label = mode.name.replace("_", " "),
                                        icon = if (s.preferredAiMode == mode) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome,
                                        highlight = s.preferredAiMode == mode,
                                        onClick = { onSelectAiMode(mode) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = colors.glassBorder)
                            Spacer(modifier = Modifier.height(10.dp))

                            SettingsSwitchRow(
                                title = "Enable Optional Cloud Provider",
                                subtitle = "Auto-enables when you save a key. Falls back offline gracefully.",
                                checked = s.cloudEnabled,
                                onCheckedChange = onToggleCloudEnabled
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingsSwitchRow(
                                title = "Ask Consent Before Cloud Requests",
                                subtitle = "Non-free custom endpoints ALWAYS require explicit consent.",
                                checked = s.requireCloudConsent,
                                onCheckedChange = onToggleRequireCloudConsent
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassActionPill(
                                    label = "Gemini",
                                    icon = if (s.cloudProviderType == CloudProviderType.GEMINI) Icons.Rounded.CheckCircle else Icons.Rounded.Tune,
                                    highlight = s.cloudProviderType == CloudProviderType.GEMINI,
                                    onClick = { onSelectCloudProviderType(CloudProviderType.GEMINI) },
                                    modifier = Modifier.weight(1f)
                                )
                                GlassActionPill(
                                    label = "OpenAI-Compatible",
                                    icon = if (s.cloudProviderType == CloudProviderType.OPENAI_COMPATIBLE) Icons.Rounded.CheckCircle else Icons.Rounded.Tune,
                                    highlight = s.cloudProviderType == CloudProviderType.OPENAI_COMPATIBLE,
                                    onClick = { onSelectCloudProviderType(CloudProviderType.OPENAI_COMPATIBLE) },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            if (s.cloudProviderType == CloudProviderType.GEMINI) {
                                OutlinedTextField(
                                    value = geminiKeyInput,
                                    onValueChange = { geminiKeyInput = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Gemini API Key (Free at aistudio.google.com)") },
                                    singleLine = true,
                                    visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                                            Icon(if (showGeminiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle key")
                                        }
                                    }
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = geminiModelInput,
                                    onValueChange = { geminiModelInput = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Gemini Model (e.g. gemini-2.5-flash)") },
                                    singleLine = true
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onSaveGeminiCredentials(geminiKeyInput, geminiModelInput) },
                                        shape = RoundedCornerShape(10.dp)
                                    ) { Text("Encrypt & Save") }
                                    OutlinedButton(onClick = onTestCloudConnection, shape = RoundedCornerShape(10.dp)) {
                                        Text("Test Connection")
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = customNameInput,
                                    onValueChange = { customNameInput = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Provider Name (Groq / OpenRouter / Ollama)") },
                                    singleLine = true
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = customUrlInput,
                                    onValueChange = { customUrlInput = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Base URL") },
                                    singleLine = true
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = customModelInput,
                                    onValueChange = { customModelInput = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Model ID") },
                                    singleLine = true
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = customKeyInput,
                                    onValueChange = { customKeyInput = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("API Key (Encrypted in Keystore)") },
                                    singleLine = true,
                                    visualTransformation = if (showCustomKey) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showCustomKey = !showCustomKey }) {
                                            Icon(if (showCustomKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle key")
                                        }
                                    }
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                SettingsSwitchRow(
                                    title = "Free-Tier Endpoint (No Charge)",
                                    subtitle = "Uncheck if this provider bills per token.",
                                    checked = customFreeTier,
                                    onCheckedChange = { customFreeTier = it }
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            onSaveCustomProvider(customNameInput, customUrlInput, customKeyInput, customModelInput, customFreeTier)
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ) { Text("Encrypt & Save") }
                                    OutlinedButton(onClick = onTestCloudConnection, shape = RoundedCornerShape(10.dp)) {
                                        Text("Test")
                                    }
                                }
                            }

                            state.cloudTestStatus?.let { statusMsg ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = statusMsg,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (statusMsg.startsWith("Success") || statusMsg.contains("encrypted")) colors.success else colors.warning
                                )
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = "On-Device Local AI (Layer B · LiteRT)",
                            subtitle = "100% offline LLM using .task / .bin models"
                        )
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            InfoRow("Active Local Model", s.selectedLocalModel)
                            InfoRow("Token Budget", "${state.telemetry.performanceTier.localMaxTokens} (${state.telemetry.performanceTier.displayName})")
                            Spacer(modifier = Modifier.height(10.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassActionPill(
                                    label = "Import .task/.bin",
                                    icon = Icons.Rounded.UploadFile,
                                    highlight = true,
                                    onClick = { modelPickerLauncher.launch(arrayOf("*/*")) },
                                    modifier = Modifier.weight(1f)
                                )
                                GlassActionPill(
                                    label = "Unload RAM",
                                    icon = Icons.Rounded.Memory,
                                    onClick = onUnloadLocalModel,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = modelUrlInput,
                                onValueChange = { modelUrlInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Direct HTTPS Model URL (.task / .bin)") },
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    if (modelUrlInput.isNotBlank()) {
                                        onDownloadLocalModel(modelUrlInput)
                                        modelUrlInput = ""
                                    }
                                },
                                enabled = modelUrlInput.startsWith("https://"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Download Local Model")
                            }

                            when (val ts = state.modelTransferState) {
                                is ModelTransferState.InProgress -> {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text("${ts.label} (${ts.progressPercent}%)", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    LinearProgressIndicator(progress = { ts.progressPercent / 100f }, modifier = Modifier.fillMaxWidth(), color = colors.accent)
                                }
                                is ModelTransferState.Completed -> {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(ts.message, style = MaterialTheme.typography.labelMedium, color = colors.success)
                                }
                                is ModelTransferState.Error -> {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(ts.message, style = MaterialTheme.typography.labelMedium, color = colors.danger)
                                }
                                ModelTransferState.Idle -> Unit
                            }

                            if (state.installedLocalModels.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(color = colors.glassBorder)
                                Spacer(modifier = Modifier.height(8.dp))
                                state.installedLocalModels.forEach { model ->
                                    val isSelected = model.filePath == s.selectedLocalModelPath
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = model.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (isSelected) colors.accent else colors.textPrimary,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                            Text(
                                                text = "${model.sizeMb} MB · ${if (isSelected) "Active" else "Tap Use"}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colors.textSecondary
                                            )
                                        }
                                        if (!isSelected) {
                                            OutlinedButton(onClick = { onSelectLocalModel(model) }, shape = RoundedCornerShape(8.dp)) {
                                                Text("Use")
                                            }
                                        }
                                        IconButton(onClick = { onDeleteLocalModel(model) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.danger)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // TAB 2: ASSISTANT (VOICE, LANGUAGE, PERSONALITY, MODES, BRIEFING, OVERLAY)
                2 -> {
                    item {
                        SectionHeader(title = "Voice & Languages", subtitle = "English, Hindi, Assamese, Bengali & wake-word")
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(JarvisLanguage.entries) { lang ->
                                    GlassActionPill(
                                        label = lang.displayName,
                                        icon = if (s.languageCode == lang.code) Icons.Rounded.CheckCircle else Icons.Rounded.Language,
                                        highlight = s.languageCode == lang.code,
                                        onClick = { onSelectLanguage(lang.code) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = colors.glassBorder)
                            Spacer(modifier = Modifier.height(10.dp))
                            SettingsSwitchRow(
                                title = "Speak Replies Automatically (TTS)",
                                subtitle = "Reads responses aloud in matching locale.",
                                checked = s.ttsAutoSpeak,
                                onCheckedChange = onToggleTtsAutoSpeak
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingsSwitchRow(
                                title = "Foreground Wake-Word (\"Hey Jarvis\")",
                                subtitle = "Runs only with visible microphone indicator.",
                                checked = state.voiceState.wakeWordActive,
                                onCheckedChange = { enable ->
                                    if (!enable || hasMicPerm) onToggleWakeWord(enable)
                                    else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            )
                        }
                    }

                    item {
                        SectionHeader(title = "Personality, Modes & Overlay", subtitle = "Tune tone, focus mode & floating bubble")
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Assistant Personality", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AssistantPersonality.entries) { p ->
                                    GlassActionPill(
                                        label = p.displayName,
                                        icon = if (s.personality == p) Icons.Rounded.CheckCircle else Icons.Rounded.Psychology,
                                        highlight = s.personality == p,
                                        onClick = { onSelectPersonality(p) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Focus Mode", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AssistantMode.entries) { mode ->
                                    GlassActionPill(
                                        label = mode.displayName,
                                        icon = if (s.assistantMode == mode) Icons.Rounded.CheckCircle else Icons.Rounded.Tune,
                                        highlight = s.assistantMode == mode,
                                        onClick = { onSelectMode(mode) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = colors.glassBorder)
                            Spacer(modifier = Modifier.height(10.dp))
                            SettingsSwitchRow(
                                title = "Floating Assistant Orb",
                                subtitle = "Draggable bubble over other apps matching your accent color.",
                                checked = state.overlayRunning,
                                onCheckedChange = onToggleOverlay
                            )
                        }
                    }

                    item {
                        SectionHeader(title = "Daily Briefing", subtitle = "Free keyless Open-Meteo weather & reminder")
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = briefingCityInput,
                                onValueChange = { briefingCityInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("City Name (e.g. Silchar)") },
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            SettingsSwitchRow(
                                title = "Daily Briefing Notification",
                                subtitle = "Periodic reminder via Android WorkManager.",
                                checked = briefingScheduled,
                                onCheckedChange = { briefingScheduled = it }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { onSaveBriefingConfig(briefingCityInput, briefingScheduled) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Save Briefing Settings")
                            }
                        }
                    }
                }

                // TAB 3: SECURITY, VAULT & ABOUT
                3 -> {
                    item {
                        SectionHeader(title = "Security & Biometric Protection", subtitle = "Keystore AES-256-GCM vault & safety override")
                    }

                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = if (s.emergencyDisableActive) colors.danger else null
                        ) {
                            InfoRow("Credential Vault", if (s.keystoreEncrypted) "Android Keystore AES-256-GCM" else "Unavailable")
                            InfoRow("Biometric Status", state.biometricCapability.label)
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = colors.glassBorder)
                            Spacer(modifier = Modifier.height(10.dp))

                            SettingsSwitchRow(
                                title = "Biometric Guard (Sensitive Ops)",
                                subtitle = "Requires fingerprint/face/PIN to wipe vault, clear logs, or resume from Emergency Stop.",
                                checked = s.biometricLockEnabled,
                                onCheckedChange = onToggleBiometricLock
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingsSwitchRow(
                                title = "Trusted Autonomy (Low-Risk)",
                                subtitle = "Auto-run approved actions like apps, timers, and flashlight.",
                                checked = s.trustedAutonomyEnabled,
                                onCheckedChange = onToggleTrustedAutonomy
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(onClick = onWipeEncryptedVault, shape = RoundedCornerShape(10.dp)) {
                                Icon(Icons.Rounded.Shield, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Wipe Encrypted API Keys")
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = colors.glassBorder)
                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Emergency Assistant Disable", style = MaterialTheme.typography.bodyMedium, color = colors.danger, fontWeight = FontWeight.Bold)
                                    Text("Halts all commands, workflows, voice, wake-word, and overlay.", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                }
                                Switch(
                                    checked = s.emergencyDisableActive,
                                    onCheckedChange = onToggleEmergencyDisable,
                                    colors = SwitchDefaults.colors(checkedTrackColor = colors.danger)
                                )
                            }
                        }
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                JarvisLogoMark(size = 42.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text("JARVIS – Redesigned", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                    Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = colors.glassBorder)
                            Spacer(modifier = Modifier.height(8.dp))
                            InfoRow("Developer", "Shah Alam Laskar")
                            InfoRow("Contact", "shahalamlaskar.official@gmail.com")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalJarvisColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val colors = LocalJarvisColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary,
            fontWeight = FontWeight.Medium
        )
    }
}
