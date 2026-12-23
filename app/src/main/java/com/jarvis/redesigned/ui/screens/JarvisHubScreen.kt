package com.jarvis.redesigned.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WbSunny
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jarvis.redesigned.core.automation.WorkflowCodec
import com.jarvis.redesigned.core.automation.WorkflowCondition
import com.jarvis.redesigned.core.automation.WorkflowStep
import com.jarvis.redesigned.core.docs.GeneratedFileInfo
import com.jarvis.redesigned.data.local.entity.MemoryEntity
import com.jarvis.redesigned.data.local.entity.SkillEntity
import com.jarvis.redesigned.data.local.entity.SmartDeviceEntity
import com.jarvis.redesigned.data.local.entity.TaskEntity
import com.jarvis.redesigned.data.local.entity.WorkflowEntity
import com.jarvis.redesigned.ui.components.BentoTile
import com.jarvis.redesigned.ui.components.GlassActionPill
import com.jarvis.redesigned.ui.components.GlassCard
import com.jarvis.redesigned.ui.components.JarvisSegmentedBar
import com.jarvis.redesigned.ui.components.SectionHeader
import com.jarvis.redesigned.ui.components.StatusPill
import com.jarvis.redesigned.ui.theme.LocalJarvisColors
import com.jarvis.redesigned.ui.viewmodel.JarvisUiState
import kotlinx.coroutines.launch

/**
 * Clean 3-Tab JARVIS Hub (Memory | Routines | Power Tools).
 * Replaces 6 separate fragmented screens with one calm, organized workspace.
 */
