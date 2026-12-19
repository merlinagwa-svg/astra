package com.example.astra.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.astra.agents.AgentExecutionResult
import com.example.astra.agents.AgentOrchestrator
import com.example.astra.agents.AgentSpec
import com.example.astra.agents.AgentStepLog
import com.example.astra.ai.AiRepository
import com.example.astra.ai.ChatTurn
import com.example.astra.ai.CouncilResult
import com.example.astra.ai.ModelCatalog
import com.example.astra.ai.ModelSpec
import com.example.astra.ai.ProviderId
import com.example.astra.data.model.AgentRun
import com.example.astra.data.model.ArenaRecord
import com.example.astra.data.model.AuditLogEntry
import com.example.astra.data.model.AutomationRule
import com.example.astra.data.model.ChatMessage
import com.example.astra.data.model.Conversation
import com.example.astra.data.model.CreativeAssetMeta
import com.example.astra.data.model.GameProfile
import com.example.astra.data.model.MemoryLayer
import com.example.astra.data.model.MemoryRecord
import com.example.astra.data.model.ProjectSpace
import com.example.astra.data.model.ResearchMode
import com.example.astra.data.model.ResearchReport
import com.example.astra.data.model.WorkspaceNote
import com.example.astra.data.model.WorkspaceTask
import com.example.astra.data.repository.AstraFirestoreRepository
import com.example.astra.data.repository.AstraPrefs
import com.example.astra.data.repository.LocalPreferences
import com.example.astra.research.ResearchEngine
import com.example.astra.research.ResearchOutput
import com.example.astra.research.SearchProvider
import com.example.astra.security.PromptGuard
import com.example.astra.security.SecureVault
import com.example.astra.ui.chat.ArenaBattleResult
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
class AstraViewModel(
    private val appContext: Context,
    private val repo: AstraFirestoreRepository,
    val localPrefs: LocalPreferences,
    val vault: SecureVault
) : ViewModel() {

    private var latestPrefs = AstraPrefs()

    val prefs: StateFlow<AstraPrefs> = localPrefs.prefsFlow
        .catch { emit(AstraPrefs()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AstraPrefs())

    init {
        viewModelScope.launch {
            prefs.collect { latestPrefs = it }
        }
    }

    val aiRepository = AiRepository(
        vault = vault,
        customEndpointProvider = { latestPrefs.customEndpointUrl },
        enabledProvidersProvider = { latestPrefs.enabledProviders }
    )
    private val searchProvider = SearchProvider(vault)
    private val researchEngine = ResearchEngine(searchProvider, aiRepository)
    private val agentOrchestrator = AgentOrchestrator(aiRepository, researchEngine)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    // Safe two-tier Flow helper preventing CancellationException crashes in Compose
    private fun <T> Flow<List<T>>.safeListState(tag: String): StateFlow<List<T>> =
        this.catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.e(TAG, "Stream error ($tag): ${(fsErr ?: error).message}")
            emit(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val conversations: StateFlow<List<Conversation>> = repo.observeConversations().safeListState("conversations")
    val projects: StateFlow<List<ProjectSpace>> = repo.observeProjects().safeListState("projects")
    val memories: StateFlow<List<MemoryRecord>> = repo.observeMemories().safeListState("memories")
    val tasks: StateFlow<List<WorkspaceTask>> = repo.observeTasks().safeListState("tasks")
    val notes: StateFlow<List<WorkspaceNote>> = repo.observeNotes().safeListState("notes")
    val researchReports: StateFlow<List<ResearchReport>> = repo.observeResearchReports().safeListState("research")
    val agentRuns: StateFlow<List<AgentRun>> = repo.observeAgentRuns().safeListState("agentRuns")
    val automations: StateFlow<List<AutomationRule>> = repo.observeAutomations().safeListState("automations")
    val gameProfiles: StateFlow<List<GameProfile>> = repo.observeGameProfiles().safeListState("games")
    val arenaRecords: StateFlow<List<ArenaRecord>> = repo.observeArenaRecords().safeListState("arena")
    val assets: StateFlow<List<CreativeAssetMeta>> = repo.observeAssets().safeListState("assets")
    val auditLogs: StateFlow<List<AuditLogEntry>> = repo.observeAuditLogs().safeListState("audits")

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val activeMessages: StateFlow<List<ChatMessage>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(emptyList())
            else repo.observeMessages(convId)
        }
        .safeListState("messages")

    // Chat live state
    private var streamingJob: Job? = null
    private val _isStreaming = MutableStateFlow(false)
    val isStreaming = _isStreaming.asStateFlow()
    private val _streamingText = MutableStateFlow("")
    val streamingText = _streamingText.asStateFlow()
    private val _routingBanner = MutableStateFlow("")
    val routingBanner = _routingBanner.asStateFlow()
    private val _retrievedMemories = MutableStateFlow<List<PromptGuard.RetrievedMemory>>(emptyList())
    val retrievedMemories = _retrievedMemories.asStateFlow()
    private val _chatError = MutableStateFlow<String?>(null)
    val chatError = _chatError.asStateFlow()

    // Council
    private val _councilRunning = MutableStateFlow(false)
    val councilRunning = _councilRunning.asStateFlow()
    private val _councilResult = MutableStateFlow<CouncilResult?>(null)
    val councilResult = _councilResult.asStateFlow()
    private val _councilError = MutableStateFlow<String?>(null)
    val councilError = _councilError.asStateFlow()

    // Arena
    private val _arenaRunning = MutableStateFlow(false)
    val arenaRunning = _arenaRunning.asStateFlow()
    private val _arenaBattle = MutableStateFlow<ArenaBattleResult?>(null)
    val arenaBattle = _arenaBattle.asStateFlow()

    // Research
    private val _researchRunning = MutableStateFlow(false)
    val researchRunning = _researchRunning.asStateFlow()
    private val _researchOutput = MutableStateFlow<ResearchOutput?>(null)
    val researchOutput = _researchOutput.asStateFlow()
    private val _researchError = MutableStateFlow<String?>(null)
    val researchError = _researchError.asStateFlow()

    // Agents
    private var agentJob: Job? = null
    private val _agentRunning = MutableStateFlow(false)
    val agentRunning = _agentRunning.asStateFlow()
    private val _agentLiveSteps = MutableStateFlow<List<AgentStepLog>>(emptyList())
    val agentLiveSteps = _agentLiveSteps.asStateFlow()
    private val _agentLatestResult = MutableStateFlow<AgentExecutionResult?>(null)
    val agentLatestResult = _agentLatestResult.asStateFlow()

    // Studio
    private val _studioLoading = MutableStateFlow(false)
    val studioLoading = _studioLoading.asStateFlow()
    private val _studioBitmap = MutableStateFlow<Bitmap?>(null)
    val studioBitmap = _studioBitmap.asStateFlow()
    private val _studioText = MutableStateFlow<String?>(null)
    val studioText = _studioText.asStateFlow()
    private val _studioError = MutableStateFlow<String?>(null)
    val studioError = _studioError.asStateFlow()

    // Nexus summary
    private val _dailySummary = MutableStateFlow<String?>(null)
    val dailySummary = _dailySummary.asStateFlow()
    private val _isSummarizing = MutableStateFlow(false)
    val isSummarizing = _isSummarizing.asStateFlow()

    // Developer
    private val _devLoading = MutableStateFlow(false)
    val devLoading = _devLoading.asStateFlow()
    private val _devOutput = MutableStateFlow<String?>(null)
    val devOutput = _devOutput.asStateFlow()
    private val _devError = MutableStateFlow<String?>(null)
    val devError = _devError.asStateFlow()
    private val _apiTestResult = MutableStateFlow<String?>(null)
    val apiTestResult = _apiTestResult.asStateFlow()
    private val _apiTesting = MutableStateFlow(false)
    val apiTesting = _apiTesting.asStateFlow()

    // Gaming
    private val _gamingLoading = MutableStateFlow(false)
    val gamingLoading = _gamingLoading.asStateFlow()
    private val _gamingGuide = MutableStateFlow<String?>(null)
    val gamingGuide = _gamingGuide.asStateFlow()

    // Provider connectivity tests
    private val _providerTestStatuses = MutableStateFlow<Map<String, String>>(emptyMap())
    val providerTestStatuses = _providerTestStatuses.asStateFlow()

    // --- Actions ---
    fun selectConversation(id: String) {
        _activeConversationId.value = id
        _chatError.value = null
    }

    fun newConversation(projectId: String = "") {
        _activeConversationId.value = null
        _retrievedMemories.value = emptyList()
        _routingBanner.value = ""
        _chatError.value = null
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            repo.deleteConversation(id)
            if (_activeConversationId.value == id) _activeConversationId.value = null
        }
    }

    fun dismissChatError() {
        _chatError.value = null
    }

    fun stopStreaming() {
        streamingJob?.cancel()
        _isStreaming.value = false
    }

    fun sendMessage(text: String, bitmap: Bitmap?, projectId: String) {
        streamingJob?.cancel()
        streamingJob = viewModelScope.launch {
            _chatError.value = null
            try {
                val convId = _activeConversationId.value ?: run {
                    val created = repo.createConversation(
                        title = text.take(48),
                        persona = latestPrefs.activePersona,
                        systemPrompt = latestPrefs.customSystemPrompt,
                        projectId = projectId,
                        modelId = latestPrefs.preferredModelId
                    ).getOrThrow()
                    _activeConversationId.value = created
                    created
                }

                val priorHistory = activeMessages.value.map { ChatTurn(it.role, it.content) }
                repo.addMessage(convId, "user", text, modelId = "user")

                val routing = aiRepository.routeRequest(text, hasImage = bitmap != null, prefs = latestPrefs)
                _routingBanner.value = routing.reason

                val memMatches = if (latestPrefs.injectMemoryEnabled) {
                    PromptGuard.retrieveRelevantMemories(text, memories.value, projectId.ifBlank { null })
                } else emptyList()
                _retrievedMemories.value = memMatches

                val systemBuilder = StringBuilder()
                val basePersonaPrompt = latestPrefs.customSystemPrompt.ifBlank {
                    AiRepository.personas.firstOrNull { it.first == latestPrefs.activePersona }?.second
                        ?: AiRepository.personas.first().second
                }
                systemBuilder.append(basePersonaPrompt)
                if (memMatches.isNotEmpty()) {
                    systemBuilder.append("\n\nApproved User Memory Context:\n")
                    memMatches.forEach { m ->
                        systemBuilder.append("- [${m.record.layer}] ${m.record.title}: ${m.record.content}\n")
                    }
                }

                _isStreaming.value = true
                _streamingText.value = ""
                val startMs = System.currentTimeMillis()
                val buffer = StringBuilder()

                aiRepository.streamChat(
                    model = routing.selectedModel,
                    prompt = text,
                    systemPrompt = systemBuilder.toString(),
                    history = priorHistory,
                    imageBitmap = bitmap
                ).collect { delta ->
                    buffer.append(delta)
                    _streamingText.value = buffer.toString()
                }

                val elapsed = System.currentTimeMillis() - startMs
                val finalAnswer = buffer.toString().trim()
                if (finalAnswer.isNotBlank()) {
                    repo.addMessage(
                        conversationId = convId,
                        role = "assistant",
                        content = finalAnswer,
                        modelId = routing.selectedModel.id,
                        providerId = routing.selectedModel.provider.name,
                        routingReason = routing.fallbackNote,
                        latencyMs = elapsed
                    )
                    repo.updateConversationMeta(convId, modelId = routing.selectedModel.id)
                } else {
                    _chatError.value = "Model returned an empty response."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat error", e)
                _chatError.value = e.localizedMessage ?: "Failed to generate response."
            } finally {
                _isStreaming.value = false
                _streamingText.value = ""
            }
        }
    }

    fun regenerateLast() {
        val lastUser = activeMessages.value.lastOrNull { it.role == "user" } ?: return
        sendMessage(lastUser.content, null, "")
    }

    suspend fun askVoiceTurn(prompt: String, history: List<ChatTurn>): Result<String> {
        return try {
            val routing = aiRepository.routeRequest(prompt, hasImage = false, prefs = latestPrefs)
            val memMatches = if (latestPrefs.injectMemoryEnabled) {
                PromptGuard.retrieveRelevantMemories(prompt, memories.value, null, maxItems = 3)
            } else emptyList()

            val systemBuilder = StringBuilder()
            systemBuilder.append(
                "You are ASTRA in live hands-free voice assistant mode. " +
                    "Reply naturally in 1 to 3 concise spoken sentences. " +
                    "Never use markdown symbols, bullet lists, tables, code fences, or hashtags because your reply will be read aloud."
            )
            if (memMatches.isNotEmpty()) {
                systemBuilder.append("\nRelevant approved user context:\n")
                memMatches.forEach { m ->
                    systemBuilder.append("${m.record.title}: ${m.record.content}\n")
                }
            }

            val buffer = StringBuilder()
            aiRepository.streamChat(
                model = routing.selectedModel,
                prompt = prompt,
                systemPrompt = systemBuilder.toString(),
                history = history.takeLast(8),
                imageBitmap = null
            ).collect { delta ->
                buffer.append(delta)
            }

            val answer = buffer.toString().trim()
            if (answer.isBlank()) {
                Result.failure(IllegalStateException("Model returned an empty voice response."))
            } else {
                Result.success(answer)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Voice turn error", e)
            Result.failure(e)
        }
    }

    fun branchFromMessage(msg: ChatMessage) {
        viewModelScope.launch {
            val newId = repo.createConversation(
                title = "Branch: ${msg.content.take(36)}",
                persona = latestPrefs.activePersona,
                systemPrompt = latestPrefs.customSystemPrompt
            ).getOrNull() ?: return@launch
            repo.addMessage(newId, msg.role, msg.content, modelId = msg.modelId, branchParentId = msg.id)
            _activeConversationId.value = newId
        }
    }

    fun toggleBookmark(msg: ChatMessage) {
        val convId = _activeConversationId.value ?: return
        viewModelScope.launch {
            repo.toggleMessageBookmark(convId, msg.id, !msg.bookmarked)
        }
    }

    fun saveChatPreferences(autoRoute: Boolean, modelId: String, persona: String, systemPrompt: String, injectMemory: Boolean) {
        viewModelScope.launch {
            localPrefs.setAutoRouting(autoRoute)
            localPrefs.setPreferredModel(modelId)
            localPrefs.setPersona(persona, systemPrompt)
            localPrefs.setInjectMemory(injectMemory)
        }
    }

    // --- Council ---
    fun runCouncil(question: String, models: List<ModelSpec>) {
        viewModelScope.launch {
            _councilRunning.value = true
            _councilError.value = null
            try {
                _councilResult.value = aiRepository.councilEngine.runCouncil(
                    question = question,
                    selectedModels = models,
                    includeStrictCritique = latestPrefs.labExperimentalCouncilCritique
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _councilError.value = e.localizedMessage ?: "AI Council failed."
            } finally {
                _councilRunning.value = false
            }
        }
    }

    // --- Arena ---
    fun runArena(prompt: String, modelA: ModelSpec, modelB: ModelSpec) {
        viewModelScope.launch {
            _arenaRunning.value = true
            try {
                val dA = async {
                    runCatching { aiRepository.generateDirect(modelA, prompt) }
                }
                val dB = async {
                    runCatching { aiRepository.generateDirect(modelB, prompt) }
                }
                val rA = dA.await()
                val rB = dB.await()
                _arenaBattle.value = ArenaBattleResult(
                    prompt = prompt,
                    modelA = modelA,
                    modelB = modelB,
                    responseA = rA.getOrNull(),
                    responseB = rB.getOrNull(),
                    errorA = rA.exceptionOrNull()?.localizedMessage,
                    errorB = rB.exceptionOrNull()?.localizedMessage
                )
            } finally {
                _arenaRunning.value = false
            }
        }
    }

    fun voteArenaWinner(battle: ArenaBattleResult, winner: String) {
        viewModelScope.launch {
            repo.saveArenaRecord(
                prompt = battle.prompt,
                modelA = battle.modelA.displayName,
                modelB = battle.modelB.displayName,
                winner = winner,
                latencyAMs = battle.responseA?.latencyMs ?: 0L,
                latencyBMs = battle.responseB?.latencyMs ?: 0L
            )
            _arenaBattle.value = null
        }
    }

    // --- Research ---
    fun hasSearchKey(): Boolean = searchProvider.hasBraveKey() || searchProvider.hasGoogleSearchKey()

    fun runResearch(query: String, mode: ResearchMode, domainFilter: String) {
        viewModelScope.launch {
            _researchRunning.value = true
            _researchError.value = null
            try {
                val out = researchEngine.runResearch(
                    query = query,
                    mode = mode,
                    preferredSearch = latestPrefs.searchProvider,
                    strictCitations = latestPrefs.labStrictCitationMode,
                    domainFilter = domainFilter
                )
                _researchOutput.value = out
                val serializedSources = out.sources.joinToString("\n") { "${it.title} | ${it.url}" }
                repo.saveResearchReport(
                    query = query,
                    mode = out.mode.name,
                    summary = out.reportMarkdown,
                    providerUsed = out.providerUsed,
                    sourceEntries = serializedSources,
                    sourceCount = out.sources.size
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _researchError.value = e.localizedMessage ?: "Research failed."
            } finally {
                _researchRunning.value = false
            }
        }
    }

    fun deleteResearchReport(id: String) {
        viewModelScope.launch { repo.deleteResearchReport(id) }
    }

    // --- Agents ---
    fun runAgent(agent: AgentSpec, objective: String) {
        agentJob?.cancel()
        agentJob = viewModelScope.launch {
            _agentRunning.value = true
            _agentLiveSteps.value = emptyList()
            try {
                val memContext = PromptGuard.retrieveRelevantMemories(objective, memories.value, null)
                    .joinToString("\n") { "- ${it.record.title}: ${it.record.content}" }
                val res = agentOrchestrator.execute(
                    agent = agent,
                    objective = objective,
                    approvedMemoryContext = memContext,
                    preferredSearch = latestPrefs.searchProvider,
                    onStep = { step ->
                        _agentLiveSteps.value = _agentLiveSteps.value.filterNot { it.stepNumber == step.stepNumber } + step
                    }
                )
                _agentLatestResult.value = res
                repo.saveAgentRun(
                    agentId = agent.id,
                    agentName = agent.name,
                    prompt = objective,
                    status = res.status,
                    output = res.finalOutput,
                    stepsUsed = res.steps.size,
                    latencyMs = res.latencyMs
                )
                repo.logAudit("AGENT_RUN", "AGENTS", "${agent.name} executed (${res.status})")
            } catch (e: CancellationException) {
                throw e
            } finally {
                _agentRunning.value = false
            }
        }
    }

    fun cancelAgentRun() {
        agentJob?.cancel()
        _agentRunning.value = false
    }

    // --- Studio ---
    fun generateStudioImage(prompt: String, inputBitmap: Bitmap?) {
        viewModelScope.launch {
            _studioLoading.value = true
            _studioError.value = null
            _studioBitmap.value = null
            try {
                val bmp = aiRepository.generateImage(prompt, inputBitmap)
                if (bmp != null) {
                    _studioBitmap.value = bmp
                    repo.saveCreativeAssetMeta(
                        title = prompt.take(40),
                        kind = "IMAGE",
                        prompt = prompt,
                        modelId = ModelCatalog.IMAGE_GEN_MODEL_ID
                    )
                } else {
                    _studioError.value = "No image was returned by ${ModelCatalog.IMAGE_GEN_MODEL_ID}."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioError.value = e.localizedMessage ?: "Image generation failed. Verify Blaze plan billing for Nano Banana 2.1."
            } finally {
                _studioLoading.value = false
            }
        }
    }

    fun generateStudioBrief(kind: String, prompt: String) {
        viewModelScope.launch {
            _studioLoading.value = true
            _studioError.value = null
            _studioText.value = null
            try {
                val instruction = when (kind) {
                    "VIDEO_PLAN" -> "Create a concise scene-by-scene video storyboard with duration, visual framing, audio cues, and captions."
                    "AUDIO_SCRIPT" -> "Write a clean narration/voiceover script ready for Text-to-Speech playback. Avoid stage directions inside spoken lines."
                    else -> "Create a bold creative design brief covering concept, layout hierarchy, color palette, typography, and export formats."
                }
                val resp = aiRepository.generateDirect(
                    model = ModelCatalog.find("gemini-4-hydrogen"),
                    prompt = "$instruction\n\nPrompt: $prompt",
                    systemPrompt = "You are ASTRA Studio Creative Director."
                )
                _studioText.value = resp.text
                repo.saveCreativeAssetMeta(prompt.take(40), kind, prompt, resp.modelId, resp.text.take(2000))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioError.value = e.localizedMessage ?: "Studio generation failed."
            } finally {
                _studioLoading.value = false
            }
        }
    }

    // --- Memory ---
    fun addMemory(layer: String, title: String, content: String, tags: String, projectId: String) {
        viewModelScope.launch {
            repo.saveMemory(layer, title, content, source = "User approved entry", tags = tags, projectId = projectId)
            repo.logAudit("MEMORY_CREATED", "KNOWLEDGE", "Saved ${MemoryLayer.safeParse(layer).label}: $title")
        }
    }

    fun toggleMemoryApproval(record: MemoryRecord) {
        viewModelScope.launch { repo.updateMemory(record.id, approved = !record.approved) }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch { repo.deleteMemory(id) }
    }

    // --- Nexus ---
    fun addTask(title: String, priority: String, due: String) {
        viewModelScope.launch { repo.addTask(title, priority = priority, dueLabel = due) }
    }
    fun toggleTask(task: WorkspaceTask) {
        viewModelScope.launch { repo.toggleTask(task.id, !task.completed) }
    }
    fun deleteTask(id: String) {
        viewModelScope.launch { repo.deleteTask(id) }
    }
    fun addNote(title: String, body: String, category: String) {
        viewModelScope.launch { repo.addNote(title, body, category) }
    }
    fun toggleNotePin(note: WorkspaceNote) {
        viewModelScope.launch { repo.toggleNotePin(note.id, !note.pinned) }
    }
    fun deleteNote(id: String) {
        viewModelScope.launch { repo.deleteNote(id) }
    }
    fun addProject(name: String, desc: String) {
        viewModelScope.launch { repo.createProject(name, desc) }
    }
    fun deleteProject(id: String) {
        viewModelScope.launch { repo.deleteProject(id) }
    }
    fun addAutomation(name: String, trigger: String, action: String) {
        viewModelScope.launch { repo.addAutomation(name, trigger, action) }
    }
    fun toggleAutomation(rule: AutomationRule) {
        viewModelScope.launch { repo.toggleAutomation(rule.id, !rule.enabled) }
    }
    fun deleteAutomation(id: String) {
        viewModelScope.launch { repo.deleteAutomation(id) }
    }

    fun generateDailySummary() {
        viewModelScope.launch {
            _isSummarizing.value = true
            try {
                val openTasks = tasks.value.filter { !it.completed }.take(15).joinToString("\n") { "- [${it.priority}] ${it.title}" }
                val recentNotes = notes.value.take(5).joinToString("\n") { "- ${it.title}: ${it.body.take(120)}" }
                val prompt = "Create a concise daily command briefing from these real workspace items.\n\nOpen Tasks:\n$openTasks\n\nRecent Notes:\n$recentNotes"
                _dailySummary.value = aiRepository.generateDirect(ModelCatalog.find("gemini-3.5-flash-lite"), prompt).text
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _dailySummary.value = "Summary failed: ${e.localizedMessage}"
            } finally {
                _isSummarizing.value = false
            }
        }
    }

    // --- Developer ---
    fun runDevStage(stage: String, codeOrSpec: String) {
        viewModelScope.launch {
            _devLoading.value = true
            _devError.value = null
            try {
                val resp = aiRepository.generateDirect(
                    model = ModelCatalog.find("gemini-4-hydrogen"),
                    prompt = "Workflow Stage: $stage\n\nInput:\n$codeOrSpec\n\nRespond rigorously with code blocks where helpful. Never claim you executed code.",
                    systemPrompt = "You are ASTRA Developer Assistant."
                )
                _devOutput.value = resp.text
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _devError.value = e.localizedMessage ?: "Developer analysis failed."
            } finally {
                _devLoading.value = false
            }
        }
    }

    fun testHttpEndpoint(method: String, rawUrl: String) {
        viewModelScope.launch {
            _apiTesting.value = true
            try {
                val safeUrl = PromptGuard.validatePublicHttpUrl(rawUrl).getOrElse {
                    _apiTestResult.value = "Blocked: ${it.message}"
                    return@launch
                }
                val result = withContext(Dispatchers.IO) {
                    val start = System.currentTimeMillis()
                    val builder = Request.Builder().url(safeUrl)
                    val req = if (method == "HEAD") builder.head().build() else builder.get().build()
                    httpClient.newCall(req).execute().use { resp ->
                        val body = if (method == "HEAD") "" else resp.body?.string().orEmpty().take(2500)
                        val ms = System.currentTimeMillis() - start
                        "HTTP ${resp.code} ${resp.message} (${ms} ms)\nContent-Type: ${resp.header("Content-Type")}\n\n$body"
                    }
                }
                _apiTestResult.value = result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _apiTestResult.value = "Request failed: ${e.localizedMessage}"
            } finally {
                _apiTesting.value = false
            }
        }
    }

    // --- Gaming ---
    fun addGameProfile(title: String, platform: String, goal: String, notes: String, items: String) {
        viewModelScope.launch { repo.addGameProfile(title, platform, goal, notes, items) }
    }
    fun deleteGameProfile(id: String) {
        viewModelScope.launch { repo.deleteGameProfile(id) }
    }
    fun askGameGuide(query: String) {
        viewModelScope.launch {
            _gamingLoading.value = true
            try {
                val resp = aiRepository.generateDirect(
                    model = ModelCatalog.find("gemini-4-hydrogen"),
                    prompt = "$query\n\nIMPORTANT: Do NOT invent promo/redeem codes, fake patch numbers, or unverified drop rates.",
                    systemPrompt = "You are ASTRA Gaming Companion."
                )
                _gamingGuide.value = resp.text
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _gamingGuide.value = "Error: ${e.localizedMessage}"
            } finally {
                _gamingLoading.value = false
            }
        }
    }

    // --- Labs ---
    fun toggleLabFlag(flag: String, enabled: Boolean) {
        viewModelScope.launch { localPrefs.setLabFlag(flag, enabled) }
    }
    fun resetLabFlags() {
        viewModelScope.launch { localPrefs.resetLabsFlags() }
    }

    // --- Providers & Security ---
    fun saveApiKey(slot: String, value: String, label: String) {
        val ok = vault.putSecret(slot, value)
        viewModelScope.launch {
            if (ok) {
                when (slot) {
                    SecureVault.SLOT_OPENAI -> localPrefs.setProviderEnabled(ProviderId.OPENAI.name, true)
                    SecureVault.SLOT_ANTHROPIC -> localPrefs.setProviderEnabled(ProviderId.ANTHROPIC.name, true)
                    SecureVault.SLOT_GROK -> localPrefs.setProviderEnabled(ProviderId.GROK.name, true)
                    SecureVault.SLOT_DEEPSEEK -> localPrefs.setProviderEnabled(ProviderId.DEEPSEEK.name, true)
                    SecureVault.SLOT_CUSTOM -> localPrefs.setProviderEnabled(ProviderId.CUSTOM.name, true)
                }
                repo.logAudit("KEY_STORED", "SECURITY", "Saved encrypted key for $label in Keystore vault.")
            }
        }
    }

    fun removeApiKey(slot: String, label: String) {
        vault.removeSecret(slot)
        viewModelScope.launch {
            repo.logAudit("KEY_REMOVED", "SECURITY", "Removed key for $label from Keystore vault.")
        }
    }

    fun toggleProvider(providerId: String, enabled: Boolean) {
        viewModelScope.launch { localPrefs.setProviderEnabled(providerId, enabled) }
    }

    fun saveCustomEndpoint(url: String, model: String) {
        viewModelScope.launch { localPrefs.setCustomEndpoint(url, model) }
    }

    fun testProvider(providerId: ProviderId, modelId: String) {
        viewModelScope.launch {
            _providerTestStatuses.value = _providerTestStatuses.value + (providerId.name to "Testing...")
            val res = aiRepository.testProvider(providerId, modelId)
            val label = if (res.ok) "OK: ${res.message}" else "FAIL: ${res.message}"
            _providerTestStatuses.value = _providerTestStatuses.value + (providerId.name to label)
        }
    }

    fun exportAllData() {
        viewModelScope.launch {
            val json = repo.exportAllDataJson().getOrElse { "Export failed: ${it.message}" }
            repo.logAudit("DATA_EXPORT", "PRIVACY", "Exported workspace JSON snapshot.")
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_TEXT, json)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(send, "Export ASTRA Workspace").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(chooser)
        }
    }

    fun wipeAllData() {
        viewModelScope.launch {
            vault.clearAll()
            repo.wipeAllUserData()
        }
    }

    companion object {
        private const val TAG = "AstraViewModel"

        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = context.applicationContext
                AstraViewModel(
                    appContext = app,
                    repo = AstraFirestoreRepository(app),
                    localPrefs = LocalPreferences(app),
                    vault = SecureVault(app)
                )
            }
        }
    }
}
