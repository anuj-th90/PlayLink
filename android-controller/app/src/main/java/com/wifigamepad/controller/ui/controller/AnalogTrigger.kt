package com.wifigamepad.controller.ui.controller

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wifigamepad.controller.ui.theme.GreenAccent
import com.wifigamepad.controller.ui.theme.SurfaceRaised

/**
 * Vertical analog trigger.
 * Drag downward from 0.0 → 1.0 (fully pressed). Resets to 0 on release.
 */
@Composable
fun AnalogTrigger(
    label: String,
    value: Float,
    modifier: Modifier = Modifier,
    width: Dp = 48.dp,
    height: Dp = 80.dp,
    onValueChange: (Float) -> Unit,
    onRelease: () -> Unit = { onValueChange(0f) },
    tintColor: Color = GreenAccent
) {
    val textMeasurer = rememberTextMeasurer()
    var trackHeightPx by remember { mutableStateOf(0f) }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter
    ) {
        Canvas(
            modifier = Modifier
                .size(width, height)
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
                            val v = (offset.y / trackHeightPx).coerceIn(0f, 1f)
                            onValueChange(v)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val v = (change.position.y / trackHeightPx).coerceIn(0f, 1f)
                            onValueChange(v)
                        },
                        onDragEnd    = { onRelease() },
                        onDragCancel = { onRelease() }
                    )
                }
        ) {
            trackHeightPx = size.height
            val w = size.width
            val h = size.height
            val cornerR = CornerRadius(8.dp.toPx())

            // Track background
            drawRoundRect(
                color = SurfaceRaised,
                size = Size(w, h),
                cornerRadius = cornerR
            )
            // Fill based on value
            val fillH = h * value
            drawRoundRect(
                color = tintColor.copy(alpha = 0.75f),
                topLeft = Offset(0f, h - fillH),
                size = Size(w, fillH),
                cornerRadius = cornerR
            )
            // Border
            drawRoundRect(
                color = tintColor.copy(alpha = 0.4f),
                size = Size(w, h),
                cornerRadius = cornerR,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
            )

            // Label
            val measured = textMeasurer.measure(
                label,
                style = TextStyle(
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color.White.copy(alpha = 0.8f)
                )
            )
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = (w - measured.size.width) / 2f,
                    y = 4.dp.toPx()
                )
            )
        }
    }
}
