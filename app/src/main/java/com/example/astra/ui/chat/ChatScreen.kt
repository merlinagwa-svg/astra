package com.example.astra.ui.chat

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.astra.ai.AiRepository
import com.example.astra.ai.ModelCatalog
import com.example.astra.ai.ModelSpec
import com.example.astra.data.model.ChatMessage
import com.example.astra.data.model.Conversation
import com.example.astra.data.model.ProjectSpace
import com.example.astra.data.repository.AstraPrefs
import com.example.astra.security.PromptGuard
import com.example.astra.ui.components.AstraMarkdownView
import com.example.astra.ui.components.AstraStatusBadge
import com.example.astra.ui.components.AstraTopBar
import com.example.astra.ui.components.EmptyAstraState
import com.example.astra.ui.components.GlassPanel
import com.example.ui.theme.AstraAmber
import com.example.ui.theme.AstraBorder
import com.example.ui.theme.AstraCard
import com.example.ui.theme.AstraCyan
import com.example.ui.theme.AstraEmerald
import com.example.ui.theme.AstraRose
import com.example.ui.theme.AstraTextPrimary
import com.example.ui.theme.AstraTextSecondary
import com.example.ui.theme.AstraViolet
import com.example.ui.theme.AstraVoid
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    conversations: List<Conversation>,
    activeConversationId: String?,
    messages: List<ChatMessage>,
    projects: List<ProjectSpace>,
    prefs: AstraPrefs,
    availableModels: List<ModelSpec>,
    isStreaming: Boolean,
    streamingText: String,
    routingBanner: String,
    retrievedMemories: List<PromptGuard.RetrievedMemory>,
    errorBanner: String?,
    onBack: () -> Unit,
    onSelectConversation: (String) -> Unit,
    onNewConversation: (projectId: String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onSendMessage: (text: String, bitmap: Bitmap?, projectId: String) -> Unit,
    onStopStreaming: () -> Unit,
    onRegenerateLast: () -> Unit,
    onBranchFrom: (ChatMessage) -> Unit,
    onToggleBookmark: (ChatMessage) -> Unit,
    onSavePreferences: (autoRoute: Boolean, modelId: String, persona: String, systemPrompt: String, injectMemory: Boolean) -> Unit,
    onDismissError: () -> Unit,
    onOpenVoiceMode: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    var input by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showConfigSheet by remember { mutableStateOf(false) }
    var showMemoryInspector by remember { mutableStateOf(false) }
    var historySearch by remember { mutableStateOf("") }
    var activeProjectId by remember { mutableStateOf("") }

    // On-device TextToSpeech for spoken responses (no permission needed)
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.getDefault()
            }
        }
        tts = instance
        onDispose { instance.shutdown() }
    }

    // Zero-permission Android Photo Picker
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                // Downscale to stay well under 20MB inline media payload
                val maxDim = 1280
                val scale = minOf(1f, maxDim.toFloat() / maxOf(raw.width, raw.height).toFloat())
                attachedBitmap = if (scale < 1f) {
                    Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt(), (raw.height * scale).toInt(), true)
                } else raw
            }
        }
    }

    // System speech recognizer intent (no RECORD_AUDIO permission needed)
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                input = if (input.isBlank()) spoken else "$input $spoken"
            }
        }
    }

    LaunchedEffect(messages.size, streamingText.length) {
        val target = (messages.size + if (isStreaming) 1 else 0 - 1).coerceAtLeast(0)
        if (target > 0) listState.animateScrollToItem(target)
    }

    val activeConversation = conversations.firstOrNull { it.id == activeConversationId }
    val activeModelLabel = ModelCatalog.find(prefs.preferredModelId, prefs.customModelName).displayName

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AstraVoid)
            .imePadding()
    ) {
        AstraTopBar(
            title = activeConversation?.title ?: "ASTRA Intelligence",
            subtitle = if (prefs.autoRouting) "Auto-Router • ${prefs.activePersona}" else activeModelLabel,
            onBack = onBack,
            trailing = {
                IconButton(onClick = onOpenVoiceMode, modifier = Modifier.testTag("chat_voice_mode_button")) {
                    Icon(Icons.Default.GraphicEq, contentDescription = "Open hands-free voice mode", tint = AstraEmerald)
                }
                IconButton(onClick = { showHistorySheet = true }, modifier = Modifier.testTag("chat_history_button")) {
                    Icon(Icons.Default.History, contentDescription = "Conversation history", tint = AstraTextPrimary)
                }
                IconButton(onClick = { showConfigSheet = true }, modifier = Modifier.testTag("chat_config_button")) {
                    Icon(Icons.Default.Tune, contentDescription = "Model and persona settings", tint = AstraCyan)
                }
                IconButton(
                    onClick = {
                        val export = buildString {
                            appendLine("# ${activeConversation?.title ?: "ASTRA Conversation"}")
                            appendLine()
                            messages.forEach {
                                appendLine("**${it.role.uppercase()}** (${it.modelId})")
                                appendLine(it.content)
                                appendLine()
                            }
                        }
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, export)
                        }
                        context.startActivity(Intent.createChooser(send, "Export Conversation"))
                    },
                    enabled = messages.isNotEmpty(),
                    modifier = Modifier.testTag("chat_export_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Export conversation", tint = AstraTextSecondary)
                }
            }
        )

        // Routing & Memory status ribbon
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (routingBanner.isNotBlank()) {
                AstraStatusBadge(text = routingBanner, color = AstraCyan)
            }
            if (retrievedMemories.isNotEmpty()) {
                AstraStatusBadge(
                    text = "${retrievedMemories.size} MEMOR${if (retrievedMemories.size == 1) "Y" else "IES"}",
                    color = AstraEmerald,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { showMemoryInspector = true }
                )
            }
            if (projects.isNotEmpty()) {
                FilterChip(
                    selected = activeProjectId.isNotBlank(),
                    onClick = {
                        activeProjectId = if (activeProjectId.isBlank()) projects.first().id else ""
                    },
                    label = {
                        Text(
                            projects.firstOrNull { it.id == activeProjectId }?.name ?: "No Project Scope",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }
        }

        if (!errorBanner.isNullOrBlank()) {
            Surface(
                color = AstraRose.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, AstraRose.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = errorBanner,
                        style = MaterialTheme.typography.bodySmall,
                        color = AstraRose,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissError) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss error", tint = AstraRose)
                    }
                }
            }
        }

        // Message Stream
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty() && !isStreaming) {
                item {
                    EmptyAstraState(
                        icon = Icons.Default.AutoAwesome,
                        title = "Ready for Multi-Model Intelligence",
                        message = "Ask anything, attach an image, dictate with voice, or tune routing & persona from the top-right panel."
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "Design a clean Kotlin repository architecture with offline-first caching",
                            "Compare microservices vs modular monolith trade-offs for a small team",
                            "Draft a 30-day AI engineering study roadmap with milestones"
                        ).forEach { prompt ->
                            GlassPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { input = prompt },
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Text(prompt, style = MaterialTheme.typography.bodySmall, color = AstraCyan)
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                ChatBubble(
                    message = msg,
                    onCopy = { clipboard.setText(AnnotatedString(msg.content)) },
                    onSpeak = { tts?.speak(msg.content.take(3000), TextToSpeech.QUEUE_FLUSH, null, "astra_tts") },
                    onBookmark = { onToggleBookmark(msg) },
                    onBranch = { onBranchFrom(msg) }
                )
            }

            if (isStreaming) {
                item {
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = AstraCyan.copy(alpha = 0.5f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = AstraCyan
                            )
                            Text("Streaming response...", style = MaterialTheme.typography.labelSmall, color = AstraCyan)
                        }
                        if (streamingText.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            AstraMarkdownView(text = streamingText)
                        }
                    }
                }
            }
        }

        // Attached image preview
        attachedBitmap?.let { bmp ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Attached image preview",
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Text("Image attached for multimodal analysis", style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary, modifier = Modifier.weight(1f))
                IconButton(onClick = { attachedBitmap = null }) {
                    Icon(Icons.Default.Close, contentDescription = "Remove attached image", tint = AstraTextSecondary)
                }
            }
        }

        // Composer Bar
        Surface(
            color = AstraCard,
            border = BorderStroke(1.dp, AstraBorder),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.testTag("chat_attach_image")
                    ) {
                        Icon(Icons.Default.Image, contentDescription = "Attach image", tint = AstraTextSecondary)
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("Message ASTRA...", color = AstraTextSecondary) },
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AstraCyan,
                            unfocusedBorderColor = AstraBorder,
                            focusedTextColor = AstraTextPrimary,
                            unfocusedTextColor = AstraTextPrimary
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    IconButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to ASTRA")
                                }
                                voiceLauncher.launch(intent)
                            }
                        },
                        modifier = Modifier.testTag("chat_voice_input")
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = "Voice input", tint = AstraTextSecondary)
                    }
                    if (isStreaming) {
                        IconButton(onClick = onStopStreaming, modifier = Modifier.testTag("chat_stop_button")) {
                            Surface(shape = CircleShape, color = AstraRose, modifier = Modifier.size(38.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Stop, contentDescription = "Stop generation", tint = AstraVoid, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    } else {
                        IconButton(
                            onClick = {
                                if (input.isNotBlank() || attachedBitmap != null) {
                                    val txt = input.trim().ifBlank { "Analyze this attached image." }
                                    val bmp = attachedBitmap
                                    input = ""
                                    attachedBitmap = null
                                    onSendMessage(txt, bmp, activeProjectId)
                                }
                            },
                            enabled = input.isNotBlank() || attachedBitmap != null,
                            modifier = Modifier.testTag("chat_send_button")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (input.isNotBlank() || attachedBitmap != null) AstraCyan else AstraBorder,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Send message",
                                        tint = AstraVoid,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                if (messages.isNotEmpty() && !isStreaming) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onRegenerateLast, modifier = Modifier.testTag("chat_regen_button")) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Regenerate", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    // History Sheet
    if (showHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            containerColor = AstraCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Conversations", style = MaterialTheme.typography.titleLarge, color = AstraTextPrimary)
                    TextButton(
                        onClick = {
                            onNewConversation(activeProjectId)
                            showHistorySheet = false
                        },
                        modifier = Modifier.testTag("new_conversation_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("New")
                    }
                }
                OutlinedTextField(
                    value = historySearch,
                    onValueChange = { historySearch = it },
                    placeholder = { Text("Search conversations...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val filtered = conversations.filter {
                    historySearch.isBlank() || it.title.contains(historySearch, ignoreCase = true)
                }
                if (filtered.isEmpty()) {
                    Text("No matching conversations.", style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                } else {
                    filtered.take(20).forEach { conv ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (conv.id == activeConversationId) AstraCyan.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable {
                                    onSelectConversation(conv.id)
                                    showHistorySheet = false
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(conv.title, style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${conv.persona} • ${conv.modelId}", style = MaterialTheme.typography.labelSmall, color = AstraTextSecondary)
                            }
                            IconButton(onClick = { onDeleteConversation(conv.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete conversation", tint = AstraTextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    // Model & Persona Configuration Sheet
    if (showConfigSheet) {
        var autoRoute by remember { mutableStateOf(prefs.autoRouting) }
        var selectedModelId by remember { mutableStateOf(prefs.preferredModelId) }
        var selectedPersona by remember { mutableStateOf(prefs.activePersona) }
        var sysPrompt by remember { mutableStateOf(prefs.customSystemPrompt) }
        var injectMem by remember { mutableStateOf(prefs.injectMemoryEnabled) }

        ModalBottomSheet(
            onDismissRequest = { showConfigSheet = false },
            containerColor = AstraCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Intelligence Routing & Persona", style = MaterialTheme.typography.titleLarge, color = AstraTextPrimary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Intelligent Auto-Routing", style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary)
                        Text("Selects optimal configured model per task", style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                    }
                    Switch(checked = autoRoute, onCheckedChange = { autoRoute = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Inject Approved Memory", style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary)
                        Text("Retrieves only relevant approved facts", style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                    }
                    Switch(checked = injectMem, onCheckedChange = { injectMem = it })
                }
                Text("Configured Models", style = MaterialTheme.typography.labelMedium, color = AstraCyan)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableModels.forEach { spec ->
                        FilterChip(
                            selected = selectedModelId == spec.id,
                            onClick = { selectedModelId = spec.id },
                            label = { Text(spec.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text("Persona", style = MaterialTheme.typography.labelMedium, color = AstraViolet)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiRepository.personas.forEach { (name, defaultPrompt) ->
                        FilterChip(
                            selected = selectedPersona == name,
                            onClick = {
                                selectedPersona = name
                                sysPrompt = defaultPrompt
                            },
                            label = { Text(name, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = sysPrompt,
                    onValueChange = { sysPrompt = it },
                    label = { Text("System Instructions") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { showConfigSheet = false }) { Text("Cancel") }
                    TextButton(
                        onClick = {
                            onSavePreferences(autoRoute, selectedModelId, selectedPersona, sysPrompt, injectMem)
                            showConfigSheet = false
                        }
                    ) { Text("Apply", color = AstraCyan, fontWeight = FontWeight.Bold) }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showMemoryInspector) {
        AlertDialog(
            onDismissRequest = { showMemoryInspector = false },
            containerColor = AstraCard,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Psychology, contentDescription = null, tint = AstraEmerald)
                    Text("Retrieved Memory Context")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    retrievedMemories.forEach { item ->
                        GlassPanel(contentPadding = PaddingValues(10.dp)) {
                            Text(item.record.title, style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary)
                            Text("Reason: ${item.reason} (score ${item.score})", style = MaterialTheme.typography.labelSmall, color = AstraEmerald)
                            Text(item.record.content, style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary, maxLines = 3)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMemoryInspector = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onBookmark: () -> Unit,
    onBranch: () -> Unit
) {
    val isUser = message.role == "user"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) AstraCyan.copy(alpha = 0.16f) else AstraCard,
            border = BorderStroke(1.dp, if (isUser) AstraCyan.copy(alpha = 0.45f) else AstraBorder),
            modifier = Modifier.widthIn(max = 340.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (!isUser && message.modelId.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        Text(message.modelId, style = MaterialTheme.typography.labelSmall, color = AstraCyan)
                        if (message.latencyMs > 0) {
                            Text("${message.latencyMs}ms", style = MaterialTheme.typography.labelSmall, color = AstraTextSecondary)
                        }
                    }
                }
                if (isUser) {
                    Text(message.content, style = MaterialTheme.typography.bodyMedium, color = AstraTextPrimary)
                } else {
                    AstraMarkdownView(text = message.content)
                }
                if (!isUser) {
                    if (message.routingReason.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(message.routingReason, style = MaterialTheme.typography.labelSmall, color = AstraAmber)
                    }
                    Row(
                        modifier = Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        IconButton(onClick = onCopy) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy message", tint = AstraTextSecondary, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = onSpeak) {
                            Icon(Icons.Default.VolumeUp, contentDescription = "Read aloud", tint = AstraTextSecondary, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = onBookmark) {
                            Icon(
                                if (message.bookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Bookmark message",
                                tint = if (message.bookmarked) AstraAmber else AstraTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onBranch) {
                            Icon(Icons.Default.CallSplit, contentDescription = "Branch conversation", tint = AstraTextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
