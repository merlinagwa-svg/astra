package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AstraDarkColorScheme = darkColorScheme(
    primary = AstraCyan,
    onPrimary = AstraVoid,
    primaryContainer = Color(0xFF0C3554),
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = AstraViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2D1E5E),
    onSecondaryContainer = Color(0xFFDDD6FE),
    tertiary = AstraEmerald,
    onTertiary = AstraVoid,
    tertiaryContainer = Color(0xFF0A3A2E),
    onTertiaryContainer = Color(0xFFA7F3D0),
    background = AstraVoid,
    onBackground = AstraTextPrimary,
    surface = AstraSurface,
    onSurface = AstraTextPrimary,
    surfaceVariant = AstraSurfaceVariant,
    onSurfaceVariant = AstraTextSecondary,
    surfaceContainerLowest = AstraVoid,
    surfaceContainerLow = AstraSurface,
    surfaceContainer = AstraCard,
    surfaceContainerHigh = AstraCardElevated,
    surfaceContainerHighest = Color(0xFF1E2D54),
    outline = AstraBorder,
    outlineVariant = Color(0xFF172342),
    error = AstraRose,
    onError = Color(0xFF3F0A14),
    errorContainer = Color(0xFF4C1120),
    onErrorContainer = Color(0xFFFECDD3)
)

val AstraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AstraTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AstraDarkColorScheme,
        typography = Typography,
        shapes = AstraShapes,
        content = content
    )
}
