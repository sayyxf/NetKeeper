package com.netoptimizer.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Dark =
    darkColorScheme(
        primary = Color(0xFF7DE7FF),
        onPrimary = Color(0xFF003642),
        primaryContainer = Color(0xFF164A5C),
        onPrimaryContainer = Color(0xFFCDEFFF),
        secondary = Color(0xFF9AB7FF),
        onSecondary = Color(0xFF0B2456),
        secondaryContainer = Color(0xFF1E3558),
        onSecondaryContainer = Color(0xFFD9E3FF),
        tertiary = Color(0xFF9FE6B0),
        onTertiary = Color(0xFF06371B),
        background = Color(0xFF080B12),
        onBackground = Color(0xFFE9F1FA),
        surface = Color(0xFF111722),
        onSurface = Color(0xFFE9F1FA),
        surfaceVariant = Color(0xFF17212E),
        onSurfaceVariant = Color(0xFFB4C2D2),
        outline = Color(0xFF4B5B6D),
        error = Color(0xFFFF8B92),
        onError = Color(0xFF3A0007),
    )

private val PureBlack =
    Dark.copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceVariant = Color(0xFF0D0D0D),
        surfaceContainer = Color.Black,
        surfaceContainerHigh = Color(0xFF111111),
    )

@Composable
fun SayyxfTheme(
    pureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (pureBlack) PureBlack else Dark,
        typography = Typography(),
        content = content,
    )
}
