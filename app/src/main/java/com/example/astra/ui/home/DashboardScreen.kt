package com.example.astra.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.astra.navigation.AstraRoute
import com.example.astra.ui.components.AstraSectionHeader
import com.example.astra.ui.components.AstraStatusBadge
import com.example.astra.ui.components.GlassPanel
import com.example.ui.theme.AstraAmethyst
import com.example.ui.theme.AstraBorder
import com.example.ui.theme.AstraCyan
import com.example.ui.theme.AstraElectricBlue
import com.example.ui.theme.AstraEmerald
import com.example.ui.theme.AstraAmber
import com.example.ui.theme.AstraTextPrimary
import com.example.ui.theme.AstraTextSecondary
import com.example.ui.theme.AstraViolet
import com.example.ui.theme.AstraVoid

private data class DivisionItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val route: String,
    val icon: ImageVector,
    val accent: Color,
    val badge: String
)

data class DashboardSummary(
    val userName: String,
    val activeModelName: String,
    val configuredProvidersCount: Int,
    val openTasksCount: Int,
    val memoriesCount: Int,
    val conversationsCount: Int,
    val agentRunsCount: Int
)

@Composable
fun DashboardScreen(
    summary: DashboardSummary,
    onNavigate: (String) -> Unit
) {
    val divisions = listOf(
        DivisionItem("intel", "Intelligence", "Multi-model chat & routing", AstraRoute.CHAT, Icons.Default.ChatBubble, AstraCyan, "LIVE"),
        DivisionItem("voice", "Voice Mode", "Hands-free talk & commands", AstraRoute.VOICE, Icons.Default.GraphicEq, AstraEmerald, "FREE"),
        DivisionItem("council", "AI Council", "Multi-model consensus", AstraRoute.COUNCIL, Icons.Default.Groups, AstraViolet, "LIVE"),
        DivisionItem("arena", "Model Arena", "Benchmark & rate models", AstraRoute.ARENA, Icons.Default.Balance, AstraElectricBlue, "LIVE"),
        DivisionItem("research", "Research", "Web search & URL synthesis", AstraRoute.RESEARCH, Icons.Default.TravelExplore, AstraEmerald, "HYBRID"),
        DivisionItem("agents", "Agents", "9 budgeted specialists", AstraRoute.AGENTS, Icons.Default.Hub, AstraCyan, "LIVE"),
        DivisionItem("studio", "Studio", "Image gen, edit & briefs", AstraRoute.STUDIO, Icons.Default.Brush, AstraAmethyst, "LIVE"),
        DivisionItem("nexus", "Nexus", "Tasks, notes & automation", AstraRoute.NEXUS, Icons.Default.Dashboard, AstraAmber, "LIVE"),
        DivisionItem("knowledge", "Knowledge", "5-layer memory manager", AstraRoute.MEMORY, Icons.Default.Psychology, AstraEmerald, "LIVE"),
        DivisionItem("developer", "Developer", "Review, debug & API test", AstraRoute.DEVELOPER, Icons.Default.Code, AstraElectricBlue, "LIVE"),
        DivisionItem("gaming", "Gaming", "Profiles, goals & guides", AstraRoute.GAMING, Icons.Default.SportsEsports, AstraViolet, "HYBRID"),
        DivisionItem("labs", "Labs", "Experimental feature flags", AstraRoute.LABS, Icons.Default.Science, AstraAmber, "BETA"),
        DivisionItem("control", "Control", "Keys, security & matrix", AstraRoute.CONTROL, Icons.Default.Settings, AstraTextSecondary, "LIVE")
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AstraVoid),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Command Banner
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, AstraBorder),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(178.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_astra_hero_1797676819078),
                        contentDescription = "ASTRA command horizon",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        AstraVoid.copy(alpha = 0.94f),
                                        AstraVoid.copy(alpha = 0.70f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AstraStatusBadge(
                                text = "${summary.configuredProvidersCount} PROVIDER${if (summary.configuredProvidersCount == 1) "" else "S"} READY",
                                color = AstraEmerald,
                                pulsing = true
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "ASTRA COMMAND",
                                style = MaterialTheme.typography.labelSmall,
                                color = AstraCyan,
                                letterSpacing = 1.6.sp
                            )
                            Text(
                                text = "Welcome, ${summary.userName.ifBlank { "Operator" }}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = AstraTextPrimary
                            )
                            Text(
                                text = "Active: ${summary.activeModelName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AstraTextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionPill("Voice", Icons.Default.GraphicEq, AstraEmerald, "qa_voice") { onNavigate(AstraRoute.VOICE) }
                QuickActionPill("Ask AI", Icons.Default.AutoAwesome, AstraCyan, "qa_chat") { onNavigate(AstraRoute.CHAT) }
                QuickActionPill("Council", Icons.Default.Groups, AstraViolet, "qa_council") { onNavigate(AstraRoute.COUNCIL) }
                QuickActionPill("Research", Icons.Default.TravelExplore, AstraEmerald, "qa_research") { onNavigate(AstraRoute.RESEARCH) }
                QuickActionPill("Studio", Icons.Default.Brush, AstraAmethyst, "qa_studio") { onNavigate(AstraRoute.STUDIO) }
                QuickActionPill("Providers", Icons.Default.Settings, AstraAmber, "qa_providers") { onNavigate(AstraRoute.PROVIDERS) }
            }
        }

        // Live Workspace Metrics
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile("CHATS", "${summary.conversationsCount}", AstraCyan, Modifier.weight(1f)) { onNavigate(AstraRoute.CHAT) }
                MetricTile("TASKS", "${summary.openTasksCount}", AstraAmber, Modifier.weight(1f)) { onNavigate(AstraRoute.NEXUS) }
                MetricTile("MEMORY", "${summary.memoriesCount}", AstraEmerald, Modifier.weight(1f)) { onNavigate(AstraRoute.MEMORY) }
                MetricTile("AGENTS", "${summary.agentRunsCount}", AstraViolet, Modifier.weight(1f)) { onNavigate(AstraRoute.AGENTS) }
            }
        }

        // Divisions Grid (2 columns)
        item {
            AstraSectionHeader(
                title = "Ecosystem Divisions",
                actionLabel = "Matrix",
                onAction = { onNavigate(AstraRoute.SECURITY) }
            )
        }

        val rows = divisions.chunked(2)
        items(rows.size) { rowIndex ->
            val pair = rows[rowIndex]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { div ->
                    DivisionCard(
                        item = div,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(div.route) }
                    )
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = AstraTextPrimary)
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassPanel(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 8.dp),
        borderColor = accent.copy(alpha = 0.30f)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AstraTextSecondary
            )
        }
    }
}

@Composable
private fun DivisionCard(
    item: DivisionItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassPanel(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("division_card_${item.id}"),
        contentPadding = PaddingValues(14.dp),
        borderColor = AstraBorder.copy(alpha = 0.72f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = CircleShape,
                color = item.accent.copy(alpha = 0.16f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.title,
                        tint = item.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = item.badge,
                style = MaterialTheme.typography.labelSmall,
                color = item.accent
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium,
            color = AstraTextPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = item.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = AstraTextSecondary,
            maxLines = 2
        )
    }
}
