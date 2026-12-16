package com.example.pocketcloud.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Indigo300,
    onPrimary = DarkBackground,
    primaryContainer = Indigo900,
    onPrimaryContainer = Indigo300,
    secondary = Cyan200,
    onSecondary = DarkBackground,
    tertiary = Cyan400,
    background = DarkBackground,
    onBackground = OnBackground,
    surface = DarkSurface,
    onSurface = OnBackground,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFB0B8E0),
    error = ErrorRed
)

private val LightColorScheme = lightColorScheme(
    primary = Indigo500,
    onPrimary = LightSurface,
    primaryContainer = LightSurfaceVariant,
    onPrimaryContainer = Indigo900,
    secondary = Cyan400,
    onSecondary = LightSurface,
    tertiary = Indigo900,
    background = LightBackground,
    onBackground = OnBackgroundLight,
    surface = LightSurface,
    onSurface = OnBackgroundLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF3A4080),
    error = ErrorRed
)

@Composable
fun PocketCloudTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
