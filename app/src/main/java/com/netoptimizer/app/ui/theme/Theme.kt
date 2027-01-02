package com.netoptimizer.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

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

private val Light =
    lightColorScheme(
        primary = Color(0xFF00677D),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFB2EBFF),
        onPrimaryContainer = Color(0xFF001F27),
        secondary = Color(0xFF4A5E92),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD9E2FF),
        onSecondaryContainer = Color(0xFF001945),
        tertiary = Color(0xFF386A4E),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFBBF1CF),
        onTertiaryContainer = Color(0xFF002114),
        background = Color(0xFFF6FAFD),
        onBackground = Color(0xFF171C20),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF171C20),
        surfaceVariant = Color(0xFFE3EDF3),
        onSurfaceVariant = Color(0xFF3F484E),
        outline = Color(0xFF6F797F),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
    )

@Composable
fun SayyxfTheme(
    pureBlack: Boolean = false,
    themeMode: String = "dark",
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val dark =
        when (themeMode) {
            "light" -> false
            "dark" -> true
            else -> isSystemInDarkTheme()
        }
    val scheme =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            dark -> if (pureBlack) PureBlack else Dark
            else -> Light
        }
    MaterialTheme(
        colorScheme = scheme,
        typography = Typography(),
        content = content,
    )
}
