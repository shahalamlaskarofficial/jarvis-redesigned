package com.jarvis.redesigned.ui.screens

import android.Manifest
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jarvis.redesigned.core.docs.GeneratedFileInfo
import com.jarvis.redesigned.data.local.entity.SmartDeviceEntity
import com.jarvis.redesigned.data.local.entity.TaskEntity
import com.jarvis.redesigned.ui.components.BentoTile
import com.jarvis.redesigned.ui.components.GlassActionPill
import com.jarvis.redesigned.ui.components.GlassCard
import com.jarvis.redesigned.ui.components.JarvisSegmentedBar
import com.jarvis.redesigned.ui.components.SectionHeader
import com.jarvis.redesigned.ui.components.StatusPill
import com.jarvis.redesigned.ui.theme.LocalJarvisColors
import com.jarvis.redesigned.ui.viewmodel.JarvisUiState

@Composable
fun ToolsHubScreen(
    state: JarvisUiState,
    onAnalyzeCameraBitmap: (Bitmap) -> Unit,
    onAnalyzeImageUri: (Uri) -> Unit,
    onAskVisualQuestion: (String) -> Unit,
    onExportOcrToPdf: () -> Unit,
    onToggleFaceConsent: (Boolean) -> Unit,
    onRunDeepResearch: (String) -> Unit,
    onRunWebsiteAnalysis: (String) -> Unit,
    onRunFactVerify: (String) -> Unit,
    onLoadNews: (String) -> Unit,
    onGeneratePdf: (String, String) -> Unit,
    onGenerateMarkdown: (String, String) -> Unit,
    onShareGeneratedFile: (GeneratedFileInfo) -> Unit,
    onSaveGitHubConfig: (String, String) -> Unit,
    onLoadGitHubRepos: (String) -> Unit,
    onInspectRepoActions: (String) -> Unit,
    onRunApiTest: (String, String, String, String) -> Unit,
    onRunCodeReview: (String) -> Unit,
    onShowTerminalHelp: (String) -> Unit,
    onPlanGoal: (String) -> Unit,
    onAddReminder: (String, Long, String) -> Unit,
    onRunTaskWithRecovery: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    onAddSmartDevice: (String, String, String, String, String, String) -> Unit,
    onToggleSmartDevice: (SmartDeviceEntity, Boolean) -> Unit,
    onDeleteSmartDevice: (SmartDeviceEntity) -> Unit,
    onSaveSmartHomeHub: (String, String) -> Unit,
    onRefreshPermissions: () -> Unit
) {
    val colors = LocalJarvisColors.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp -> if (bmp != null) onAnalyzeCameraBitmap(bmp) }
    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> onRefreshPermissions(); if (granted) cameraPreviewLauncher.launch(null) }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) onAnalyzeImageUri(uri) }
    val hasCameraPerm = state.permissions.firstOrNull { it.id == "CAMERA" }?.isGranted == true

    var vqaQuestion by rememberSaveable { mutableStateOf("What do you see and what is important here?") }
    var researchQuery by rememberSaveable { mutableStateOf("") }
    var docTitle by rememberSaveable { mutableStateOf("JARVIS Notes") }
    var docBody by rememberSaveable { mutableStateOf("") }

    var ghUser by remember(state.settings.githubUsername) { mutableStateOf(state.settings.githubUsername) }
    var ghToken by remember { mutableStateOf("") }
    var apiMethod by rememberSaveable { mutableStateOf("GET") }
    var apiUrl by rememberSaveable { mutableStateOf("https://api.github.com/zen") }
    var apiHeaders by rememberSaveable { mutableStateOf("Accept: application/json") }
    var apiBody by rememberSaveable { mutableStateOf("") }
    var codeSnippet by rememberSaveable { mutableStateOf("") }

    var goalInput by rememberSaveable { mutableStateOf("") }
    var reminderTitle by rememberSaveable { mutableStateOf("") }
    var reminderMins by rememberSaveable { mutableStateOf("15") }
    var showAddDeviceDialog by remember { mutableStateOf(false) }
    var haUrl by remember(state.settings.smartHomeBaseUrl) { mutableStateOf(state.settings.smartHomeBaseUrl) }
    var haToken by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(modifier = Modifier.height(6.dp))
        JarvisSegmentedBar(tabs = listOf("Vision", "Research", "Dev Lab", "Home"), selectedIndex = selectedTab, onSelect = { selectedTab = it })
        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (selectedTab) {
                0 -> {
                    item {
                        SectionHeader("Camera & Vision Intelligence", "On-device ML Kit OCR, Objects, Consent Faces & VQA")
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BentoTile("Camera Scan", "Live photo & OCR", Icons.Rounded.CameraAlt, highlight = true, onClick = {
                                if (hasCameraPerm) cameraPreviewLauncher.launch(null) else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                            }, modifier = Modifier.weight(1f))
                            BentoTile("Gallery / Shot", "Analyze screenshot", Icons.Rounded.PhotoLibrary, onClick = { galleryLauncher.launch("image/*") }, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Face Detection Consent", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                    Text("Runs 100% on-device via ML Kit when consented.", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                }
                                Switch(checked = state.settings.faceRecognitionConsent, onCheckedChange = onToggleFaceConsent)
                            }
                        }
                    }
                    state.tools.visionResult?.let { vr ->
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                SectionHeader("Vision Analysis", vr.sourceLabel)
                                Spacer(modifier = Modifier.height(8.dp))
                                vr.bitmapPreview?.let { bmp ->
                                    Image(bitmap = bmp.asImageBitmap(), contentDescription = "Preview", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(14.dp)))
                                    Spacer(modifier = Modifier.height(10.dp))
                                }
                                if (vr.objectLabels.isNotEmpty()) {
                                    Text("DETECTED OBJECTS", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                                    Text(vr.objectLabels.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                                Text("FACE ANALYSIS", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                                Text(vr.faceSummary, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("OCR TEXT RECOGNITION", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                                Text(vr.ocrText.ifBlank { "No text recognized in this image." }, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                                if (vr.ocrText.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    GlassActionPill("Save Scanned Text as PDF", Icons.Rounded.PictureAsPdf, highlight = true, onClick = onExportOcrToPdf)
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(color = colors.glassBorder)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Visual Question Answering (VQA)", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(value = vqaQuestion, onValueChange = { vqaQuestion = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Ask about this image") }, singleLine = true)
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(onClick = { onAskVisualQuestion(vqaQuestion) }, shape = RoundedCornerShape(10.dp)) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Ask Vision AI")
                                }
                                if (vr.vqaAnswer.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(vr.vqaAnswer, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                                }
                            }
                        }
                    }
                }
                1 -> {
                    item {
                        SectionHeader("Deep Research, Website & Fact Verify", "Keyless Wikipedia, DuckDuckGo, HTML Inspector & RSS News")
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(value = researchQuery, onValueChange = { researchQuery = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Topic, Claim, or HTTPS URL") }, singleLine = true)
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item { GlassActionPill("Research", Icons.Rounded.Search, highlight = true, onClick = { onRunDeepResearch(researchQuery) }) }
                                item { GlassActionPill("Website", Icons.Rounded.Public, onClick = { onRunWebsiteAnalysis(researchQuery) }) }
                                item { GlassActionPill("Verify", Icons.Rounded.FactCheck, onClick = { onRunFactVerify(researchQuery) }) }
                                item { GlassActionPill("Live News", Icons.Rounded.Newspaper, onClick = { onLoadNews(researchQuery.ifBlank { "technology" }) }) }
                            }
                            if (state.tools.researchOutput.isNotBlank()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(color = colors.glassBorder)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(state.tools.researchOutput, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                            }
                        }
                    }
                    if (state.tools.newsHeadlines.isNotEmpty()) {
                        item { SectionHeader("Live News Monitor") }
                        items(state.tools.newsHeadlines, key = { it.title }) { news ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, padding = PaddingValues(12.dp)) {
                                Text(news.source.uppercase(), style = MaterialTheme.typography.labelMedium, color = colors.accent)
                                Text(news.title, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                            }
                        }
                    }
                    item {
                        SectionHeader("Document & PDF Generator", "Creates multi-page PDFs & Markdown files offline")
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(value = docTitle, onValueChange = { docTitle = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Document Title") }, singleLine = true)
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(value = docBody, onValueChange = { docBody = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Content (empty uses Research Output)") }, minLines = 3, maxLines = 6)
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    Button(onClick = { onGeneratePdf(docTitle, docBody.ifBlank { state.tools.researchOutput }) }, shape = RoundedCornerShape(10.dp)) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Export PDF")
                                    }
                                }
                                item {
                                    OutlinedButton(onClick = { onGenerateMarkdown(docTitle, docBody.ifBlank { state.tools.researchOutput }) }, shape = RoundedCornerShape(10.dp)) {
                                        Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Save .MD")
                                    }
                                }
                            }
                        }
                    }
                    if (state.tools.generatedFiles.isNotEmpty()) {
                        item { SectionHeader("Generated Files (${state.tools.generatedFiles.size})") }
                        items(state.tools.generatedFiles.take(6), key = { it.absolutePath }) { file ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, padding = PaddingValues(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(file.fileName, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                        Text("${file.sizeKb} KB · ${file.mimeType}", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                    }
                                    IconButton(onClick = { onShareGeneratedFile(file) }) { Icon(Icons.Rounded.Share, contentDescription = "Share", tint = colors.accent) }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        SectionHeader("GitHub Repository & CI Manager", "Inspect repos & GitHub Actions directly from Android")
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(value = ghUser, onValueChange = { ghUser = it }, modifier = Modifier.fillMaxWidth(), label = { Text("GitHub Username") }, singleLine = true)
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(value = ghToken, onValueChange = { ghToken = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Optional GitHub PAT (Encrypted via Keystore)") }, singleLine = true)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onSaveGitHubConfig(ghUser, ghToken); ghToken = ""; onLoadGitHubRepos(ghUser) }, shape = RoundedCornerShape(10.dp)) { Text("Sync Repos") }
                                OutlinedButton(onClick = { onLoadGitHubRepos(ghUser) }, shape = RoundedCornerShape(10.dp)) { Text("Refresh") }
                            }
                        }
                    }
                    if (state.tools.githubRepos.isNotEmpty()) {
                        items(state.tools.githubRepos.take(6), key = { it.fullName }) { repo ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, padding = PaddingValues(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(repo.fullName, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                        Text("${repo.language} · ★${repo.stars} · ${repo.defaultBranch}", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                                        Text(repo.description, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                                    }
                                    GlassActionPill("CI", Icons.Rounded.PlayArrow, highlight = true, onClick = { onInspectRepoActions(repo.fullName) })
                                }
                            }
                        }
                    }
                    item {
                        SectionHeader("Live HTTP API Tester", "Test REST endpoints with status, latency & JSON viewer")
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf("GET", "POST", "PUT", "DELETE")) { m ->
                                    GlassActionPill(m, Icons.Rounded.Http, highlight = apiMethod == m, onClick = { apiMethod = m })
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(value = apiUrl, onValueChange = { apiUrl = it }, modifier = Modifier.fillMaxWidth(), label = { Text("HTTPS Endpoint URL") }, singleLine = true)
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(value = apiHeaders, onValueChange = { apiHeaders = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Headers (Key: Value)") }, maxLines = 3)
                            if (apiMethod != "GET") {
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(value = apiBody, onValueChange = { apiBody = it }, modifier = Modifier.fillMaxWidth(), label = { Text("JSON Body") }, minLines = 2, maxLines = 5)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(onClick = { onRunApiTest(apiMethod, apiUrl, apiHeaders, apiBody) }, shape = RoundedCornerShape(10.dp)) { Text("Send $apiMethod Request") }
                            state.tools.apiTestResponse?.let { r ->
                                Spacer(modifier = Modifier.height(10.dp))
                                StatusPill("HTTP ${r.statusCode} · ${r.latencyMs} ms", if (r.isSuccess) colors.success else colors.danger)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(r.responseBody.take(1200), style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                            }
                        }
                    }
                    item {
                        SectionHeader("Static Code Reviewer & Terminal Assistant", "Offline audit & Android/Git/Termux CLI reference")
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(value = codeSnippet, onValueChange = { codeSnippet = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Paste Kotlin / Python / JS code to review") }, minLines = 3, maxLines = 6)
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item { GlassActionPill("Review Code", Icons.Rounded.BugReport, highlight = true, onClick = { onRunCodeReview(codeSnippet) }) }
                                item { GlassActionPill("Git CLI", Icons.Rounded.Terminal, onClick = { onShowTerminalHelp("git") }) }
                                item { GlassActionPill("Gradle", Icons.Rounded.Code, onClick = { onShowTerminalHelp("gradle") }) }
                                item { GlassActionPill("Termux", Icons.Rounded.Terminal, onClick = { onShowTerminalHelp("termux") }) }
                            }
                            if (state.tools.devOutput.isNotBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                HorizontalDivider(color = colors.glassBorder)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(state.tools.devOutput, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                            }
                        }
                    }
                }
                3 -> {
                    item {
                        SectionHeader("Autonomous Goal Planner & Reminders", "Prioritized multi-step tasks, WorkManager alerts & auto-recovery")
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(value = goalInput, onValueChange = { goalInput = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Multi-step goal (e.g. Prepare Physics exam)") }, singleLine = true)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { if (goalInput.isNotBlank()) { onPlanGoal(goalInput); goalInput = "" } }, shape = RoundedCornerShape(10.dp)) { Text("Auto-Plan Goal") }
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = colors.glassBorder)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = reminderTitle, onValueChange = { reminderTitle = it }, modifier = Modifier.weight(1f), label = { Text("Reminder") }, singleLine = true)
                                OutlinedTextField(value = reminderMins, onValueChange = { reminderMins = it.filter(Char::isDigit).take(4) }, modifier = Modifier.width(78.dp), label = { Text("Min") }, singleLine = true)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(onClick = {
                                val mins = reminderMins.toLongOrNull() ?: 15L
                                if (reminderTitle.isNotBlank()) { onAddReminder(reminderTitle, mins, "HIGH"); reminderTitle = "" }
                            }, shape = RoundedCornerShape(10.dp)) { Text("Schedule Reminder") }
                        }
                    }
                    if (state.tools.tasks.isNotEmpty()) {
                        items(state.tools.tasks, key = { it.id }) { task ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, padding = PaddingValues(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("[${task.priority}] · ${task.status}", style = MaterialTheme.typography.labelMedium, color = if (task.status == "COMPLETED" || task.status == "RECOVERED") colors.success else colors.accent)
                                        Text(task.title, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                        if (task.details.isNotBlank()) Text(task.details, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                    }
                                    IconButton(onClick = { onRunTaskWithRecovery(task) }) { Icon(Icons.Rounded.CheckCircle, contentDescription = "Execute", tint = colors.success) }
                                    IconButton(onClick = { onDeleteTask(task) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.danger) }
                                }
                            }
                        }
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            SectionHeader("Smart Home Control", "Home Assistant REST & HTTPS Webhooks")
                            GlassActionPill("Add Device", Icons.Rounded.Add, highlight = true, onClick = { showAddDeviceDialog = true })
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(value = haUrl, onValueChange = { haUrl = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Home Assistant URL (Optional)") }, singleLine = true)
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(value = haToken, onValueChange = { haToken = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Long-Lived Access Token (Encrypted)") }, singleLine = true)
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(onClick = { onSaveSmartHomeHub(haUrl, haToken); haToken = "" }, shape = RoundedCornerShape(10.dp)) { Text("Save Hub Config") }
                        }
                    }
                    if (state.tools.smartDevices.isEmpty()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("No smart home devices added yet. Tap Add Device to connect lights, fans, plugs, or scenes—then control them by voice (\"turn on bedroom light\").", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                            }
                        }
                    } else {
                        items(state.tools.smartDevices, key = { it.id }) { dev ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, padding = PaddingValues(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Home, contentDescription = null, tint = if (dev.isOn) colors.accent else colors.textSecondary)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(dev.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                        Text("${dev.room} · ${dev.deviceType} · ${dev.protocol}", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                    }
                                    Switch(checked = dev.isOn, onCheckedChange = { onToggleSmartDevice(dev, it) })
                                    IconButton(onClick = { onDeleteSmartDevice(dev) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.danger) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDeviceDialog) {
        var name by remember { mutableStateOf("") }
        var room by remember { mutableStateOf("Bedroom") }
        var type by remember { mutableStateOf("LIGHT") }
        var protocol by remember { mutableStateOf("WEBHOOK") }
        var onUrl by remember { mutableStateOf("") }
        var offUrl by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDeviceDialog = false },
            title = { Text("Add Smart Home Device") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Device Name (e.g. Bedroom Light)") }, singleLine = true)
                    OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Room") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlassActionPill("WEBHOOK", Icons.Rounded.Http, highlight = protocol == "WEBHOOK", onClick = { protocol = "WEBHOOK" })
                        GlassActionPill("HOME_ASSISTANT", Icons.Rounded.Home, highlight = protocol == "HOME_ASSISTANT", onClick = { protocol = "HOME_ASSISTANT" })
                    }
                    OutlinedTextField(value = onUrl, onValueChange = { onUrl = it }, label = { Text(if (protocol == "HOME_ASSISTANT") "Entity ID (light.bedroom)" else "HTTPS Turn-ON Webhook URL") }, singleLine = true)
                    if (protocol == "WEBHOOK") OutlinedTextField(value = offUrl, onValueChange = { offUrl = it }, label = { Text("Optional Turn-OFF URL") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = { onAddSmartDevice(name, room, type, protocol, onUrl, offUrl); showAddDeviceDialog = false }, enabled = name.isNotBlank() && onUrl.isNotBlank()) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddDeviceDialog = false }) { Text("Cancel") } }
        )
    }
}
