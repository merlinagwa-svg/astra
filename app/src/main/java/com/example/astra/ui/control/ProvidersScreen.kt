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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.astra.ai.ProviderId
import com.example.astra.data.repository.AstraPrefs
import com.example.astra.security.SecureVault
import com.example.astra.ui.components.AstraSectionHeader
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
fun ProvidersScreen(
    prefs: AstraPrefs,
    vault: SecureVault,
    testStatuses: Map<String, String>,
    onBack: () -> Unit,
    onSaveKey: (slot: String, value: String, providerLabel: String) -> Unit,
    onRemoveKey: (slot: String, providerLabel: String) -> Unit,
    onToggleProvider: (providerId: String, enabled: Boolean) -> Unit,
    onSaveCustomEndpoint: (url: String, model: String) -> Unit,
    onTestProvider: (ProviderId, modelId: String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(AstraVoid)) {
        AstraTopBar(
            title = "Providers & API Vault",
            subtitle = "Encrypted with Android Keystore AES-256-GCM",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Built-in Gemini
            item {
                GlassPanel(borderColor = AstraEmerald.copy(alpha = 0.5f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Google Gemini (Built-in)", style = MaterialTheme.typography.titleMedium, color = AstraTextPrimary)
                        AstraStatusBadge("NO KEY NEEDED", AstraEmerald)
                    }
                    Text("Models: gemini-4-hydrogen, gemini-3.5-flash-lite, gemini-3.8-flash, gemini-nano-banana-2.1", style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                    testStatuses[ProviderId.GEMINI.name]?.let {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(it, style = MaterialTheme.typography.labelSmall, color = AstraCyan)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onTestProvider(ProviderId.GEMINI, "gemini-3.5-flash-lite") },
                        modifier = Modifier.height(48.dp).testTag("test_gemini_button")
                    ) { Text("Test Connectivity") }
                }
            }

            item { AstraSectionHeader("External AI Providers (Optional)") }

            item {
                ProviderKeyCard(
                    title = "OpenAI",
                    hint = "sk-...",
                    slot = SecureVault.SLOT_OPENAI,
                    providerId = ProviderId.OPENAI,
                    testModelId = "gpt-4o-mini",
                    enabled = ProviderId.OPENAI.name in prefs.enabledProviders,
                    masked = vault.maskedPreview(SecureVault.SLOT_OPENAI),
                    configured = vault.hasSecret(SecureVault.SLOT_OPENAI),
                    status = testStatuses[ProviderId.OPENAI.name],
                    onSave = onSaveKey,
                    onRemove = onRemoveKey,
                    onToggle = onToggleProvider,
                    onTest = onTestProvider
                )
            }
            item {
                ProviderKeyCard(
                    title = "Anthropic Claude",
                    hint = "sk-ant-...",
                    slot = SecureVault.SLOT_ANTHROPIC,
                    providerId = ProviderId.ANTHROPIC,
                    testModelId = "claude-sonnet-4-20250514",
                    enabled = ProviderId.ANTHROPIC.name in prefs.enabledProviders,
                    masked = vault.maskedPreview(SecureVault.SLOT_ANTHROPIC),
                    configured = vault.hasSecret(SecureVault.SLOT_ANTHROPIC),
                    status = testStatuses[ProviderId.ANTHROPIC.name],
                    onSave = onSaveKey,
                    onRemove = onRemoveKey,
                    onToggle = onToggleProvider,
                    onTest = onTestProvider
                )
            }
            item {
                ProviderKeyCard(
                    title = "xAI Grok",
                    hint = "xai-...",
                    slot = SecureVault.SLOT_GROK,
                    providerId = ProviderId.GROK,
                    testModelId = "grok-2-latest",
                    enabled = ProviderId.GROK.name in prefs.enabledProviders,
                    masked = vault.maskedPreview(SecureVault.SLOT_GROK),
                    configured = vault.hasSecret(SecureVault.SLOT_GROK),
                    status = testStatuses[ProviderId.GROK.name],
                    onSave = onSaveKey,
                    onRemove = onRemoveKey,
                    onToggle = onToggleProvider,
                    onTest = onTestProvider
                )
            }
            item {
                ProviderKeyCard(
                    title = "DeepSeek",
                    hint = "sk-...",
                    slot = SecureVault.SLOT_DEEPSEEK,
                    providerId = ProviderId.DEEPSEEK,
                    testModelId = "deepseek-chat",
                    enabled = ProviderId.DEEPSEEK.name in prefs.enabledProviders,
                    masked = vault.maskedPreview(SecureVault.SLOT_DEEPSEEK),
                    configured = vault.hasSecret(SecureVault.SLOT_DEEPSEEK),
                    status = testStatuses[ProviderId.DEEPSEEK.name],
                    onSave = onSaveKey,
                    onRemove = onRemoveKey,
                    onToggle = onToggleProvider,
                    onTest = onTestProvider
                )
            }

            // Custom OpenAI-compatible Endpoint
            item {
                var url by remember(prefs.customEndpointUrl) { mutableStateOf(prefs.customEndpointUrl) }
                var model by remember(prefs.customModelName) { mutableStateOf(prefs.customModelName) }
                var key by remember { mutableStateOf("") }
                GlassPanel {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Custom OpenAI-Compatible", style = MaterialTheme.typography.titleMedium, color = AstraTextPrimary)
                        Switch(
                            checked = ProviderId.CUSTOM.name in prefs.enabledProviders,
                            onCheckedChange = { onToggleProvider(ProviderId.CUSTOM.name, it) }
                        )
                    }
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Base URL (https://.../v1)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(value = key, onValueChange = { key = it }, label = { Text("API Key (${vault.maskedPreview(SecureVault.SLOT_CUSTOM)})") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onSaveCustomEndpoint(url, model)
                                if (key.isNotBlank()) {
                                    onSaveKey(SecureVault.SLOT_CUSTOM, key, "Custom Endpoint")
                                    key = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AstraCyan, contentColor = AstraVoid),
                            modifier = Modifier.height(48.dp)
                        ) { Text("Save") }
                        OutlinedButton(
                            onClick = { onTestProvider(ProviderId.CUSTOM, model) },
                            modifier = Modifier.height(48.dp)
                        ) { Text("Test") }
                    }
                    testStatuses[ProviderId.CUSTOM.name]?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = AstraCyan)
                    }
                }
            }

            item { AstraSectionHeader("Live Web Search Providers") }

            item {
                SearchKeyCard(
                    title = "Brave Search API",
                    slot = SecureVault.SLOT_BRAVE_SEARCH,
                    masked = vault.maskedPreview(SecureVault.SLOT_BRAVE_SEARCH),
                    configured = vault.hasSecret(SecureVault.SLOT_BRAVE_SEARCH),
                    onSave = onSaveKey,
                    onRemove = onRemoveKey
                )
            }
            item {
                SearchKeyCard(
                    title = "Google Programmable Search Key",
                    slot = SecureVault.SLOT_GOOGLE_SEARCH,
                    masked = vault.maskedPreview(SecureVault.SLOT_GOOGLE_SEARCH),
                    configured = vault.hasSecret(SecureVault.SLOT_GOOGLE_SEARCH),
                    onSave = onSaveKey,
                    onRemove = onRemoveKey
                )
            }
            item {
                SearchKeyCard(
                    title = "Google Search Engine ID (CX)",
                    slot = SecureVault.SLOT_GOOGLE_CX,
                    masked = vault.maskedPreview(SecureVault.SLOT_GOOGLE_CX),
                    configured = vault.hasSecret(SecureVault.SLOT_GOOGLE_CX),
                    onSave = onSaveKey,
                    onRemove = onRemoveKey
                )
            }
        }
    }
}