@Composable
fun JarvisHubScreen(
    state: JarvisUiState,
    onRunCommandAndReturn: (String) -> Unit,
    onMemorySearchChange: (String) -> Unit,
    onSaveMemory: (Long, String, String, String) -> Unit,
    onDeleteMemory: (MemoryEntity) -> Unit,
    onExportFullBackup: suspend () -> String,
    onImportFullBackup: (String) -> Unit,
    onPushCloudSync: () -> Unit,
    onPullCloudSync: () -> Unit,
    onSaveWorkflow: (Long, String, String, String, String, List<WorkflowStep>) -> Unit,
    onToggleWorkflow: (WorkflowEntity, Boolean) -> Unit,
    onDeleteWorkflow: (WorkflowEntity) -> Unit,
    onPlanGoal: (String) -> Unit,
    onAddReminder: (String, Long, String) -> Unit,
    onRunTaskWithRecovery: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    onInstallSkill: (SkillEntity) -> Unit,
    onToggleSkill: (SkillEntity, Boolean) -> Unit,
    onDeleteSkill: (SkillEntity) -> Unit,
    onAddSmartDevice: (String, String, String, String, String, String) -> Unit,
    onToggleSmartDevice: (SmartDeviceEntity, Boolean) -> Unit,
    onDeleteSmartDevice: (SmartDeviceEntity) -> Unit,
    onSaveGitHubConfig: (String, String) -> Unit,
    onLoadGitHubRepos: (String) -> Unit,
    onInspectRepoActions: (String) -> Unit,
    onRunApiTest: (String, String, String, String) -> Unit,
    onRunCodeReview: (String) -> Unit,
    onShowTerminalHelp: (String) -> Unit,
    onGeneratePdf: (String, String) -> Unit,
    onShareFile: (GeneratedFileInfo) -> Unit,
    onRunSpeedTest: () -> Unit
) {
    val colors = LocalJarvisColors.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var activePowerTool by rememberSaveable { mutableStateOf("") }

    var editingMemory by remember { mutableStateOf<MemoryEntity?>(null) }
    var showAddMemory by remember { mutableStateOf(false) }
    var showAddWorkflow by remember { mutableStateOf(false) }
    var showAddDevice by remember { mutableStateOf(false) }
    var backupImportText by remember { mutableStateOf("") }

    var goalInput by rememberSaveable { mutableStateOf("") }
    var remTitle by rememberSaveable { mutableStateOf("") }
    var remMins by rememberSaveable { mutableStateOf("15") }

    var ghUser by remember(state.settings.githubUsername) { mutableStateOf(state.settings.githubUsername) }
    var ghToken by remember { mutableStateOf("") }
    var apiUrl by rememberSaveable { mutableStateOf("https://api.github.com/zen") }
    var codeInput by rememberSaveable { mutableStateOf("") }
    var pdfTitle by rememberSaveable { mutableStateOf("JARVIS Report") }
    var pdfBody by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        JarvisSegmentedBar(
            tabs = listOf("Memory", "Routines", "Tools"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                // ==================== TAB 0: ENCRYPTED MEMORY & SYNC ====================
                0 -> {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            SectionHeader("Encrypted Memory Vault", "${state.memories.size} facts · AES-256 protected")
                            GlassActionPill("Add", Icons.Rounded.Add, highlight = true, onClick = { showAddMemory = true })
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = state.memorySearchQuery,
                            onValueChange = onMemorySearchChange,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Search what JARVIS knows about you...", color = colors.textMuted) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.accent) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }

                    if (state.memories.isEmpty()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("No memories saved yet. Speak naturally — e.g. \"My physics exam is next Monday\" — and JARVIS will save it automatically.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                            }
                        }
                    } else {
                        items(state.memories, key = { it.id }) { mem ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, padding = PaddingValues(13.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(mem.category.uppercase(), style = MaterialTheme.typography.labelMedium, color = colors.accent)
                                        Text(mem.key, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                        Text(mem.value, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                                    }
                                    IconButton(onClick = { editingMemory = mem }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = colors.accent) }
                                    IconButton(onClick = { onDeleteMemory(mem) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.danger) }
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader("Backup & Private Cloud Sync", "Export JSON or sync via Private GitHub Gist")
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassActionPill("Cloud Push", Icons.Rounded.CloudUpload, highlight = true, onClick = onPushCloudSync, modifier = Modifier.weight(1f))
                                GlassActionPill("Cloud Pull", Icons.Rounded.CloudDownload, onClick = onPullCloudSync, modifier = Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { scope.launch { clipboard.setText(AnnotatedString(onExportFullBackup())) } },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy Full Backup JSON")
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(value = backupImportText, onValueChange = { backupImportText = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Paste Backup JSON to Restore") }, maxLines = 3)
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(onClick = { if (backupImportText.isNotBlank()) { onImportFullBackup(backupImportText); backupImportText = "" } }, enabled = backupImportText.isNotBlank(), shape = RoundedCornerShape(10.dp)) {
                                Text("Restore Backup")
                            }
                            state.tools.syncStatusMessage?.let { msg ->
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(msg, style = MaterialTheme.typography.labelMedium, color = colors.accent)
                            }
                        }
                    }
                }

                // ==================== TAB 1: ROUTINES, TASKS & REMINDERS ====================
                1 -> {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            SectionHeader("Voice & Text Routines", "${state.workflows.size} custom automations")
                            GlassActionPill("New", Icons.Rounded.Add, highlight = true, onClick = { showAddWorkflow = true })
                        }
                    }
                    items(state.workflows, key = { it.id }) { wf ->
                        val steps = remember(wf.stepsJson) { WorkflowCodec.decodeSteps(wf.stepsJson) }
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, padding = PaddingValues(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(wf.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                    Text("Say: \"${wf.triggerPhrase}\" · ${steps.size} step(s)", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                                }
                                Switch(checked = wf.enabled, onCheckedChange = { onToggleWorkflow(wf, it) })
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassActionPill("Run", Icons.Rounded.PlayArrow, highlight = true, onClick = { onRunCommandAndReturn(wf.triggerPhrase) })
                                GlassActionPill("Delete", Icons.Rounded.Delete, onClick = { onDeleteWorkflow(wf) })
                            }
                        }
                    }

                    item {
                        SectionHeader("Goal Planner & Scheduled Reminders", "WorkManager background alerts + task recovery")
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = goalInput, onValueChange = { goalInput = it }, modifier = Modifier.weight(1f), label = { Text("Goal to auto-plan") }, singleLine = true)
                                Button(onClick = { if (goalInput.isNotBlank()) { onPlanGoal(goalInput); goalInput = "" } }, shape = RoundedCornerShape(10.dp)) { Text("Plan") }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = remTitle, onValueChange = { remTitle = it }, modifier = Modifier.weight(1f), label = { Text("Reminder") }, singleLine = true)
                                OutlinedTextField(value = remMins, onValueChange = { remMins = it.filter(Char::isDigit).take(4) }, modifier = Modifier.width(70.dp), label = { Text("Min") }, singleLine = true)
                                OutlinedButton(onClick = {
                                    if (remTitle.isNotBlank()) { onAddReminder(remTitle, remMins.toLongOrNull() ?: 15L, "HIGH"); remTitle = "" }
                                }, shape = RoundedCornerShape(10.dp)) { Text("Set") }
                            }
                        }
                    }

                    items(state.tools.tasks, key = { it.id }) { task ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, padding = PaddingValues(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("[${task.priority}] · ${task.status}", style = MaterialTheme.typography.labelMedium, color = if (task.status == "COMPLETED") colors.success else colors.accent)
                                    Text(task.title, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                }
                                IconButton(onClick = { onRunTaskWithRecovery(task) }) { Icon(Icons.Rounded.CheckCircle, contentDescription = "Done", tint = colors.success) }
                                IconButton(onClick = { onDeleteTask(task) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.danger) }
                            }
                        }
                    }
                }

                // ==================== TAB 2: ORGANIZED POWER TOOLS BENTO ====================
                2 -> {
                    item {
                        SectionHeader("Power Modules", "Tap any module to expand cleanly inline")
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                BentoTile("Daily Briefing", "Weather & agenda", Icons.Rounded.WbSunny, highlight = true, onClick = { onRunCommandAndReturn("daily briefing") }, modifier = Modifier.weight(1f))
                                BentoTile("Smart Home", "${state.tools.smartDevices.size} devices", Icons.Rounded.Home, highlight = activePowerTool == "HOME", onClick = { activePowerTool = if (activePowerTool == "HOME") "" else "HOME" }, modifier = Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                BentoTile("Dev Lab", "GitHub, API & Code", Icons.Rounded.Code, highlight = activePowerTool == "DEV", onClick = { activePowerTool = if (activePowerTool == "DEV") "" else "DEV" }, modifier = Modifier.weight(1f))
                                BentoTile("PDF & Docs", "${state.tools.generatedFiles.size} saved", Icons.Rounded.PictureAsPdf, highlight = activePowerTool == "PDF", onClick = { activePowerTool = if (activePowerTool == "PDF") "" else "PDF" }, modifier = Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                BentoTile("Skills Store", "${state.installedSkills.size} installed", Icons.Rounded.Download, highlight = activePowerTool == "SKILLS", onClick = { activePowerTool = if (activePowerTool == "SKILLS") "" else "SKILLS" }, modifier = Modifier.weight(1f))
                                BentoTile("Speed Test", state.tools.speedTestResult.status.take(18), Icons.Rounded.Speed, onClick = onRunSpeedTest, modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    // Expandable Smart Home Panel
                    if (activePowerTool == "HOME") {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    SectionHeader("Smart Home Devices")
                                    GlassActionPill("Add", Icons.Rounded.Add, highlight = true, onClick = { showAddDevice = true })
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                if (state.tools.smartDevices.isEmpty()) {
                                    Text("No smart devices yet. Add a Webhook or Home Assistant entity to control by tap or voice.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                                } else {
                                    state.tools.smartDevices.forEach { dev ->
                                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(dev.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                                Text("${dev.room} · ${dev.protocol}", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                            }
                                            Switch(checked = dev.isOn, onCheckedChange = { onToggleSmartDevice(dev, it) })
                                            IconButton(onClick = { onDeleteSmartDevice(dev) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.danger) }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Expandable Dev Lab Panel
                    if (activePowerTool == "DEV") {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                SectionHeader("GitHub, HTTP API Tester & Code Review")
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(value = ghUser, onValueChange = { ghUser = it }, modifier = Modifier.weight(1f), label = { Text("GitHub Username") }, singleLine = true)
                                    Button(onClick = { onSaveGitHubConfig(ghUser, ghToken); ghToken = ""; onLoadGitHubRepos(ghUser) }, shape = RoundedCornerShape(10.dp)) { Text("Repos") }
                                }
                                if (state.tools.githubRepos.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    state.tools.githubRepos.take(4).forEach { repo ->
                                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(repo.fullName, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, modifier = Modifier.weight(1f))
                                            GlassActionPill("CI", Icons.Rounded.PlayArrow, highlight = true, onClick = { onInspectRepoActions(repo.fullName) })
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                HorizontalDivider(color = colors.glassBorder)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(value = apiUrl, onValueChange = { apiUrl = it }, modifier = Modifier.weight(1f), label = { Text("HTTPS API URL") }, singleLine = true)
                                    Button(onClick = { onRunApiTest("GET", apiUrl, "Accept: application/json", "") }, shape = RoundedCornerShape(10.dp)) { Text("GET") }
                                }
                                state.tools.apiTestResponse?.let { r ->
                                    Spacer(modifier = Modifier.height(6.dp))
                                    StatusPill("HTTP ${r.statusCode} · ${r.latencyMs} ms", if (r.isSuccess) colors.success else colors.danger)
                                    Text(r.responseBody.take(400), style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(value = codeInput, onValueChange = { codeInput = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Paste code for offline review") }, maxLines = 4)
                                Spacer(modifier = Modifier.height(8.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item { GlassActionPill("Review", Icons.Rounded.BugReport, highlight = true, onClick = { onRunCodeReview(codeInput) }) }
                                    item { GlassActionPill("Git CLI", Icons.Rounded.Terminal, onClick = { onShowTerminalHelp("git") }) }
                                    item { GlassActionPill("Gradle", Icons.Rounded.Code, onClick = { onShowTerminalHelp("gradle") }) }
                                }
                                if (state.tools.devOutput.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(state.tools.devOutput, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                                }
                            }
                        }
                    }

                    // Expandable PDF Generator Panel
                    if (activePowerTool == "PDF") {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                SectionHeader("Offline Multi-Page PDF Generator")
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(value = pdfTitle, onValueChange = { pdfTitle = it }, modifier = Modifier.fillMaxWidth(), label = { Text("PDF Title") }, singleLine = true)
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(value = pdfBody, onValueChange = { pdfBody = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Content") }, minLines = 3, maxLines = 5)
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(onClick = { onGeneratePdf(pdfTitle, pdfBody) }, shape = RoundedCornerShape(10.dp)) { Text("Generate PDF") }
                                if (state.tools.generatedFiles.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    state.tools.generatedFiles.take(4).forEach { f ->
                                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("${f.fileName} (${f.sizeKb} KB)", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, modifier = Modifier.weight(1f))
                                            IconButton(onClick = { onShareFile(f) }) { Icon(Icons.Rounded.Share, contentDescription = "Share", tint = colors.accent) }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Expandable Skills Marketplace Panel
                    if (activePowerTool == "SKILLS") {
                        val installedIds = state.installedSkills.map { it.id }.toSet()
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                SectionHeader("Sandboxed Skills", "Manifest-restricted offline plugins")
                                Spacer(modifier = Modifier.height(8.dp))
                                state.installedSkills.forEach { sk ->
                                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sk.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                            Text("Trigger: \"${sk.triggerPrefix}\" · ${sk.declaredPermissions}", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                        }
                                        Switch(checked = sk.enabled, onCheckedChange = { onToggleSkill(sk, it) })
                                        if (sk.skillType != "BUILT_IN") {
                                            IconButton(onClick = { onDeleteSkill(sk) }) { Icon(Icons.Rounded.Delete, contentDescription = "Uninstall", tint = colors.danger) }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider(color = colors.glassBorder)
                                Spacer(modifier = Modifier.height(8.dp))
                                state.marketplaceCatalog.filterNot { it.id in installedIds }.forEach { cat ->
                                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cat.name, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                            Text(cat.description, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                        }
                                        OutlinedButton(onClick = { onInstallSkill(cat) }, shape = RoundedCornerShape(8.dp)) { Text("Install") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddMemory || editingMemory != null) {
        val cur = editingMemory
        var k by remember(cur) { mutableStateOf(cur?.key ?: "") }
        var v by remember(cur) { mutableStateOf(cur?.value ?: "") }
        var c by remember(cur) { mutableStateOf(cur?.category ?: "Personal") }
        AlertDialog(
            onDismissRequest = { showAddMemory = false; editingMemory = null },
            title = { Text(if (cur == null) "Store Encrypted Memory" else "Edit Memory") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = k, onValueChange = { k = it }, label = { Text("Key") }, singleLine = true)
                    OutlinedTextField(value = v, onValueChange = { v = it }, label = { Text("Value") })
                    OutlinedTextField(value = c, onValueChange = { c = it }, label = { Text("Category") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = { onSaveMemory(cur?.id ?: 0L, k, v, c); showAddMemory = false; editingMemory = null }, enabled = k.isNotBlank() && v.isNotBlank()) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddMemory = false; editingMemory = null }) { Text("Cancel") } }
        )
    }

    if (showAddWorkflow) {
        var name by remember { mutableStateOf("") }
        var trigger by remember { mutableStateOf("") }
        var step1 by remember { mutableStateOf("daily briefing") }
        var step2 by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddWorkflow = false },
            title = { Text("New Voice/Text Routine") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Routine Name") }, singleLine = true)
                    OutlinedTextField(value = trigger, onValueChange = { trigger = it }, label = { Text("Trigger Phrase") }, singleLine = true)
                    OutlinedTextField(value = step1, onValueChange = { step1 = it }, label = { Text("Step 1 Command") }, singleLine = true)
                    OutlinedTextField(value = step2, onValueChange = { step2 = it }, label = { Text("Optional Step 2 Command") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val steps = buildList {
                            if (step1.isNotBlank()) add(WorkflowStep(step1.trim()))
                            if (step2.isNotBlank()) add(WorkflowStep(step2.trim(), delaySeconds = 1))
                        }
                        onSaveWorkflow(0L, name, trigger, "BOTH", WorkflowCondition.ALWAYS.code, steps)
                        showAddWorkflow = false
                    },
                    enabled = name.isNotBlank() && trigger.isNotBlank() && step1.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddWorkflow = false }) { Text("Cancel") } }
        )
    }

    if (showAddDevice) {
        var name by remember { mutableStateOf("") }
        var room by remember { mutableStateOf("Bedroom") }
        var protocol by remember { mutableStateOf("WEBHOOK") }
        var target by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDevice = false },
            title = { Text("Add Smart Home Device") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Device Name (e.g. Bedroom Light)") }, singleLine = true)
                    OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Room") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlassActionPill("WEBHOOK", Icons.Rounded.Http, highlight = protocol == "WEBHOOK", onClick = { protocol = "WEBHOOK" })
                        GlassActionPill("HOME_ASSISTANT", Icons.Rounded.Home, highlight = protocol == "HOME_ASSISTANT", onClick = { protocol = "HOME_ASSISTANT" })
                    }
                    OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text(if (protocol == "HOME_ASSISTANT") "Entity ID" else "HTTPS Webhook URL") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = { onAddSmartDevice(name, room, "LIGHT", protocol, target, ""); showAddDevice = false }, enabled = name.isNotBlank() && target.isNotBlank()) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddDevice = false }) { Text("Cancel") } }
        )
    }
}
