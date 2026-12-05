package com.wifigamepad.controller.ui.controller

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wifigamepad.controller.ui.theme.GreenAccent
import kotlin.math.hypot
import kotlin.math.min

/**
 * Virtual analog joystick.
 *
 * Reports normalised X/Y in [-1, 1] via [onMove].
 * Calls [onRelease] when the finger lifts (returns to center).
 *
 * @param size       Diameter of the joystick widget in dp.
 * @param onMove     Called with (x, y) where each is in [-1.0, 1.0].
 * @param onRelease  Called when the thumb is lifted.
 * @param onClick    Optional: called on a quick tap (stick click / LS / RS).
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

    Box(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onClick?.invoke() })
            }
            .pointerInput(Unit) {
                val radius = (size.toPx() / 2f) * 0.9f   // max thumb travel = 90% of radius
                detectDragGestures(
                    onDragStart = { startOffset ->
                        isDragging = true
                        // Start drag from wherever the finger lands
                        val centered = startOffset - Offset(size.toPx() / 2f, size.toPx() / 2f)
                        thumbOffset = clampToCircle(centered, radius)
                        reportNormalized(thumbOffset, radius, onMove)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        thumbOffset = clampToCircle(thumbOffset + dragAmount, radius)
                        reportNormalized(thumbOffset, radius, onMove)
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
            val center = Offset(size.toPx() / 2f, size.toPx() / 2f)
            val outerRadius = size.toPx() / 2f
            val thumbRadius = outerRadius * 0.30f

            drawJoystickBase(center, outerRadius, tintColor)
            drawJoystickThumb(center + thumbOffset, thumbRadius, tintColor, isDragging)
        }
    }
}

private fun clampToCircle(offset: Offset, radius: Float): Offset {
    val dist = hypot(offset.x, offset.y)
    return if (dist <= radius) offset
    else Offset((offset.x / dist) * radius, (offset.y / dist) * radius)
}

private fun reportNormalized(offset: Offset, radius: Float, onMove: (Float, Float) -> Unit) {
    val x = (offset.x / radius).coerceIn(-1f, 1f)
    // Y-axis: screen-down is positive in touch coords, but negative in gamepad convention
    val y = -(offset.y / radius).coerceIn(-1f, 1f)
    onMove(x, y)
}

private fun DrawScope.drawJoystickBase(center: Offset, radius: Float, tint: Color) {
    // Outer ring
    drawCircle(
        color = tint.copy(alpha = 0.08f),
        radius = radius,
        center = center
    )
    drawCircle(
        color = tint.copy(alpha = 0.30f),
        radius = radius,
        center = center,
        style = Stroke(width = 2.dp.toPx())
    )
    // Inner guide ring
    drawCircle(
        color = tint.copy(alpha = 0.12f),
        radius = radius * 0.45f,
        center = center,
        style = Stroke(width = 1.dp.toPx())
    )
    // Cross hairs
    val arm = radius * 0.5f
    drawLine(tint.copy(alpha = 0.15f),
        center - Offset(arm, 0f), center + Offset(arm, 0f), strokeWidth = 1f)
    drawLine(tint.copy(alpha = 0.15f),
        center - Offset(0f, arm), center + Offset(0f, arm), strokeWidth = 1f)
}

private fun DrawScope.drawJoystickThumb(
    pos: Offset, radius: Float, tint: Color, pressed: Boolean
) {
    val alpha = if (pressed) 0.90f else 0.70f
    drawCircle(color = tint.copy(alpha = alpha * 0.25f), radius = radius * 1.4f, center = pos)
    drawCircle(color = tint.copy(alpha = alpha), radius = radius, center = pos)
    drawCircle(
        color = Color.White.copy(alpha = 0.15f),
        radius = radius,
        center = pos,
        style = Stroke(width = 1.5f)
    )
}
