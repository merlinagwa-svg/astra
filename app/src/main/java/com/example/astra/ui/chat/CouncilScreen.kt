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
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import com.example.astra.ai.CouncilResult
import com.example.astra.ai.ModelSpec
import com.example.astra.ui.components.AstraGradientButton
import com.example.astra.ui.components.AstraMarkdownView
import com.example.astra.ui.components.AstraStatusBadge
import com.example.astra.ui.components.AstraTopBar
import com.example.astra.ui.components.EmptyAstraState
import com.example.astra.ui.components.GlassPanel
import com.example.ui.theme.AstraAmber
import com.example.ui.theme.AstraCyan
import com.example.ui.theme.AstraEmerald
import com.example.ui.theme.AstraRose
import com.example.ui.theme.AstraTextPrimary
import com.example.ui.theme.AstraTextSecondary
import com.example.ui.theme.AstraViolet
import com.example.ui.theme.AstraVoid

@Composable
fun CouncilScreen(
    availableModels: List<ModelSpec>,
    isRunning: Boolean,
    result: CouncilResult?,
    errorMessage: String?,
    onBack: () -> Unit,
    onRunCouncil: (question: String, selected: List<ModelSpec>) -> Unit
) {
    var question by remember { mutableStateOf("") }
    var selectedIds by remember(availableModels) {
        mutableStateOf(availableModels.take(3).map { it.id }.toSet())
    }

    Column(modifier = Modifier.fillMaxSize().background(AstraVoid)) {
        AstraTopBar(
            title = "AI Council",
            subtitle = "Independent answers + contradiction synthesis",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GlassPanel {
                    Text("Select Council Members", style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableModels.forEach { spec ->
                            val chosen = spec.id in selectedIds
                            FilterChip(
                                selected = chosen,
                                onClick = {
                                    selectedIds = if (chosen && selectedIds.size > 1) selectedIds - spec.id
                                    else selectedIds + spec.id
                                },
                                label = { Text(spec.displayName, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        label = { Text("Submit a question to the Council") },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth().testTag("council_question_input")
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    AstraGradientButton(
                        text = if (isRunning) "Deliberating..." else "Convene AI Council",
                        icon = Icons.Default.Groups,
                        enabled = !isRunning && question.isNotBlank(),
                        onClick = {
                            val chosenModels = availableModels.filter { it.id in selectedIds }
                            onRunCouncil(question.trim(), chosenModels)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "council_run_button"
                    )
                }
            }

            if (isRunning) {
                item {
                    GlassPanel(borderColor = AstraViolet.copy(alpha = 0.5f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AstraViolet)
                            Text("Running ${selectedIds.size} models in parallel & synthesizing consensus...", style = MaterialTheme.typography.bodySmall, color = AstraTextPrimary)
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                item {
                    GlassPanel(borderColor = AstraRose.copy(alpha = 0.5f)) {
                        Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = AstraRose)
                    }
                }
            }

            if (result == null && !isRunning) {
                item {
                    EmptyAstraState(
                        icon = Icons.Default.Groups,
                        title = "Multi-Model Verification",
                        message = "Submit complex decisions, research hypotheses, or architecture trade-offs. Add OpenAI, Claude, Grok, or DeepSeek keys in Providers to expand the Council."
                    )
                }
            }

            result?.let { res ->
                item {
                    GlassPanel(borderColor = AstraCyan.copy(alpha = 0.55f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AstraStatusBadge("SYNTHESIS", AstraCyan)
                            Text("${res.totalElapsedMs} ms total", style = MaterialTheme.typography.labelSmall, color = AstraTextSecondary)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        AstraMarkdownView(text = res.synthesis)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Synthesized by ${res.synthesisModelId}. Majority agreement does not guarantee factual correctness.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AstraAmber
                        )
                    }
                }

                items(res.answers) { ans ->
                    GlassPanel(
                        borderColor = if (ans.error == null) AstraEmerald.copy(alpha = 0.35f) else AstraRose.copy(alpha = 0.4f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(ans.model.displayName, style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary)
                            Text("${ans.latencyMs} ms", style = MaterialTheme.typography.labelSmall, color = AstraTextSecondary)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        if (ans.error != null) {
                            Text("Error: ${ans.error}", style = MaterialTheme.typography.bodySmall, color = AstraRose)
                        } else {
                            AstraMarkdownView(text = ans.text)
                        }
                    }
                }
            }
        }
    }
}
