package com.example.astra.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.astraDataStore by preferencesDataStore(name = "astra_preferences")

data class AstraPrefs(
    val autoRouting: Boolean = true,
    val preferredModelId: String = "gemini-4-hydrogen",
    val preferredCodeModelId: String = "gemini-4-hydrogen",
    val preferredResearchModelId: String = "gemini-4-hydrogen",
    val preferredChatModelId: String = "gemini-3.5-flash-lite",
    val fallbackEnabled: Boolean = true,
    val customEndpointUrl: String = "",
    val customModelName: String = "",
    val enabledProviders: Set<String> = setOf("GEMINI"),
    val searchProvider: String = "AUTO",
    val activePersona: String = "ASTRA Core",
    val customSystemPrompt: String = "",
    val injectMemoryEnabled: Boolean = true,
    val labVoiceOverlay: Boolean = false,
    val labExperimentalCouncilCritique: Boolean = false,
    val labStrictCitationMode: Boolean = true,
    val labSemanticBoost: Boolean = false
)

class LocalPreferences(private val context: Context) {
    val prefsFlow: Flow<AstraPrefs> = context.astraDataStore.data.map { p ->
        AstraPrefs(
            autoRouting = p[KEY_AUTO_ROUTING] ?: true,
            preferredModelId = p[KEY_PREFERRED_MODEL] ?: "gemini-4-hydrogen",
            preferredCodeModelId = p[KEY_CODE_MODEL] ?: "gemini-4-hydrogen",
            preferredResearchModelId = p[KEY_RESEARCH_MODEL] ?: "gemini-4-hydrogen",
            preferredChatModelId = p[KEY_CHAT_MODEL] ?: "gemini-3.5-flash-lite",
            fallbackEnabled = p[KEY_FALLBACK_ENABLED] ?: true,
            customEndpointUrl = p[KEY_CUSTOM_ENDPOINT] ?: "",
            customModelName = p[KEY_CUSTOM_MODEL] ?: "",
            enabledProviders = p[KEY_ENABLED_PROVIDERS] ?: setOf("GEMINI"),
            searchProvider = p[KEY_SEARCH_PROVIDER] ?: "AUTO",
            activePersona = p[KEY_PERSONA] ?: "ASTRA Core",
            customSystemPrompt = p[KEY_SYSTEM_PROMPT] ?: "",
            injectMemoryEnabled = p[KEY_INJECT_MEMORY] ?: true,
            labVoiceOverlay = p[KEY_LAB_VOICE] ?: false,
            labExperimentalCouncilCritique = p[KEY_LAB_COUNCIL] ?: false,
            labStrictCitationMode = p[KEY_LAB_CITATIONS] ?: true,
            labSemanticBoost = p[KEY_LAB_SEMANTIC] ?: false
        )
    }

    suspend fun setAutoRouting(enabled: Boolean) {
        context.astraDataStore.edit { it[KEY_AUTO_ROUTING] = enabled }
    }

    suspend fun setPreferredModel(modelId: String) {
        context.astraDataStore.edit { it[KEY_PREFERRED_MODEL] = modelId }
    }

    suspend fun setTaskModel(task: String, modelId: String) {
        context.astraDataStore.edit {
            when (task) {
                "CODE" -> it[KEY_CODE_MODEL] = modelId
                "RESEARCH" -> it[KEY_RESEARCH_MODEL] = modelId
                "CHAT" -> it[KEY_CHAT_MODEL] = modelId
                else -> it[KEY_PREFERRED_MODEL] = modelId
            }
        }
    }

    suspend fun setFallbackEnabled(enabled: Boolean) {
        context.astraDataStore.edit { it[KEY_FALLBACK_ENABLED] = enabled }
    }

    suspend fun setCustomEndpoint(url: String, modelName: String) {
        context.astraDataStore.edit {
            it[KEY_CUSTOM_ENDPOINT] = url.trim()
            it[KEY_CUSTOM_MODEL] = modelName.trim()
        }
    }

    suspend fun setProviderEnabled(providerId: String, enabled: Boolean) {
        context.astraDataStore.edit { prefs ->
            val current = prefs[KEY_ENABLED_PROVIDERS]?.toMutableSet() ?: mutableSetOf("GEMINI")
            if (enabled) current.add(providerId) else current.remove(providerId)
            if (current.isEmpty()) current.add("GEMINI")
            prefs[KEY_ENABLED_PROVIDERS] = current
        }
    }

    suspend fun setSearchProvider(provider: String) {
        context.astraDataStore.edit { it[KEY_SEARCH_PROVIDER] = provider }
    }

    suspend fun setPersona(persona: String, systemPrompt: String) {
        context.astraDataStore.edit {
            it[KEY_PERSONA] = persona
            it[KEY_SYSTEM_PROMPT] = systemPrompt
        }
    }

    suspend fun setInjectMemory(enabled: Boolean) {
        context.astraDataStore.edit { it[KEY_INJECT_MEMORY] = enabled }
    }

    suspend fun setLabFlag(flag: String, enabled: Boolean) {
        context.astraDataStore.edit {
            when (flag) {
                "VOICE" -> it[KEY_LAB_VOICE] = enabled
                "COUNCIL_CRITIQUE" -> it[KEY_LAB_COUNCIL] = enabled
                "STRICT_CITATIONS" -> it[KEY_LAB_CITATIONS] = enabled
                "SEMANTIC_BOOST" -> it[KEY_LAB_SEMANTIC] = enabled
            }
        }
    }

    suspend fun resetLabsFlags() {
        context.astraDataStore.edit {
            it[KEY_LAB_VOICE] = false
            it[KEY_LAB_COUNCIL] = false
            it[KEY_LAB_CITATIONS] = true
            it[KEY_LAB_SEMANTIC] = false
        }
    }

    companion object {
        private val KEY_AUTO_ROUTING = booleanPreferencesKey("auto_routing")
        private val KEY_PREFERRED_MODEL = stringPreferencesKey("preferred_model")
        private val KEY_CODE_MODEL = stringPreferencesKey("code_model")
        private val KEY_RESEARCH_MODEL = stringPreferencesKey("research_model")
        private val KEY_CHAT_MODEL = stringPreferencesKey("chat_model")
        private val KEY_FALLBACK_ENABLED = booleanPreferencesKey("fallback_enabled")
        private val KEY_CUSTOM_ENDPOINT = stringPreferencesKey("custom_endpoint")
        private val KEY_CUSTOM_MODEL = stringPreferencesKey("custom_model")
        private val KEY_ENABLED_PROVIDERS = stringSetPreferencesKey("enabled_providers")
        private val KEY_SEARCH_PROVIDER = stringPreferencesKey("search_provider")
        private val KEY_PERSONA = stringPreferencesKey("persona")
        private val KEY_SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        private val KEY_INJECT_MEMORY = booleanPreferencesKey("inject_memory")
        private val KEY_LAB_VOICE = booleanPreferencesKey("lab_voice")
        private val KEY_LAB_COUNCIL = booleanPreferencesKey("lab_council")
        private val KEY_LAB_CITATIONS = booleanPreferencesKey("lab_citations")
        private val KEY_LAB_SEMANTIC = booleanPreferencesKey("lab_semantic")
    }
}
