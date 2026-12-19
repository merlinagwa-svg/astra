package com.example.astra.core

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class FeatureStatus(val label: String) {
    LIVE("Live"),
    NEEDS_KEY("Needs API Key"),
    HYBRID("Live + Optional Key"),
    EXPERIMENTAL("Experimental"),
    LOCAL("On-Device")
}

data class MatrixEntry(
    val division: String,
    val feature: String,
    val status: FeatureStatus,
    val requirement: String
)

object AstraVerificationMatrix {
    val entries: List<MatrixEntry> = listOf(
        MatrixEntry("Intelligence", "Gemini 4 Hydrogen & 3.5 Flash-Lite", FeatureStatus.LIVE, "Built-in Firebase AI Logic + App Check"),
        MatrixEntry("Intelligence", "OpenAI / Claude / Grok / DeepSeek / Custom", FeatureStatus.NEEDS_KEY, "Add API key in Providers (Keystore encrypted)"),
        MatrixEntry("Intelligence", "AI Council & Model Arena", FeatureStatus.HYBRID, "Compares live Gemini + any configured providers"),
        MatrixEntry("Research", "Direct Public Webpage Extraction", FeatureStatus.LIVE, "Public HTTP/HTTPS URLs fetched with OkHttp"),
        MatrixEntry("Research", "Brave / Google Programmable Search", FeatureStatus.NEEDS_KEY, "Add search API key in Providers"),
        MatrixEntry("Studio", "Text-to-Image & Photo Editing", FeatureStatus.LIVE, "Gemini Nano Banana 2.1 (Blaze plan for quota)"),
        MatrixEntry("Studio", "Video / Audio Briefs & TTS Voiceover", FeatureStatus.LOCAL, "On-device Android TTS + Gemini scripting"),
        MatrixEntry("Knowledge", "5-Layer Memory & Cloud Sync", FeatureStatus.LIVE, "Firestore user-scoped subcollections"),
        MatrixEntry("Nexus", "Tasks, Notes, Projects & Automations", FeatureStatus.LIVE, "Firestore + Calendar intent export"),
        MatrixEntry("Agents", "9 Specialized Agents (Budgeted)", FeatureStatus.LIVE, "Structured multi-step orchestration + cancel"),
        MatrixEntry("Developer", "Code Review, Plan, Debug & Live API Tester", FeatureStatus.LIVE, "OkHttp sandboxed HTTP request runner"),
        MatrixEntry("Gaming", "Game Profiles, Collections & Guides", FeatureStatus.HYBRID, "Firestore profiles + AI guides (+ live search w/ key)"),
        MatrixEntry("Labs", "Feature Flags & Rollback", FeatureStatus.EXPERIMENTAL, "Isolated DataStore toggles"),
        MatrixEntry("Control", "Keystore Vault, Audit Logs & JSON Export", FeatureStatus.LIVE, "Android Keystore AES-256-GCM + Share sheet")
    )
}
