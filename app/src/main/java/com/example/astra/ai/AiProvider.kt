package com.example.astra.ai

import android.graphics.Bitmap
import kotlinx.coroutines.flow.Flow

enum class ProviderId(val displayName: String, val shortLabel: String) {
    GEMINI("Google Gemini", "Gemini"),
    OPENAI("OpenAI", "OpenAI"),
    ANTHROPIC("Anthropic Claude", "Claude"),
    GROK("xAI Grok", "Grok"),
    DEEPSEEK("DeepSeek", "DeepSeek"),
    CUSTOM("Custom OpenAI-Compatible", "Custom");

    companion object {
        fun safeParse(raw: String): ProviderId =
            entries.firstOrNull { it.name == raw } ?: GEMINI
    }
}

data class AiCapabilities(
    val streaming: Boolean = true,
    val vision: Boolean = false,
    val coding: Boolean = true,
    val reasoning: Boolean = false,
    val research: Boolean = true,
    val imageGeneration: Boolean = false
)

data class ModelSpec(
    val id: String,
    val provider: ProviderId,
    val displayName: String,
    val description: String,
    val capabilities: AiCapabilities,
    val tier: String
)

data class ChatTurn(
    val role: String, // "user" or "model"
    val content: String
)

data class AiRequest(
    val prompt: String,
    val modelId: String,
    val systemPrompt: String = "",
    val history: List<ChatTurn> = emptyList(),
    val imageBitmap: Bitmap? = null,
    val maxTokens: Int = 2048
)

data class AiResponse(
    val text: String,
    val modelId: String,
    val providerId: ProviderId,
    val latencyMs: Long,
    val tokenCount: Long = 0L,
    val fallbackUsed: Boolean = false,
    val fallbackNote: String = ""
)

data class ConnectivityResult(
    val ok: Boolean,
    val message: String,
    val latencyMs: Long
)

interface AiProviderAdapter {
    val providerId: ProviderId
    fun isConfigured(): Boolean
    fun streamGenerate(request: AiRequest): Flow<String>
    suspend fun generate(request: AiRequest): AiResponse
    suspend fun testConnectivity(modelId: String): ConnectivityResult
}
