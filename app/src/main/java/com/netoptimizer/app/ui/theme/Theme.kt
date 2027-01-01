package com.netoptimizer.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Dark = darkColorScheme(
    primary = Color(0xFF7DE7FF),
    onPrimary = Color(0xFF003642),
    secondary = Color(0xFF9AB7FF),
    background = Color(0xFF080B12),
    onBackground = Color(0xFFE9F1FA),
    surface = Color(0xFF111722),
    surfaceVariant = Color(0xFF1B2533),
    onSurfaceVariant = Color(0xFFAAB8C8),
    error = Color(0xFFFF8B92),
)

@Composable
fun SayyxfTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Dark,
        typography = Typography(),
        content = content,
    )
}
