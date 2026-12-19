package com.example.astra.ui.agents

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.astra.agents.AgentCatalog
import com.example.astra.agents.AgentExecutionResult
import com.example.astra.agents.AgentSpec
import com.example.astra.agents.AgentStepLog
import com.example.astra.data.model.AgentRun
import com.example.astra.ui.components.AstraGradientButton
import com.example.astra.ui.components.AstraMarkdownView
import com.example.astra.ui.components.AstraSectionHeader
import com.example.astra.ui.components.AstraStatusBadge
import com.example.astra.ui.components.AstraTopBar
import com.example.astra.ui.components.GlassPanel
import com.example.ui.theme.AstraBorder
import com.example.ui.theme.AstraCyan
import com.example.ui.theme.AstraEmerald
import com.example.ui.theme.AstraRose
import com.example.ui.theme.AstraTextPrimary
import com.example.ui.theme.AstraTextSecondary
import com.example.ui.theme.AstraViolet
import com.example.ui.theme.AstraVoid

@Composable
fun AgentsScreen(
    isRunning: Boolean,
    liveSteps: List<AgentStepLog>,
    latestResult: AgentExecutionResult?,
    runHistory: List<AgentRun>,
    onBack: () -> Unit,
    onRunAgent: (AgentSpec, objective: String) -> Unit,
    onCancelRun: () -> Unit
) {
    var selectedAgent by remember { mutableStateOf(AgentCatalog.agents.first()) }
    var objective by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(AstraVoid)) {
        AstraTopBar(
            title = "ASTRA Agents",
            subtitle = "9 specialized workers • budgeted & cancellable",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AstraSectionHeader("Select Specialist Agent")
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AgentCatalog.agents.forEach { agent ->
                        val active = agent.id == selectedAgent.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) AstraCyan.copy(alpha = 0.16f) else AstraVoid,
                            border = BorderStroke(1.dp, if (active) AstraCyan else AstraBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedAgent = agent }
                                .padding(0.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(agent.name, style = MaterialTheme.typography.titleSmall, color = if (active) AstraCyan else AstraTextPrimary)
                                Text("Max ${agent.maxSteps} steps", style = MaterialTheme.typography.labelSmall, color = AstraTextSecondary)
                            }
                        }
                    }
                }
            }

            item {
                GlassPanel {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(selectedAgent.name, style = MaterialTheme.typography.titleMedium, color = AstraTextPrimary)
                        AstraStatusBadge("BUDGET: ${selectedAgent.maxSteps} STEPS", AstraViolet)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(selectedAgent.role, style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                    Text("Permissions: ${selectedAgent.permissions}", style = MaterialTheme.typography.labelSmall, color = AstraEmerald)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = objective,
                        onValueChange = { objective = it },
                        label = { Text("Delegate objective") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("agent_objective_input")
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AstraGradientButton(
                            text = if (isRunning) "Executing..." else "Run Agent",
                            icon = Icons.Default.Hub,
                            enabled = !isRunning && objective.isNotBlank(),
                            onClick = { onRunAgent(selectedAgent, objective.trim()) },
                            modifier = Modifier.weight(1f),
                            testTag = "agent_run_button"
                        )
                        if (isRunning) {
                            OutlinedButton(
                                onClick = onCancelRun,
                                modifier = Modifier.height(50.dp).testTag("agent_cancel_button")
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = "Cancel", tint = AstraRose)
                            }
                        }
                    }
                }
            }

            if (liveSteps.isNotEmpty()) {
                item {
                    GlassPanel(borderColor = AstraCyan.copy(alpha = 0.45f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isRunning) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = AstraCyan)
                            }
                            Text("Execution Timeline", style = MaterialTheme.typography.titleSmall, color = AstraCyan)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        liveSteps.forEach { step ->
                            val color = when (step.status) {
                                "DONE" -> AstraEmerald
                                "FAILED", "CANCELLED" -> AstraRose
                                else -> AstraCyan
                            }
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Text("Step ${step.stepNumber} • ${step.phase} [${step.status}]", style = MaterialTheme.typography.labelSmall, color = color)
                                Text(step.detail, style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary, maxLines = 3)
                            }
                        }
                    }
                }
            }

            latestResult?.let { res ->
                item {
                    GlassPanel(borderColor = if (res.status == "COMPLETED") AstraEmerald.copy(alpha = 0.45f) else AstraRose.copy(alpha = 0.45f)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            AstraStatusBadge("${res.agent.name.uppercase()} • ${res.status}", if (res.status == "COMPLETED") AstraEmerald else AstraRose)
                            Text("${res.latencyMs} ms", style = MaterialTheme.typography.labelSmall, color = AstraTextSecondary)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        AstraMarkdownView(text = res.finalOutput)
                    }
                }
            }

            if (runHistory.isNotEmpty()) {
                item { AstraSectionHeader("Execution Log (${runHistory.size})") }
                items(runHistory.take(15), key = { it.id }) { run ->
                    GlassPanel(contentPadding = PaddingValues(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(run.agentName, style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary)
                            Text("${run.status} • ${run.stepsUsed} steps", style = MaterialTheme.typography.labelSmall, color = AstraCyan)
                        }
                        Text(run.prompt, style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary, maxLines = 2)
                    }
                }
            }
        }
    }
}
