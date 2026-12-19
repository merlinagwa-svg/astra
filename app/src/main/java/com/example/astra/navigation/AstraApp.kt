package com.example.astra.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.astra.ai.ModelCatalog
import com.example.astra.security.SecureVault
import com.example.astra.ui.AstraViewModel
import com.example.astra.ui.agents.AgentsScreen
import com.example.astra.ui.auth.signOutUser
import com.example.astra.ui.chat.ArenaScreen
import com.example.astra.ui.chat.ChatScreen
import com.example.astra.ui.chat.CouncilScreen
import com.example.astra.ui.control.ControlScreen
import com.example.astra.ui.control.ProvidersScreen
import com.example.astra.ui.control.SecurityScreen
import com.example.astra.ui.developer.DeveloperScreen
import com.example.astra.ui.gaming.GamingScreen
import com.example.astra.ui.home.DashboardScreen
import com.example.astra.ui.home.DashboardSummary
import com.example.astra.ui.knowledge.MemoryScreen
import com.example.astra.ui.labs.LabsScreen
import com.example.astra.ui.nexus.NexusScreen
import com.example.astra.ui.research.ResearchScreen
import com.example.astra.ui.studio.StudioScreen
import com.example.astra.ui.voice.VoiceAssistantScreen
import com.example.ui.theme.AstraCyan
import com.example.ui.theme.AstraSurface
import com.example.ui.theme.AstraTextSecondary
import com.example.ui.theme.AstraVoid

private data class NavTab(val route: String, val label: String, val icon: ImageVector)

private val primaryTabs = listOf(
    NavTab(AstraRoute.DASHBOARD, "Home", Icons.Default.Home),
    NavTab(AstraRoute.CHAT, "Chat", Icons.Default.ChatBubble),
    NavTab(AstraRoute.AGENTS, "Agents", Icons.Default.Hub),
    NavTab(AstraRoute.NEXUS, "Nexus", Icons.Default.Dashboard),
    NavTab(AstraRoute.CONTROL, "Control", Icons.Default.Settings)
)

