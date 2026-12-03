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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jarvis.redesigned.ui.components.GlassActionPill
import com.jarvis.redesigned.ui.components.GlassCard
import com.jarvis.redesigned.ui.components.SectionHeader
import com.jarvis.redesigned.ui.components.StatusPill
import com.jarvis.redesigned.ui.theme.LocalJarvisColors

private data class BuiltInSkillSpec(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val permissionNote: String,
    val sampleCommand: String
)

private val phase1NativeSkills = listOf(
    BuiltInSkillSpec(
        id = "core.app_launcher",
        name = "App Launcher",
        version = "v1.0 · Offline",
        description = "Resolves installed Android launcher packages using scoped intent queries.",
        permissionNote = "Standard LAUNCHER query",
        sampleCommand = "open settings"
    ),
    BuiltInSkillSpec(
        id = "core.torch",
        name = "Flashlight Controller",
        version = "v1.0 · Offline",
        description = "Controls rear Camera2 LED torch hardware directly.",
        permissionNote = "No runtime permission needed",
        sampleCommand = "flashlight"
    ),
    BuiltInSkillSpec(
        id = "core.audio",
        name = "Audio Stream Manager",
        version = "v1.0 · Offline",
        description = "Adjusts media volume percentage, mute, and step increments.",
        permissionNote = "Standard AudioManager",
        sampleCommand = "volume 50%"
    ),
    BuiltInSkillSpec(
        id = "core.brightness",
        name = "Display Brightness",
        version = "v1.0 · Offline",
        description = "Sets manual display luminance level via Settings.System.",
        permissionNote = "Requires Modify System Settings",
        sampleCommand = "brightness 50%"
    ),
    BuiltInSkillSpec(
        id = "core.clock",
        name = "Timers & Alarms",
        version = "v1.0 · Offline",
        description = "Creates native Android clock timers and alarms reliably.",
        permissionNote = "SET_ALARM permission",
        sampleCommand = "set timer 3 minutes"
    ),
    BuiltInSkillSpec(
        id = "core.memory",
        name = "Local Memory Vault",
        version = "v1.0 · Offline",
        description = "Stores and recalls key-value personal facts inside encrypted-ready Room storage.",
        permissionNote = "Local storage only",
        sampleCommand = "remember assistant is Jarvis"
    ),
    BuiltInSkillSpec(
        id = "core.diagnostics",
        name = "Hardware Diagnostics",
        version = "v1.0 · Offline",
        description = "Reads live battery capacity, available RAM, and JVM memory heap.",
        permissionNote = "Standard system telemetry",
        sampleCommand = "system diagnostics"
    )
)

@Composable
fun SkillsMarketplaceScreen(
    onRunSkillCommand: (String) -> Unit
) {
    val colors = LocalJarvisColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Built-In Native Skills",
                subtitle = "Verified offline modules registered with Layer A"
            )
        }

        items(phase1NativeSkills, key = { it.id }) { skill ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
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
                            text = "${skill.id} · ${skill.version}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    GlassActionPill(
                        label = "Run",
                        icon = Icons.Rounded.PlayArrow,
                        highlight = true,
                        onClick = { onRunSkillCommand(skill.sampleCommand) }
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
                    text = "Boundary: ${skill.permissionNote}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                StatusPill(text = "PHASE 3 ARCHITECTURE", dotColor = colors.accentSecondary)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Sandboxed Third-Party & Custom Skills",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Phase 3 expands this registry with JSON skill manifests, restricted permission scopes, import/export packages, and enable/disable toggles for custom community skills.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }
    }
}

private data class NativeRoutine(
    val title: String,
    val description: String,
    val command: String
)

private val phase1Routines = listOf(
    NativeRoutine(
        title = "System Health Check",
        description = "Inspect live battery level, free RAM, JVM heap, and low-RAM status.",
        command = "system diagnostics"
    ),
    NativeRoutine(
        title = "Focus Session (25 min)",
        description = "Starts a native 25-minute Pomodoro timer labeled Focus.",
        command = "set timer 25 minutes for Focus"
    ),
    NativeRoutine(
        title = "Instant Silent Audio",
        description = "Immediately mutes media playback volume.",
        command = "volume mute"
    ),
    NativeRoutine(
        title = "Quick Connectivity Panel",
        description = "Opens Android's native Wi-Fi & internet control sheet.",
        command = "open wifi"
    )
)

@Composable
fun AutomationStudioScreen(
    onRunRoutine: (String) -> Unit
) {
    val colors = LocalJarvisColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Instant Native Routines",
                subtitle = "Executable Phase 1 device actions"
            )
        }

        items(phase1Routines, key = { it.title }) { routine ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = routine.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = routine.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    GlassActionPill(
                        label = "Trigger",
                        icon = Icons.Rounded.PlayArrow,
                        highlight = true,
                        onClick = { onRunRoutine(routine.command) }
                    )
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                StatusPill(text = "PHASE 3 WORKFLOW ENGINE", dotColor = colors.accentSecondary)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Visual Custom Command Studio",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Phase 3 activates the multi-step visual workflow builder supporting voice/text triggers (e.g. \"Good Morning\"), conditional gates, timed delays, confirmation prompts, and JSON import/export.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }
    }
}
