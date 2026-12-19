package com.example.astra.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Conversation",
    val folder: String = "",
    val projectId: String = "",
    val persona: String = "ASTRA Core",
    val systemPrompt: String = "",
    val modelId: String = "gemini-4-hydrogen",
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val content: String = "",
    val modelId: String = "",
    val providerId: String = "",
    val routingReason: String = "",
    val latencyMs: Long = 0L,
    val tokenCount: Long = 0L,
    val bookmarked: Boolean = false,
    val branchParentId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectSpace(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val accentHex: String = "#38BDF8",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class MemoryLayer(val label: String, val summary: String) {
    SHORT_TERM("Short-Term", "Active session context"),
    LONG_TERM("Long-Term", "Approved persistent facts & preferences"),
    PROJECT("Project", "Scoped strictly to one project"),
    KNOWLEDGE("Knowledge", "Saved notes, docs & research facts"),
    PROCEDURAL("Procedural", "Recurring workflows & style instructions");

    companion object {
        fun safeParse(raw: String): MemoryLayer =
            entries.firstOrNull { it.name == raw } ?: LONG_TERM
    }
}

@Keep
@IgnoreExtraProperties
data class MemoryRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val layer: String = MemoryLayer.LONG_TERM.name,
    val title: String = "",
    val content: String = "",
    val source: String = "User",
    val projectId: String = "",
    val approved: Boolean = true,
    val tags: String = "",
    val expiresLabel: String = "Never",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class TaskPriority(val label: String) {
    LOW("Low"), MEDIUM("Medium"), HIGH("High");

    companion object {
        fun safeParse(raw: String): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

@Keep
@IgnoreExtraProperties
data class WorkspaceTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val details: String = "",
    val completed: Boolean = false,
    val priority: String = TaskPriority.MEDIUM.name,
    val dueLabel: String = "",
    val projectId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkspaceNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "General",
    val pinned: Boolean = false,
    val projectId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class ResearchMode(val label: String) {
    QUICK("Quick"), DEEP("Deep"), DIRECT_URL("Direct URL");

    companion object {
        fun safeParse(raw: String): ResearchMode =
            entries.firstOrNull { it.name == raw } ?: QUICK
    }
}

@Keep
@IgnoreExtraProperties
data class ResearchReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val query: String = "",
    val mode: String = ResearchMode.QUICK.name,
    val folder: String = "General",
    val summary: String = "",
    val providerUsed: String = "",
    val sourceEntries: String = "",
    val sourceCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AgentRun(
    @DocumentId val id: String = "",
    val userId: String = "",
    val agentId: String = "",
    val agentName: String = "",
    val prompt: String = "",
    val status: String = "COMPLETED",
    val output: String = "",
    val stepsUsed: Long = 0L,
    val latencyMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AutomationRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val triggerText: String = "",
    val actionText: String = "",
    val enabled: Boolean = true,
    val lastRunLabel: String = "Never",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GameProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val platform: String = "PC",
    val currentGoal: String = "",
    val progressNotes: String = "",
    val collectionItems: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val prompt: String = "",
    val modelA: String = "",
    val modelB: String = "",
    val winner: String = "",
    val latencyAMs: Long = 0L,
    val latencyBMs: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CreativeAssetMeta(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val kind: String = "IMAGE",
    val prompt: String = "",
    val modelId: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val action: String = "",
    val category: String = "SYSTEM",
    val detail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
