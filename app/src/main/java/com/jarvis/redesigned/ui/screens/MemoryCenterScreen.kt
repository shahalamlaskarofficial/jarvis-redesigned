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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jarvis.redesigned.data.local.entity.MemoryEntity
import com.jarvis.redesigned.ui.components.GlassActionPill
import com.jarvis.redesigned.ui.components.GlassCard
import com.jarvis.redesigned.ui.components.JarvisSegmentedBar
import com.jarvis.redesigned.ui.components.SectionHeader
import com.jarvis.redesigned.ui.theme.LocalJarvisColors
import com.jarvis.redesigned.ui.viewmodel.JarvisUiState

@Composable
fun MemoryCenterScreen(
    state: JarvisUiState,
    onSearchChange: (String) -> Unit,
    onSaveMemory: (Long, String, String, String) -> Unit,
    onDeleteMemory: (MemoryEntity) -> Unit
) {
    val colors = LocalJarvisColors.current
    var editingMemory by remember { mutableStateOf<MemoryEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedCategoryTab by rememberSaveable { mutableIntStateOf(0) }

    val categories = listOf("All", "Personal", "Schedule", "General")
    val visibleMemories = remember(state.memories, selectedCategoryTab) {
        if (selectedCategoryTab == 0) {
            state.memories
        } else {
            val target = categories[selectedCategoryTab]
            state.memories.filter { it.category.equals(target, ignoreCase = true) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionHeader(
                title = "Memory Vault",
                subtitle = "${state.memories.size} private local entries"
            )
            GlassActionPill(
                label = "Add",
                icon = Icons.Rounded.Add,
                highlight = true,
                onClick = { showAddDialog = true }
            )
        }

        JarvisSegmentedBar(
            tabs = categories,
            selectedIndex = selectedCategoryTab,
            onSelect = { selectedCategoryTab = it }
        )

        OutlinedTextField(
            value = state.memorySearchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search keys or values...", color = colors.textMuted) },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.accent)
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.accent,
                unfocusedBorderColor = colors.glassBorder,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary
            )
        )

        if (visibleMemories.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "No memories in this category",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tap Add above or tell JARVIS: \"My name is ...\", \"I live in ...\", or \"Remember exam date is Monday\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visibleMemories, key = { it.id }) { mem ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        padding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mem.category.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accent
                                )
                                Text(
                                    text = mem.key,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = mem.value,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(onClick = { editingMemory = mem }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = colors.accent)
                            }
                            IconButton(onClick = { onDeleteMemory(mem) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.danger)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog || editingMemory != null) {
        val current = editingMemory
        var keyText by remember(current) { mutableStateOf(current?.key ?: "") }
        var valueText by remember(current) { mutableStateOf(current?.value ?: "") }
        var catText by remember(current) { mutableStateOf(current?.category ?: "Personal") }

        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
                editingMemory = null
            },
            title = { Text(if (current == null) "Store Local Memory" else "Edit Memory") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = keyText,
                        onValueChange = { keyText = it },
                        label = { Text("Key (e.g. City, Exam Date)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { valueText = it },
                        label = { Text("Value") }
                    )
                    OutlinedTextField(
                        value = catText,
                        onValueChange = { catText = it },
                        label = { Text("Category (Personal / Schedule / General)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveMemory(current?.id ?: 0L, keyText, valueText, catText)
                        showAddDialog = false
                        editingMemory = null
                    },
                    enabled = keyText.isNotBlank() && valueText.isNotBlank()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddDialog = false
                    editingMemory = null
                }) {
                    Text("Cancel")
                }
            }
        )
    }
}