@Composable
fun AstraApp(
    userId: String,
    userName: String,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val vm: AstraViewModel = viewModel(key = userId, factory = AstraViewModel.factory(context))
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: AstraRoute.DASHBOARD

    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val activeConvId by vm.activeConversationId.collectAsStateWithLifecycle()
    val messages by vm.activeMessages.collectAsStateWithLifecycle()
    val projects by vm.projects.collectAsStateWithLifecycle()
    val memories by vm.memories.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val researchReports by vm.researchReports.collectAsStateWithLifecycle()
    val agentRuns by vm.agentRuns.collectAsStateWithLifecycle()
    val automations by vm.automations.collectAsStateWithLifecycle()
    val gameProfiles by vm.gameProfiles.collectAsStateWithLifecycle()
    val arenaRecords by vm.arenaRecords.collectAsStateWithLifecycle()
    val assets by vm.assets.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()

    val isStreaming by vm.isStreaming.collectAsStateWithLifecycle()
    val streamingText by vm.streamingText.collectAsStateWithLifecycle()
    val routingBanner by vm.routingBanner.collectAsStateWithLifecycle()
    val retrievedMemories by vm.retrievedMemories.collectAsStateWithLifecycle()
    val chatError by vm.chatError.collectAsStateWithLifecycle()

    val councilRunning by vm.councilRunning.collectAsStateWithLifecycle()
    val councilResult by vm.councilResult.collectAsStateWithLifecycle()
    val councilError by vm.councilError.collectAsStateWithLifecycle()

    val arenaRunning by vm.arenaRunning.collectAsStateWithLifecycle()
    val arenaBattle by vm.arenaBattle.collectAsStateWithLifecycle()

    val researchRunning by vm.researchRunning.collectAsStateWithLifecycle()
    val researchOutput by vm.researchOutput.collectAsStateWithLifecycle()
    val researchError by vm.researchError.collectAsStateWithLifecycle()

    val agentRunning by vm.agentRunning.collectAsStateWithLifecycle()
    val agentLiveSteps by vm.agentLiveSteps.collectAsStateWithLifecycle()
    val agentLatestResult by vm.agentLatestResult.collectAsStateWithLifecycle()

    val studioLoading by vm.studioLoading.collectAsStateWithLifecycle()
    val studioBitmap by vm.studioBitmap.collectAsStateWithLifecycle()
    val studioText by vm.studioText.collectAsStateWithLifecycle()
    val studioError by vm.studioError.collectAsStateWithLifecycle()

    val dailySummary by vm.dailySummary.collectAsStateWithLifecycle()
    val isSummarizing by vm.isSummarizing.collectAsStateWithLifecycle()

    val devLoading by vm.devLoading.collectAsStateWithLifecycle()
    val devOutput by vm.devOutput.collectAsStateWithLifecycle()
    val devError by vm.devError.collectAsStateWithLifecycle()
    val apiTestResult by vm.apiTestResult.collectAsStateWithLifecycle()
    val apiTesting by vm.apiTesting.collectAsStateWithLifecycle()

    val gamingLoading by vm.gamingLoading.collectAsStateWithLifecycle()
    val gamingGuide by vm.gamingGuide.collectAsStateWithLifecycle()
    val providerTestStatuses by vm.providerTestStatuses.collectAsStateWithLifecycle()

    val availableModels = remember(prefs, auditLogs.size) {
        vm.aiRepository.configuredModels(prefs)
    }

    val showChrome = currentRoute in primaryTabs.map { it.route } && currentRoute != AstraRoute.CHAT

    fun navigateTo(route: String) {
        if (route == currentRoute) return
        navController.navigate(route) {
            launchSingleTop = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = AstraVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(containerColor = AstraSurface) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = AstraCyan,
                                    selectedTextColor = AstraCyan,
                                    unselectedIconColor = AstraTextSecondary,
                                    unselectedTextColor = AstraTextSecondary,
                                    indicatorColor = AstraCyan.copy(alpha = 0.16f)
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (showChrome && useRail) {
                    NavigationRail(containerColor = AstraSurface) {
                        primaryTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTo(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AstraRoute.DASHBOARD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(AstraRoute.DASHBOARD) {
                        DashboardScreen(
                            summary = DashboardSummary(
                                userName = userName.substringBefore(" "),
                                activeModelName = ModelCatalog.find(prefs.preferredModelId, prefs.customModelName).displayName,
                                configuredProvidersCount = availableModels.map { it.provider }.distinct().size,
                                openTasksCount = tasks.count { !it.completed },
                                memoriesCount = memories.size,
                                conversationsCount = conversations.size,
                                agentRunsCount = agentRuns.size
                            ),
                            onNavigate = ::navigateTo
                        )
                    }

                    composable(AstraRoute.CHAT) {
                        ChatScreen(
                            conversations = conversations,
                            activeConversationId = activeConvId,
                            messages = messages,
                            projects = projects,
                            prefs = prefs,
                            availableModels = availableModels,
                            isStreaming = isStreaming,
                            streamingText = streamingText,
                            routingBanner = routingBanner,
                            retrievedMemories = retrievedMemories,
                            errorBanner = chatError,
                            onBack = { navController.popBackStack() },
                            onSelectConversation = vm::selectConversation,
                            onNewConversation = vm::newConversation,
                            onDeleteConversation = vm::deleteConversation,
                            onSendMessage = vm::sendMessage,
                            onStopStreaming = vm::stopStreaming,
                            onRegenerateLast = vm::regenerateLast,
                            onBranchFrom = vm::branchFromMessage,
                            onToggleBookmark = vm::toggleBookmark,
                            onSavePreferences = vm::saveChatPreferences,
                            onDismissError = vm::dismissChatError,
                            onOpenVoiceMode = { navigateTo(AstraRoute.VOICE) }
                        )
                    }

                    composable(AstraRoute.VOICE) {
                        VoiceAssistantScreen(
                            onBack = { navController.popBackStack() },
                            onAskVoiceTurn = vm::askVoiceTurn,
                            onAddTask = vm::addTask,
                            onAddNote = vm::addNote,
                            onNavigateRoute = ::navigateTo
                        )
                    }

                    composable(AstraRoute.COUNCIL) {
                        CouncilScreen(
                            availableModels = availableModels,
                            isRunning = councilRunning,
                            result = councilResult,
                            errorMessage = councilError,
                            onBack = { navController.popBackStack() },
                            onRunCouncil = vm::runCouncil
                        )
                    }

                    composable(AstraRoute.ARENA) {
                        ArenaScreen(
                            availableModels = availableModels,
                            history = arenaRecords,
                            isRunning = arenaRunning,
                            battle = arenaBattle,
                            onBack = { navController.popBackStack() },
                            onRunArena = vm::runArena,
                            onVoteWinner = vm::voteArenaWinner
                        )
                    }

                    composable(AstraRoute.RESEARCH) {
                        ResearchScreen(
                            hasSearchKey = vm.hasSearchKey(),
                            savedReports = researchReports,
                            isRunning = researchRunning,
                            latestOutput = researchOutput,
                            errorMessage = researchError,
                            onBack = { navController.popBackStack() },
                            onRunResearch = vm::runResearch,
                            onDeleteReport = vm::deleteResearchReport
                        )
                    }

                    composable(AstraRoute.AGENTS) {
                        AgentsScreen(
                            isRunning = agentRunning,
                            liveSteps = agentLiveSteps,
                            latestResult = agentLatestResult,
                            runHistory = agentRuns,
                            onBack = { navController.popBackStack() },
                            onRunAgent = vm::runAgent,
                            onCancelRun = vm::cancelAgentRun
                        )
                    }

                    composable(AstraRoute.STUDIO) {
                        StudioScreen(
                            isLoading = studioLoading,
                            generatedBitmap = studioBitmap,
                            generatedText = studioText,
                            errorMessage = studioError,
                            assets = assets,
                            onBack = { navController.popBackStack() },
                            onGenerateImage = vm::generateStudioImage,
                            onGenerateBrief = vm::generateStudioBrief
                        )
                    }

                    composable(AstraRoute.NEXUS) {
                        NexusScreen(
                            tasks = tasks,
                            notes = notes,
                            projects = projects,
                            automations = automations,
                            dailySummary = dailySummary,
                            isSummarizing = isSummarizing,
                            onBack = { navController.popBackStack() },
                            onAddTask = vm::addTask,
                            onToggleTask = vm::toggleTask,
                            onDeleteTask = vm::deleteTask,
                            onAddNote = vm::addNote,
                            onToggleNotePin = vm::toggleNotePin,
                            onDeleteNote = vm::deleteNote,
                            onAddProject = vm::addProject,
                            onDeleteProject = vm::deleteProject,
                            onAddAutomation = vm::addAutomation,
                            onToggleAutomation = vm::toggleAutomation,
                            onDeleteAutomation = vm::deleteAutomation,
                            onGenerateDailySummary = vm::generateDailySummary
                        )
                    }

                    composable(AstraRoute.MEMORY) {
                        MemoryScreen(
                            memories = memories,
                            projects = projects,
                            onBack = { navController.popBackStack() },
                            onAddMemory = vm::addMemory,
                            onToggleApproved = vm::toggleMemoryApproval,
                            onDeleteMemory = vm::deleteMemory
                        )
                    }

                    composable(AstraRoute.DEVELOPER) {
                        DeveloperScreen(
                            isLoading = devLoading,
                            outputMarkdown = devOutput,
                            errorMessage = devError,
                            apiTestResult = apiTestResult,
                            isTestingApi = apiTesting,
                            onBack = { navController.popBackStack() },
                            onRunDevTask = vm::runDevStage,
                            onTestHttpEndpoint = vm::testHttpEndpoint
                        )
                    }

                    composable(AstraRoute.GAMING) {
                        GamingScreen(
                            profiles = gameProfiles,
                            isLoadingGuide = gamingLoading,
                            guideMarkdown = gamingGuide,
                            onBack = { navController.popBackStack() },
                            onAddProfile = vm::addGameProfile,
                            onDeleteProfile = vm::deleteGameProfile,
                            onAskGuide = vm::askGameGuide
                        )
                    }

                    composable(AstraRoute.LABS) {
                        LabsScreen(
                            prefs = prefs,
                            onBack = { navController.popBackStack() },
                            onToggleFlag = vm::toggleLabFlag,
                            onResetDefaults = vm::resetLabFlags
                        )
                    }

                    composable(AstraRoute.CONTROL) {
                        ControlScreen(
                            userEmail = userEmail,
                            configuredKeysCount = vm.vault.configuredSlotCount(SecureVault.ALL_SLOTS),
                            auditCount = auditLogs.size,
                            totalMessagesCount = conversations.size,
                            onBack = { navController.popBackStack() },
                            onNavigate = ::navigateTo,
                            onSignOut = {
                                signOutUser(credentialManager, scope)
                            }
                        )
                    }

                    composable(AstraRoute.PROVIDERS) {
                        ProvidersScreen(
                            prefs = prefs,
                            vault = vm.vault,
                            testStatuses = providerTestStatuses,
                            onBack = { navController.popBackStack() },
                            onSaveKey = vm::saveApiKey,
                            onRemoveKey = vm::removeApiKey,
                            onToggleProvider = vm::toggleProvider,
                            onSaveCustomEndpoint = vm::saveCustomEndpoint,
                            onTestProvider = vm::testProvider
                        )
                    }

                    composable(AstraRoute.SECURITY) {
                        SecurityScreen(
                            configuredVaultSlots = vm.vault.configuredSlotCount(SecureVault.ALL_SLOTS),
                            auditLogs = auditLogs,
                            onBack = { navController.popBackStack() },
                            onExportAllData = vm::exportAllData,
                            onWipeAllData = vm::wipeAllData
                        )
                    }
                }
            }
        }
    }
}
