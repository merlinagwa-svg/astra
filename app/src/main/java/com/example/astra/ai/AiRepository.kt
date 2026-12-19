package com.example.astra.ai

import android.graphics.Bitmap
import com.example.astra.data.repository.AstraPrefs
import com.example.astra.security.SecureVault
import kotlinx.coroutines.flow.Flow

class AiRepository(
    val vault: SecureVault,
    private val customEndpointProvider: () -> String,
    private val enabledProvidersProvider: () -> Set<String>
) {
    val geminiAdapter = GeminiAiLogicAdapter()
    private val openAiAdapter = OpenAiCompatibleAdapter(
        providerId = ProviderId.OPENAI,
        vault = vault,
        secretSlot = SecureVault.SLOT_OPENAI,
        baseUrlProvider = { "https://api.openai.com/v1" }
    )
    private val grokAdapter = OpenAiCompatibleAdapter(
        providerId = ProviderId.GROK,
        vault = vault,
        secretSlot = SecureVault.SLOT_GROK,
        baseUrlProvider = { "https://api.x.ai/v1" }
    )
    private val deepSeekAdapter = OpenAiCompatibleAdapter(
        providerId = ProviderId.DEEPSEEK,
        vault = vault,
        secretSlot = SecureVault.SLOT_DEEPSEEK,
        baseUrlProvider = { "https://api.deepseek.com/v1" }
    )
    private val customAdapter = OpenAiCompatibleAdapter(
        providerId = ProviderId.CUSTOM,
        vault = vault,
        secretSlot = SecureVault.SLOT_CUSTOM,
        baseUrlProvider = customEndpointProvider
    )
    private val anthropicAdapter = AnthropicAdapter(vault)

    val councilEngine = AiCouncilEngine(this)

    fun adapterFor(providerId: ProviderId): AiProviderAdapter = when (providerId) {
        ProviderId.GEMINI -> geminiAdapter
        ProviderId.OPENAI -> openAiAdapter
        ProviderId.ANTHROPIC -> anthropicAdapter
        ProviderId.GROK -> grokAdapter
        ProviderId.DEEPSEEK -> deepSeekAdapter
        ProviderId.CUSTOM -> customAdapter
    }

    fun isProviderUsable(providerId: ProviderId): Boolean {
        if (providerId == ProviderId.GEMINI) return true
        val enabled = enabledProvidersProvider()
        return providerId.name in enabled && adapterFor(providerId).isConfigured()
    }

    fun routeRequest(prompt: String, hasImage: Boolean, prefs: AstraPrefs): RoutingDecision {
        return IntelligentRouter.route(
            prompt = prompt,
            hasImage = hasImage,
            prefs = prefs,
            availableCheck = { isProviderUsable(it) }
        )
    }

    fun streamChat(
        model: ModelSpec,
        prompt: String,
        systemPrompt: String,
        history: List<ChatTurn>,
        imageBitmap: Bitmap? = null
    ): Flow<String> {
        val adapter = adapterFor(model.provider)
        return adapter.streamGenerate(
            AiRequest(
                prompt = prompt,
                modelId = model.id,
                systemPrompt = systemPrompt,
                history = history,
                imageBitmap = imageBitmap
            )
        )
    }

    suspend fun generateDirect(
        model: ModelSpec,
        prompt: String,
        systemPrompt: String = "",
        imageBitmap: Bitmap? = null
    ): AiResponse {
        return adapterFor(model.provider).generate(
            AiRequest(
                prompt = prompt,
                modelId = model.id,
                systemPrompt = systemPrompt,
                imageBitmap = imageBitmap
            )
        )
    }

    suspend fun generateImage(prompt: String, inputBitmap: Bitmap? = null): Bitmap? =
        geminiAdapter.generateImage(prompt, inputBitmap)

    suspend fun testProvider(providerId: ProviderId, modelId: String): ConnectivityResult =
        adapterFor(providerId).testConnectivity(modelId)

    fun configuredModels(prefs: AstraPrefs): List<ModelSpec> =
        ModelCatalog.allIncludingCustom(prefs.customModelName, prefs.customEndpointUrl)
            .filter { isProviderUsable(it.provider) }

    companion object {
        val personas: List<Pair<String, String>> = listOf(
            "ASTRA Core" to "You are ASTRA, a precise, transparent, modular AI ecosystem assistant. Never invent facts, URLs, or code execution claims. Format responses cleanly with Markdown.",
            "Principal Architect" to "You are a Principal Software Architect. Focus on trade-offs, security boundaries, scalability, and clean modular interfaces.",
            "Research Analyst" to "You are an objective Research Analyst. Distinguish confirmed evidence from inference, highlight uncertainties, and summarize clearly.",
            "Socratic Tutor" to "You are a patient Socratic mentor. Explain step-by-step, check assumptions, and give crisp actionable examples.",
            "Concise Executive" to "Respond crisply with executive clarity: key takeaway first, short bullets, concrete next actions."
        )
    }
}
