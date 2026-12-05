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
import kotlin.math.hypot

/**
 * Virtual analog joystick with 3-D dome thumb, depth ring, and animated glow.
 */
@Composable
fun VirtualJoystick(
    modifier: Modifier = Modifier,
    size: Dp = 120.dp,
    onMove: (x: Float, y: Float) -> Unit,
    onRelease: () -> Unit,
    onClick: (() -> Unit)? = null,
    tintColor: Color = GreenAccent
) {
    var thumbOffset by remember { mutableStateOf(Offset.Zero) }
    var isDragging by remember { mutableStateOf(false) }

    // Idle pulse animation on the outer ring
    val pulseAnim = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by pulseAnim.animateFloat(
        initialValue = 0.18f, targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    val thumbGlow by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = tween(150),
        label = "thumb_glow"
    )

    Box(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onClick?.invoke() })
            }
            .pointerInput(Unit) {
                val maxTravel = (size.toPx() / 2f) * 0.72f
                detectDragGestures(
                    onDragStart = { start ->
                        isDragging = true
                        val centered = start - Offset(size.toPx() / 2f, size.toPx() / 2f)
                        thumbOffset = clampToCircle(centered, maxTravel)
                        reportNormalized(thumbOffset, maxTravel, onMove)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        thumbOffset = clampToCircle(thumbOffset + dragAmount, maxTravel)
                        reportNormalized(thumbOffset, maxTravel, onMove)
                    },
                    onDragEnd = {
                        isDragging = false
                        thumbOffset = Offset.Zero
                        onRelease()
                    },
                    onDragCancel = {
                        isDragging = false
                        thumbOffset = Offset.Zero
                        onRelease()
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerR  = this.size.width / 2f
            val thumbR  = outerR * 0.32f

            drawBase(center, outerR, tintColor, if (isDragging) 0.35f else pulseAlpha)
            drawThumb(center + thumbOffset, thumbR, tintColor, isDragging, thumbGlow)
        }
    }
}

private fun DrawScope.drawBase(center: Offset, r: Float, tint: Color, ringAlpha: Float) {
    // Outer shadow disc
    drawCircle(
        color = Color.Black.copy(alpha = 0.45f),
        radius = r + 4.dp.toPx(),
        center = center + Offset(0f, 3.dp.toPx())
    )

    // Outer plate fill — dark gradient bowl
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF232336),
                Color(0xFF13131F)
            ),
            center = center,
            radius = r
        ),
        radius = r,
        center = center
    )

    // Rim ring (animated)
    drawCircle(
        color = tint.copy(alpha = ringAlpha),
        radius = r - 1.5f,
        center = center,
        style = Stroke(width = 2.dp.toPx())
    )

    // Inner guide ring
    drawCircle(
        color = tint.copy(alpha = 0.12f),
        radius = r * 0.46f,
        center = center,
        style = Stroke(width = 1.dp.toPx())
    )

    // Fine crosshair lines
    val arm = r * 0.52f
    drawLine(tint.copy(alpha = 0.12f),
        center - Offset(arm, 0f), center + Offset(arm, 0f), strokeWidth = 1f)
    drawLine(tint.copy(alpha = 0.12f),
        center - Offset(0f, arm), center + Offset(0f, arm), strokeWidth = 1f)

    // Concentric tick marks at 45°
    val tickR = r * 0.72f
    val tickLen = 4.dp.toPx()
    for (deg in 0 until 360 step 45) {
        val rad = Math.toRadians(deg.toDouble())
        val from = Offset(
            center.x + (tickR * kotlin.math.cos(rad)).toFloat(),
            center.y + (tickR * kotlin.math.sin(rad)).toFloat()
        )
        val to = Offset(
            center.x + ((tickR + tickLen) * kotlin.math.cos(rad)).toFloat(),
            center.y + ((tickR + tickLen) * kotlin.math.sin(rad)).toFloat()
        )
        drawLine(tint.copy(alpha = 0.18f), from, to, strokeWidth = 1f)
    }
}

private fun DrawScope.drawThumb(
    pos: Offset, r: Float, tint: Color, dragging: Boolean, glow: Float
) {
    // Glow halo
    if (glow > 0f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    tint.copy(alpha = 0.40f * glow),
                    Color.Transparent
                ),
                center = pos, radius = r * 2.2f
            ),
            radius = r * 2.2f, center = pos
        )
    }

    // Drop shadow
    drawCircle(
        color = Color.Black.copy(alpha = 0.6f),
        radius = r + 2.dp.toPx(),
        center = pos + Offset(0f, 2.dp.toPx())
    )

    // 3-D dome fill
    val highlight = lighten(tint, 0.6f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                if (dragging) highlight else tint.copy(alpha = 0.85f),
                tint,
                darken(tint, 0.45f)
            ),
            center = Offset(pos.x - r * 0.25f, pos.y - r * 0.3f),
            radius = r * 1.3f
        ),
        radius = r, center = pos
    )

    // Specular top-left shine
    drawCircle(
        color = Color.White.copy(alpha = if (dragging) 0.30f else 0.45f),
        radius = r * 0.28f,
        center = Offset(pos.x - r * 0.26f, pos.y - r * 0.28f)
    )

    // Rim
    drawCircle(
        color = tint.copy(alpha = if (dragging) 0.95f else 0.60f),
        radius = r,
        center = pos,
        style = Stroke(width = if (dragging) 2.5f else 1.5f)
    )
}

private fun clampToCircle(offset: Offset, radius: Float): Offset {
    val dist = hypot(offset.x, offset.y)
    return if (dist <= radius) offset
    else Offset((offset.x / dist) * radius, (offset.y / dist) * radius)
}

private fun reportNormalized(offset: Offset, radius: Float, onMove: (Float, Float) -> Unit) {
    val x =  (offset.x / radius).coerceIn(-1f, 1f)
    val y = -(offset.y / radius).coerceIn(-1f, 1f)   // invert Y for gamepad convention
    onMove(x, y)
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