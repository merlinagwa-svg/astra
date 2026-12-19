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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Wifi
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.astra.ai.ChatTurn
import com.example.astra.ui.components.AstraStatusBadge
import com.example.astra.voice.PhoneActionExecutor
import com.example.astra.voice.PhoneActionParser
import com.example.ui.theme.AstraAmber
import com.example.ui.theme.AstraBorder
import com.example.ui.theme.AstraBorderBright
import com.example.ui.theme.AstraCard
import com.example.ui.theme.AstraCardElevated
import com.example.ui.theme.AstraCyan
import com.example.ui.theme.AstraElectricBlue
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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

private data class QuickVoiceChip(
    val label: String,
    val command: String,
    val icon: ImageVector,
    val accent: Color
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
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var orbState by remember { mutableStateOf(VoiceOrbState.IDLE) }
    var liveCaption by remember { mutableStateOf("Tap the orb to start a live voice conversation.") }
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
                        scope.launch { orbState = VoiceOrbState.SPEAKING }
                    }

                    override fun onDone(utteranceId: String?) {
                        scope.launch {
                            if (activeRun && handsFreeLoop) {
                                delay(260)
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
                            liveCaption = "Listening to you..."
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
                                    delay(320)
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
                liveCaption = "Listening to you..."
                recognizer.startListening(intent)
            }.onFailure {
                launchFallbackRecognizer()
            }
        }
    }

    LaunchedEffect(pendingAutoListen) {
        if (pendingAutoListen) {
            pendingAutoListen = false
            if (activeRun && handsFreeLoop) startListeningAction()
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
        liveCaption = "Paused — tap the orb anytime to continue."
    }

    val targetAccent = when (orbState) {
        VoiceOrbState.IDLE -> AstraCyan
        VoiceOrbState.LISTENING -> AstraCyan
        VoiceOrbState.THINKING -> AstraViolet
        VoiceOrbState.SPEAKING -> AstraEmerald
        VoiceOrbState.ERROR -> AstraRose
    }
    val accentColor by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 420),
        label = "voice_accent"
    )

    val statusLabel = when (orbState) {
        VoiceOrbState.IDLE -> "NEURAL VOICE • STANDBY"
        VoiceOrbState.LISTENING -> "LISTENING LIVE"
        VoiceOrbState.THINKING -> "PROCESSING"
        VoiceOrbState.SPEAKING -> "SPEAKING • TAP ORB TO INTERRUPT"
        VoiceOrbState.ERROR -> "ATTENTION NEEDED"
    }

    val quickChips = remember {
        listOf(
            QuickVoiceChip("5m Timer", "Set timer 5 minutes", Icons.Default.Timer, AstraCyan),
            QuickVoiceChip("7:30 Alarm", "Set alarm for 7:30 am", Icons.Default.Alarm, AstraAmber),
            QuickVoiceChip("Wi-Fi", "Open Wi-Fi settings", Icons.Default.Wifi, AstraEmerald),
            QuickVoiceChip("Camera", "Open Camera", Icons.Default.CameraAlt, AstraViolet),
            QuickVoiceChip("Task", "Add task review notes", Icons.Default.CheckCircle, AstraElectricBlue),
            QuickVoiceChip("Maps", "Directions to nearest coffee shop", Icons.Default.Navigation, AstraCyan)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AstraVoid)
    ) {
        // Atmospheric deep-space backdrop glow & subtle radial rings
        Canvas(modifier = Modifier.fillMaxSize()) {
            val orbCenter = Offset(size.width / 2f, size.height * 0.28f)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(AstraVoid, Color(0xFF060C1E), AstraVoid)
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (orbState == VoiceOrbState.IDLE) 0.14f else 0.26f),
                        AstraViolet.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = orbCenter,
                    radius = size.minDimension * 0.85f
                ),
                center = orbCenter,
                radius = size.minDimension * 0.85f
            )
            // Subtle precision grid dots
            val step = 44.dp.toPx()
            var y = step
            while (y < size.height * 0.55f) {
                var x = step
                while (x < size.width) {
                    val dist = (Offset(x, y) - orbCenter).getDistance()
                    val alpha = (1f - (dist / (size.minDimension * 0.65f))).coerceIn(0f, 1f) * 0.12f
                    if (alpha > 0.01f) {
                        drawCircle(color = accentColor.copy(alpha = alpha), radius = 1.2.dp.toPx(), center = Offset(x, y))
                    }
                    x += step
                }
                y += step
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Minimal HUD Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        stopAll()
                        onBack()
                    },
                    modifier = Modifier.testTag("topbar_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Navigate back",
                        tint = AstraTextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ASTRA Voice",
                        style = MaterialTheme.typography.titleLarge,
                        color = AstraTextPrimary
                    )
                    Text(
                        text = if (handsFreeLoop) "HANDS-FREE • ON-DEVICE FREE" else "SINGLE TURN • ON-DEVICE FREE",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        letterSpacing = 1.1.sp
                    )
                }
                if (transcript.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            transcript.clear()
                            conversationHistory.clear()
                            lastActionBadge = null
                            liveCaption = "Conversation cleared. Tap the orb to talk."
                        },
                        modifier = Modifier.testTag("voice_clear_transcript")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear voice transcript",
                            tint = AstraTextSecondary
                        )
                    }
                }
            }

            // Holographic Orb Stage
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AstraStatusBadge(
                    text = statusLabel,
                    color = accentColor,
                    pulsing = orbState != VoiceOrbState.IDLE
                )

                Spacer(modifier = Modifier.height(10.dp))

                HolographicVoiceOrb(
                    state = orbState,
                    rms = micRms,
                    accentColor = accentColor,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        when (orbState) {
                            VoiceOrbState.LISTENING, VoiceOrbState.THINKING -> stopAll()
                            VoiceOrbState.SPEAKING -> {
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

                Spacer(modifier = Modifier.height(8.dp))

                // Smooth Live Caption Stage
                AnimatedContent(
                    targetState = liveCaption,
                    transitionSpec = {
                        (fadeIn(tween(220)) + slideInVertically { it / 4 }) togetherWith fadeOut(tween(150))
                    },
                    label = "live_caption"
                ) { caption ->
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = if (orbState == VoiceOrbState.LISTENING) FontWeight.Medium else FontWeight.Normal,
                            lineHeight = 23.sp
                        ),
                        color = if (orbState == VoiceOrbState.ERROR) AstraRose else AstraTextPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 500.dp)
                            .padding(horizontal = 10.dp)
                    )
                }

                // Live Phone Action Pill
                AnimatedVisibility(
                    visible = lastActionBadge != null,
                    enter = fadeIn(spring()) + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
                    exit = fadeOut()
                ) {
                    lastActionBadge?.let { badge ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = AstraAmber.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, AstraAmber.copy(alpha = 0.45f)),
                            modifier = Modifier.padding(top = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Bolt, contentDescription = null, tint = AstraAmber, modifier = Modifier.size(16.dp))
                                Text(badge, style = MaterialTheme.typography.labelMedium, color = AstraAmber)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Asymmetric Conversation Timeline
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (transcript.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = AstraCard.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, AstraBorder.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "VOICE CAPABILITIES",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AstraCyan,
                                    letterSpacing = 1.4.sp
                                )
                                VoiceTipRow(Icons.Default.Timer, AstraCyan, "Alarms & timers", "“Set a timer for 10 minutes”")
                                VoiceTipRow(Icons.Default.Wifi, AstraEmerald, "Apps & settings", "“Open Wi-Fi” or “Open Camera”")
                                VoiceTipRow(Icons.Default.CheckCircle, AstraViolet, "Nexus tasks & notes", "“Add task finish report”")
                                VoiceTipRow(Icons.Default.GraphicEq, AstraAmber, "Live AI talk back", "Ask anything — replies aloud")
                            }
                        }
                    }
                } else {
                    items(transcript, key = { it.id }) { entry ->
                        VoiceTranscriptBubble(
                            entry = entry,
                            onReplay = { speakOut(entry.text) }
                        )
                    }
                }
            }

            // Quick Phone Commands Shelf
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickChips.forEach { chip ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = AstraCardElevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, chip.accent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                handleUtteranceAction(chip.command)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(chip.icon, contentDescription = null, tint = chip.accent, modifier = Modifier.size(16.dp))
                            Text(
                                text = chip.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = AstraTextPrimary
                            )
                        }
                    }
                }
            }

            // Floating Glass Control Dock
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = AstraCard.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, AstraBorderBright.copy(alpha = 0.55f)),
                    modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Hands-free loop toggle
                        DockActionButton(
                            icon = Icons.Default.Loop,
                            label = if (handsFreeLoop) "Loop" else "Once",
                            active = handsFreeLoop,
                            activeColor = AstraCyan,
                            testTag = "voice_loop_toggle",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                handsFreeLoop = !handsFreeLoop
                            }
                        )

                        // Center Hero Mic / Stop button
                        Surface(
                            shape = CircleShape,
                            color = if (activeRun) AstraRose else accentColor,
                            border = BorderStroke(3.dp, (if (activeRun) AstraRose else accentColor).copy(alpha = 0.3f)),
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                                    tint = AstraVoid,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        // Mute / Speak toggle
                        DockActionButton(
                            icon = if (voiceOutputEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            label = if (voiceOutputEnabled) "Audio" else "Muted",
                            active = voiceOutputEnabled,
                            activeColor = AstraEmerald,
                            testTag = "voice_mute_toggle",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                voiceOutputEnabled = !voiceOutputEnabled
                                if (!voiceOutputEnabled) runCatching { tts?.stop() }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) activeColor else AstraTextSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) activeColor else AstraTextSecondary
        )
    }
}

