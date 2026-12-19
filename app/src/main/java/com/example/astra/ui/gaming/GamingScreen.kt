package com.example.astra.ui.gaming

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.example.astra.data.model.GameProfile
import com.example.astra.ui.components.AstraGradientButton
import com.example.astra.ui.components.AstraMarkdownView
import com.example.astra.ui.components.AstraSectionHeader
import com.example.astra.ui.components.AstraStatusBadge
import com.example.astra.ui.components.AstraTopBar
import com.example.astra.ui.components.EmptyAstraState
import com.example.astra.ui.components.GlassPanel
import com.example.ui.theme.AstraAmber
import com.example.ui.theme.AstraCard
import com.example.ui.theme.AstraCyan
import com.example.ui.theme.AstraTextPrimary
import com.example.ui.theme.AstraTextSecondary
import com.example.ui.theme.AstraViolet
import com.example.ui.theme.AstraVoid

@Composable
fun GamingScreen(
    profiles: List<GameProfile>,
    isLoadingGuide: Boolean,
    guideMarkdown: String?,
    onBack: () -> Unit,
    onAddProfile: (title: String, platform: String, goal: String, notes: String, items: String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onAskGuide: (question: String) -> Unit
) {
    var guideQuery by remember { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = AstraVoid,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = AstraViolet,
                contentColor = AstraTextPrimary,
                modifier = Modifier.testTag("gaming_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add game profile")
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            AstraTopBar(
                title = "ASTRA Gaming",
                subtitle = "Profiles, progress tracking & honest strategy guides",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    GlassPanel {
                        AstraStatusBadge("NO FABRICATED CODES OR PATCH STATS", AstraAmber)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = guideQuery,
                            onValueChange = { guideQuery = it },
                            label = { Text("Ask for build strategy, progression guide, or tips") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("gaming_query_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        AstraGradientButton(
                            text = if (isLoadingGuide) "Researching Strategy..." else "Ask Game Companion",
                            icon = Icons.Default.SportsEsports,
                            enabled = !isLoadingGuide && guideQuery.isNotBlank(),
                            onClick = { onAskGuide(guideQuery.trim()) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "gaming_ask_button"
                        )
                    }
                }

                if (isLoadingGuide) {
                    item {
                        GlassPanel {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AstraViolet)
                                Text("Building strategy response...", style = MaterialTheme.typography.bodySmall, color = AstraTextPrimary)
                            }
                        }
                    }
                }

                if (!guideMarkdown.isNullOrBlank()) {
                    item {
                        GlassPanel(borderColor = AstraViolet.copy(alpha = 0.5f)) {
                            AstraMarkdownView(text = guideMarkdown)
                        }
                    }
                }

                item { AstraSectionHeader("Your Game Profiles (${profiles.size})") }

                if (profiles.isEmpty()) {
                    item {
                        EmptyAstraState(
                            icon = Icons.Default.SportsEsports,
                            title = "No Game Profiles Yet",
                            message = "Track your games, platforms, current goals, build notes, and item collections."
                        )
                    }
                }

                items(profiles, key = { it.id }) { p ->
                    GlassPanel {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.title, style = MaterialTheme.typography.titleMedium, color = AstraTextPrimary)
                                Text(p.platform, style = MaterialTheme.typography.labelSmall, color = AstraCyan)
                            }
                            IconButton(onClick = { onDeleteProfile(p.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete profile", tint = AstraTextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (p.currentGoal.isNotBlank()) {
                            Text("Goal: ${p.currentGoal}", style = MaterialTheme.typography.bodySmall, color = AstraTextPrimary)
                        }
                        if (p.collectionItems.isNotBlank()) {
                            Text("Items: ${p.collectionItems}", style = MaterialTheme.typography.labelSmall, color = AstraViolet)
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var platform by remember { mutableStateOf("PC") }
        var goal by remember { mutableStateOf("") }
        var itemsText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = AstraCard,
            title = { Text("Add Game Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Game Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = platform, onValueChange = { platform = it }, label = { Text("Platform (PC/PS5/Switch/Mobile)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = goal, onValueChange = { goal = it }, label = { Text("Current Goal") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = itemsText, onValueChange = { itemsText = it }, label = { Text("Collection / Build Notes") }, modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (title.isNotBlank()) {
                            onAddProfile(title, platform, goal, "", itemsText)
                            showAdd = false
                        }
                    }
                ) { Text("Save", color = AstraViolet) }
            }
        )
    }
}
