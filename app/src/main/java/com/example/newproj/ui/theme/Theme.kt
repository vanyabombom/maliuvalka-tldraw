package com.example.newproj.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = TldrawBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEAF2FF),
    onPrimaryContainer = Color(0xFF114694),
    background = TldrawLightBg,
    onBackground = TldrawLightInk,
    surface = TldrawLightPanel,
    onSurface = TldrawLightInk,
    surfaceVariant = Color(0xFFF2F4F7),
    onSurfaceVariant = TldrawLightMuted,
    outlineVariant = TldrawLightBorder
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF539BF5),
    onPrimary = Color(0xFF0A2447),
    primaryContainer = Color(0xFF1E3250),
    onPrimaryContainer = Color(0xFFD6E7FF),
    background = TldrawDarkBg,
    onBackground = TldrawDarkInk,
    surface = TldrawDarkPanel,
    onSurface = TldrawDarkInk,
    surfaceVariant = Color(0xFF282B33),
    onSurfaceVariant = TldrawDarkMuted,
    outlineVariant = TldrawDarkBorder
)

@Composable
fun MaliuvalkaTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = MaliuvalkaTypography,
        content = content
    )
}
