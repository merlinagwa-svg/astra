package com.example.astra.ui.knowledge

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.astra.data.model.MemoryLayer
import com.example.astra.data.model.MemoryRecord
import com.example.astra.data.model.ProjectSpace
import com.example.astra.ui.components.AstraStatusBadge
import com.example.astra.ui.components.AstraTopBar
import com.example.astra.ui.components.EmptyAstraState
import com.example.astra.ui.components.GlassPanel
import com.example.ui.theme.AstraCard
import com.example.ui.theme.AstraCyan
import com.example.ui.theme.AstraEmerald
import com.example.ui.theme.AstraTextPrimary
import com.example.ui.theme.AstraTextSecondary
import com.example.ui.theme.AstraViolet
import com.example.ui.theme.AstraVoid

@Composable
fun MemoryScreen(
    memories: List<MemoryRecord>,
    projects: List<ProjectSpace>,
    onBack: () -> Unit,
    onAddMemory: (layer: String, title: String, content: String, tags: String, projectId: String) -> Unit,
    onToggleApproved: (MemoryRecord) -> Unit,
    onDeleteMemory: (String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var layerFilter by remember { mutableStateOf<MemoryLayer?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = memories.filter { m ->
        (layerFilter == null || m.layer == layerFilter?.name) &&
            (search.isBlank() || m.title.contains(search, true) || m.content.contains(search, true) || m.tags.contains(search, true))
    }

    Scaffold(
        containerColor = AstraVoid,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = AstraEmerald,
                contentColor = AstraVoid,
                modifier = Modifier.testTag("add_memory_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add memory record")
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            AstraTopBar(
                title = "ASTRA Knowledge",
                subtitle = "5-layer approved persistent memory",
                onBack = onBack
            )
            Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search memories, facts, tags...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("memory_search_input")
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = layerFilter == null, onClick = { layerFilter = null }, label = { Text("All", style = MaterialTheme.typography.labelSmall) })
                    MemoryLayer.entries.forEach { layer ->
                        FilterChip(selected = layerFilter == layer, onClick = { layerFilter = layer }, label = { Text(layer.label, style = MaterialTheme.typography.labelSmall) })
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyAstraState(
                            icon = Icons.Default.Psychology,
                            title = "No Memory Records Found",
                            message = "Save user-approved facts, project knowledge, or recurring workflows. Only approved records matching the active project scope are injected into chats."
                        )
                    }
                }
                items(filtered, key = { it.id }) { mem ->
                    val layer = MemoryLayer.safeParse(mem.layer)
                    GlassPanel(
                        borderColor = if (mem.approved) AstraEmerald.copy(alpha = 0.4f) else AstraTextSecondary.copy(alpha = 0.25f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AstraStatusBadge(layer.label.uppercase(), if (layer == MemoryLayer.PROCEDURAL) AstraViolet else AstraCyan)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(checked = mem.approved, onCheckedChange = { onToggleApproved(mem) })
                                IconButton(onClick = { onDeleteMemory(mem.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete memory", tint = AstraTextSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Text(mem.title, style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(mem.content, style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Source: ${mem.source} • ${if (mem.approved) "Approved for retrieval" else "Paused"}${if (mem.tags.isNotBlank()) " • #${mem.tags}" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AstraEmerald
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        var tags by remember { mutableStateOf("") }
        var layer by remember { mutableStateOf(MemoryLayer.LONG_TERM) }
        var projectId by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = AstraCard,
            title = { Text("Add Memory Record") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MemoryLayer.entries.forEach { l ->
                            FilterChip(selected = layer == l, onClick = { layer = l }, label = { Text(l.label, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Content / Fact") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("Tags (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (projects.isNotEmpty()) {
                        FilterChip(
                            selected = projectId.isNotBlank(),
                            onClick = { projectId = if (projectId.isBlank()) projects.first().id else "" },
                            label = { Text(projects.firstOrNull { it.id == projectId }?.name ?: "Global (All Projects)", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (title.isNotBlank() && content.isNotBlank()) {
                            onAddMemory(layer.name, title, content, tags, projectId)
                            showAddDialog = false
                        }
                    }
                ) { Text("Save", color = AstraEmerald) }
            }
        )
    }
}
