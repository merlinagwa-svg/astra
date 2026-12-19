package com.example.astra.ui.labs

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.astra.data.repository.AstraPrefs
import com.example.astra.ui.components.AstraStatusBadge
import com.example.astra.ui.components.AstraTopBar
import com.example.astra.ui.components.GlassPanel
import com.example.ui.theme.AstraAmber
import com.example.ui.theme.AstraTextPrimary
import com.example.ui.theme.AstraTextSecondary
import com.example.ui.theme.AstraVoid

@Composable
fun LabsScreen(
    prefs: AstraPrefs,
    onBack: () -> Unit,
    onToggleFlag: (flag: String, enabled: Boolean) -> Unit,
    onResetDefaults: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(AstraVoid)) {
        AstraTopBar(
            title = "ASTRA Labs",
            subtitle = "Isolated experimental feature flags",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassPanel(borderColor = AstraAmber.copy(alpha = 0.45f)) {
                    AstraStatusBadge("EXPERIMENTAL SANDBOX", AstraAmber)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Flags below are isolated in local DataStore and can be rolled back immediately without affecting saved cloud data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AstraTextSecondary
                    )
                }
            }
            item {
                LabToggleCard(
                    title = "Strict Citation Verification Mode",
                    version = "v0.9-exp",
                    description = "Forces Research synthesis to cite exact source indices [n] or mark claims unverified.",
                    checked = prefs.labStrictCitationMode,
                    onCheckedChange = { onToggleFlag("STRICT_CITATIONS", it) }
                )
            }
            item {
                LabToggleCard(
                    title = "AI Council Adversarial Critique",
                    version = "v0.6-exp",
                    description = "Adds an extra skeptic instruction flagging majority-wording bias during Council synthesis.",
                    checked = prefs.labExperimentalCouncilCritique,
                    onCheckedChange = { onToggleFlag("COUNCIL_CRITIQUE", it) }
                )
            }
            item {
                LabToggleCard(
                    title = "Semantic Tag Weight Boost",
                    version = "v0.4-exp",
                    description = "Applies higher weighting to explicit tag matches in Memory retrieval scoring.",
                    checked = prefs.labSemanticBoost,
                    onCheckedChange = { onToggleFlag("SEMANTIC_BOOST", it) }
                )
            }
            item {
                LabToggleCard(
                    title = "Voice Action HUD Indicator",
                    version = "v0.2-alpha",
                    description = "Shows quick voice-trigger styling across chat composer surfaces.",
                    checked = prefs.labVoiceOverlay,
                    onCheckedChange = { onToggleFlag("VOICE", it) }
                )
            }
            item {
                OutlinedButton(
                    onClick = onResetDefaults,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    androidx.compose.material3.Icon(Icons.Default.Restore, contentDescription = null)
                    Text("  Rollback All Flags to Defaults")
                }
            }
        }
    }
}

@Composable
private fun LabToggleCard(
    title: String,
    version: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    GlassPanel {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary)
                Text(version, style = MaterialTheme.typography.labelSmall, color = AstraAmber)
                Spacer(modifier = Modifier.height(4.dp))
                Text(description, style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
