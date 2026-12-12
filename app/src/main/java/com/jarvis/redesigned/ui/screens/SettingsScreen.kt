package com.jarvis.redesigned.ui.screens

import android.Manifest
import android.net.Uri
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Psychology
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.jarvis.redesigned.BuildConfig
import com.jarvis.redesigned.core.ai.InstalledLocalModel
import com.jarvis.redesigned.core.ai.ModelTransferState
import com.jarvis.redesigned.core.language.JarvisLanguage
import com.jarvis.redesigned.data.preferences.AccentPreset
import com.jarvis.redesigned.data.preferences.AnimationQuality
import com.jarvis.redesigned.data.preferences.AssistantMode
import com.jarvis.redesigned.data.preferences.AssistantPersonality
import com.jarvis.redesigned.data.preferences.CloudProviderType
import com.jarvis.redesigned.data.preferences.PreferredAiMode
import com.jarvis.redesigned.data.preferences.ThemeMode
import com.jarvis.redesigned.ui.components.GlassActionPill
import com.jarvis.redesigned.ui.components.GlassCard
import com.jarvis.redesigned.ui.components.SectionHeader
import com.jarvis.redesigned.ui.theme.LocalJarvisColors
import com.jarvis.redesigned.ui.viewmodel.JarvisUiState

