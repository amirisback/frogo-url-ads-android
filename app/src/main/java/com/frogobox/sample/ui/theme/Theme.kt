package com.frogobox.sample.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = AccentPrimaryLight,
    onPrimary = OnAccentPrimaryLight,
    primaryContainer = StatusLoadingBgLight,
    onPrimaryContainer = StatusLoadingFgLight,
    secondary = TextSecondaryLight,
    onSecondary = PanelLight,
    background = CanvasLight,
    onBackground = TextPrimaryLight,
    surface = PanelLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = PanelSubtleLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineSubtleLight,
    outlineVariant = OutlineSubtleLight
)

private val DarkColorScheme = darkColorScheme(
    primary = AccentPrimaryDark,
    onPrimary = OnAccentPrimaryDark,
    primaryContainer = StatusLoadingBgDark,
    onPrimaryContainer = StatusLoadingFgDark,
    secondary = TextSecondaryDark,
    onSecondary = CanvasDark,
    background = CanvasDark,
    onBackground = TextPrimaryDark,
    surface = PanelDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = PanelSubtleDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = OutlineSubtleDark,
    outlineVariant = OutlineSubtleDark
)

@Composable
fun KickStartTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
