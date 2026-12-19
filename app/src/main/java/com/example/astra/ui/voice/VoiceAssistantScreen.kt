package com.example.astra.ui.voice

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.astra.ai.ChatTurn
import com.example.astra.ui.components.AstraStatusBadge
import com.example.astra.ui.components.AstraTopBar
import com.example.astra.ui.components.GlassPanel
import com.example.astra.voice.PhoneActionExecutor
import com.example.astra.voice.PhoneActionParser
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

enum class VoiceOrbState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR
}

private data class VoiceEntry(
    val id: String = UUID.randomUUID().toString(),
    val role: String, // "user", "assistant", "action"
    val text: String,
    val badge: String = ""
)

@Composable
fun VoiceAssistantScreen(
    onBack: () -> Unit,
    onAskVoiceTurn: suspend (prompt: String, history: List<ChatTurn>) -> Result<String>,
    onAddTask: (title: String, priority: String, dueDate: String) -> Unit,
    onAddNote: (title: String, content: String, tags: String) -> Unit,
    onNavigateRoute: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var orbState by remember { mutableStateOf(VoiceOrbState.IDLE) }
    var liveCaption by remember { mutableStateOf("Tap the orb to start talking with ASTRA.") }
    var lastActionBadge by remember { mutableStateOf<String?>(null) }
    var handsFreeLoop by remember { mutableStateOf(true) }
    var voiceOutputEnabled by remember { mutableStateOf(true) }
    var micRms by remember { mutableFloatStateOf(0f) }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val transcript = remember { mutableStateListOf<VoiceEntry>() }
    val conversationHistory = remember { mutableStateListOf<ChatTurn>() }
    var pendingAutoListen by remember { mutableStateOf(false) }

    val speechAvailable = remember(context) { SpeechRecognizer.isRecognitionAvailable(context) }
    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    var activeRun by remember { mutableStateOf(false) }

    // Reference forwarders for callbacks
    var startListeningAction by remember { mutableStateOf<() -> Unit>({}) }
    var handleUtteranceAction by remember { mutableStateOf<(String) -> Unit>({}) }

    // On-device Text-to-Speech (100% free, zero API calls)
    DisposableEffect(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.getDefault()
                instance?.setSpeechRate(1.03f)
                instance?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        scope.launch {
                            orbState = VoiceOrbState.SPEAKING
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        scope.launch {
                            if (activeRun && handsFreeLoop) {
                                delay(280)
                                pendingAutoListen = true
                            } else {
                                orbState = VoiceOrbState.IDLE
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        scope.launch { orbState = VoiceOrbState.IDLE }
                    }
                })
                ttsReady = true
            }
        }
        tts = instance
        onDispose {
            runCatching { instance.stop() }
            runCatching { instance.shutdown() }
        }
    }

    // Cleanup SpeechRecognizer when leaving Voice Mode
    DisposableEffect(Unit) {
        onDispose {
            activeRun = false
            runCatching { speechRecognizer?.cancel() }
            runCatching { speechRecognizer?.destroy() }
        }
    }

    fun speakOut(text: String) {
        val clean = PhoneActionParser.stripMarkdownForSpeech(text).take(2000)
        if (!voiceOutputEnabled || !ttsReady || clean.isBlank()) {
            if (activeRun && handsFreeLoop) {
                pendingAutoListen = true
            } else {
                orbState = VoiceOrbState.IDLE
            }
            return
        }
        orbState = VoiceOrbState.SPEAKING
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "astra_voice_${System.currentTimeMillis()}")
    }

    // Zero-permission fallback voice dialog
    val fallbackVoiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                handleUtteranceAction(spoken)
            } else {
                orbState = VoiceOrbState.IDLE
            }
        } else {
            orbState = VoiceOrbState.IDLE
        }
    }

    fun launchFallbackRecognizer() {
        runCatching {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to ASTRA")
            }
            fallbackVoiceLauncher.launch(intent)
        }.onFailure {
            orbState = VoiceOrbState.ERROR
            liveCaption = "Speech recognition is not available on this device."
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            activeRun = true
            startListeningAction()
        } else {
            liveCaption = "Mic permission denied — using tap-to-speak popup instead."
            launchFallbackRecognizer()
        }
    }

    handleUtteranceAction = { spokenRaw ->
        val spoken = spokenRaw.trim()
        if (spoken.isBlank()) {
            if (activeRun && handsFreeLoop) pendingAutoListen = true else orbState = VoiceOrbState.IDLE
        } else {
            transcript.add(VoiceEntry(role = "user", text = spoken))
            orbState = VoiceOrbState.THINKING
            liveCaption = "“$spoken”"
            micRms = 0f

            // Check safe local phone commands first (instant & offline!)
            val command = PhoneActionParser.parse(spoken)
            if (command != null) {
                val result = PhoneActionExecutor.execute(
                    context = context,
                    command = command,
                    onAddTask = onAddTask,
                    onAddNote = onAddNote
                )
                lastActionBadge = result.actionLabel
                transcript.add(VoiceEntry(role = "action", text = result.spokenReply, badge = result.actionLabel))
                liveCaption = result.spokenReply
                speakOut(result.spokenReply)
                if (result.navigateToRoute != null) {
                    activeRun = false
                    scope.launch {
                        delay(700)
                        onNavigateRoute(result.navigateToRoute)
                    }
                }
            } else {
                // Send to Gemini AI (concise spoken reply)
                scope.launch {
                    val replyResult = onAskVoiceTurn(spoken, conversationHistory.toList())
                    replyResult.onSuccess { reply ->
                        val cleanReply = PhoneActionParser.stripMarkdownForSpeech(reply)
                        conversationHistory.add(ChatTurn("user", spoken))
                        conversationHistory.add(ChatTurn("assistant", cleanReply))
                        transcript.add(VoiceEntry(role = "assistant", text = cleanReply))
                        liveCaption = cleanReply
                        speakOut(cleanReply)
                    }.onFailure { err ->
                        val msg = err.localizedMessage ?: "I couldn't reach Gemini right now."
                        transcript.add(VoiceEntry(role = "assistant", text = msg, badge = "ERROR"))
                        liveCaption = msg
                        orbState = VoiceOrbState.ERROR
                        activeRun = false
                    }
                }
            }
        }
    }

    startListeningAction = {
        runCatching { tts?.stop() }
        if (!hasMicPermission) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else if (!speechAvailable) {
            launchFallbackRecognizer()
        } else {
            runCatching {
                val recognizer = speechRecognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { sr ->
                    sr.setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            orbState = VoiceOrbState.LISTENING
                            liveCaption = "Listening..."
                        }

                        override fun onBeginningOfSpeech() {}

                        override fun onRmsChanged(rmsdB: Float) {
                            micRms = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        }

                        override fun onBufferReceived(buffer: ByteArray?) {}

                        override fun onEndOfSpeech() {
                            micRms = 0f
                        }

                        override fun onError(error: Int) {
                            micRms = 0f
                            val isSilence = error == SpeechRecognizer.ERROR_NO_MATCH ||
                                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                            if (isSilence && activeRun && handsFreeLoop) {
                                scope.launch {
                                    delay(350)
                                    pendingAutoListen = true
                                }
                            } else {
                                orbState = VoiceOrbState.IDLE
                                liveCaption = when (error) {
                                    SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error. Tap the orb to retry."
                                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                        "Speech service needs a connection. Tap to retry."
                                    else -> "Didn't catch that. Tap the orb to speak again."
                                }
                                activeRun = false
                            }
                        }

                        override fun onResults(results: Bundle?) {
                            val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                            if (!spoken.isNullOrBlank()) {
                                handleUtteranceAction(spoken)
                            } else if (activeRun && handsFreeLoop) {
                                pendingAutoListen = true
                            } else {
                                orbState = VoiceOrbState.IDLE
                            }
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                            if (!partial.isNullOrBlank()) {
                                liveCaption = "“$partial...”"
                            }
                        }

                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })
                    speechRecognizer = sr
                }
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                }
                orbState = VoiceOrbState.LISTENING
                liveCaption = "Listening..."
                recognizer.startListening(intent)
            }.onFailure {
                launchFallbackRecognizer()
            }
        }
    }

    LaunchedEffect(pendingAutoListen) {
        if (pendingAutoListen) {
            pendingAutoListen = false
            if (activeRun && handsFreeLoop) {
                startListeningAction()
            }
        }
    }

    LaunchedEffect(transcript.size) {
        if (transcript.isNotEmpty()) {
            listState.animateScrollToItem(transcript.size - 1)
        }
    }

    fun stopAll() {
        activeRun = false
        pendingAutoListen = false
        micRms = 0f
        runCatching { speechRecognizer?.cancel() }
        runCatching { tts?.stop() }
        orbState = VoiceOrbState.IDLE
        liveCaption = "Voice mode paused. Tap the orb to resume."
    }

    val accentColor = when (orbState) {
        VoiceOrbState.IDLE -> AstraCyan
        VoiceOrbState.LISTENING -> AstraCyan
        VoiceOrbState.THINKING -> AstraViolet
        VoiceOrbState.SPEAKING -> AstraEmerald
        VoiceOrbState.ERROR -> AstraRose
    }

    val statusText = when (orbState) {
        VoiceOrbState.IDLE -> "READY • FREE ON-DEVICE VOICE"
        VoiceOrbState.LISTENING -> "LISTENING..."
        VoiceOrbState.THINKING -> "THINKING..."
        VoiceOrbState.SPEAKING -> "SPEAKING • TAP ORB TO INTERRUPT"
        VoiceOrbState.ERROR -> "CHECK MIC OR CONNECTION"
    }

    val quickCommands = listOf(
        "Set timer 5 minutes",
        "Set alarm for 7:30 am",
        "Open Wi-Fi settings",
        "Open Camera",
        "Add task buy groceries",
        "Directions to nearest coffee shop"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AstraVoid)
    ) {
        AstraTopBar(
            title = "ASTRA Voice",
            subtitle = "Hands-free talk back & safe phone commands",
            onBack = {
                stopAll()
                onBack()
            },
            trailing = {
                IconButton(
                    onClick = {
                        voiceOutputEnabled = !voiceOutputEnabled
                        if (!voiceOutputEnabled) runCatching { tts?.stop() }
                    },
                    modifier = Modifier.testTag("voice_mute_toggle")
                ) {
                    Icon(
                        imageVector = if (voiceOutputEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = if (voiceOutputEnabled) "Mute voice reply" else "Unmute voice reply",
                        tint = if (voiceOutputEnabled) AstraEmerald else AstraTextSecondary
                    )
                }
                IconButton(
                    onClick = { handsFreeLoop = !handsFreeLoop },
                    modifier = Modifier.testTag("voice_loop_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Default.Loop,
                        contentDescription = if (handsFreeLoop) "Disable continuous hands-free mode" else "Enable continuous hands-free mode",
                        tint = if (handsFreeLoop) AstraCyan else AstraTextSecondary
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            AstraStatusBadge(
                text = statusText,
                color = accentColor,
                pulsing = orbState != VoiceOrbState.IDLE
            )
            Spacer(modifier = Modifier.height(14.dp))

            // Animated Voice Orb
            VoiceOrb(
                state = orbState,
                rms = micRms,
                accentColor = accentColor,
                onClick = {
                    when (orbState) {
                        VoiceOrbState.LISTENING, VoiceOrbState.THINKING -> stopAll()
                        VoiceOrbState.SPEAKING -> {
                            // Barge-in: interrupt speech and listen immediately
                            activeRun = true
                            startListeningAction()
                        }
                        VoiceOrbState.IDLE, VoiceOrbState.ERROR -> {
                            activeRun = true
                            startListeningAction()
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = liveCaption,
                style = MaterialTheme.typography.bodyMedium,
                color = AstraTextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            )

            lastActionBadge?.let { badge ->
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AstraAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AstraAmber.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = AstraAmber, modifier = Modifier.size(16.dp))
                        Text(badge, style = MaterialTheme.typography.labelMedium, color = AstraAmber)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Mode controls row
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (activeRun) AstraRose.copy(alpha = 0.18f) else AstraCyan.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, if (activeRun) AstraRose else AstraCyan),
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (activeRun) stopAll() else {
                                activeRun = true
                                startListeningAction()
                            }
                        }
                        .testTag("voice_primary_toggle")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (activeRun) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = if (activeRun) "Stop voice session" else "Start voice session",
                            tint = if (activeRun) AstraRose else AstraCyan,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = if (handsFreeLoop) "Hands-Free Loop: ON" else "Single Turn Mode",
                        style = MaterialTheme.typography.labelLarge,
                        color = AstraTextPrimary
                    )
                    Text(
                        text = "Android Speech + TTS • Free, zero extra API cost",
                        style = MaterialTheme.typography.labelSmall,
                        color = AstraTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quick Phone Commands Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickCommands.forEach { cmd ->
                    AssistChip(
                        onClick = { handleUtteranceAction(cmd) },
                        label = { Text(cmd, style = MaterialTheme.typography.labelSmall) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = AstraCard,
                            labelColor = AstraTextPrimary
                        ),
                        border = BorderStroke(1.dp, AstraBorder)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Live Session Transcript
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (transcript.isEmpty()) {
                item {
                    GlassPanel {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Try saying things like:",
                                style = MaterialTheme.typography.titleSmall,
                                color = AstraCyan
                            )
                            Text("• “Set a timer for 10 minutes” or “Alarm for 7 AM”", style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                            Text("• “Open Wi-Fi settings”, “Open Camera”, or “Open YouTube”", style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                            Text("• “Add task finish report” or “Take a note idea”", style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                            Text("• “Directions to the airport” or ask any AI question!", style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
                        }
                    }
                }
            } else {
                items(transcript, key = { it.id }) { entry ->
                    val isUser = entry.role == "user"
                    val isAction = entry.role == "action"
                    val bubbleColor = when {
                        isUser -> AstraCyan.copy(alpha = 0.14f)
                        isAction -> AstraAmber.copy(alpha = 0.12f)
                        else -> AstraCard
                    }
                    val borderColor = when {
                        isUser -> AstraCyan.copy(alpha = 0.35f)
                        isAction -> AstraAmber.copy(alpha = 0.35f)
                        else -> AstraBorder
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = bubbleColor,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = when {
                                    isUser -> "YOU"
                                    isAction -> entry.badge.ifBlank { "PHONE ACTION" }.uppercase()
                                    else -> "ASTRA"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    isUser -> AstraCyan
                                    isAction -> AstraAmber
                                    else -> AstraEmerald
                                },
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = entry.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AstraTextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceOrb(
    state: VoiceOrbState,
    rms: Float,
    accentColor: Color,
    onClick: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "voice_orb")
    val pulse by infinite.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (state == VoiceOrbState.SPEAKING) 620 else 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin"
    )

    val dynamicScale = when (state) {
        VoiceOrbState.LISTENING -> 0.95f + rms * 0.25f
        VoiceOrbState.SPEAKING -> pulse
        VoiceOrbState.THINKING -> 1f
        VoiceOrbState.IDLE, VoiceOrbState.ERROR -> 0.96f
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(164.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("voice_orb_button")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension / 2f

            // Outer ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.34f), Color.Transparent),
                    center = center,
                    radius = baseRadius * (0.85f + (dynamicScale - 0.9f))
                ),
                radius = baseRadius,
                center = center
            )

            // Secondary harmonic ring
            drawCircle(
                color = accentColor.copy(alpha = 0.28f),
                radius = baseRadius * 0.68f * dynamicScale,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            // Thinking spinner arc
            if (state == VoiceOrbState.THINKING) {
                val arcDiameter = baseRadius * 1.48f
                drawArc(
                    color = accentColor,
                    startAngle = spin,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(center.x - arcDiameter / 2f, center.y - arcDiameter / 2f),
                    size = Size(arcDiameter, arcDiameter),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Core glowing sphere
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.92f),
                        AstraViolet.copy(alpha = 0.68f),
                        AstraVoid
                    ),
                    center = Offset(center.x - baseRadius * 0.12f, center.y - baseRadius * 0.12f),
                    radius = baseRadius * 0.56f * dynamicScale
                ),
                radius = baseRadius * 0.48f * dynamicScale,
                center = center
            )
        }

        Icon(
            imageVector = when (state) {
                VoiceOrbState.LISTENING -> Icons.Default.GraphicEq
                VoiceOrbState.SPEAKING -> Icons.AutoMirrored.Filled.VolumeUp
                VoiceOrbState.THINKING -> Icons.Default.Bolt
                VoiceOrbState.IDLE, VoiceOrbState.ERROR -> Icons.Default.Mic
            },
            contentDescription = "Tap to talk to ASTRA",
            tint = AstraTextPrimary,
            modifier = Modifier.size(34.dp)
        )
    }
}
