package com.example.astra.ui.research

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.astra.data.model.ResearchMode
import com.example.astra.data.model.ResearchReport
import com.example.astra.research.ResearchOutput
import com.example.astra.ui.components.AstraGradientButton
import com.example.astra.ui.components.AstraMarkdownView
import com.example.astra.ui.components.AstraSectionHeader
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
import com.example.ui.theme.AstraVoid

@Composable
fun ResearchScreen(
    hasSearchKey: Boolean,
    savedReports: List<ResearchReport>,
    isRunning: Boolean,
    latestOutput: ResearchOutput?,
    errorMessage: String?,
    onBack: () -> Unit,
    onRunResearch: (query: String, mode: ResearchMode, domainFilter: String) -> Unit,
    onDeleteReport: (String) -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var domainFilter by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(ResearchMode.QUICK) }

    Column(modifier = Modifier.fillMaxSize().background(AstraVoid)) {
        AstraTopBar(
            title = "ASTRA Research",
            subtitle = if (hasSearchKey) "Live Web Search API active" else "Direct URL Live • Search Key Optional",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GlassPanel {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ResearchMode.entries.forEach { m ->
                            FilterChip(
                                selected = mode == m,
                                onClick = { mode = m },
                                label = { Text(m.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = {
                            Text(if (mode == ResearchMode.DIRECT_URL) "Public HTTPS URL to inspect" else "Research question or topic")
                        },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("research_query_input")
                    )
                    if (mode != ResearchMode.DIRECT_URL) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = domainFilter,
                            onValueChange = { domainFilter = it },
                            label = { Text("Optional domain filter (e.g. developer.android.com)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (!hasSearchKey && mode != ResearchMode.DIRECT_URL) {
                        Spacer(modifier = Modifier.height(8.dp))
                        AstraStatusBadge("NO SEARCH KEY: OFFLINE BRIEFING (NO FAKE URLS)", AstraAmber)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    AstraGradientButton(
                        text = if (isRunning) "Researching..." else "Execute Research",
                        icon = Icons.Default.TravelExplore,
                        enabled = !isRunning && query.isNotBlank(),
                        onClick = { onRunResearch(query.trim(), mode, domainFilter.trim()) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "research_run_button"
                    )
                }
            }

            if (isRunning) {
                item {
                    GlassPanel(borderColor = AstraEmerald.copy(alpha = 0.5f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AstraEmerald)
                            Text("Running research pipeline & isolating retrieved data...", style = MaterialTheme.typography.bodySmall, color = AstraTextPrimary)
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

            latestOutput?.let { out ->
                item {
                    GlassPanel(borderColor = AstraCyan.copy(alpha = 0.5f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AstraStatusBadge(out.mode.label.uppercase(), AstraCyan)
                            IconButton(
                                onClick = {
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "# ${out.query}\nSource: ${out.providerUsed}\n\n${out.reportMarkdown}")
                                    }
                                    context.startActivity(Intent.createChooser(send, "Export Research Report"))
                                }
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Export report", tint = AstraCyan)
                            }
                        }
                        Text(out.providerUsed, style = MaterialTheme.typography.labelSmall, color = AstraTextSecondary)
                        Spacer(modifier = Modifier.height(6.dp))
                        out.stageLog.forEach { step ->
                            Text(step, style = MaterialTheme.typography.labelSmall, color = AstraEmerald)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        AstraMarkdownView(text = out.reportMarkdown)
                    }
                }

                if (out.sources.isNotEmpty()) {
                    item { AstraSectionHeader("Retrieved Sources (${out.sources.size})") }
                    items(out.sources) { src ->
                        GlassPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (src.url.startsWith("http")) {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(src.url)))
                                        }
                                    }
                                },
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(src.title, style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary)
                                    Text(src.domain, style = MaterialTheme.typography.labelSmall, color = AstraCyan)
                                    if (!src.accessible) {
                                        Text(src.errorNote, style = MaterialTheme.typography.labelSmall, color = AstraRose)
                                    }
                                }
                                Icon(Icons.Default.OpenInNew, contentDescription = "Open source", tint = AstraTextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            if (savedReports.isEmpty() && latestOutput == null && !isRunning) {
                item {
                    EmptyAstraState(
                        icon = Icons.Default.TravelExplore,
                        title = "Verified Intelligence Research",
                        message = "Paste any public HTTPS URL for instant extraction, or add a Brave / Google Programmable Search key in Providers for live web search."
                    )
                }
            }

            if (savedReports.isNotEmpty()) {
                item { AstraSectionHeader("Saved Reports (${savedReports.size})") }
                items(savedReports, key = { it.id }) { rep ->
                    GlassPanel(contentPadding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rep.query, style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary, maxLines = 2)
                                Text("${rep.mode} • ${rep.sourceCount} sources • ${rep.providerUsed}", style = MaterialTheme.typography.labelSmall, color = AstraCyan)
                            }
                            IconButton(onClick = { onDeleteReport(rep.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete report", tint = AstraTextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(rep.summary.take(260), style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                    }
                }
            }
        }
    }
}
