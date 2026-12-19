package com.example.astra.ai

object ModelCatalog {
    // Official supported Firebase AI Logic Gemini models + verified 3P provider identifiers
    val models: List<ModelSpec> = listOf(
        ModelSpec(
            id = "gemini-4-hydrogen",
            provider = ProviderId.GEMINI,
            displayName = "Gemini 4 Hydrogen",
            description = "Default flagship efficiency model (LOW thinking + automatic fallback)",
            capabilities = AiCapabilities(streaming = true, vision = true, coding = true, reasoning = true, research = true),
            tier = "Built-in"
        ),
        ModelSpec(
            id = "gemini-3.5-flash-lite",
            provider = ProviderId.GEMINI,
            displayName = "Gemini 3.5 Flash-Lite",
            description = "Ultra-fast conversational & fallback model (MINIMAL thinking)",
            capabilities = AiCapabilities(streaming = true, vision = true, coding = true, reasoning = false, research = true),
            tier = "Built-in Fast"
        ),
        ModelSpec(
            id = "gemini-3.8-flash",
            provider = ProviderId.GEMINI,
            displayName = "Gemini 3.8 Flash",
            description = "Balanced multimodal model for synthesis and analysis",
            capabilities = AiCapabilities(streaming = true, vision = true, coding = true, reasoning = true, research = true),
            tier = "Built-in"
        ),
        ModelSpec(
            id = "gpt-4o",
            provider = ProviderId.OPENAI,
            displayName = "GPT-4o",
            description = "OpenAI multimodal flagship (requires OpenAI API key)",
            capabilities = AiCapabilities(streaming = true, vision = true, coding = true, reasoning = true, research = true),
            tier = "API Key"
        ),
        ModelSpec(
            id = "gpt-4o-mini",
            provider = ProviderId.OPENAI,
            displayName = "GPT-4o mini",
            description = "OpenAI fast economical model (requires OpenAI API key)",
            capabilities = AiCapabilities(streaming = true, vision = true, coding = true, reasoning = false, research = true),
            tier = "API Key"
        ),
        ModelSpec(
            id = "claude-sonnet-4-20250514",
            provider = ProviderId.ANTHROPIC,
            displayName = "Claude Sonnet 4",
            description = "Anthropic balanced coding & analysis (requires Anthropic key)",
            capabilities = AiCapabilities(streaming = true, vision = true, coding = true, reasoning = true, research = true),
            tier = "API Key"
        ),
        ModelSpec(
            id = "grok-2-latest",
            provider = ProviderId.GROK,
            displayName = "Grok 2",
            description = "xAI conversational model (requires xAI API key)",
            capabilities = AiCapabilities(streaming = true, vision = false, coding = true, reasoning = true, research = true),
            tier = "API Key"
        ),
        ModelSpec(
            id = "deepseek-chat",
            provider = ProviderId.DEEPSEEK,
            displayName = "DeepSeek Chat",
            description = "DeepSeek V3 coding & reasoning (requires DeepSeek key)",
            capabilities = AiCapabilities(streaming = true, vision = false, coding = true, reasoning = true, research = false),
            tier = "API Key"
        ),
        ModelSpec(
            id = "deepseek-reasoner",
            provider = ProviderId.DEEPSEEK,
            displayName = "DeepSeek Reasoner",
            description = "DeepSeek R1 step-by-step reasoning (requires DeepSeek key)",
            capabilities = AiCapabilities(streaming = true, vision = false, coding = true, reasoning = true, research = false),
            tier = "API Key"
        )
    )

    const val IMAGE_GEN_MODEL_ID = "gemini-nano-banana-2.1"

    fun find(modelId: String, customModelName: String = ""): ModelSpec {
        models.firstOrNull { it.id == modelId }?.let { return it }
        if (customModelName.isNotBlank() && modelId == customModelName) {
            return ModelSpec(
                id = customModelName,
                provider = ProviderId.CUSTOM,
                displayName = customModelName,
                description = "Custom OpenAI-compatible endpoint model",
                capabilities = AiCapabilities(streaming = true, vision = false, coding = true, reasoning = true, research = true),
                tier = "Custom"
            )
        }
        return models.first()
    }

    fun allIncludingCustom(customModelName: String, customUrl: String): List<ModelSpec> {
        return if (customModelName.isNotBlank() && customUrl.isNotBlank()) {
            models + ModelSpec(
                id = customModelName,
                provider = ProviderId.CUSTOM,
                displayName = "$customModelName (Custom)",
                description = customUrl,
                capabilities = AiCapabilities(streaming = true, vision = false, coding = true, reasoning = true, research = true),
                tier = "Custom"
            )
        } else models
    }
}
