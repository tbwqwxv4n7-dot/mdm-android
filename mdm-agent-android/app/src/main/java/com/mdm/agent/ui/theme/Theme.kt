package com.mdm.agent.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Paleta de cores alinhada com o painel web MDM
val Primary = Color(0xFF6366F1)
val PrimaryDark = Color(0xFF4F46E5)
val PrimaryLight = Color(0xFF818CF8)
val Secondary = Color(0xFF22C55E)
val Background = Color(0xFF0F1117)
val Surface = Color(0xFF1A1D27)
val SurfaceVariant = Color(0xFF242736)
val OnSurface = Color(0xFFE2E8F0)
val OnSurfaceVariant = Color(0xFF94A3B8)
val Error = Color(0xFFEF4444)
val Warning = Color(0xFFF59E0B)
val Success = Color(0xFF22C55E)
val Border = Color(0xFF2D3348)

private val DarkColorScheme = darkColorScheme(
    primary = Primary,
    onPrimary = Color.White,
    primaryContainer = PrimaryDark,
    secondary = Secondary,
    onSecondary = Color.White,
    background = Background,
    onBackground = OnSurface,
    surface = Surface,
    onSurface = OnSurface,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = OnSurfaceVariant,
    error = Error,
    onError = Color.White,
    outline = Border,
)

@Composable
fun MDMAgentTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography(),
        content = content,
    )
}
