package com.sourdoughlab.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = CrustMid,
    onPrimary = CrumbWhite,
    primaryContainer = CrumbCream,
    onPrimaryContainer = CrustDark,
    secondary = OvenGlow,
    onSecondary = CrumbWhite,
    tertiary = LeavenGreen,
    onTertiary = CrumbWhite,
    background = CrumbWhite,
    onBackground = InkBrown,
    surface = CrumbCream,
    onSurface = InkBrown,
)

private val DarkColors = darkColorScheme(
    primary = CrustLight,
    onPrimary = InkBrown,
    primaryContainer = CrustDark,
    onPrimaryContainer = CrumbCream,
    secondary = OvenGlow,
    onSecondary = InkBrown,
    tertiary = LeavenGreen,
    onTertiary = CrumbWhite,
    background = InkBrown,
    onBackground = CrumbCream,
    surface = CrustDark,
    onSurface = CrumbCream,
)

@Composable
fun SourdoughLabTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = SourdoughTypography,
        content = content,
    )
}
