package com.example.astra.ui.control

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.astra.navigation.AstraRoute
import com.example.astra.ui.components.AstraStatusBadge
import com.example.astra.ui.components.AstraTopBar
import com.example.astra.ui.components.GlassPanel
import com.example.ui.theme.AstraAmber
import com.example.ui.theme.AstraCyan
import com.example.ui.theme.AstraEmerald
import com.example.ui.theme.AstraRose
import com.example.ui.theme.AstraTextPrimary
import com.example.ui.theme.AstraTextSecondary
import com.example.ui.theme.AstraVoid

@Composable
fun ControlScreen(
    userEmail: String,
    configuredKeysCount: Int,
    auditCount: Int,
    totalMessagesCount: Int,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    onSignOut: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(AstraVoid)) {
        AstraTopBar(
            title = "ASTRA Control",
            subtitle = "System, providers, security & account",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassPanel(borderColor = AstraCyan.copy(alpha = 0.45f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = AstraEmerald)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(userEmail.ifBlank { "Google Account" }, style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary)
                            Text("Isolated Firestore workspace active", style = MaterialTheme.typography.labelSmall, color = AstraEmerald)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AstraStatusBadge("$configuredKeysCount 3P KEYS", AstraAmber)
                        AstraStatusBadge("$totalMessagesCount CHATS", AstraCyan)
                        AstraStatusBadge("$auditCount AUDITS", AstraEmerald)
                    }
                }
            }

            item {
                ControlMenuRow(
                    title = "AI Providers & Routing",
                    subtitle = "Gemini (Built-in), OpenAI, Claude, Grok, DeepSeek, Custom & Search APIs",
                    icon = Icons.Default.Key,
                    accent = AstraCyan,
                    tag = "control_providers_row"
                ) { onNavigate(AstraRoute.PROVIDERS) }
            }
            item {
                ControlMenuRow(
                    title = "Privacy, Security & Audit",
                    subtitle = "Keystore vault status, Feature Matrix, Audit Logs, Export & Data Wipe",
                    icon = Icons.Default.Security,
                    accent = AstraEmerald,
                    tag = "control_security_row"
                ) { onNavigate(AstraRoute.SECURITY) }
            }
            item {
                ControlMenuRow(
                    title = "ASTRA Labs",
                    subtitle = "Isolated experimental feature flags & rollback controls",
                    icon = Icons.Default.Science,
                    accent = AstraAmber,
                    tag = "control_labs_row"
                ) { onNavigate(AstraRoute.LABS) }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = AstraRose)
                    Text("  Sign Out", color = AstraRose)
                }
            }
        }
    }
}

@Composable
private fun ControlMenuRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = AstraTextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = AstraTextSecondary)
        }
    }
}