@Composable
fun SettingsScreen(
    state: JarvisUiState,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectAccent: (AccentPreset) -> Unit,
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
    onToggleEmergencyDisable: (Boolean) -> Unit
) {
    val colors = LocalJarvisColors.current
    val s = state.settings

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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Personality, Modes & Daily Briefing",
                subtitle = "Customize JARVIS tone, context profiles, weather briefing & floating orb"
            )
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
                Text("Active Context Mode", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Floating Assistant Bubble",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Draggable quick-access J orb over other apps (requires Overlay permission).",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                    Switch(checked = state.overlayRunning, onCheckedChange = onToggleOverlay)
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = colors.glassBorder)
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = briefingCityInput,
                    onValueChange = { briefingCityInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Briefing City (Keyless Free Open-Meteo Weather)") },
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Schedule Daily Briefing Reminder",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary
                    )
                    Switch(checked = briefingScheduled, onCheckedChange = { briefingScheduled = it })
                }
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = { onSaveBriefingConfig(briefingCityInput, briefingScheduled) },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save Briefing Settings")
                }
            }
        }

        item {
            SectionHeader(
                title = "Voice & Multilingual Engine",
                subtitle = "English, Hindi, Assamese, Bengali & transparent wake-word"
            )
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Assistant Language", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Speak Replies Automatically (TTS)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Reads responses using matching locale or device fallback.",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                    Switch(checked = s.ttsAutoSpeak, onCheckedChange = onToggleTtsAutoSpeak)
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Foreground Wake-Word (\"Hey Jarvis\")",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Runs only with visible Android microphone notification.",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                    Switch(
                        checked = state.voiceState.wakeWordActive,
                        onCheckedChange = { enable ->
                            if (!enable || hasMicPerm) {
                                onToggleWakeWord(enable)
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    )
                }
            }
        }

        item {
            SectionHeader(
                title = "Layer B · On-Device Local AI (LiteRT)",
                subtitle = "100% offline inference using compatible .task / .bin models"
            )
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                InfoRow("Active Local Model", s.selectedLocalModel)
                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassActionPill(
                        label = "Import .task/.bin",
                        icon = Icons.Rounded.UploadFile,
                        highlight = true,
                        onClick = { modelPickerLauncher.launch(arrayOf("*/*")) }
                    )
                    GlassActionPill(
                        label = "Unload RAM",
                        icon = Icons.Rounded.Memory,
                        onClick = onUnloadLocalModel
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
                        Text(
                            text = "${ts.label} (${ts.progressPercent}%)",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { ts.progressPercent / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.accent
                        )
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
                    Text("Installed Local Models", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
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
                                OutlinedButton(
                                    onClick = { onSelectLocalModel(model) },
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Use")
                                }
                            }
                            IconButton(onClick = { onDeleteLocalModel(model) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete model", tint = colors.danger)
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Layer C · Free-First Routing & Cloud AI",
                subtitle = "No API keys are embedded in the APK. Cloud is 100% optional."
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enable Optional Cloud Provider",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Used only when online & consented. Automatically falls back if offline or rate-limited.",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                    Switch(checked = s.cloudEnabled, onCheckedChange = onToggleCloudEnabled)
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ask Consent Before Cloud Requests",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Non-free custom endpoints ALWAYS require explicit consent.",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                    Switch(checked = s.requireCloudConsent, onCheckedChange = onToggleRequireCloudConsent)
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Active Cloud Provider", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassActionPill(
                        label = "Gemini",
                        icon = if (s.cloudProviderType == CloudProviderType.GEMINI) Icons.Rounded.CheckCircle else Icons.Rounded.Tune,
                        highlight = s.cloudProviderType == CloudProviderType.GEMINI,
                        onClick = { onSelectCloudProviderType(CloudProviderType.GEMINI) }
                    )
                    GlassActionPill(
                        label = "OpenAI-Compatible",
                        icon = if (s.cloudProviderType == CloudProviderType.OPENAI_COMPATIBLE) Icons.Rounded.CheckCircle else Icons.Rounded.Tune,
                        highlight = s.cloudProviderType == CloudProviderType.OPENAI_COMPATIBLE,
                        onClick = { onSelectCloudProviderType(CloudProviderType.OPENAI_COMPATIBLE) }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                if (s.cloudProviderType == CloudProviderType.GEMINI) {
                    OutlinedTextField(
                        value = geminiKeyInput,
                        onValueChange = { geminiKeyInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Gemini API Key (User-Provided)") },
                        singleLine = true,
                        visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                                Icon(
                                    if (showGeminiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle key visibility"
                                )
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
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { onSaveGeminiCredentials(geminiKeyInput, geminiModelInput) },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Save Gemini Config")
                    }
                } else {
                    OutlinedTextField(
                        value = customNameInput,
                        onValueChange = { customNameInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Provider Name (e.g. Groq / OpenRouter / Ollama)") },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customUrlInput,
                        onValueChange = { customUrlInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Base URL (e.g. https://api.groq.com/openai/v1)") },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customModelInput,
                        onValueChange = { customModelInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Model ID (e.g. llama-3.1-8b-instant)") },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customKeyInput,
                        onValueChange = { customKeyInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("API Key (optional for local Ollama)") },
                        singleLine = true,
                        visualTransformation = if (showCustomKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showCustomKey = !showCustomKey }) {
                                Icon(
                                    if (showCustomKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle key visibility"
                                )
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Free-Tier Endpoint (No Charge)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                        Switch(checked = customFreeTier, onCheckedChange = { customFreeTier = it })
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onSaveCustomProvider(
                                customNameInput,
                                customUrlInput,
                                customKeyInput,
                                customModelInput,
                                customFreeTier
                            )
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Save Custom Provider")
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Interface & Holographic Core",
                subtitle = "Glassmorphism themes, accents, and adaptive frame budget"
            )
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Theme Surface", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ThemeMode.entries) { mode ->
                        GlassActionPill(
                            label = mode.name,
                            icon = if (s.themeMode == mode) Icons.Rounded.CheckCircle else Icons.Rounded.Tune,
                            highlight = s.themeMode == mode,
                            onClick = { onSelectTheme(mode) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text("Accent Spectrum", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AccentPreset.entries) { preset ->
                        GlassActionPill(
                            label = preset.name.replace("_", " "),
                            icon = if (s.accentPreset == preset) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome,
                            highlight = s.accentPreset == preset,
                            onClick = { onSelectAccent(preset) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text("Animation Quality", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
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
                title = "Autonomy & Emergency Control",
                subtitle = "Trusted defaults with instant safety override"
            )
        }

        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (s.emergencyDisableActive) colors.danger else colors.glassBorder
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Trusted Autonomy (Low-Risk)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Auto-run approved actions like apps, timers, and flashlight.",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                    Switch(checked = s.trustedAutonomyEnabled, onCheckedChange = onToggleTrustedAutonomy)
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = colors.glassBorder)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Emergency Assistant Disable",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.danger,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Immediately halts commands, workflows, voice, wake-word, and overlay.",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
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
                SectionHeader(title = "Build & Developer")
                Spacer(modifier = Modifier.height(8.dp))
                InfoRow("Application", "JARVIS – Redesigned")
                InfoRow("Version", BuildConfig.VERSION_NAME)
                InfoRow("Developer", "Shah Alam Laskar")
                InfoRow("Contact", "shahalamlaskar.official@gmail.com")
            }
        }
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
