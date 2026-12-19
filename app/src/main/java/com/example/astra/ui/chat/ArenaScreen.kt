package com.example.astra.ui.chat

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
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.astra.ai.AiResponse
import com.example.astra.ai.ModelSpec
import com.example.astra.data.model.ArenaRecord
import com.example.astra.ui.components.AstraGradientButton
import com.example.astra.ui.components.AstraMarkdownView
import com.example.astra.ui.components.AstraSectionHeader
import com.example.astra.ui.components.AstraStatusBadge
import com.example.astra.ui.components.AstraTopBar
import com.example.astra.ui.components.GlassPanel
import com.example.ui.theme.AstraCyan
import com.example.ui.theme.AstraEmerald
import com.example.ui.theme.AstraRose
import com.example.ui.theme.AstraTextPrimary
import com.example.ui.theme.AstraTextSecondary
import com.example.ui.theme.AstraViolet
import com.example.ui.theme.AstraVoid

data class ArenaBattleResult(
    val prompt: String,
    val modelA: ModelSpec,
    val modelB: ModelSpec,
    val responseA: AiResponse?,
    val responseB: AiResponse?,
    val errorA: String?,
    val errorB: String?
)

@Composable
fun ArenaScreen(
    availableModels: List<ModelSpec>,
    history: List<ArenaRecord>,
    isRunning: Boolean,
    battle: ArenaBattleResult?,
    onBack: () -> Unit,
    onRunArena: (prompt: String, modelA: ModelSpec, modelB: ModelSpec) -> Unit,
    onVoteWinner: (ArenaBattleResult, winnerLabel: String) -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    var modelAId by remember(availableModels) { mutableStateOf(availableModels.firstOrNull()?.id ?: "gemini-4-hydrogen") }
    var modelBId by remember(availableModels) { mutableStateOf(availableModels.getOrNull(1)?.id ?: availableModels.firstOrNull()?.id ?: "gemini-3.5-flash-lite") }

    val specA = availableModels.firstOrNull { it.id == modelAId } ?: availableModels.first()
    val specB = availableModels.firstOrNull { it.id == modelBId } ?: availableModels.last()

    Column(modifier = Modifier.fillMaxSize().background(AstraVoid)) {
        AstraTopBar(
            title = "Model Arena",
            subtitle = "Measured latency, tokens & user ratings",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GlassPanel {
                    Text("Model A", style = MaterialTheme.typography.labelMedium, color = AstraCyan)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        availableModels.forEach { m ->
                            FilterChip(selected = m.id == specA.id, onClick = { modelAId = m.id }, label = { Text(m.displayName, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Model B", style = MaterialTheme.typography.labelMedium, color = AstraViolet)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        availableModels.forEach { m ->
                            FilterChip(selected = m.id == specB.id, onClick = { modelBId = m.id }, label = { Text(m.displayName, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text("Identical benchmark task") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("arena_prompt_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    AstraGradientButton(
                        text = if (isRunning) "Benchmarking..." else "Run Head-to-Head",
                        icon = Icons.Default.Balance,
                        enabled = !isRunning && prompt.isNotBlank(),
                        onClick = { onRunArena(prompt.trim(), specA, specB) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "arena_run_button"
                    )
                }
            }

            if (isRunning) {
                item {
                    GlassPanel {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AstraCyan)
                            Text("Running ${specA.displayName} vs ${specB.displayName}...", style = MaterialTheme.typography.bodySmall, color = AstraTextPrimary)
                        }
                    }
                }
            }

            battle?.let { b ->
                item {
                    GlassPanel(borderColor = AstraCyan.copy(alpha = 0.45f)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            AstraStatusBadge("A: ${b.modelA.displayName}", AstraCyan)
                            Text("${b.responseA?.latencyMs ?: 0} ms • ${b.responseA?.tokenCount ?: 0} tok", style = MaterialTheme.typography.labelSmall, color = AstraTextSecondary)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (b.errorA != null) Text(b.errorA, color = AstraRose, style = MaterialTheme.typography.bodySmall)
                        else AstraMarkdownView(text = b.responseA?.text.orEmpty())
                    }
                }
                item {
                    GlassPanel(borderColor = AstraViolet.copy(alpha = 0.45f)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            AstraStatusBadge("B: ${b.modelB.displayName}", AstraViolet)
                            Text("${b.responseB?.latencyMs ?: 0} ms • ${b.responseB?.tokenCount ?: 0} tok", style = MaterialTheme.typography.labelSmall, color = AstraTextSecondary)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (b.errorB != null) Text(b.errorB, color = AstraRose, style = MaterialTheme.typography.bodySmall)
                        else AstraMarkdownView(text = b.responseB?.text.orEmpty())
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onVoteWinner(b, b.modelA.displayName) },
                            colors = ButtonDefaults.buttonColors(containerColor = AstraCyan, contentColor = AstraVoid),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("A Wins") }
                        OutlinedButton(
                            onClick = { onVoteWinner(b, "Tie") },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Tie") }
                        Button(
                            onClick = { onVoteWinner(b, b.modelB.displayName) },
                            colors = ButtonDefaults.buttonColors(containerColor = AstraViolet, contentColor = AstraTextPrimary),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("B Wins") }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Token counts show 0 when a provider does not expose token metadata. Latency is measured on-device.", style = MaterialTheme.typography.labelSmall, color = AstraTextSecondary)
                }
            }

            if (history.isNotEmpty()) {
                item { AstraSectionHeader("Saved Ratings (${history.size})") }
                items(history, key = { it.id }) { rec ->
                    GlassPanel(contentPadding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = AstraEmerald, modifier = Modifier.size(16.dp))
                            Text("Winner: ${rec.winner}", style = MaterialTheme.typography.titleSmall, color = AstraEmerald)
                        }
                        Text("${rec.modelA} (${rec.latencyAMs}ms) vs ${rec.modelB} (${rec.latencyBMs}ms)", style = MaterialTheme.typography.labelSmall, color = AstraTextSecondary)
                        Text(rec.prompt, style = MaterialTheme.typography.bodySmall, color = AstraTextPrimary, maxLines = 2)
                    }
                }
            }
        }
    }
}
