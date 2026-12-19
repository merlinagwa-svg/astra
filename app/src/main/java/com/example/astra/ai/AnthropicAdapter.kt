package com.example.astra.ai

import com.example.astra.security.SecureVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class AnthropicAdapter(
    private val vault: SecureVault
) : AiProviderAdapter {
    override val providerId: ProviderId = ProviderId.ANTHROPIC

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    override fun isConfigured(): Boolean = vault.hasSecret(SecureVault.SLOT_ANTHROPIC)

    private fun buildPayload(request: AiRequest, stream: Boolean): JSONObject {
        val messages = JSONArray()
        request.history.takeLast(14).forEach { turn ->
            val role = if (turn.role == "model" || turn.role == "assistant") "assistant" else "user"
            messages.put(JSONObject().put("role", role).put("content", turn.content))
        }
        messages.put(JSONObject().put("role", "user").put("content", request.prompt))

        return JSONObject()
            .put("model", request.modelId)
            .put("max_tokens", request.maxTokens.coerceIn(64, 4096))
            .put("stream", stream)
            .put("messages", messages)
            .apply {
                if (request.systemPrompt.isNotBlank()) put("system", request.systemPrompt)
            }
    }

    override fun streamGenerate(request: AiRequest): Flow<String> = flow {
        val apiKey = vault.getSecret(SecureVault.SLOT_ANTHROPIC)
            ?: throw IllegalStateException("Anthropic API key is not configured.")
        val body = buildPayload(request, stream = true).toString()
            .toRequestBody("application/json".toMediaType())
        val httpReq = Request.Builder()
            .url(ENDPOINT)
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", API_VERSION)
            .addHeader("Accept", "text/event-stream")
            .post(body)
            .build()

        client.newCall(httpReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                val errBody = resp.body?.string()?.take(300).orEmpty()
                throw IllegalStateException("Anthropic HTTP ${resp.code}: $errBody")
            }
            val source = resp.body?.source() ?: throw IllegalStateException("Empty Anthropic stream")
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                if (data.isBlank()) continue
                val json = try { JSONObject(data) } catch (_: Exception) { continue }
                if (json.optString("type") == "content_block_delta") {
                    val text = json.optJSONObject("delta")?.optString("text").orEmpty()
                    if (text.isNotEmpty()) emit(text)
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun generate(request: AiRequest): AiResponse = withContext(Dispatchers.IO) {
        val apiKey = vault.getSecret(SecureVault.SLOT_ANTHROPIC)
            ?: throw IllegalStateException("Anthropic API key is not configured.")
        val start = System.currentTimeMillis()
        val body = buildPayload(request, stream = false).toString()
            .toRequestBody("application/json".toMediaType())
        val httpReq = Request.Builder()
            .url(ENDPOINT)
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", API_VERSION)
            .post(body)
            .build()

        client.newCall(httpReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Anthropic HTTP ${resp.code}: ${raw.take(300)}")
            }
            val json = JSONObject(raw)
            val content = json.optJSONArray("content")
                ?.optJSONObject(0)
                ?.optString("text")
                .orEmpty()
            val usage = json.optJSONObject("usage")
            val totalTokens = (usage?.optLong("input_tokens", 0L) ?: 0L) +
                (usage?.optLong("output_tokens", 0L) ?: 0L)
            AiResponse(
                text = content,
                modelId = request.modelId,
                providerId = ProviderId.ANTHROPIC,
                latencyMs = System.currentTimeMillis() - start,
                tokenCount = totalTokens
            )
        }
    }

    override suspend fun testConnectivity(modelId: String): ConnectivityResult {
        if (!isConfigured()) return ConnectivityResult(false, "Anthropic API key missing.", 0L)
        val start = System.currentTimeMillis()
        return try {
            val res = generate(AiRequest(prompt = "Reply with OK", modelId = modelId, maxTokens = 64))
            ConnectivityResult(res.text.isNotBlank(), "Connected (${res.latencyMs} ms)", res.latencyMs)
        } catch (e: Exception) {
            ConnectivityResult(false, e.localizedMessage ?: "Connection failed", System.currentTimeMillis() - start)
        }
    }

    companion object {
        private const val ENDPOINT = "https://api.anthropic.com/v1/messages"
        private const val API_VERSION = "2023-06-01"
    }
}
