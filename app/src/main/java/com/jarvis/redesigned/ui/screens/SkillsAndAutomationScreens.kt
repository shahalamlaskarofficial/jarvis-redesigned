package com.jarvis.redesigned.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.jarvis.redesigned.core.skills.SkillPermissionScope
import com.jarvis.redesigned.data.local.entity.SkillEntity
import com.jarvis.redesigned.data.local.entity.WorkflowEntity
import com.jarvis.redesigned.ui.components.GlassActionPill
import com.jarvis.redesigned.ui.components.GlassCard
import com.jarvis.redesigned.ui.components.SectionHeader
import com.jarvis.redesigned.ui.components.StatusPill
import com.jarvis.redesigned.ui.theme.LocalJarvisColors
import com.jarvis.redesigned.ui.viewmodel.JarvisUiState

@Composable
fun SkillsMarketplaceScreen(
    state: JarvisUiState,
    onRunSkillCommand: (String) -> Unit,
    onInstallOrSaveSkill: (SkillEntity) -> Unit,
    onToggleSkill: (SkillEntity, Boolean) -> Unit,
    onDeleteSkill: (SkillEntity) -> Unit,
    onExportSkillsJson: () -> String,
    onImportSkillsJson: (String) -> Unit,
    onDismissBanner: () -> Unit
) {
    val colors = LocalJarvisColors.current
    val clipboard = LocalClipboardManager.current

    var showCreateDialog by remember { mutableStateOf(false) }
    var showImportExportDialog by remember { mutableStateOf(false) }

    val installedIds = remember(state.installedSkills) { state.installedSkills.map { it.id }.toSet() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        state.studioStatusBanner?.let { banner ->
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = colors.accent) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(banner, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, modifier = Modifier.weight(1f))
                        IconButton(onClick = onDismissBanner) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = colors.textSecondary)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "Installed Skills (${state.installedSkills.size})",
                    subtitle = "Strict manifest permission sandbox enforced"
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassActionPill(
                    label = "New Skill",
                    icon = Icons.Rounded.Add,
                    highlight = true,
                    onClick = { showCreateDialog = true }
                )
                GlassActionPill(
                    label = "Import / Export",
                    icon = Icons.Rounded.UploadFile,
                    onClick = { showImportExportDialog = true }
                )
            }
        }

        items(state.installedSkills, key = { it.id }) { skill ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = skill.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${skill.skillType} · v${skill.version} · ${skill.author}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent
                        )
                    }
                    Switch(
                        checked = skill.enabled,
                        onCheckedChange = { onToggleSkill(skill, it) }
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = skill.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Trigger: \"${skill.triggerPrefix}\" → ${skill.commandTemplate}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = "Permissions: ${skill.declaredPermissions} · ${if (skill.offlineCapable) "Offline" else "Online"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accentSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassActionPill(
                        label = "Run",
                        icon = Icons.Rounded.PlayArrow,
                        highlight = true,
                        onClick = {
                            val testInput = if (skill.commandTemplate.contains("{{arg}}")) {
                                "${skill.triggerPrefix} settings"
                            } else {
                                skill.triggerPrefix
                            }
                            onRunSkillCommand(testInput)
                        }
                    )
                    if (skill.skillType != "BUILT_IN") {
                        GlassActionPill(
                            label = "Uninstall",
                            icon = Icons.Rounded.Delete,
                            onClick = { onDeleteSkill(skill) }
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeader(
                title = "Community Marketplace Catalog",
                subtitle = "Verified manifest-scoped offline skills (zero unrestricted access)"
            )
        }

        items(state.marketplaceCatalog, key = { it.id }) { catalogSkill ->
            val alreadyInstalled = catalogSkill.id in installedIds
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = catalogSkill.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${catalogSkill.author} · v${catalogSkill.version} · Trigger: \"${catalogSkill.triggerPrefix}\"",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    if (alreadyInstalled) {
                        StatusPill(text = "INSTALLED", dotColor = colors.success)
                    } else {
                        Button(
                            onClick = { onInstallOrSaveSkill(catalogSkill) },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Install")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = catalogSkill.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Manifest Scope: ${catalogSkill.declaredPermissions}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateCustomSkillDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { skill ->
                onInstallOrSaveSkill(skill)
                showCreateDialog = false
            }
        )
    }

    if (showImportExportDialog) {
        JsonTransferDialog(
            title = "Skills Manifest JSON",
            exportedJson = onExportSkillsJson(),
            onCopy = { clipboard.setText(AnnotatedString(it)) },
            onImport = { raw ->
                onImportSkillsJson(raw)
                showImportExportDialog = false
            },
            onDismiss = { showImportExportDialog = false }
        )
    }
}

@Composable
private fun CreateCustomSkillDialog(
    onDismiss: () -> Unit,
    onSave: (SkillEntity) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var template by remember { mutableStateOf("set timer 10 minutes for Break") }
    val selectedScopes = remember { mutableStateListOf(SkillPermissionScope.CLOCK.name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Sandboxed Skill") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Skill Name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = trigger,
                    onValueChange = { trigger = it },
                    label = { Text("Trigger Prefix (e.g. break timer)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") }
                )
                OutlinedTextField(
                    value = template,
                    onValueChange = { template = it },
                    label = { Text("Command or say: message") }
                )
                Text(
                    text = "Declare Required Sandbox Scopes:",
                    style = MaterialTheme.typography.labelMedium
                )
                SkillPermissionScope.entries.forEach { scope ->
                    val checked = scope.name in selectedScopes
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                if (isChecked && !checked) selectedScopes.add(scope.name)
                                if (!isChecked) selectedScopes.remove(scope.name)
                            }
                        )
                        Text(scope.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val slug = name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_")
                    onSave(
                        SkillEntity(
                            id = "custom.${slug.ifEmpty { System.currentTimeMillis().toString() }}",
                            name = name.trim(),
                            version = "1.0.0",
                            author = "Custom User Skill",
                            description = description.trim().ifEmpty { "User-created sandboxed skill" },
                            triggerPrefix = trigger.trim(),
                            skillType = "CUSTOM",
                            offlineCapable = true,
                            declaredPermissions = selectedScopes.joinToString(",")
                                .ifEmpty { SkillPermissionScope.SPEAK_TEXT.name },
                            commandTemplate = template.trim(),
                            enabled = true
                        )
                    )
                },
                enabled = name.isNotBlank() && trigger.isNotBlank() && template.isNotBlank()
            ) {
                Text("Save Skill")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AutomationStudioScreen(
    state: JarvisUiState,
    onRunRoutine: (String) -> Unit,
    onSaveWorkflow: (Long, String, String, String, String, List<WorkflowStep>) -> Unit,
    onToggleWorkflow: (WorkflowEntity, Boolean) -> Unit,
    onDeleteWorkflow: (WorkflowEntity) -> Unit,
    onExportWorkflowsJson: () -> String,
    onImportWorkflowsJson: (String) -> Unit,
    onDismissBanner: () -> Unit
) {
    val colors = LocalJarvisColors.current
    val clipboard = LocalClipboardManager.current

    var editingWorkflow by remember { mutableStateOf<WorkflowEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showImportExportDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        state.studioStatusBanner?.let { banner ->
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = colors.accent) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(banner, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, modifier = Modifier.weight(1f))
                        IconButton(onClick = onDismissBanner) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = colors.textSecondary)
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Custom Command Studio (${state.workflows.size})",
                subtitle = "Voice & text triggers, conditions, multi-step chains, delays & confirmations"
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassActionPill(
                    label = "New Workflow",
                    icon = Icons.Rounded.Add,
                    highlight = true,
                    onClick = { showCreateDialog = true }
                )
                GlassActionPill(
                    label = "Import / Export",
                    icon = Icons.Rounded.UploadFile,
                    onClick = { showImportExportDialog = true }
                )
            }
        }

        items(state.workflows, key = { it.id }) { workflow ->
            val steps = remember(workflow.stepsJson) { WorkflowCodec.decodeSteps(workflow.stepsJson) }
            val condLabel = WorkflowCondition.entries
                .firstOrNull { it.code == workflow.conditionRule }?.label ?: workflow.conditionRule

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = workflow.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Trigger: \"${workflow.triggerPhrase}\" · ${workflow.triggerMode}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent
                        )
                    }
                    Switch(
                        checked = workflow.enabled,
                        onCheckedChange = { onToggleWorkflow(workflow, it) }
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Condition: $condLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accentSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))

                steps.forEachIndexed { idx, step ->
                    val badges = buildList {
                        if (step.delaySeconds > 0) add("wait ${step.delaySeconds}s")
                        if (step.requiresConfirmation) add("confirm")
                    }.joinToString(" · ")
                    Text(
                        text = "${idx + 1}. ${step.actionCommand}${if (badges.isNotEmpty()) " [$badges]" else ""}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassActionPill(
                        label = "Run",
                        icon = Icons.Rounded.PlayArrow,
                        highlight = true,
                        onClick = { onRunRoutine(workflow.triggerPhrase) }
                    )
                    GlassActionPill(
                        label = "Edit",
                        icon = Icons.Rounded.Edit,
                        onClick = { editingWorkflow = workflow }
                    )
                    GlassActionPill(
                        label = "Delete",
                        icon = Icons.Rounded.Delete,
                        onClick = { onDeleteWorkflow(workflow) }
                    )
                }
            }
        }
    }

    if (showCreateDialog || editingWorkflow != null) {
        WorkflowBuilderDialog(
            initial = editingWorkflow,
            onDismiss = {
                showCreateDialog = false
                editingWorkflow = null
            },
            onSave = { id, name, trigger, mode, condition, steps ->
                onSaveWorkflow(id, name, trigger, mode, condition, steps)
                showCreateDialog = false
                editingWorkflow = null
            }
        )
    }

    if (showImportExportDialog) {
        JsonTransferDialog(
            title = "Workflows Configuration JSON",
            exportedJson = onExportWorkflowsJson(),
            onCopy = { clipboard.setText(AnnotatedString(it)) },
            onImport = { raw ->
                onImportWorkflowsJson(raw)
                showImportExportDialog = false
            },
            onDismiss = { showImportExportDialog = false }
        )
    }
}

