package com.example.astra.ui.control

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.astra.core.AstraVerificationMatrix
import com.example.astra.core.FeatureStatus
import com.example.astra.data.model.AuditLogEntry
import com.example.astra.ui.components.AstraSectionHeader
import com.example.astra.ui.components.AstraStatusBadge
import com.example.astra.ui.components.AstraTopBar
import com.example.astra.ui.components.GlassPanel
import com.example.ui.theme.AstraAmber
import com.example.ui.theme.AstraCard
import com.example.ui.theme.AstraCyan
import com.example.ui.theme.AstraEmerald
import com.example.ui.theme.AstraRose
import com.example.ui.theme.AstraTextPrimary
import com.example.ui.theme.AstraTextSecondary
import com.example.ui.theme.AstraViolet
import com.example.ui.theme.AstraVoid

@Composable
fun SecurityScreen(
    configuredVaultSlots: Int,
    auditLogs: List<AuditLogEntry>,
    onBack: () -> Unit,
    onExportAllData: () -> Unit,
    onWipeAllData: () -> Unit
) {
    var confirmWipe by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(AstraVoid)) {
        AstraTopBar(
            title = "Privacy & Security",
            subtitle = "Transparency matrix, vault & audit logs",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassPanel(borderColor = AstraEmerald.copy(alpha = 0.5f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = AstraEmerald)
                        Text("Security Posture", style = MaterialTheme.typography.titleMedium, color = AstraTextPrimary)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("• Android Keystore AES-256-GCM vault ($configuredVaultSlots key slot(s) stored on-device)", style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                    Text("• Zero broad storage permissions (uses Android Photo Picker)", style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                    Text("• Firebase App Check + per-UID zero-trust Firestore rules", style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                    Text("• External web pages framed as untrusted data against prompt injection", style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onExportAllData,
                            colors = ButtonDefaults.buttonColors(containerColor = AstraCyan, contentColor = AstraVoid),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_data_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Text("  Export JSON")
                        }
                        OutlinedButton(
                            onClick = { confirmWipe = true },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("wipe_data_button")
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, tint = AstraRose)
                            Text("  Delete All", color = AstraRose)
                        }
                    }
                }
            }

            item { AstraSectionHeader("Feature Verification Matrix") }
            items(AstraVerificationMatrix.entries) { item ->
                val color = when (item.status) {
                    FeatureStatus.LIVE -> AstraEmerald
                    FeatureStatus.HYBRID -> AstraCyan
                    FeatureStatus.NEEDS_KEY -> AstraAmber
                    FeatureStatus.EXPERIMENTAL -> AstraViolet
                    FeatureStatus.LOCAL -> AstraTextSecondary
                }
                GlassPanel(contentPadding = PaddingValues(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${item.division} — ${item.feature}", style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary, modifier = Modifier.weight(1f))
                        AstraStatusBadge(item.status.label.uppercase(), color)
                    }
                    Text(item.requirement, style = MaterialTheme.typography.labelSmall, color = AstraTextSecondary)
                }
            }

            item { AstraSectionHeader("Immutable Audit Log (${auditLogs.size})") }
            if (auditLogs.isEmpty()) {
                item { Text("No audit events recorded yet.", style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary) }
            }
            items(auditLogs.take(30), key = { it.id }) { log ->
                GlassPanel(contentPadding = PaddingValues(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.action, style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary)
                        Text(log.category, style = MaterialTheme.typography.labelSmall, color = AstraCyan)
                    }
                    Text(log.detail, style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                }
            }
        }
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            containerColor = AstraCard,
            title = { Text("Delete All Workspace Data?") },
            text = { Text("This permanently deletes your conversations, memories, tasks, notes, research reports, agent runs, and local Keystore API keys. This action cannot be undone.") },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("Cancel") } },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmWipe = false
                        onWipeAllData()
                    }
                ) { Text("Delete Everything", color = AstraRose) }
            }
        )
    }
}
