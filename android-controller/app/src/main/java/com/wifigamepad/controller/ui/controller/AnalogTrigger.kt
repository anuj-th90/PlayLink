package com.wifigamepad.controller.ui.controller

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wifigamepad.controller.ui.theme.GreenAccent

/**
 * Vertical analog trigger with 3-D depth, gradient fill, and glow at max press.
 */
@Composable
fun AnalogTrigger(
    label: String,
    value: Float,
    modifier: Modifier = Modifier,
    width: Dp = 52.dp,
    height: Dp = 84.dp,
    scale: Float = 1f,
    onValueChange: (Float) -> Unit,
    onRelease: () -> Unit = { onValueChange(0f) },
    tintColor: Color = GreenAccent
) {
    val textMeasurer = rememberTextMeasurer()
    var trackHeightPx by remember { mutableStateOf(0f) }

    // Smooth value animation for fill
    val animValue by animateFloatAsState(
        targetValue = value,
        animationSpec = tween(durationMillis = 40),
        label = "trigger_val"
    )

    Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        Canvas(
            modifier = Modifier
                .size(width * scale, height * scale)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            onValueChange(1f)
                            tryAwaitRelease()
                            onRelease()
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            trackHeightPx = size.height.toFloat()
                            onValueChange((offset.y / trackHeightPx).coerceIn(0f, 1f))
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            onValueChange((change.position.y / trackHeightPx).coerceIn(0f, 1f))
                        },
                        onDragEnd    = { onRelease() },
                        onDragCancel = { onRelease() }
                    )
                }
        ) {
            trackHeightPx = size.height
            val w = size.width
            val h = size.height
            val cornerR = CornerRadius(10.dp.toPx())

            // Drop shadow
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.5f),
                topLeft = Offset(2.dp.toPx(), 3.dp.toPx()),
                size = Size(w, h),
                cornerRadius = cornerR
            )

            // Track background — 3D recessed look
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0E0E18), Color(0xFF1A1A28))
                ),
                size = Size(w, h),
                cornerRadius = cornerR
            )

            // Top bevel (inner shadow)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent),
                    endY = h * 0.25f
                ),
                size = Size(w, h),
                cornerRadius = cornerR
            )

            // Fill — rises from bottom
            if (animValue > 0.01f) {
                val fillH = h * animValue
                val fillTop = h - fillH

                // Glow at max press
                if (animValue > 0.85f) {
                    val glowAlpha = ((animValue - 0.85f) / 0.15f) * 0.5f
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(tintColor.copy(alpha = glowAlpha), Color.Transparent),
                            center = Offset(w / 2f, fillTop),
                            radius = w * 1.5f
                        ),
                        topLeft = Offset(-w * 0.3f, fillTop - w * 0.3f),
                        size = Size(w * 1.6f, fillH + w * 0.6f),
                        cornerRadius = cornerR
                    )
                }

                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lighten(tintColor, 0.4f).copy(alpha = 0.95f),
                            tintColor.copy(alpha = 0.90f),
                            darken(tintColor, 0.3f).copy(alpha = 0.85f)
                        ),
                        startY = fillTop,
                        endY = h
                    ),
                    topLeft = Offset(0f, fillTop),
                    size = Size(w, fillH),
                    cornerRadius = cornerR
                )

                // Specular line on fill
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.18f),
                            Color.Transparent
                        )
                    ),
                    topLeft = Offset(0f, fillTop),
                    size = Size(w * 0.4f, fillH),
                    cornerRadius = cornerR
                )
            }

            // Tick marks — 3 levels
            val tickColor = Color.White.copy(alpha = 0.18f)
            for (i in 1..3) {
                val ty = h * (1f - i * 0.25f)
                drawLine(tickColor, Offset(4.dp.toPx(), ty), Offset(w - 4.dp.toPx(), ty), 1f)
            }

            // Outer border
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        tintColor.copy(alpha = if (value > 0.1f) 0.65f else 0.30f),
                        darken(tintColor, 0.3f).copy(alpha = if (value > 0.1f) 0.50f else 0.18f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                ),
                size = Size(w, h),
                cornerRadius = cornerR,
                style = Stroke(width = 1.5f)
            )

            // Label
            val measured = textMeasurer.measure(
                label,
                style = TextStyle(
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.85f)
                )
            )
            drawText(
                textLayoutResult = measured,
                topLeft = Offset((w - measured.size.width) / 2f, 5.dp.toPx())
            )

            // Percentage readout at bottom when active
            if (value > 0.05f) {
                val pct = "${(value * 100).toInt()}%"
                val pctMeasured = textMeasurer.measure(
                    pct,
                    style = TextStyle(
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White.copy(alpha = 0.70f)
                    )
                )
                drawText(
                    textLayoutResult = pctMeasured,
                    topLeft = Offset(
                        (w - pctMeasured.size.width) / 2f,
                        h - pctMeasured.size.height - 4.dp.toPx()
                    )
                )
            }
        }
    }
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