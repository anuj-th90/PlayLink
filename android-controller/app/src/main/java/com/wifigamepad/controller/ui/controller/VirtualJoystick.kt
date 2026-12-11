package com.wifigamepad.controller.ui.controller

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wifigamepad.controller.ui.theme.GreenAccent
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun VirtualJoystick(
    modifier: Modifier = Modifier,
    size: Dp = 140.dp,
    onMove: (x: Float, y: Float) -> Unit,
    onRelease: () -> Unit,
    onClick: (() -> Unit)? = null,
    tintColor: Color = GreenAccent
) {
    var thumbOffset by remember { mutableStateOf(Offset.Zero) }
    var isDragging  by remember { mutableStateOf(false) }

    // Idle ring pulse
    val pulse = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by pulse.animateFloat(
        initialValue = 0.25f, targetValue = 0.55f,
        animationSpec = infiniteRepeatable(tween(1400, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "pa"
    )
    val thumbGlow by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = tween(150), label = "tg"
    )

    Box(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) { detectTapGestures(onTap = { onClick?.invoke() }) }
            .pointerInput(Unit) {
                val maxTravel = (size.toPx() / 2f) * 0.68f
                detectDragGestures(
                    onDragStart = { start ->
                        isDragging = true
                        thumbOffset = clampToCircle(start - Offset(size.toPx() / 2f, size.toPx() / 2f), maxTravel)
                        reportNormalized(thumbOffset, maxTravel, onMove)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        thumbOffset = clampToCircle(thumbOffset + dragAmount, maxTravel)
                        reportNormalized(thumbOffset, maxTravel, onMove)
                    },
                    onDragEnd    = { isDragging = false; thumbOffset = Offset.Zero; onRelease() },
                    onDragCancel = { isDragging = false; thumbOffset = Offset.Zero; onRelease() }
                )
            }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerR = this.size.width / 2f
            val thumbR = outerR * 0.30f
            drawJoystickBase(center, outerR, tintColor, if (isDragging) 0.65f else pulseAlpha)
            drawJoystickThumb(center + thumbOffset, thumbR, tintColor, isDragging, thumbGlow)
        }
    }
}

private fun DrawScope.drawJoystickBase(center: Offset, r: Float, tint: Color, ringAlpha: Float) {
    // Outer shadow
    drawCircle(Color.Black.copy(alpha = 0.55f), radius = r + 5.dp.toPx(),
        center = center + Offset(0f, 4.dp.toPx()))

    // Outer bezel — very dark, slightly raised
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF282830), Color(0xFF101018)),
            center = center, radius = r
        ),
        radius = r, center = center
    )

    // Outer rim ring — bright green, animated (key visual from reference)
    drawCircle(
        color = tint.copy(alpha = ringAlpha),
        radius = r - 2.dp.toPx(), center = center,
        style = Stroke(width = 2.5f.dp.toPx())
    )

    // Inner recessed bowl
    val bowlR = r * 0.80f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF16161E), Color(0xFF0A0A12)),
            center = center, radius = bowlR
        ),
        radius = bowlR, center = center
    )

    // Inner ring (subtle)
    drawCircle(
        color = tint.copy(alpha = 0.18f),
        radius = r * 0.44f, center = center,
        style = Stroke(width = 1.dp.toPx())
    )

    // Crosshair lines
    val arm = r * 0.50f
    drawLine(tint.copy(alpha = 0.15f), center - Offset(arm, 0f), center + Offset(arm, 0f), 1f)
    drawLine(tint.copy(alpha = 0.15f), center - Offset(0f, arm), center + Offset(0f, arm), 1f)

    // Concentric tick marks at 45°
    val tickR = r * 0.68f
    val tickLen = 4.dp.toPx()
    for (deg in 0 until 360 step 45) {
        val rad = Math.toRadians(deg.toDouble())
        drawLine(
            tint.copy(alpha = 0.20f),
            Offset(center.x + (tickR * cos(rad)).toFloat(), center.y + (tickR * sin(rad)).toFloat()),
            Offset(center.x + ((tickR + tickLen) * cos(rad)).toFloat(), center.y + ((tickR + tickLen) * sin(rad)).toFloat()),
            strokeWidth = 1f
        )
    }
}

private fun DrawScope.drawJoystickThumb(pos: Offset, r: Float, tint: Color, dragging: Boolean, glow: Float) {
    // Glow halo when dragging
    if (glow > 0f) drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(tint.copy(alpha = 0.45f * glow), Color.Transparent),
            center = pos, radius = r * 2.4f
        ),
        radius = r * 2.4f, center = pos
    )

    // Drop shadow
    drawCircle(Color.Black.copy(alpha = 0.65f), radius = r + 2.dp.toPx(),
        center = pos + Offset(0f, 3.dp.toPx()))

    // Dome fill — dark base with radial gradient depth
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                if (dragging) lighten(tint, 0.4f) else Color(0xFF3A3A44),
                if (dragging) tint else Color(0xFF22222A),
                darken(if (dragging) tint else Color(0xFF22222A), 0.4f)
            ),
            center = Offset(pos.x - r * 0.22f, pos.y - r * 0.28f),
            radius = r * 1.3f
        ),
        radius = r, center = pos
    )

    // Specular top-left shine
    drawCircle(
        Color.White.copy(alpha = if (dragging) 0.25f else 0.40f),
        radius = r * 0.26f,
        center = Offset(pos.x - r * 0.26f, pos.y - r * 0.28f)
    )

    // Green center dot (visible in reference)
    drawCircle(
        color = tint.copy(alpha = if (dragging) 1f else 0.60f),
        radius = r * 0.14f, center = pos
    )

    // Rim
    drawCircle(
        color = tint.copy(alpha = if (dragging) 1.0f else 0.55f),
        radius = r - 0.5f, center = pos,
        style = Stroke(width = if (dragging) 2.5f else 1.5f)
    )
}

private fun clampToCircle(offset: Offset, radius: Float): Offset {
    val dist = hypot(offset.x, offset.y)
    return if (dist <= radius) offset
    else Offset((offset.x / dist) * radius, (offset.y / dist) * radius)
}

private fun reportNormalized(offset: Offset, radius: Float, onMove: (Float, Float) -> Unit) {
    onMove(
        (offset.x / radius).coerceIn(-1f, 1f),
        -(offset.y / radius).coerceIn(-1f, 1f)
    )
}

private fun lighten(c: Color, f: Float) = Color(
    red   = (c.red   + (1f - c.red)   * f).coerceIn(0f, 1f),
    green = (c.green + (1f - c.green) * f).coerceIn(0f, 1f),
    blue  = (c.blue  + (1f - c.blue)  * f).coerceIn(0f, 1f),
    alpha = c.alpha
)
private fun darken(c: Color, f: Float) = Color(
    red   = (c.red   * (1f - f)).coerceIn(0f, 1f),
    green = (c.green * (1f - f)).coerceIn(0f, 1f),
    blue  = (c.blue  * (1f - f)).coerceIn(0f, 1f),
    alpha = c.alpha
)