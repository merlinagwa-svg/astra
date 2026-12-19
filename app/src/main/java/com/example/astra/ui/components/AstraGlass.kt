package com.example.astra.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AstraBorder
import com.example.ui.theme.AstraBorderBright
import com.example.ui.theme.AstraCard
import com.example.ui.theme.AstraCyan
import com.example.ui.theme.AstraElectricBlue
import com.example.ui.theme.AstraEmerald
import com.example.ui.theme.AstraTextPrimary
import com.example.ui.theme.AstraTextSecondary
import com.example.ui.theme.AstraViolet
import com.example.ui.theme.AstraVoid
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    borderColor: Color = AstraBorder.copy(alpha = 0.72f),
    backgroundBrush: Brush = Brush.verticalGradient(
        listOf(AstraCard.copy(alpha = 0.88f), Color(0xFF0A1226).copy(alpha = 0.92f))
    ),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .background(backgroundBrush)
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun AstraStatusBadge(
    text: String,
    color: Color = AstraCyan,
    pulsing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val alpha = if (pulsing) {
        val transition = rememberInfiniteTransition(label = "pulse")
        val anim by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dotAlpha"
        )
        anim
    } else 1f

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.38f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun AstraGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String = "astra_primary_button"
) {
    val brush = if (enabled) {
        Brush.horizontalGradient(listOf(AstraCyan, AstraElectricBlue, AstraViolet))
    } else {
        Brush.horizontalGradient(listOf(AstraBorder, AstraBorder))
    }
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(brush)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) AstraVoid else AstraTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) AstraVoid else AstraTextSecondary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun AstraTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("topbar_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Navigate back",
                    tint = AstraTextPrimary
                )
            }
        } else {
            Spacer(modifier = Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = AstraTextPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = AstraCyan
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun AstraSectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = AstraTextSecondary,
            letterSpacing = 1.2.sp
        )
        if (actionLabel != null && onAction != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 12.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = AstraCyan
                )
            }
        }
    }
}

@Composable
fun EmptyAstraState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier
) {
    GlassPanel(
        modifier = modifier.fillMaxWidth(),
        borderColor = AstraBorder.copy(alpha = 0.5f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = AstraCyan.copy(alpha = 0.12f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = AstraCyan,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = AstraTextPrimary
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = AstraTextSecondary
            )
        }
    }
}

/**
 * Lightweight, safe Markdown + fenced code block renderer with copy support.
 * Uses pure Compose Text (no WebView / HTML injection).
 */
@Composable
fun AstraMarkdownView(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = AstraTextPrimary
) {
    val clipboard = LocalClipboardManager.current
    val segments = splitMarkdownCodeBlocks(text)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        segments.forEach { segment ->
            if (segment.isCode) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF060B18),
                    border = BorderStroke(1.dp, AstraBorderBright.copy(alpha = 0.6f))
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF0F1930))
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = segment.language.ifBlank { "code" }.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = AstraCyan
                            )
                            IconButton(
                                onClick = { clipboard.setText(AnnotatedString(segment.content)) }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy code",
                                    tint = AstraTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(12.dp)
                        ) {
                            Text(
                                text = segment.content,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                                color = Color(0xFFE2E8F0)
                            )
                        }
                    }
                }
            } else if (segment.content.isNotBlank()) {
                val annotated = formatInlineMarkdown(segment.content, textColor)
                Text(
                    text = annotated,
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColor,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

private data class MdSegment(val content: String, val isCode: Boolean, val language: String = "")

private fun splitMarkdownCodeBlocks(raw: String): List<MdSegment> {
    val result = mutableListOf<MdSegment>()
    val regex = Regex("```([a-zA-Z0-9_+-]*)\\n?([\\s\\S]*?)```")
    var lastIndex = 0
    for (match in regex.findAll(raw)) {
        if (match.range.first > lastIndex) {
            result.add(MdSegment(raw.substring(lastIndex, match.range.first).trim(), false))
        }
        result.add(MdSegment(match.groupValues[2].trimEnd(), true, match.groupValues[1]))
        lastIndex = match.range.last + 1
    }
    if (lastIndex < raw.length) {
        result.add(MdSegment(raw.substring(lastIndex).trim(), false))
    }
    return result
}

private fun formatInlineMarkdown(raw: String, baseColor: Color): AnnotatedString = buildAnnotatedString {
    val lines = raw.lines()
    lines.forEachIndexed { idx, line ->
        when {
            line.startsWith("### ") -> {
                withStyle(SpanStyle(color = AstraCyan, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)) {
                    append(line.removePrefix("### "))
                }
            }
            line.startsWith("## ") -> {
                withStyle(SpanStyle(color = AstraTextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)) {
                    append(line.removePrefix("## "))
                }
            }
            line.startsWith("# ") -> {
                withStyle(SpanStyle(color = AstraCyan, fontWeight = FontWeight.Bold, fontSize = 18.sp)) {
                    append(line.removePrefix("# "))
                }
            }
            line.startsWith("- ") || line.startsWith("* ") -> {
                withStyle(SpanStyle(color = AstraViolet, fontWeight = FontWeight.Bold)) { append("• ") }
                appendStyledLine(line.drop(2), baseColor)
            }
            else -> appendStyledLine(line, baseColor)
        }
        if (idx < lines.lastIndex) append("\n")
    }
}

private fun AnnotatedString.Builder.appendStyledLine(line: String, baseColor: Color) {
    val regex = Regex("(\\*\\*[^*]+\\*\\*|`[^`]+`)")
    var cursor = 0
    for (m in regex.findAll(line)) {
        if (m.range.first > cursor) append(line.substring(cursor, m.range.first))
        val token = m.value
        if (token.startsWith("**")) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = baseColor)) {
                append(token.removeSurrounding("**"))
            }
        } else {
            withStyle(
                SpanStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    color = AstraEmerald,
                    background = Color(0xFF0C1830),
                    fontSize = 12.5.sp
                )
            ) {
                append(token.removeSurrounding("`"))
            }
        }
        cursor = m.range.last + 1
    }
    if (cursor < line.length) append(line.substring(cursor))
}
