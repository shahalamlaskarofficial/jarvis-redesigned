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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jarvis.redesigned.BuildConfig
import com.jarvis.redesigned.data.preferences.AccentPreset
import com.jarvis.redesigned.data.preferences.AnimationQuality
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
    onSelectAiMode: (PreferredAiMode) -> Unit,
    onToggleCloudProvider: (Boolean) -> Unit,
    onToggleTrustedAutonomy: (Boolean) -> Unit,
    onToggleEmergencyDisable: (Boolean) -> Unit
) {
    val colors = LocalJarvisColors.current
    val s = state.settings

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Appearance & Interface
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

        // Free-First AI & Model Configuration
        item {
            SectionHeader(
                title = "AI Routing & Model Configuration",
                subtitle = "Free-first layered architecture (Layer A → B → C)"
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

                InfoRow("Layer A (Native Engine)", "Active · Offline · Free")
                InfoRow("Layer B (Local LiteRT-LM)", "${s.selectedLocalModel} (Phase 2)")
                InfoRow("Layer C (Optional Cloud)", "${s.selectedCloudProvider} · ${s.selectedCloudModel}")
                InfoRow("Explicit Charge Consent", if (s.requireCloudConsent) "Enforced Always" else "Standard")

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Allow Optional Cloud Provider",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "No API key is embedded in the APK. Cloud client activates in Phase 2.",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                    Switch(
                        checked = s.cloudEnabled,
                        onCheckedChange = onToggleCloudProvider
                    )
                }
            }
        }

        // Safety & Autonomy Controls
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
                    Switch(
                        checked = s.trustedAutonomyEnabled,
                        onCheckedChange = onToggleTrustedAutonomy
                    )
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
                            text = "Immediately halts all command execution across JARVIS.",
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

        // Build & Developer Info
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