@Composable
private fun WorkflowBuilderDialog(
    initial: WorkflowEntity?,
    onDismiss: () -> Unit,
    onSave: (Long, String, String, String, String, List<WorkflowStep>) -> Unit
) {
    val colors = LocalJarvisColors.current
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var triggerPhrase by remember(initial) { mutableStateOf(initial?.triggerPhrase ?: "") }
    var triggerMode by remember(initial) { mutableStateOf(initial?.triggerMode ?: "BOTH") }
    var conditionCode by remember(initial) { mutableStateOf(initial?.conditionRule ?: WorkflowCondition.ALWAYS.code) }

    val steps = remember(initial) {
        mutableStateListOf<WorkflowStep>().apply {
            val existing = initial?.let { WorkflowCodec.decodeSteps(it.stepsJson) }.orEmpty()
            if (existing.isNotEmpty()) addAll(existing) else add(WorkflowStep("daily briefing", 0, false))
        }
    }

    var newStepCmd by remember { mutableStateOf("") }
    var newStepDelay by remember { mutableStateOf("0") }
    var newStepConfirm by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Build Custom Workflow" else "Edit Workflow") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Workflow Name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = triggerPhrase,
                    onValueChange = { triggerPhrase = it },
                    label = { Text("Voice/Text Trigger (e.g. good morning)") },
                    singleLine = true
                )

                Text("Trigger Mode", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("BOTH", "VOICE", "TEXT").forEach { mode ->
                        GlassActionPill(
                            label = mode,
                            icon = Icons.Rounded.CheckCircle,
                            highlight = triggerMode == mode,
                            onClick = { triggerMode = mode }
                        )
                    }
                }

                Text("Condition Rule", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(WorkflowCondition.entries) { cond ->
                        GlassActionPill(
                            label = cond.label,
                            icon = Icons.Rounded.CheckCircle,
                            highlight = conditionCode == cond.code,
                            onClick = { conditionCode = cond.code }
                        )
                    }
                }

                HorizontalDivider(color = colors.glassBorder)
                Text("Action Steps (${steps.size})", style = MaterialTheme.typography.labelMedium, color = colors.accent)

                steps.forEachIndexed { idx, step ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${idx + 1}. ${step.actionCommand}", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Delay: ${step.delaySeconds}s · Confirm: ${if (step.requiresConfirmation) "Yes" else "No"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                        IconButton(onClick = { steps.removeAt(idx) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove step", tint = colors.danger)
                        }
                    }
                }

                HorizontalDivider(color = colors.glassBorder)
                Text("Add Step", style = MaterialTheme.typography.labelMedium, color = colors.accentSecondary)
                OutlinedTextField(
                    value = newStepCmd,
                    onValueChange = { newStepCmd = it },
                    label = { Text("Command (e.g. open Spotify, study mode)") },
                    singleLine = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newStepDelay,
                        onValueChange = { newStepDelay = it.filter(Char::isDigit).take(2) },
                        label = { Text("Delay (s)") },
                        singleLine = true,
                        modifier = Modifier.width(96.dp)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = newStepConfirm, onCheckedChange = { newStepConfirm = it })
                        Text("Confirm", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (newStepCmd.isNotBlank()) {
                            steps.add(
                                WorkflowStep(
                                    actionCommand = newStepCmd.trim(),
                                    delaySeconds = (newStepDelay.toIntOrNull() ?: 0).coerceIn(0, 60),
                                    requiresConfirmation = newStepConfirm
                                )
                            )
                            newStepCmd = ""
                            newStepDelay = "0"
                            newStepConfirm = false
                        }
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Append Step")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial?.id ?: 0L,
                        name,
                        triggerPhrase,
                        triggerMode,
                        conditionCode,
                        steps.toList()
                    )
                },
                enabled = name.isNotBlank() && triggerPhrase.isNotBlank() && steps.isNotEmpty()
            ) {
                Text("Save Workflow")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun JsonTransferDialog(
    title: String,
    exportedJson: String,
    onCopy: (String) -> Unit,
    onImport: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var importText by remember { mutableStateOf("") }
    var copiedFlag by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onCopy(exportedJson)
                        copiedFlag = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (copiedFlag) "Copied Export JSON to Clipboard" else "Copy Current Export JSON")
                }
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    label = { Text("Paste JSON to Import") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(importText) },
                enabled = importText.isNotBlank()
            ) {
                Text("Import JSON")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
