package com.ramjilive.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val RamjiDarkScheme = darkColorScheme(
    primary = SaffronPrimary,
    onPrimary = OnSaffron,
    primaryContainer = SaffronDark,
    onPrimaryContainer = TextPrimary,
    secondary = AmberAccent,
    onSecondary = OnSaffron,
    background = CharcoalBackground,
    onBackground = TextPrimary,
    surface = CharcoalSurface,
    onSurface = TextPrimary,
    surfaceVariant = CharcoalSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = CharcoalOutline,
    error = LiveCrimson,
    onError = TextPrimary
)

@Composable
fun RamjiLiveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RamjiDarkScheme,
        typography = RamjiTypography,
        content = content
    )
}
