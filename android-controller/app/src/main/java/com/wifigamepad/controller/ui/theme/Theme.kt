package com.wifigamepad.controller.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ─── PlayLink color palette ───────────────────────────────────────────────────
val GreenAccent     = Color(0xFF00D084)
val GreenDim        = Color(0xFF009960)
val OrangeAccent    = Color(0xFFFFA500)   // bumper / center button accent
val BackgroundDeep  = Color(0xFF1A1A1E)   // charcoal base (matches reference)
val BackgroundCard  = Color(0xFF222228)
val BackgroundPanel = Color(0xFF222228)
val SurfaceRaised   = Color(0xFF2C2C34)
val BorderColor     = Color(0xFF3A3A44)
val TextPrimary     = Color(0xFFFFFFFF)
val TextSecondary   = Color(0xFFB0B0B0)
val TextMuted       = Color(0xFF666666)
val DangerRed       = Color(0xFFE81123)

// Xbox button colours (match reference: vivid on dark dome)
val ButtonA = Color(0xFF00C853)   // green
val ButtonB = Color(0xFFFF1744)   // red
val ButtonX = Color(0xFFFF6D00)   // orange (reference shows orange X)
val ButtonY = Color(0xFFFFD600)   // yellow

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