@Composable
private fun VoiceTipRow(icon: ImageVector, tint: Color, title: String, example: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = tint.copy(alpha = 0.14f),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            }
        }
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary)
            Text(example, style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary)
        }
    }
}

@Composable
private fun VoiceTranscriptBubble(
    entry: VoiceEntry,
    onReplay: () -> Unit
) {
    val isUser = entry.role == "user"
    val isAction = entry.role == "action"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 18.dp
            ),
            color = when {
                isUser -> AstraCyan.copy(alpha = 0.16f)
                isAction -> AstraAmber.copy(alpha = 0.12f)
                else -> AstraCard.copy(alpha = 0.92f)
            },
            border = BorderStroke(
                1.dp,
                when {
                    isUser -> AstraCyan.copy(alpha = 0.4f)
                    isAction -> AstraAmber.copy(alpha = 0.4f)
                    else -> AstraBorder
                }
            ),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Row(
                modifier = Modifier.padding(
                    start = 14.dp,
                    top = 10.dp,
                    bottom = 10.dp,
                    end = if (!isUser && !isAction) 4.dp else 14.dp
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = when {
                            isUser -> "YOU"
                            isAction -> entry.badge.ifBlank { "ACTION" }.uppercase()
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
                if (!isUser && !isAction) {
                    Spacer(modifier = Modifier.width(2.dp))
                    IconButton(onClick = onReplay) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Replay voice reply",
                            tint = AstraEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HolographicVoiceOrb(
    state: VoiceOrbState,
    rms: Float,
    accentColor: Color,
    onClick: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "holo_orb")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val slowSpin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "slowSpin"
    )
    val fastSpin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fastSpin"
    )
    val breathe by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )

    val smoothRms by animateFloatAsState(
        targetValue = rms,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "smooth_rms"
    )

    val coreScale = when (state) {
        VoiceOrbState.LISTENING -> 0.96f + smoothRms * 0.22f
        VoiceOrbState.SPEAKING -> breathe + 0.04f
        VoiceOrbState.THINKING -> 0.96f
        VoiceOrbState.IDLE -> breathe
        VoiceOrbState.ERROR -> 0.94f
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(214.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("voice_orb_button")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f

            // Ambient plasma aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.30f), Color.Transparent),
                    center = center,
                    radius = maxR
                ),
                radius = maxR,
                center = center
            )

            // Outer telemetry tick ring
            val tickOuter = maxR * 0.95f
            val tickInnerBase = maxR * 0.90f
            val ticks = 48
            for (i in 0 until ticks) {
                val angleDeg = i * (360f / ticks) + slowSpin * 0.35f
                val rad = Math.toRadians(angleDeg.toDouble())
                val isMajor = i % 6 == 0
                val inner = if (isMajor) maxR * 0.86f else tickInnerBase
                val start = Offset(center.x + (cos(rad) * inner).toFloat(), center.y + (sin(rad) * inner).toFloat())
                val end = Offset(center.x + (cos(rad) * tickOuter).toFloat(), center.y + (sin(rad) * tickOuter).toFloat())
                drawLine(
                    color = accentColor.copy(alpha = if (isMajor) 0.55f else 0.18f),
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 32-bar live radial waveform equalizer
            val bars = 32
            val waveBase = maxR * 0.63f * coreScale
            for (i in 0 until bars) {
                val angleRad = (2.0 * PI * i / bars) - (phase * 0.25)
                val amp = when (state) {
                    VoiceOrbState.LISTENING -> (0.15f + smoothRms * 0.85f) * (0.45f + 0.55f * ((sin(i * 0.9 + phase * 3.0) + 1.0) / 2.0)).toFloat()
                    VoiceOrbState.SPEAKING -> (0.28f + 0.58f * ((sin(i * 0.65 - phase * 4.0) + 1.0) / 2.0)).toFloat()
                    VoiceOrbState.THINKING -> (0.18f + 0.22f * ((sin(i * 0.5 + phase * 2.0) + 1.0) / 2.0)).toFloat()
                    VoiceOrbState.IDLE -> 0.08f + 0.05f * ((sin(i * 0.5 + phase) + 1.0) / 2.0).toFloat()
                    VoiceOrbState.ERROR -> 0.06f
                }
                val barLen = maxR * 0.22f * amp
                val sx = center.x + (cos(angleRad) * waveBase).toFloat()
                val sy = center.y + (sin(angleRad) * waveBase).toFloat()
                val ex = center.x + (cos(angleRad) * (waveBase + barLen)).toFloat()
                val ey = center.y + (sin(angleRad) * (waveBase + barLen)).toFloat()
                drawLine(
                    color = accentColor.copy(alpha = 0.45f + amp * 0.5f),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Counter-rotating comet arcs during THINKING (or soft ring otherwise)
            val arcRadius = maxR * 0.72f
            val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
            if (state == VoiceOrbState.THINKING) {
                drawArc(
                    color = accentColor,
                    startAngle = fastSpin,
                    sweepAngle = 95f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = AstraCyan.copy(alpha = 0.65f),
                    startAngle = -fastSpin + 180f,
                    sweepAngle = 60f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            } else {
                drawArc(
                    color = accentColor.copy(alpha = 0.38f),
                    startAngle = slowSpin,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Core holographic glass sphere
            val coreR = maxR * 0.50f * coreScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.95f),
                        AstraViolet.copy(alpha = 0.72f),
                        Color(0xFF0A142D)
                    ),
                    center = Offset(center.x - coreR * 0.22f, center.y - coreR * 0.22f),
                    radius = coreR * 1.15f
                ),
                radius = coreR,
                center = center
            )

            // Specular glass crescent highlight
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.34f), Color.Transparent),
                    center = Offset(center.x - coreR * 0.28f, center.y - coreR * 0.30f),
                    radius = coreR * 0.55f
                ),
                radius = coreR * 0.45f,
                center = Offset(center.x - coreR * 0.25f, center.y - coreR * 0.26f)
            )
            // Rim border
            drawCircle(
                color = accentColor.copy(alpha = 0.65f),
                radius = coreR,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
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
            modifier = Modifier.size(38.dp)
        )
    }
}
