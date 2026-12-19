package com.example.astra.ui.developer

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Http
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.astra.ui.components.AstraGradientButton
import com.example.astra.ui.components.AstraMarkdownView
import com.example.astra.ui.components.AstraStatusBadge
import com.example.astra.ui.components.AstraTopBar
import com.example.astra.ui.components.GlassPanel
import com.example.ui.theme.AstraAmber
import com.example.ui.theme.AstraCyan
import com.example.ui.theme.AstraElectricBlue
import com.example.ui.theme.AstraEmerald
import com.example.ui.theme.AstraRose
import com.example.ui.theme.AstraTextPrimary
import com.example.ui.theme.AstraTextSecondary
import com.example.ui.theme.AstraVoid
import com.example.ui.theme.JetBrainsMonoFontFamily

private val devStages = listOf("PLAN", "IMPLEMENT", "DEBUG", "TEST", "REVIEW", "DOCUMENT")

@Composable
fun DeveloperScreen(
    isLoading: Boolean,
    outputMarkdown: String?,
    errorMessage: String?,
    apiTestResult: String?,
    isTestingApi: Boolean,
    onBack: () -> Unit,
    onRunDevTask: (stage: String, codeOrSpec: String) -> Unit,
    onTestHttpEndpoint: (method: String, url: String) -> Unit
) {
    var modeApiTester by remember { mutableStateOf(false) }
    var stage by remember { mutableStateOf("PLAN") }
    var codeInput by remember { mutableStateOf("") }
    var apiUrl by remember { mutableStateOf("https://api.github.com/zen") }
    var apiMethod by remember { mutableStateOf("GET") }

    Column(modifier = Modifier.fillMaxSize().background(AstraVoid)) {
        AstraTopBar(
            title = "ASTRA Developer",
            subtitle = "PLAN → IMPLEMENT → TEST → REVIEW → DOCUMENT",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !modeApiTester, onClick = { modeApiTester = false }, label = { Text("Code Workflow") })
                    FilterChip(selected = modeApiTester, onClick = { modeApiTester = true }, label = { Text("Live API Tester") })
                }
            }

            if (!modeApiTester) {
                item {
                    GlassPanel {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            devStages.forEach { s ->
                                FilterChip(selected = stage == s, onClick = { stage = s }, label = { Text(s, style = MaterialTheme.typography.labelSmall) })
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it },
                            label = { Text("Paste code, error trace, or engineering spec") },
                            textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 12.5.sp, color = AstraTextPrimary),
                            minLines = 5,
                            maxLines = 12,
                            modifier = Modifier.fillMaxWidth().testTag("dev_code_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        AstraGradientButton(
                            text = if (isLoading) "Analyzing..." else "Run $stage Stage",
                            icon = Icons.Default.Code,
                            enabled = !isLoading && codeInput.isNotBlank(),
                            onClick = { onRunDevTask(stage, codeInput.trim()) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "dev_run_button"
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Note: Analysis runs via AI without executing arbitrary code on device.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AstraAmber
                        )
                    }
                }

                if (isLoading) {
                    item {
                        GlassPanel {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AstraElectricBlue)
                                Text("Running $stage engineering review...", style = MaterialTheme.typography.bodySmall, color = AstraTextPrimary)
                            }
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    item { GlassPanel(borderColor = AstraRose.copy(alpha = 0.5f)) { Text(errorMessage, color = AstraRose, style = MaterialTheme.typography.bodySmall) } }
                }

                if (!outputMarkdown.isNullOrBlank()) {
                    item {
                        GlassPanel(borderColor = AstraElectricBlue.copy(alpha = 0.5f)) {
                            AstraStatusBadge("$stage RESULT", AstraElectricBlue)
                            Spacer(modifier = Modifier.height(8.dp))
                            AstraMarkdownView(text = outputMarkdown)
                        }
                    }
                }
            } else {
                item {
                    GlassPanel {
                        AstraStatusBadge("PUBLIC HTTP/HTTPS SANDBOX", AstraEmerald)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("GET", "HEAD").forEach { m ->
                                FilterChip(selected = apiMethod == m, onClick = { apiMethod = m }, label = { Text(m, style = MaterialTheme.typography.labelSmall) })
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = apiUrl,
                            onValueChange = { apiUrl = it },
                            label = { Text("Public API Endpoint URL") },
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 12.5.sp, color = AstraTextPrimary),
                            modifier = Modifier.fillMaxWidth().testTag("dev_api_url_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        AstraGradientButton(
                            text = if (isTestingApi) "Sending Request..." else "Send HTTP Request",
                            icon = Icons.Default.Http,
                            enabled = !isTestingApi && apiUrl.isNotBlank(),
                            onClick = { onTestHttpEndpoint(apiMethod, apiUrl.trim()) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "dev_api_send_button"
                        )
                    }
                }
                if (!apiTestResult.isNullOrBlank()) {
                    item {
                        GlassPanel(borderColor = AstraCyan.copy(alpha = 0.45f)) {
                            Text("Response", style = MaterialTheme.typography.labelMedium, color = AstraCyan)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                apiTestResult,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = AstraTextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
