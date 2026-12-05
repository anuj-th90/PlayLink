package com.wifigamepad.controller.ui.controller

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Single gamepad button (circle).
 *
 * [accentColor] is the button's identity colour (green for A, red for B, etc).
 * [pressed] reflects current state from ViewModel for rendering.
 */
@Composable
fun GamepadButtonCircle(
    label: String,
    accentColor: Color,
    pressed: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    onPress: () -> Unit,
    onRelease: () -> Unit
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPress()
                        tryAwaitRelease()
                        onRelease()
                    }
                )
            }
    ) {
        val center = Offset(size.toPx() / 2f, size.toPx() / 2f)
        val radius = size.toPx() / 2f

        // Outer glow when pressed
        if (pressed) {
            drawCircle(
                color = accentColor.copy(alpha = 0.25f),
                radius = radius * 1.25f,
                center = center
            )
        }

        // Fill
        drawCircle(
            color = if (pressed) accentColor else accentColor.copy(alpha = 0.15f),
            radius = radius,
            center = center
        )
        // Border
        drawCircle(
            color = accentColor.copy(alpha = if (pressed) 1f else 0.6f),
            radius = radius,
            center = center,
            style = Stroke(width = if (pressed) 2.5f else 1.5f)
        )
        // Label
        val measured = textMeasurer.measure(
            label,
            style = TextStyle(
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = if (pressed) Color.White else Color.White.copy(alpha = 0.8f)
            )
        )
        drawText(
            textMeasurer = textMeasurer,
            text = label,
            topLeft = Offset(
                x = center.x - measured.size.width / 2f,
                y = center.y - measured.size.height / 2f
            ),
            style = TextStyle(
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = if (pressed) Color.White else Color.White.copy(alpha = 0.8f)
            )
        )
    }
}

/**
 * D-pad: a 3×3 grid of four directional buttons sharing one state.
 * Uses multi-touch tracking: each direction is independently held.
 */
@Composable
fun DPad(
    up: Boolean, down: Boolean, left: Boolean, right: Boolean,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 44.dp,
    onDPadChange: (up: Boolean, down: Boolean, left: Boolean, right: Boolean) -> Unit
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        DPadButton("▲", up, buttonSize) { onDPadChange(it, down, left, right) }
        Row {
            DPadButton("◄", left, buttonSize) { onDPadChange(up, down, it, right) }
            Spacer(Modifier.size(buttonSize))
            DPadButton("►", right, buttonSize) { onDPadChange(up, down, left, it) }
        }
        DPadButton("▼", down, buttonSize) { onDPadChange(up, it, left, right) }
    }
}

@Composable
private fun DPadButton(
    label: String,
    pressed: Boolean,
    size: Dp,
    onStateChange: (Boolean) -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val color = if (pressed) Color.White else Color.White.copy(alpha = 0.5f)

    Canvas(
        modifier = Modifier
            .size(size)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onStateChange(true)
                        tryAwaitRelease()
                        onStateChange(false)
                    }
                )
            }
    ) {
        val bg = if (pressed) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.06f)
        drawRect(color = bg, size = this.size)
        drawRect(
            color = Color.White.copy(alpha = 0.15f),
            size = this.size,
            style = Stroke(width = 0.5f)
        )
        val measured = textMeasurer.measure(
            label,
            style = TextStyle(fontSize = 16.sp, color = color, fontWeight = FontWeight.Bold)
        )
        drawText(
            textMeasurer = textMeasurer,
            text = label,
            topLeft = Offset(
                (this.size.width - measured.size.width) / 2f,
                (this.size.height - measured.size.height) / 2f
            ),
            style = TextStyle(
                fontSize = 16.sp,
                color = color,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

/** Small pill-shaped bumper button */
@Composable
fun BumperButton(
    label: String,
    pressed: Boolean,
    modifier: Modifier = Modifier,
    width: Dp = 72.dp,
    height: Dp = 32.dp,
    onPress: () -> Unit,
    onRelease: () -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val accentColor = Color.White

    Canvas(
        modifier = modifier
            .size(width, height)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPress()
                        tryAwaitRelease()
                        onRelease()
                    }
                )
            }
    ) {
        val bg = if (pressed) accentColor.copy(alpha = 0.25f) else accentColor.copy(alpha = 0.08f)
        drawRoundRect(
            color = bg,
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx())
        )
        drawRoundRect(
            color = accentColor.copy(alpha = if (pressed) 0.7f else 0.3f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()),
            style = Stroke(width = 1.5f)
        )
        val measured = textMeasurer.measure(
            label,
            style = TextStyle(
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (pressed) Color.White else Color.White.copy(alpha = 0.6f)
            )
        )
        drawText(
            textMeasurer = textMeasurer,
            text = label,
            topLeft = Offset(
                (this.size.width - measured.size.width) / 2f,
                (this.size.height - measured.size.height) / 2f
            ),
            style = TextStyle(
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (pressed) Color.White else Color.White.copy(alpha = 0.6f)
            )
        )
    }
}

/** Small center button (Start / Select / Guide) */
@Composable
fun CenterButton(
    label: String,
    pressed: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    accentColor: Color = Color.White,
    onPress: () -> Unit,
    onRelease: () -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    Canvas(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPress()
                        tryAwaitRelease()
                        onRelease()
                    }
                )
            }
    ) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = this.size.width / 2f
        drawCircle(color = accentColor.copy(alpha = if (pressed) 0.3f else 0.1f), radius = r, center = c)
        drawCircle(color = accentColor.copy(alpha = if (pressed) 0.8f else 0.35f), radius = r,
            center = c, style = Stroke(1.5f))
        val measured = textMeasurer.measure(label,
            style = TextStyle(fontSize = 11.sp, color = accentColor.copy(alpha = if (pressed) 1f else 0.6f)))
        drawText(
            textMeasurer = textMeasurer,
            text = label,
            topLeft = Offset(
                c.x - measured.size.width / 2f,
                c.y - measured.size.height / 2f
            ),
            style = TextStyle(
                fontSize = 11.sp,
                color = accentColor.copy(alpha = if (pressed) 1f else 0.6f)
            )
        )
    }
}
