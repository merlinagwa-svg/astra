package com.example.astra.ui.studio

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.astra.data.model.CreativeAssetMeta
import com.example.astra.ui.components.AstraGradientButton
import com.example.astra.ui.components.AstraMarkdownView
import com.example.astra.ui.components.AstraSectionHeader
import com.example.astra.ui.components.AstraStatusBadge
import com.example.astra.ui.components.AstraTopBar
import com.example.astra.ui.components.GlassPanel
import com.example.ui.theme.AstraAmethyst
import com.example.ui.theme.AstraCyan
import com.example.ui.theme.AstraEmerald
import com.example.ui.theme.AstraRose
import com.example.ui.theme.AstraTextPrimary
import com.example.ui.theme.AstraTextSecondary
import com.example.ui.theme.AstraVoid
import java.util.Locale

enum class StudioMode(val label: String) {
    IMAGE("Image Studio"),
    VIDEO_PLAN("Video Plan"),
    AUDIO_SCRIPT("Audio & TTS"),
    DESIGN_BRIEF("Design Brief")
}

@Composable
fun StudioScreen(
    isLoading: Boolean,
    generatedBitmap: Bitmap?,
    generatedText: String?,
    errorMessage: String?,
    assets: List<CreativeAssetMeta>,
    onBack: () -> Unit,
    onGenerateImage: (prompt: String, inputBitmap: Bitmap?) -> Unit,
    onGenerateBrief: (kind: String, prompt: String) -> Unit
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(StudioMode.IMAGE) }
    var prompt by remember { mutableStateOf("") }
    var referenceBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        var inst: TextToSpeech? = null
        inst = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) inst?.language = Locale.getDefault()
        }
        tts = inst
        onDispose { inst.shutdown() }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                referenceBitmap = bmp
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(AstraVoid)) {
        AstraTopBar(
            title = "ASTRA Studio",
            subtitle = "Gemini Nano Banana 2.1 + Creative Briefs + TTS",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            item {
                GlassPanel {
                    if (mode == StudioMode.IMAGE) {
                        AstraStatusBadge("MODEL: GEMINI NANO BANANA 2.1", AstraAmethyst)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Image generation requires Blaze billing enabled on the connected Firebase project. Real API errors are surfaced honestly.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AstraTextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(if (referenceBitmap != null) "Change Reference Photo" else "Optional: Pick Photo to Edit")
                        }
                        referenceBitmap?.let { bmp ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Reference photo",
                                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Text("Editing mode active", style = MaterialTheme.typography.bodySmall, color = AstraCyan, modifier = Modifier.weight(1f))
                                IconButton(onClick = { referenceBitmap = null }) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove reference photo", tint = AstraTextSecondary)
                                }
                            }
                        }
                    } else {
                        AstraStatusBadge("${mode.label.uppercase()} • ON-DEVICE + GEMINI", AstraCyan)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = {
                            Text(
                                when (mode) {
                                    StudioMode.IMAGE -> "Describe image or edit instruction"
                                    StudioMode.VIDEO_PLAN -> "Video concept, duration & scene goals"
                                    StudioMode.AUDIO_SCRIPT -> "Voiceover / narration script prompt"
                                    StudioMode.DESIGN_BRIEF -> "Poster, logo, brand or thumbnail brief"
                                }
                            )
                        },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("studio_prompt_input")
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    AstraGradientButton(
                        text = when {
                            isLoading -> if (mode == StudioMode.IMAGE) "Synthesizing (30-60s)..." else "Generating..."
                            mode == StudioMode.IMAGE -> "Generate Image"
                            else -> "Create ${mode.label}"
                        },
                        icon = Icons.Default.Brush,
                        enabled = !isLoading && prompt.isNotBlank(),
                        onClick = {
                            if (mode == StudioMode.IMAGE) onGenerateImage(prompt.trim(), referenceBitmap)
                            else onGenerateBrief(mode.name, prompt.trim())
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "studio_generate_button"
                    )
                }
            }

            if (isLoading) {
                item {
                    GlassPanel(borderColor = AstraAmethyst.copy(alpha = 0.5f)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(color = AstraAmethyst)
                            Text(
                                if (mode == StudioMode.IMAGE) "Generating image (may take 30-60s)..." else "Crafting creative deliverable...",
                                style = MaterialTheme.typography.bodySmall,
                                color = AstraTextSecondary
                            )
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                item {
                    GlassPanel(borderColor = AstraRose.copy(alpha = 0.55f)) {
                        Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = AstraRose)
                    }
                }
            }

            generatedBitmap?.let { bmp ->
                item {
                    GlassPanel(borderColor = AstraEmerald.copy(alpha = 0.45f)) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "AI generated artwork",
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            }

            if (!generatedText.isNullOrBlank()) {
                item {
                    GlassPanel(borderColor = AstraCyan.copy(alpha = 0.45f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AstraStatusBadge("STUDIO OUTPUT", AstraCyan)
                            IconButton(
                                onClick = {
                                    tts?.speak(generatedText.take(3000), TextToSpeech.QUEUE_FLUSH, null, "astra_studio_tts")
                                }
                            ) {
                                Icon(Icons.Default.VolumeUp, contentDescription = "Preview voiceover aloud", tint = AstraCyan)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        AstraMarkdownView(text = generatedText)
                    }
                }
            }

            if (assets.isNotEmpty()) {
                item { AstraSectionHeader("Saved Studio History (${assets.size})") }
                items(assets.take(12), key = { it.id }) { a ->
                    GlassPanel(contentPadding = PaddingValues(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(a.title, style = MaterialTheme.typography.titleSmall, color = AstraTextPrimary, maxLines = 1)
                            Text(a.kind, style = MaterialTheme.typography.labelSmall, color = AstraAmethyst)
                        }
                        Text(a.prompt, style = MaterialTheme.typography.bodySmall, color = AstraTextSecondary, maxLines = 2)
                    }
                }
            }
        }
    }
}
