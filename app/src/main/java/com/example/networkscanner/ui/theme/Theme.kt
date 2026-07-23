package com.example.networkscanner.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColors = darkColorScheme(
    background = BackgroundBlack,
    surface = CardDark,
    primary = AccentGreen,
    onBackground = TextPrimary,
    onSurface = TextPrimary
)

@Composable
fun NetworkScannerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = Typography,
        content = content
    )
}
