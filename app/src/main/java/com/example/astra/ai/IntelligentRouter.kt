package com.example.astra.ai

import com.example.astra.data.repository.AstraPrefs

enum class TaskCategory(val label: String) {
    VISION("Image Understanding"),
    CODING("Software Engineering"),
    RESEARCH("Research & Analysis"),
    REASONING("Complex Reasoning"),
    CREATIVE("Creative Direction"),
    CHAT("Everyday Conversation")
}

data class RoutingDecision(
    val category: TaskCategory,
    val selectedModel: ModelSpec,
    val reason: String,
    val fallbackNote: String = ""
)

object IntelligentRouter {
    private val codeKeywords = listOf(
        "code", "kotlin", "python", "java", "typescript", "javascript", "sql", "bug", "debug",
        "error", "exception", "compile", "gradle", "api", "refactor", "algorithm", "function",
        "class ", "compose", "coroutine", "git", "regex", "html", "css", "rust", "docker"
    )
    private val researchKeywords = listOf(
        "research", "compare", "sources", "citations", "latest", "report", "market", "benchmark",
        "study", "paper", "evidence", "investigate", "news", "analyze data", "fact check"
    )
    private val reasoningKeywords = listOf(
        "prove", "architecture", "trade-off", "tradeoff", "system design", "security audit",
        "derive", "equation", "strategy", "math", "logic", "root cause", "evaluate"
    )
    private val creativeKeywords = listOf(
        "story", "script", "storyboard", "poster", "logo", "brand", "caption", "poem",
        "concept art", "design brief", "voiceover", "thumbnail", "creative"
    )

    fun classify(prompt: String, hasImage: Boolean): TaskCategory {
        if (hasImage) return TaskCategory.VISION
        val lower = prompt.lowercase()
        return when {
            codeKeywords.any { it in lower } -> TaskCategory.CODING
            researchKeywords.any { it in lower } -> TaskCategory.RESEARCH
            reasoningKeywords.any { it in lower } -> TaskCategory.REASONING
            creativeKeywords.any { it in lower } -> TaskCategory.CREATIVE
            else -> TaskCategory.CHAT
        }
    }

    fun route(
        prompt: String,
        hasImage: Boolean,
        prefs: AstraPrefs,
        availableCheck: (ProviderId) -> Boolean
    ): RoutingDecision {
        val category = classify(prompt, hasImage)
        val catalog = ModelCatalog.allIncludingCustom(prefs.customModelName, prefs.customEndpointUrl)

        val desiredModelId = if (!prefs.autoRouting) {
            prefs.preferredModelId
        } else {
            when (category) {
                TaskCategory.CODING -> prefs.preferredCodeModelId
                TaskCategory.RESEARCH -> prefs.preferredResearchModelId
                TaskCategory.CHAT -> prefs.preferredChatModelId
                TaskCategory.VISION, TaskCategory.REASONING, TaskCategory.CREATIVE -> prefs.preferredModelId
            }
        }

        val desiredSpec = ModelCatalog.find(desiredModelId, prefs.customModelName)
        val desiredUsable = availableCheck(desiredSpec.provider) &&
            (!hasImage || desiredSpec.capabilities.vision)

        if (desiredUsable) {
            val modePrefix = if (prefs.autoRouting) "Auto-routed (${category.label})" else "Manual selection"
            return RoutingDecision(
                category = category,
                selectedModel = desiredSpec,
                reason = "$modePrefix -> ${desiredSpec.displayName}"
            )
        }

        // Transparent fallback to best available model matching capability
        val fallback = catalog.firstOrNull { spec ->
            availableCheck(spec.provider) && (!hasImage || spec.capabilities.vision)
        } ?: ModelCatalog.models.first()

        val reasonText = if (hasImage && !desiredSpec.capabilities.vision) {
            "${desiredSpec.displayName} lacks image input; transparently switched to ${fallback.displayName}."
        } else {
            "${desiredSpec.provider.displayName} is unconfigured or disabled; transparently fell back to ${fallback.displayName}."
        }

        return RoutingDecision(
            category = category,
            selectedModel = fallback,
            reason = "Fallback (${category.label}) -> ${fallback.displayName}",
            fallbackNote = reasonText
        )
    }
}
