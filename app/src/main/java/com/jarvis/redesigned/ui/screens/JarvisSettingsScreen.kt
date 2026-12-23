package com.jarvis.redesigned.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import java.util.Locale

/**
 * Clean 3-Tab Settings Center (Brain | Voice & Look | System).
 */
@Composable
fun JarvisSettingsScreen(
    state: JarvisUiState,
    onSelectAiMode: (PreferredAiMode) -> Unit,
    onToggleCloudEnabled: (Boolean) -> Unit,
    onSelectCloudProviderType: (CloudProviderType) -> Unit,
    onSaveGeminiCredentials: (String, String) -> Unit,
    onSaveCustomProvider: (String, String, String, String, Boolean) -> Unit,
    onTestCloudConnection: () -> Unit,
    onImportLocalModel: (Uri) -> Unit,
    onDownloadLocalModel: (String) -> Unit,
    onSelectLocalModel: (InstalledLocalModel) -> Unit,
    onDeleteLocalModel: (InstalledLocalModel) -> Unit,
    onUnloadLocalModel: () -> Unit,
    onPlayJarvisIntro: () -> Unit,
    onUpdateVoiceCalibration: (Float, Float) -> Unit,
    onSelectVoiceByName: (String) -> Unit,
    onToggleTtsAutoSpeak: (Boolean) -> Unit,
    onToggleContinuousConv: (Boolean) -> Unit,
    onSaveCustomWakeWord: (String) -> Unit,
    onToggleHudSfx: (Boolean) -> Unit,
    onToggleBootGreeting: (Boolean) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSelectPersonality: (AssistantPersonality) -> Unit,
    onSelectMode: (AssistantMode) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectAccent: (AccentPreset) -> Unit,
    onSaveCustomAccentHex: (String) -> Unit,
    onSelectAnimQuality: (AnimationQuality) -> Unit,
    onOpenPermission: (String) -> Unit,
    onRefreshPermissions: () -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onTogglePersistentNotif: (Boolean) -> Unit,
    onToggleFaceConsent: (Boolean) -> Unit,
    onWipeEncryptedVault: () -> Unit,
    onToggleEmergencyDisable: (Boolean) -> Unit
) {
    val colors = LocalJarvisColors.current
    val s = state.settings
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    var geminiKey by remember(s.geminiApiKey) { mutableStateOf(s.geminiApiKey) }
    var geminiModel by remember(s.selectedCloudModel) { mutableStateOf(s.selectedCloudModel) }
    var showGeminiKey by rememberSaveable { mutableStateOf(false) }

    var customName by remember(s.customProviderName) { mutableStateOf(s.customProviderName) }
    var customUrl by remember(s.customBaseUrl) { mutableStateOf(s.customBaseUrl) }
    var customKey by remember(s.customApiKey) { mutableStateOf(s.customApiKey) }
    var customModel by remember(s.customModelId) { mutableStateOf(s.customModelId) }
    var customFree by remember(s.customProviderFreeTier) { mutableStateOf(s.customProviderFreeTier) }

    var modelUrl by rememberSaveable { mutableStateOf("") }
    var wakeWordInput by remember(s.customWakeWord) { mutableStateOf(s.customWakeWord) }
    var pitchSlider by remember(s.voicePitch) { mutableFloatStateOf(s.voicePitch) }
    var rateSlider by remember(s.voiceRate) { mutableFloatStateOf(s.voiceRate) }

    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onImportLocalModel(uri) }
    val runtimePermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onRefreshPermissions() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        JarvisSegmentedBar(
            tabs = listOf("Brain", "Voice & Look", "System"),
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
                // ==================== TAB 0: AI BRAIN (OFFLINE + LOCAL LLM + FREE CLOUD) ====================
                0 -> {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            SectionHeader("3-Layer Free-First Intelligence", "Offline Multi-Action Brain → Local LLM → Free Cloud Function Calling")
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(PreferredAiMode.entries) { mode ->
                                    GlassActionPill(mode.name.replace("_", " "), if (s.preferredAiMode == mode) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome, highlight = s.preferredAiMode == mode, onClick = { onSelectAiMode(mode) })
                                }
                            }
                        }
                    }

                    // Free Cloud AI with Native Function Calling
                    item {
                        SectionHeader("Cloud Brain (Free Tier · Function Calling)", "Gemini 3.8 Flash / 3.5 Flash-Lite / Groq · Encrypted via Android Keystore")
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            SwitchRow("Enable Cloud Function Calling", "Executes real phone actions from natural speech.", s.cloudEnabled, onToggleCloudEnabled)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassActionPill("Gemini 3.8", if (s.cloudProviderType == CloudProviderType.GEMINI) Icons.Rounded.CheckCircle else Icons.Rounded.Tune, highlight = s.cloudProviderType == CloudProviderType.GEMINI, onClick = { onSelectCloudProviderType(CloudProviderType.GEMINI) }, modifier = Modifier.weight(1f))
                                GlassActionPill("OpenAI-Compat", if (s.cloudProviderType == CloudProviderType.OPENAI_COMPATIBLE) Icons.Rounded.CheckCircle else Icons.Rounded.Tune, highlight = s.cloudProviderType == CloudProviderType.OPENAI_COMPATIBLE, onClick = { onSelectCloudProviderType(CloudProviderType.OPENAI_COMPATIBLE) }, modifier = Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            if (s.cloudProviderType == CloudProviderType.GEMINI) {
                                OutlinedTextField(
                                    value = geminiKey, onValueChange = { geminiKey = it }, modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Free Gemini API Key (aistudio.google.com)") }, singleLine = true,
                                    visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = { IconButton(onClick = { showGeminiKey = !showGeminiKey }) { Icon(if (showGeminiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle") } }
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(value = geminiModel, onValueChange = { geminiModel = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Model (gemini-3.8-flash)") }, singleLine = true)
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onSaveGeminiCredentials(geminiKey, geminiModel) }, shape = RoundedCornerShape(10.dp)) { Text("Encrypt & Activate") }
                                    OutlinedButton(onClick = onTestCloudConnection, shape = RoundedCornerShape(10.dp)) { Text("Test Brain") }
                                }
                            } else {
                                OutlinedTextField(value = customName, onValueChange = { customName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Provider Name (Groq / OpenRouter / Ollama)") }, singleLine = true)
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(value = customUrl, onValueChange = { customUrl = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Base URL") }, singleLine = true)
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(value = customModel, onValueChange = { customModel = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Model ID") }, singleLine = true)
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(value = customKey, onValueChange = { customKey = it }, modifier = Modifier.fillMaxWidth(), label = { Text("API Key (Encrypted)") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                                Spacer(modifier = Modifier.height(6.dp))
                                SwitchRow("Free-Tier Endpoint", "No charges expected.", customFree) { customFree = it }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onSaveCustomProvider(customName, customUrl, customKey, customModel, customFree) }, shape = RoundedCornerShape(10.dp)) { Text("Save") }
                                    OutlinedButton(onClick = onTestCloudConnection, shape = RoundedCornerShape(10.dp)) { Text("Test") }
                                }
                            }
                            state.cloudTestStatus?.let { st ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(st, style = MaterialTheme.typography.labelMedium, color = if (st.startsWith("Connected") || st.contains("encrypted")) colors.success else colors.warning)
                            }
                        }
                    }

                    // Offline On-Device LLM (.task / .bin)
                    item {
                        SectionHeader("On-Device Offline LLM (Zero Internet)", "Import a quantized Gemma / Qwen .task or .bin model for offline chat + device control")
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            InfoRow("Active Local Model", s.selectedLocalModel)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassActionPill("Import .task/.bin", Icons.Rounded.UploadFile, highlight = true, onClick = { modelPicker.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f))
                                GlassActionPill("Unload RAM", Icons.Rounded.Memory, onClick = onUnloadLocalModel, modifier = Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(value = modelUrl, onValueChange = { modelUrl = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Direct HTTPS Model URL") }, singleLine = true)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { if (modelUrl.isNotBlank()) { onDownloadLocalModel(modelUrl); modelUrl = "" } }, enabled = modelUrl.startsWith("https://"), shape = RoundedCornerShape(10.dp)) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Download Local Model")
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
                                state.installedLocalModels.forEach { m ->
                                    val sel = m.filePath == s.selectedLocalModelPath
                                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(m.name, style = MaterialTheme.typography.bodyMedium, color = if (sel) colors.accent else colors.textPrimary)
                                            Text("${m.sizeMb} MB", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                        }
                                        if (!sel) OutlinedButton(onClick = { onSelectLocalModel(m) }) { Text("Use") }
                                        IconButton(onClick = { onDeleteLocalModel(m) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.danger) }
                                    }
                                }
                            }
                        }
                    }
                }

                // ==================== TAB 1: BRITISH JARVIS VOICE & CUSTOM COLOR STUDIO ====================
                1 -> {
                    item {
                        SectionHeader("J.A.R.V.I.S. British Voice Studio", "Calibrated British male cadence + HUD acoustics")
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            InfoRow("Active Voice", state.voiceState.activeVoiceLabel)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = onPlayJarvisIntro, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Test JARVIS British Intro")
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Voice Pitch (${String.format(Locale.ROOT, "%.2f", pitchSlider)}) — Lower is deeper", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                            Slider(
                                value = pitchSlider,
                                onValueChange = { pitchSlider = it },
                                onValueChangeFinished = { onUpdateVoiceCalibration(pitchSlider, rateSlider) },
                                valueRange = 0.70f..1.20f,
                                colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
                            )

                            Text("Speech Pace (${String.format(Locale.ROOT, "%.2f", rateSlider)}) — 0.94 is composed", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                            Slider(
                                value = rateSlider,
                                onValueChange = { rateSlider = it },
                                onValueChangeFinished = { onUpdateVoiceCalibration(pitchSlider, rateSlider) },
                                valueRange = 0.75f..1.30f,
                                colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
                            )

                            if (state.voiceState.availableVoices.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Installed Offline/Neural Voices", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                                Spacer(modifier = Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(state.voiceState.availableVoices, key = { it.internalName }) { vp ->
                                        GlassActionPill(vp.displayName, Icons.Rounded.RecordVoiceOver, highlight = s.selectedVoiceName == vp.internalName, onClick = { onSelectVoiceByName(vp.internalName) })
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = colors.glassBorder)
                            Spacer(modifier = Modifier.height(10.dp))
                            SwitchRow("Auto-Speak Replies", "Speaks responses cleanly with instant barge-in.", s.ttsAutoSpeak, onToggleTtsAutoSpeak)
                            Spacer(modifier = Modifier.height(6.dp))
                            SwitchRow("Continuous Hands-Free Loop", "Listens again automatically after JARVIS finishes speaking.", s.continuousConversation, onToggleContinuousConv)
                            Spacer(modifier = Modifier.height(6.dp))
                            SwitchRow("Stark HUD Sound Chimes", "Subtle synthesized acoustic tones on boot, listen & actions.", s.hudSoundEffectsEnabled, onToggleHudSfx)
                            Spacer(modifier = Modifier.height(6.dp))
                            SwitchRow("Boot Greeting", "Spoken \"Systems are now fully operational\" on launch.", s.bootGreetingEnabled, onToggleBootGreeting)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = wakeWordInput, onValueChange = { wakeWordInput = it }, modifier = Modifier.weight(1f), label = { Text("Wake Word") }, singleLine = true)
                                Button(onClick = { onSaveCustomWakeWord(wakeWordInput) }, shape = RoundedCornerShape(10.dp)) { Text("Set") }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(JarvisLanguage.entries) { lang -> GlassActionPill(lang.displayName, Icons.Rounded.Language, highlight = s.languageCode == lang.code, onClick = { onSelectLanguage(lang.code) }) }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AssistantPersonality.entries) { p -> GlassActionPill(p.displayName, Icons.Rounded.Psychology, highlight = s.personality == p, onClick = { onSelectPersonality(p) }) }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AssistantMode.entries) { m -> GlassActionPill(m.displayName, Icons.Rounded.Tune, highlight = s.assistantMode == m, onClick = { onSelectMode(m) }) }
                            }
                        }
                    }

                    // Theme & Custom Color Studio
                    item {
                        SectionHeader("Theme & Custom Color Studio", "Matte Carbon, Obsidian, Alabaster + any custom Hex/HSL color")
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeMode.entries.forEach { mode ->
                                    GlassActionPill(mode.label, if (s.themeMode == mode) Icons.Rounded.CheckCircle else Icons.Rounded.Tune, highlight = s.themeMode == mode, onClick = { onSelectTheme(mode) }, modifier = Modifier.weight(1f))
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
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
                                        Text(preset.displayName, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AnimationQuality.entries) { q -> GlassActionPill(q.name.replace("_", " "), Icons.Rounded.Tune, highlight = s.animationQuality == q, onClick = { onSelectAnimQuality(q) }) }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = colors.glassBorder)
                            Spacer(modifier = Modifier.height(12.dp))
                            CustomColorStudio(currentHex = s.activeAccentHex, onApplyHex = onSaveCustomAccentHex)
                        }
                    }
                }

                // ==================== TAB 2: SYSTEM HEALTH, PERMISSIONS & SECURITY ====================
                2 -> {
                    item {
                        val t = state.telemetry
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            SectionHeader("Live Hardware Telemetry", t.deviceModel)
                            Spacer(modifier = Modifier.height(8.dp))
                            InfoRow("Battery & Thermal", "${t.batteryPercent}% · ${String.format(Locale.ROOT, "%.1f", t.batteryTempC)}°C")
                            InfoRow("RAM Free", "${t.availableRamMb} MB / ${t.totalRamMb} MB")
                            InfoRow("Storage Free", "${String.format(Locale.ROOT, "%.1f", t.freeStorageGb)} GB / ${String.format(Locale.ROOT, "%.1f", t.totalStorageGb)} GB")
                            InfoRow("Performance Tier", "${t.performanceTier.displayName} (${t.cpuCores} cores)")
                        }
                    }

                    item { SectionHeader("Android Permissions", "Grant only what you want JARVIS to control") }
                    items(state.permissions, key = { it.id }) { perm ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, padding = PaddingValues(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (perm.isGranted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning, contentDescription = null, tint = if (perm.isGranted) colors.success else colors.warning)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(perm.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                    Text(perm.description, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                }
                                if (!perm.isGranted) {
                                    Button(onClick = {
                                        when {
                                            perm.id == "RECORD_AUDIO" -> runtimePermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            perm.id == "CAMERA" -> runtimePermLauncher.launch(Manifest.permission.CAMERA)
                                            perm.id == "READ_CONTACTS" -> runtimePermLauncher.launch(Manifest.permission.READ_CONTACTS)
                                            perm.id == "BLUETOOTH_CONNECT" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> runtimePermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                            perm.id == "NOTIFICATIONS" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> runtimePermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            else -> onOpenPermission(perm.id)
                                        }
                                    }, shape = RoundedCornerShape(10.dp)) { Text("Grant") }
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader("Security Vault & Emergency Control")
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = if (s.emergencyDisableActive) colors.danger else null) {
                            InfoRow("Encryption", if (s.keystoreEncrypted) "Android Keystore AES-256-GCM" else "Unavailable")
                            Spacer(modifier = Modifier.height(8.dp))
                            SwitchRow("Biometric Guard", "Fingerprint / Face / PIN for sensitive operations.", s.biometricLockEnabled, onToggleBiometricLock)
                            Spacer(modifier = Modifier.height(6.dp))
                            SwitchRow("Face Detection Consent", "On-device ML Kit face analysis in camera scans.", s.faceRecognitionConsent, onToggleFaceConsent)
                            Spacer(modifier = Modifier.height(6.dp))
                            SwitchRow("Lock-Screen Notification", "Persistent quick actions in notification shade.", s.persistentNotificationEnabled, onTogglePersistentNotif)
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(onClick = onWipeEncryptedVault, shape = RoundedCornerShape(10.dp)) {
                                Icon(Icons.Rounded.Shield, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Wipe Encrypted API Keys")
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { onToggleEmergencyDisable(!s.emergencyDisableActive) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = if (s.emergencyDisableActive) colors.success else colors.danger),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (s.emergencyDisableActive) "Resume JARVIS Systems" else "Emergency Lockdown")
                            }
                        }
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                JarvisLogoMark(size = 38.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text("JARVIS – Redesigned", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                    Text("v${BuildConfig.VERSION_NAME} · True Iron Man Core", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                                }
                            }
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
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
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
