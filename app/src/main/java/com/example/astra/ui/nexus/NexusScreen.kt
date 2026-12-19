package com.example.astra.ui.nexus

import android.content.Intent
import android.provider.CalendarContract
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.astra.data.model.AutomationRule
import com.example.astra.data.model.ProjectSpace
import com.example.astra.data.model.TaskPriority
import com.example.astra.data.model.WorkspaceNote
import com.example.astra.data.model.WorkspaceTask
import com.example.astra.ui.components.AstraGradientButton
import com.example.astra.ui.components.AstraMarkdownView
import com.example.astra.ui.components.AstraStatusBadge
import com.example.astra.ui.components.AstraTopBar
import com.example.astra.ui.components.GlassPanel
import com.example.ui.theme.AstraAmber
import com.example.ui.theme.AstraCard
import com.example.ui.theme.AstraCyan
import com.example.ui.theme.AstraEmerald
import com.example.ui.theme.AstraTextPrimary
import com.example.ui.theme.AstraTextSecondary
import com.example.ui.theme.AstraViolet
import com.example.ui.theme.AstraVoid

private enum class NexusTab(val label: String) {
    TASKS("Tasks"), NOTES("Notes"), PROJECTS("Projects"), AUTOMATIONS("Automations")
}

@Composable
fun NexusScreen(
    tasks: List<WorkspaceTask>,
    notes: List<WorkspaceNote>,
    projects: List<ProjectSpace>,
    automations: List<AutomationRule>,
    dailySummary: String?,
    isSummarizing: Boolean,
    onBack: () -> Unit,
    onAddTask: (title: String, priority: String, due: String) -> Unit,
    onToggleTask: (WorkspaceTask) -> Unit,
    onDeleteTask: (String) -> Unit,
    onAddNote: (title: String, body: String, category: String) -> Unit,
    onToggleNotePin: (WorkspaceNote) -> Unit,
    onDeleteNote: (String) -> Unit,
    onAddProject: (name: String, description: String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onAddAutomation: (name: String, trigger: String, action: String) -> Unit,
    onToggleAutomation: (AutomationRule) -> Unit,
    onDeleteAutomation: (String) -> Unit,
    onGenerateDailySummary: () -> Unit
) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(NexusTab.TASKS) }
    var showCreate by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = AstraVoid,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                containerColor = AstraAmber,
                contentColor = AstraVoid,
                modifier = Modifier.testTag("nexus_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create item")
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            AstraTopBar(
                title = "ASTRA Nexus",
                subtitle = "Productivity, projects & safe automations",
                onBack = onBack
            )

            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NexusTab.entries.forEach { t ->
                    FilterChip(
                        selected = tab == t,
                        onClick = { tab = t },
                        label = { Text(t.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (tab == NexusTab.TASKS) {
                    item {
                        AstraGradientButton(
                            text = if (isSummarizing) "Generating Daily Summary..." else "AI Daily Summary",
                            icon = Icons.Default.AutoAwesome,
                            enabled = !isSummarizing,
                            onClick = onGenerateDailySummary,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "nexus_daily_summary_button"
                        )
                    }
                    if (!dailySummary.isNullOrBlank()) {
                        item {
                            GlassPanel(borderColor = AstraCyan.copy(alpha = 0.45f)) {
                                AstraStatusBadge("DAILY SUMMARY", AstraCyan)
                                Spacer(modifier = Modifier.height(6.dp))
                                AstraMarkdownView(text = dailySummary)
                            }
                        }
                    }
                    items(tasks, key = { it.id }) { task ->
                        GlassPanel(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = task.completed, onCheckedChange = { onToggleTask(task) })
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        task.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (task.completed) AstraTextSecondary else AstraTextPrimary,
                                        textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                    Text(
                                        "${task.priority}${if (task.dueLabel.isNotBlank()) " • ${task.dueLabel}" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AstraAmber
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_INSERT).apply {
                                                data = CalendarContract.Events.CONTENT_URI
                                                putExtra(CalendarContract.Events.TITLE, task.title)
                                                putExtra(CalendarContract.Events.DESCRIPTION, task.details)
                                            }
                                            context.startActivity(intent)
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.CalendarToday, contentDescription = "Add to calendar", tint = AstraCyan, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteTask(task.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete task", tint = AstraTextSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                if (tab == NexusTab.NOTES) {
                    items(notes.sortedByDescending { it.pinned }, key = { it.id }) { note ->
                        GlassPanel {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(note.title, style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary)
                                    Text(note.category, style = MaterialTheme.typography.labelSmall, color = AstraCyan)
                                }
                                IconButton(onClick = { onToggleNotePin(note) }) {
                                    Icon(Icons.Default.PushPin, contentDescription = "Pin note", tint = if (note.pinned) AstraAmber else AstraTextSecondary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteNote(note.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete note", tint = AstraTextSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(note.body, style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                        }
                    }
                }

                if (tab == NexusTab.PROJECTS) {
                    items(projects, key = { it.id }) { p ->
                        GlassPanel(borderColor = AstraViolet.copy(alpha = 0.4f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.name, style = MaterialTheme.typography.titleMedium, color = AstraTextPrimary)
                                    Text(p.description.ifBlank { "Isolated workspace scope" }, style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                                }
                                IconButton(onClick = { onDeleteProject(p.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete project", tint = AstraTextSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                if (tab == NexusTab.AUTOMATIONS) {
                    items(automations, key = { it.id }) { rule ->
                        GlassPanel(borderColor = if (rule.enabled) AstraEmerald.copy(alpha = 0.45f) else AstraTextSecondary.copy(alpha = 0.25f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rule.name, style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary)
                                    Text("WHEN: ${rule.triggerText}", style = MaterialTheme.typography.labelSmall, color = AstraCyan)
                                    Text("THEN: ${rule.actionText}", style = MaterialTheme.typography.labelSmall, color = AstraEmerald)
                                }
                                Switch(checked = rule.enabled, onCheckedChange = { onToggleAutomation(rule) })
                                IconButton(onClick = { onDeleteAutomation(rule.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete automation", tint = AstraTextSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var f1 by remember { mutableStateOf("") }
        var f2 by remember { mutableStateOf("") }
        var f3 by remember { mutableStateOf("") }
        var prio by remember { mutableStateOf(TaskPriority.MEDIUM) }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = AstraCard,
            title = { Text("New ${tab.label.removeSuffix("s")}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = f1, onValueChange = { f1 = it },
                        label = { Text(if (tab == NexusTab.PROJECTS) "Project Name" else if (tab == NexusTab.AUTOMATIONS) "Rule Name" else "Title") },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    when (tab) {
                        NexusTab.TASKS -> {
                            OutlinedTextField(value = f2, onValueChange = { f2 = it }, label = { Text("Due label (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TaskPriority.entries.forEach { p ->
                                    FilterChip(selected = prio == p, onClick = { prio = p }, label = { Text(p.label, style = MaterialTheme.typography.labelSmall) })
                                }
                            }
                        }
                        NexusTab.NOTES -> {
                            OutlinedTextField(value = f2, onValueChange = { f2 = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = f3, onValueChange = { f3 = it }, label = { Text("Note body") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                        }
                        NexusTab.PROJECTS -> {
                            OutlinedTextField(value = f2, onValueChange = { f2 = it }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                        }
                        NexusTab.AUTOMATIONS -> {
                            OutlinedTextField(value = f2, onValueChange = { f2 = it }, label = { Text("Trigger (e.g. New project created)") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = f3, onValueChange = { f3 = it }, label = { Text("Action (e.g. Prepare task checklist)") }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (f1.isNotBlank()) {
                            when (tab) {
                                NexusTab.TASKS -> onAddTask(f1, prio.name, f2)
                                NexusTab.NOTES -> onAddNote(f1, f3, f2.ifBlank { "General" })
                                NexusTab.PROJECTS -> onAddProject(f1, f2)
                                NexusTab.AUTOMATIONS -> onAddAutomation(f1, f2.ifBlank { "Manual trigger" }, f3.ifBlank { "Notify operator" })
                            }
                            showCreate = false
                        }
                    }
                ) { Text("Create", color = AstraAmber) }
            }
        )
    }
}