@Composable
private fun ProviderKeyCard(
    title: String,
    hint: String,
    slot: String,
    providerId: ProviderId,
    testModelId: String,
    enabled: Boolean,
    masked: String,
    configured: Boolean,
    status: String?,
    onSave: (String, String, String) -> Unit,
    onRemove: (String, String) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onTest: (ProviderId, String) -> Unit
) {
    var draftKey by remember { mutableStateOf("") }
    GlassPanel {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = AstraTextPrimary)
                AstraStatusBadge(if (configured) "SAVED: $masked" else "NEEDS API KEY", if (configured) AstraEmerald else AstraAmber)
            }
            Switch(checked = enabled, onCheckedChange = { onToggle(providerId.name, it) })
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = draftKey,
            onValueChange = { draftKey = it },
            label = { Text("Enter $title API key ($hint)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (draftKey.isNotBlank()) {
                        onSave(slot, draftKey, title)
                        draftKey = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AstraCyan, contentColor = AstraVoid),
                modifier = Modifier.height(48.dp)
            ) { Text("Save Key") }
            if (configured) {
                OutlinedButton(onClick = { onTest(providerId, testModelId) }, modifier = Modifier.height(48.dp)) { Text("Test") }
                OutlinedButton(onClick = { onRemove(slot, title) }, modifier = Modifier.height(48.dp)) { Text("Remove", color = AstraRose) }
            }
        }
        if (!status.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(status, style = MaterialTheme.typography.labelSmall, color = AstraCyan)
        }
    }
}

@Composable
private fun SearchKeyCard(
    title: String,
    slot: String,
    masked: String,
    configured: Boolean,
    onSave: (String, String, String) -> Unit,
    onRemove: (String, String) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    GlassPanel {
        Text(title, style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary)
        Text(if (configured) "Configured: $masked" else "Not configured", style = MaterialTheme.typography.labelSmall, color = if (configured) AstraEmerald else AstraAmber)
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            label = { Text("Value") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (draft.isNotBlank()) {
                        onSave(slot, draft, title)
                        draft = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AstraEmerald, contentColor = AstraVoid),
                modifier = Modifier.height(48.dp)
            ) { Text("Save") }
            if (configured) {
                OutlinedButton(onClick = { onRemove(slot, title) }, modifier = Modifier.height(48.dp)) { Text("Remove", color = AstraRose) }
            }
        }
    }
}
