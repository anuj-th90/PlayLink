package com.wifigamepad.controller.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ─── PlayLink color palette ───────────────────────────────────────────────────
val GreenAccent     = Color(0xFF00D084)   // primary accent
val GreenDim        = Color(0xFF009960)
val BackgroundDeep  = Color(0xFF0D0D0D)
val BackgroundCard  = Color(0xFF16213E)
val BackgroundPanel = Color(0xFF1A1A2E)
val SurfaceRaised   = Color(0xFF1E2D4A)
val BorderColor     = Color(0xFF2A3A5C)
val TextPrimary     = Color(0xFFFFFFFF)
val TextSecondary   = Color(0xFFB0B0B0)
val TextMuted       = Color(0xFF666666)
val DangerRed       = Color(0xFFE81123)

// Xbox button colours
val ButtonA = Color(0xFF107C10)
val ButtonB = Color(0xFFE81123)
val ButtonX = Color(0xFF4169E1)
val ButtonY = Color(0xFF8A2BE2)

private val DarkColors = darkColorScheme(
    primary         = GreenAccent,
    onPrimary       = Color.Black,
    secondary       = GreenDim,
    background      = BackgroundDeep,
    surface         = BackgroundCard,
    surfaceVariant  = SurfaceRaised,
    onBackground    = TextPrimary,
    onSurface       = TextPrimary,
    outline         = BorderColor,
    error           = DangerRed,
)

@Composable
fun PlayLinkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
