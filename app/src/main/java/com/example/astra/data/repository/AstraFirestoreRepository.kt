package com.example.astra.data.repository

import android.content.Context
import com.example.R
import com.example.astra.core.OperationType
import com.example.astra.core.handleFirestoreError
import com.example.astra.data.model.AgentRun
import com.example.astra.data.model.ArenaRecord
import com.example.astra.data.model.AuditLogEntry
import com.example.astra.data.model.AutomationRule
import com.example.astra.data.model.ChatMessage
import com.example.astra.data.model.Conversation
import com.example.astra.data.model.CreativeAssetMeta
import com.example.astra.data.model.GameProfile
import com.example.astra.data.model.MemoryRecord
import com.example.astra.data.model.ProjectSpace
import com.example.astra.data.model.ResearchReport
import com.example.astra.data.model.WorkspaceNote
import com.example.astra.data.model.WorkspaceTask
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class AstraFirestoreRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access your ASTRA workspace.")

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private inline fun <reified T> observeUserCollection(
        subcollection: String,
        orderField: String = "updatedAt",
        direction: Query.Direction = Query.Direction.DESCENDING,
        limitCount: Long = 100L
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$subcollection"
        emitAll(
            userRoot(uid).collection(subcollection)
                .orderBy(orderField, direction)
                .limit(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- Real-time Streams ---
    fun observeConversations(): Flow<List<Conversation>> = observeUserCollection("conversations")
    fun observeProjects(): Flow<List<ProjectSpace>> = observeUserCollection("projects")
    fun observeMemories(): Flow<List<MemoryRecord>> = observeUserCollection("memories")
    fun observeTasks(): Flow<List<WorkspaceTask>> = observeUserCollection("tasks")
    fun observeNotes(): Flow<List<WorkspaceNote>> = observeUserCollection("notes")
    fun observeResearchReports(): Flow<List<ResearchReport>> = observeUserCollection("researchReports")
    fun observeAgentRuns(): Flow<List<AgentRun>> = observeUserCollection("agentRuns", limitCount = 60L)
    fun observeAutomations(): Flow<List<AutomationRule>> = observeUserCollection("automations")
    fun observeGameProfiles(): Flow<List<GameProfile>> = observeUserCollection("gameProfiles")
    fun observeArenaRecords(): Flow<List<ArenaRecord>> = observeUserCollection("arenaRecords", limitCount = 50L)
    fun observeAssets(): Flow<List<CreativeAssetMeta>> = observeUserCollection("assets", limitCount = 60L)
    fun observeAuditLogs(): Flow<List<AuditLogEntry>> = observeUserCollection("auditLogs", orderField = "createdAt", limitCount = 100L)

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        if (conversationId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/conversations/$conversationId/messages"
        emitAll(
            userRoot(uid).collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- Conversations & Messages ---
    suspend fun createConversation(
        title: String,
        persona: String,
        systemPrompt: String = "",
        projectId: String = "",
        folder: String = "",
        modelId: String = "gemini-4-hydrogen"
    ): Result<String> = runWrite(OperationType.CREATE, "conversations") { uid ->
        val ref = userRoot(uid).collection("conversations").document()
        val payload = mapOf(
            "userId" to uid,
            "title" to title.trim().ifBlank { "New Conversation" }.take(160),
            "folder" to folder.trim().take(64).ifBlank { null },
            "projectId" to projectId.trim().take(128).ifBlank { null },
            "persona" to persona.trim().ifBlank { "ASTRA Core" }.take(64),
            "systemPrompt" to systemPrompt.trim().take(4000).ifBlank { null },
            "modelId" to modelId.trim().take(128).ifBlank { null },
            "archived" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
        ref.id
    }

    suspend fun updateConversationMeta(
        conversationId: String,
        title: String? = null,
        persona: String? = null,
        systemPrompt: String? = null,
        modelId: String? = null,
        archived: Boolean? = null
    ): Result<Unit> = runWrite(OperationType.UPDATE, "conversations/$conversationId") { uid ->
        val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        title?.let { updates["title"] = it.trim().ifBlank { "Conversation" }.take(160) }
        persona?.let { updates["persona"] = it.trim().take(64) }
        systemPrompt?.let { updates["systemPrompt"] = it.trim().take(4000) }
        modelId?.let { updates["modelId"] = it.trim().take(128) }
        archived?.let { updates["archived"] = it }
        userRoot(uid).collection("conversations").document(conversationId).update(updates).await()
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> =
        runWrite(OperationType.DELETE, "conversations/$conversationId") { uid ->
            val convRef = userRoot(uid).collection("conversations").document(conversationId)
            val msgs = convRef.collection("messages").get().await()
            for (doc in msgs.documents) {
                doc.reference.delete().await()
            }
            convRef.delete().await()
        }

    suspend fun addMessage(
        conversationId: String,
        role: String,
        content: String,
        modelId: String = "",
        providerId: String = "",
        routingReason: String = "",
        latencyMs: Long = 0L,
        tokenCount: Long = 0L,
        branchParentId: String = ""
    ): Result<String> = runWrite(OperationType.CREATE, "conversations/$conversationId/messages") { uid ->
        val safeRole = if (role in listOf("user", "assistant", "system")) role else "user"
        val ref = userRoot(uid).collection("conversations").document(conversationId)
            .collection("messages").document()
        val payload = mapOf(
            "userId" to uid,
            "role" to safeRole,
            "content" to content.trim().ifBlank { "(empty)" }.take(60_000),
            "modelId" to modelId.take(128).ifBlank { null },
            "providerId" to providerId.take(64).ifBlank { null },
            "routingReason" to routingReason.take(256).ifBlank { null },
            "latencyMs" to latencyMs.coerceIn(0L, 600_000L),
            "tokenCount" to tokenCount.coerceIn(0L, 2_000_000L),
            "bookmarked" to false,
            "branchParentId" to branchParentId.take(128).ifBlank { null },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
        userRoot(uid).collection("conversations").document(conversationId)
            .update(mapOf("updatedAt" to FieldValue.serverTimestamp())).await()
        ref.id
    }

    suspend fun toggleMessageBookmark(
        conversationId: String,
        messageId: String,
        bookmarked: Boolean
    ): Result<Unit> = runWrite(OperationType.UPDATE, "conversations/$conversationId/messages/$messageId") { uid ->
        userRoot(uid).collection("conversations").document(conversationId)
            .collection("messages").document(messageId)
            .update(mapOf("bookmarked" to bookmarked, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    suspend fun updateMessageContent(
        conversationId: String,
        messageId: String,
        content: String
    ): Result<Unit> = runWrite(OperationType.UPDATE, "conversations/$conversationId/messages/$messageId") { uid ->
        userRoot(uid).collection("conversations").document(conversationId)
            .collection("messages").document(messageId)
            .update(mapOf("content" to content.trim().take(60_000), "updatedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    // --- Projects ---
    suspend fun createProject(name: String, description: String, accentHex: String = "#38BDF8"): Result<String> =
        runWrite(OperationType.CREATE, "projects") { uid ->
            val ref = userRoot(uid).collection("projects").document()
            val payload = mapOf(
                "userId" to uid,
                "name" to name.trim().take(120),
                "description" to description.trim().take(1000),
                "accentHex" to accentHex.take(12),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            ref.id
        }

    suspend fun deleteProject(projectId: String): Result<Unit> =
        runWrite(OperationType.DELETE, "projects/$projectId") { uid ->
            userRoot(uid).collection("projects").document(projectId).delete().await()
        }

    // --- Memory ---
    suspend fun saveMemory(
        layer: String,
        title: String,
        content: String,
        source: String,
        tags: String = "",
        projectId: String = "",
        approved: Boolean = true,
        expiresLabel: String = "Never"
    ): Result<String> = runWrite(OperationType.CREATE, "memories") { uid ->
        val ref = userRoot(uid).collection("memories").document()
        val payload = mapOf(
            "userId" to uid,
            "layer" to layer,
            "title" to title.trim().take(160),
            "content" to content.trim().take(12_000),
            "source" to source.trim().take(200),
            "projectId" to projectId.trim().take(128).ifBlank { null },
            "approved" to approved,
            "tags" to tags.trim().take(300).ifBlank { null },
            "expiresLabel" to expiresLabel.trim().take(64).ifBlank { null },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
        ref.id
    }

    suspend fun updateMemory(
        memoryId: String,
        title: String? = null,
        content: String? = null,
        approved: Boolean? = null,
        tags: String? = null
    ): Result<Unit> = runWrite(OperationType.UPDATE, "memories/$memoryId") { uid ->
        val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        title?.let { updates["title"] = it.trim().take(160) }
        content?.let { updates["content"] = it.trim().take(12_000) }
        approved?.let { updates["approved"] = it }
        tags?.let { updates["tags"] = it.trim().take(300) }
        userRoot(uid).collection("memories").document(memoryId).update(updates).await()
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> =
        runWrite(OperationType.DELETE, "memories/$memoryId") { uid ->
            userRoot(uid).collection("memories").document(memoryId).delete().await()
        }

    // --- Tasks ---
    suspend fun addTask(title: String, details: String = "", priority: String = "MEDIUM", dueLabel: String = "", projectId: String = ""): Result<String> =
        runWrite(OperationType.CREATE, "tasks") { uid ->
            val ref = userRoot(uid).collection("tasks").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(200),
                "details" to details.trim().take(4000).ifBlank { null },
                "completed" to false,
                "priority" to priority,
                "dueLabel" to dueLabel.trim().take(64).ifBlank { null },
                "projectId" to projectId.trim().take(128).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            ref.id
        }

    suspend fun toggleTask(taskId: String, completed: Boolean): Result<Unit> =
        runWrite(OperationType.UPDATE, "tasks/$taskId") { uid ->
            userRoot(uid).collection("tasks").document(taskId)
                .update(mapOf("completed" to completed, "updatedAt" to FieldValue.serverTimestamp())).await()
        }

    suspend fun deleteTask(taskId: String): Result<Unit> =
        runWrite(OperationType.DELETE, "tasks/$taskId") { uid ->
            userRoot(uid).collection("tasks").document(taskId).delete().await()
        }

    // --- Notes ---
    suspend fun addNote(title: String, body: String, category: String = "General", projectId: String = ""): Result<String> =
        runWrite(OperationType.CREATE, "notes") { uid ->
            val ref = userRoot(uid).collection("notes").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(200),
                "body" to body.trim().take(30_000),
                "category" to category.trim().ifBlank { "General" }.take(64),
                "pinned" to false,
                "projectId" to projectId.trim().take(128).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            ref.id
        }

    suspend fun toggleNotePin(noteId: String, pinned: Boolean): Result<Unit> =
        runWrite(OperationType.UPDATE, "notes/$noteId") { uid ->
            userRoot(uid).collection("notes").document(noteId)
                .update(mapOf("pinned" to pinned, "updatedAt" to FieldValue.serverTimestamp())).await()
        }

    suspend fun deleteNote(noteId: String): Result<Unit> =
        runWrite(OperationType.DELETE, "notes/$noteId") { uid ->
            userRoot(uid).collection("notes").document(noteId).delete().await()
        }

    // --- Research Reports ---
    suspend fun saveResearchReport(
        query: String,
        mode: String,
        summary: String,
        providerUsed: String,
        sourceEntries: String,
        sourceCount: Int,
        folder: String = "General"
    ): Result<String> = runWrite(OperationType.CREATE, "researchReports") { uid ->
        val ref = userRoot(uid).collection("researchReports").document()
        val payload = mapOf(
            "userId" to uid,
            "query" to query.trim().take(500),
            "mode" to mode,
            "folder" to folder.trim().take(80).ifBlank { null },
            "summary" to summary.trim().take(40_000),
            "providerUsed" to providerUsed.trim().take(128),
            "sourceEntries" to sourceEntries.take(15_000).ifBlank { null },
            "sourceCount" to sourceCount.coerceIn(0, 100).toLong(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
        ref.id
    }

    suspend fun deleteResearchReport(reportId: String): Result<Unit> =
        runWrite(OperationType.DELETE, "researchReports/$reportId") { uid ->
            userRoot(uid).collection("researchReports").document(reportId).delete().await()
        }

    // --- Agent Runs ---
    suspend fun saveAgentRun(
        agentId: String,
        agentName: String,
        prompt: String,
        status: String,
        output: String,
        stepsUsed: Int,
        latencyMs: Long
    ): Result<String> = runWrite(OperationType.CREATE, "agentRuns") { uid ->
        val ref = userRoot(uid).collection("agentRuns").document()
        val payload = mapOf(
            "userId" to uid,
            "agentId" to agentId.take(64),
            "agentName" to agentName.take(80),
            "prompt" to prompt.trim().take(8000),
            "status" to status,
            "output" to output.take(40_000),
            "stepsUsed" to stepsUsed.coerceIn(0, 50).toLong(),
            "latencyMs" to latencyMs.coerceIn(0L, 600_000L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        ref.set(payload).await()
        ref.id
    }

    // --- Automations ---
    suspend fun addAutomation(name: String, triggerText: String, actionText: String): Result<String> =
        runWrite(OperationType.CREATE, "automations") { uid ->
            val ref = userRoot(uid).collection("automations").document()
            val payload = mapOf(
                "userId" to uid,
                "name" to name.trim().take(120),
                "triggerText" to triggerText.trim().take(500),
                "actionText" to actionText.trim().take(1000),
                "enabled" to true,
                "lastRunLabel" to "Never",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            ref.id
        }

    suspend fun toggleAutomation(ruleId: String, enabled: Boolean): Result<Unit> =
        runWrite(OperationType.UPDATE, "automations/$ruleId") { uid ->
            userRoot(uid).collection("automations").document(ruleId)
                .update(mapOf("enabled" to enabled, "updatedAt" to FieldValue.serverTimestamp())).await()
        }

    suspend fun deleteAutomation(ruleId: String): Result<Unit> =
        runWrite(OperationType.DELETE, "automations/$ruleId") { uid ->
            userRoot(uid).collection("automations").document(ruleId).delete().await()
        }

    // --- Game Profiles ---
    suspend fun addGameProfile(title: String, platform: String, currentGoal: String, progressNotes: String = "", collectionItems: String = ""): Result<String> =
        runWrite(OperationType.CREATE, "gameProfiles") { uid ->
            val ref = userRoot(uid).collection("gameProfiles").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(120),
                "platform" to platform.trim().ifBlank { "PC" }.take(64),
                "currentGoal" to currentGoal.trim().take(400),
                "progressNotes" to progressNotes.trim().take(6000).ifBlank { null },
                "collectionItems" to collectionItems.trim().take(4000).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            ref.id
        }

    suspend fun deleteGameProfile(gameId: String): Result<Unit> =
        runWrite(OperationType.DELETE, "gameProfiles/$gameId") { uid ->
            userRoot(uid).collection("gameProfiles").document(gameId).delete().await()
        }

    // --- Model Arena Records ---
    suspend fun saveArenaRecord(
        prompt: String,
        modelA: String,
        modelB: String,
        winner: String,
        latencyAMs: Long,
        latencyBMs: Long,
        notes: String = ""
    ): Result<String> = runWrite(OperationType.CREATE, "arenaRecords") { uid ->
        val ref = userRoot(uid).collection("arenaRecords").document()
        val payload = mapOf(
            "userId" to uid,
            "prompt" to prompt.trim().take(4000),
            "modelA" to modelA.take(128),
            "modelB" to modelB.take(128),
            "winner" to winner.take(128),
            "latencyAMs" to latencyAMs.coerceIn(0L, 600_000L),
            "latencyBMs" to latencyBMs.coerceIn(0L, 600_000L),
            "notes" to notes.trim().take(1000).ifBlank { null },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
        ref.id
    }

    // --- Creative Asset Metadata ---
    suspend fun saveCreativeAssetMeta(
        title: String,
        kind: String,
        prompt: String,
        modelId: String,
        notes: String = ""
    ): Result<String> = runWrite(OperationType.CREATE, "assets") { uid ->
        val ref = userRoot(uid).collection("assets").document()
        val payload = mapOf(
            "userId" to uid,
            "title" to title.trim().take(160),
            "kind" to kind,
            "prompt" to prompt.trim().take(4000),
            "modelId" to modelId.take(128),
            "notes" to notes.trim().take(20_000).ifBlank { null },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
        ref.id
    }

    // --- Audit Log ---
    suspend fun logAudit(action: String, category: String, detail: String): Result<Unit> =
        runWrite(OperationType.CREATE, "auditLogs") { uid ->
            val ref = userRoot(uid).collection("auditLogs").document()
            val payload = mapOf(
                "userId" to uid,
                "action" to action.trim().take(120),
                "category" to category.trim().take(64),
                "detail" to detail.trim().take(1000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
        }

    // --- Data Export & Wipe ---
    suspend fun exportAllDataJson(): Result<String> = runWrite(OperationType.LIST, "export") { uid ->
        val root = JSONObject()
        root.put("exportedAtMs", System.currentTimeMillis())
        root.put("userId", uid)
        val collections = listOf(
            "conversations", "projects", "memories", "tasks", "notes",
            "researchReports", "agentRuns", "automations", "gameProfiles",
            "arenaRecords", "assets", "auditLogs"
        )
        for (col in collections) {
            val snap = userRoot(uid).collection(col).get().await()
            val arr = JSONArray()
            for (doc in snap.documents) {
                val obj = JSONObject()
                obj.put("docId", doc.id)
                doc.data?.forEach { (k, v) -> obj.put(k, v?.toString() ?: "") }
                arr.put(obj)
            }
            root.put(col, arr)
        }
        root.toString(2)
    }

    suspend fun wipeAllUserData(): Result<Unit> = runWrite(OperationType.DELETE, "wipe") { uid ->
        val conversations = userRoot(uid).collection("conversations").get().await()
        for (conv in conversations.documents) {
            val msgs = conv.reference.collection("messages").get().await()
            msgs.documents.forEach { it.reference.delete().await() }
            conv.reference.delete().await()
        }
        val collections = listOf(
            "projects", "memories", "tasks", "notes", "researchReports",
            "agentRuns", "automations", "gameProfiles", "arenaRecords", "assets", "auditLogs"
        )
        for (col in collections) {
            val snap = userRoot(uid).collection(col).get().await()
            snap.documents.forEach { it.reference.delete().await() }
        }
    }

    private suspend fun <T> runWrite(
        op: OperationType,
        relativePath: String,
        block: suspend (uid: String) -> T
    ): Result<T> {
        val uid = auth.currentUser?.uid
        val fullPath = "users/${uid ?: "unauthenticated"}/$relativePath"
        return try {
            val verifiedUid = requireUserId()
            Result.success(block(verifiedUid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, fullPath)
            Result.failure(e)
        }
    }
}
