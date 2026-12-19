package com.example.astra.ai

import com.example.astra.security.PromptGuard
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

/**
 * Real HTTP adapter supporting OpenAI, xAI Grok, DeepSeek, and custom OpenAI-compatible endpoints.
 */
class OpenAiCompatibleAdapter(
    override val providerId: ProviderId,
    private val vault: SecureVault,
    private val secretSlot: String,
    private val baseUrlProvider: () -> String
) : AiProviderAdapter {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    override fun isConfigured(): Boolean =
        vault.hasSecret(secretSlot) && baseUrlProvider().isNotBlank()

    private fun buildEndpoint(): String {
        val raw = baseUrlProvider().trim().trimEnd('/')
        return if (raw.endsWith("/chat/completions")) raw else "$raw/chat/completions"
    }

    private fun buildPayload(request: AiRequest, stream: Boolean): JSONObject {
        val messages = JSONArray()
        if (request.systemPrompt.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", request.systemPrompt))
        }
        request.history.takeLast(14).forEach { turn ->
            val role = if (turn.role == "model" || turn.role == "assistant") "assistant" else "user"
            messages.put(JSONObject().put("role", role).put("content", turn.content))
        }
        messages.put(JSONObject().put("role", "user").put("content", request.prompt))
        return JSONObject()
            .put("model", request.modelId)
            .put("messages", messages)
            .put("stream", stream)
    }

    override fun streamGenerate(request: AiRequest): Flow<String> = flow {
        val apiKey = vault.getSecret(secretSlot)
            ?: throw IllegalStateException("${providerId.displayName} API key is not configured.")
        val endpoint = PromptGuard.validatePublicHttpUrl(buildEndpoint()).getOrThrow()
        val body = buildPayload(request, stream = true).toString()
            .toRequestBody("application/json".toMediaType())

        val httpReq = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Accept", "text/event-stream")
            .post(body)
            .build()

        client.newCall(httpReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                val errBody = resp.body?.string()?.take(300).orEmpty()
                throw IllegalStateException("${providerId.displayName} HTTP ${resp.code}: $errBody")
            }
            val source = resp.body?.source() ?: throw IllegalStateException("Empty response stream")
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                if (data == "[DONE]") break
                if (data.isBlank()) continue
                val json = try { JSONObject(data) } catch (_: Exception) { continue }
                val delta = json.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("delta")
                    ?.optString("content")
                    .orEmpty()
                if (delta.isNotEmpty()) emit(delta)
            }
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun generate(request: AiRequest): AiResponse = withContext(Dispatchers.IO) {
        val apiKey = vault.getSecret(secretSlot)
            ?: throw IllegalStateException("${providerId.displayName} API key is not configured.")
        val endpoint = PromptGuard.validatePublicHttpUrl(buildEndpoint()).getOrThrow()
        val start = System.currentTimeMillis()
        val body = buildPayload(request, stream = false).toString()
            .toRequestBody("application/json".toMediaType())
        val httpReq = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $apiKey")
            .post(body)
            .build()

        client.newCall(httpReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("${providerId.displayName} HTTP ${resp.code}: ${raw.take(300)}")
            }
            val json = JSONObject(raw)
            val content = json.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                .orEmpty()
            val tokens = json.optJSONObject("usage")?.optLong("total_tokens", 0L) ?: 0L
            AiResponse(
                text = content,
                modelId = request.modelId,
                providerId = providerId,
                latencyMs = System.currentTimeMillis() - start,
                tokenCount = tokens
            )
        }
    }

    override suspend fun testConnectivity(modelId: String): ConnectivityResult {
        if (!isConfigured()) {
            return ConnectivityResult(false, "API key or endpoint URL missing.", 0L)
        }
        val start = System.currentTimeMillis()
        return try {
            val res = generate(AiRequest(prompt = "Reply with: OK", modelId = modelId, maxTokens = 16))
            ConnectivityResult(res.text.isNotBlank(), "Connected (${res.latencyMs} ms)", res.latencyMs)
        } catch (e: Exception) {
            ConnectivityResult(false, e.localizedMessage ?: "Connection failed", System.currentTimeMillis() - start)
        }
    }
}
