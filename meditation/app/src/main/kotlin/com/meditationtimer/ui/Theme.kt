package com.meditationtimer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Night = Color(0xFF14181F)
val Brass = Color(0xFFD9B26A)

private val Colors = darkColorScheme(
    primary = Brass,
    onPrimary = Night,
    primaryContainer = Color(0xFF4A3D22),
    onPrimaryContainer = Color(0xFFF3E2BC),
    secondaryContainer = Color(0xFF4A3D22),
    onSecondaryContainer = Color(0xFFF3E2BC),
    background = Night,
    onBackground = Color(0xFFE6E3DC),
    surface = Night,
    onSurface = Color(0xFFE6E3DC),
    surfaceVariant = Color(0xFF222833),
    onSurfaceVariant = Color(0xFFA9AFBA),
    surfaceContainer = Color(0xFF1C212A),
    surfaceContainerHigh = Color(0xFF222833),
    outline = Color(0xFF596070),
)

@Composable
fun MeditationTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
