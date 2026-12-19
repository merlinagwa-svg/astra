package com.example.astra.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

class GeminiAiLogicAdapter : AiProviderAdapter {
    override val providerId: ProviderId = ProviderId.GEMINI

    override fun isConfigured(): Boolean = true

    private fun buildModel(modelName: String, systemPrompt: String = ""): GenerativeModel {
        // Match ThinkingLevel strictly to each model's supported values:
        // gemini-4-hydrogen & gemini-3.8-flash reject MINIMAL (HTTP 400), so use LOW.
        // gemini-3.5-flash-lite supports MINIMAL for ultra-low latency & fallback.
        val level = if (modelName == "gemini-3.5-flash-lite") ThinkingLevel.MINIMAL else ThinkingLevel.LOW
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = if (systemPrompt.isNotBlank()) {
                content { text(systemPrompt) }
            } else null
        )
    }

    private val defaultImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = ModelCatalog.IMAGE_GEN_MODEL_ID,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    override fun streamGenerate(request: AiRequest): Flow<String> = flow {
        val targetModel = request.modelId.ifBlank { PRIMARY_MODEL }
        val attemptModels = if (targetModel != FALLBACK_MODEL) {
            listOf(targetModel to PRIMARY_TIMEOUT_MS, FALLBACK_MODEL to FALLBACK_TIMEOUT_MS)
        } else {
            listOf(FALLBACK_MODEL to FALLBACK_TIMEOUT_MS)
        }

        var lastError: Exception? = null
        for ((index, pair) in attemptModels.withIndex()) {
            val (modelName, timeoutMs) = pair
            var emittedAny = false
            try {
                withTimeout(timeoutMs) {
                    val model = buildModel(modelName, request.systemPrompt)
                    val stream = if (request.imageBitmap != null) {
                        val payload = content {
                            image(request.imageBitmap)
                            text(request.prompt)
                        }
                        model.generateContentStream(payload)
                    } else if (request.history.isNotEmpty()) {
                        val sdkHistory = request.history.takeLast(16).map { turn ->
                            val r = if (turn.role == "model" || turn.role == "assistant") "model" else "user"
                            content(r) { text(turn.content) }
                        }
                        val chat = model.startChat(history = sdkHistory)
                        chat.sendMessageStream(request.prompt)
                    } else {
                        model.generateContentStream(request.prompt)
                    }

                    stream.collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            emittedAny = true
                            emit(delta)
                        }
                    }
                }
                return@flow
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                lastError = e
                Log.w(TAG, "Model $modelName timed out after ${timeoutMs}ms")
                if (emittedAny || index == attemptModels.lastIndex) throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (emittedAny || index == attemptModels.lastIndex || !isTransientFailure(e)) {
                    throw e
                }
                Log.w(TAG, "Primary model $modelName hit transient failure; failing over to fallback", e)
            }
        }
        if (lastError != null) throw lastError
    }

    override suspend fun generate(request: AiRequest): AiResponse {
        val start = System.currentTimeMillis()
        val targetModel = request.modelId.ifBlank { PRIMARY_MODEL }
        var usedModel = targetModel
        var fallbackUsed = false
        var fallbackNote = ""

        val text = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                runUnary(buildModel(targetModel, request.systemPrompt), request)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (targetModel == FALLBACK_MODEL) throw e
            usedModel = FALLBACK_MODEL
            fallbackUsed = true
            fallbackNote = "$targetModel timed out; automatically fell back to $FALLBACK_MODEL."
            withTimeout(FALLBACK_TIMEOUT_MS) {
                runUnary(buildModel(FALLBACK_MODEL, request.systemPrompt), request)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e) || targetModel == FALLBACK_MODEL) throw e
            usedModel = FALLBACK_MODEL
            fallbackUsed = true
            fallbackNote = "$targetModel unavailable (${e.message?.take(60)}); fell back to $FALLBACK_MODEL."
            withTimeout(FALLBACK_TIMEOUT_MS) {
                runUnary(buildModel(FALLBACK_MODEL, request.systemPrompt), request)
            }
        }

        val elapsed = System.currentTimeMillis() - start
        return AiResponse(
            text = text,
            modelId = usedModel,
            providerId = ProviderId.GEMINI,
            latencyMs = elapsed,
            fallbackUsed = fallbackUsed,
            fallbackNote = fallbackNote
        )
    }

    private suspend fun runUnary(model: GenerativeModel, request: AiRequest): String {
        val resp = if (request.imageBitmap != null) {
            model.generateContent(
                content {
                    image(request.imageBitmap)
                    text(request.prompt)
                }
            )
        } else {
            model.generateContent(request.prompt)
        }
        return resp.text.orEmpty()
    }

    override suspend fun testConnectivity(modelId: String): ConnectivityResult {
        val start = System.currentTimeMillis()
        return try {
            val model = buildModel(modelId.ifBlank { FALLBACK_MODEL })
            val res = withTimeout(20_000L) { model.generateContent("Reply with exactly: ASTRA_OK") }
            val ms = System.currentTimeMillis() - start
            val ok = !res.text.isNullOrBlank()
            ConnectivityResult(ok, if (ok) "Connected via Firebase AI Logic ($ms ms)" else "Empty response", ms)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val ms = System.currentTimeMillis() - start
            ConnectivityResult(false, e.localizedMessage ?: "Connection failed", ms)
        }
    }

    suspend fun generateImage(prompt: String, inputBitmap: Bitmap? = null): Bitmap? {
        return withTimeout(60_000L) {
            val response = if (inputBitmap != null) {
                defaultImageModel.generateContent(
                    content {
                        image(inputBitmap)
                        text(prompt)
                    }
                )
            } else {
                defaultImageModel.generateContent(prompt)
            }
            response.candidates.firstOrNull()
                ?.content?.parts
                ?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image
        }
    }

    companion object {
        private const val TAG = "GeminiAiLogicAdapter"
        const val PRIMARY_MODEL = "gemini-4-hydrogen"
        const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private val TRANSIENT_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }
}
