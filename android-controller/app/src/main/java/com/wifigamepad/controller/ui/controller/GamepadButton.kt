package com.wifigamepad.controller.ui.controller

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wifigamepad.controller.ui.theme.OrangeAccent

// ─────────────────────────────────────────────────────────────────────────────
// Face button  (deep 3-D dome, vivid accent, colored rim)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun GamepadButtonCircle(
    label: String,
    accentColor: Color,
    pressed: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 58.dp,
    onPress: () -> Unit,
    onRelease: () -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "press"
    )

    Canvas(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    onPress(); tryAwaitRelease(); onRelease()
                })
            }
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val center = Offset(cx, cy)
        val r = minOf(cx, cy)
        val scale = 1f - pressAnim * 0.07f

        // Outer glow bloom
        if (pressAnim > 0f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.40f * pressAnim), Color.Transparent),
                    center = center, radius = r * 1.8f
                ),
                radius = r * 1.8f, center = center
            )
        }

        // Drop shadow
        drawCircle(
            color = Color.Black.copy(alpha = 0.65f - pressAnim * 0.35f),
            radius = r * scale,
            center = center + Offset(0f, 4.dp.toPx() * (1f - pressAnim * 0.8f))
        )

        // Outer dark bezel ring (depth layer, matches reference)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF1A1A20), Color(0xFF0E0E14)),
                center = center, radius = r
            ),
            radius = r, center = center
        )

        // Inner dome fill
        val domeFill = if (pressed) accentColor else Color(0xFF1E1E28)
        val domeHighlight = lighten(accentColor, 0.5f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    if (pressed) domeHighlight else accentColor.copy(alpha = 0.18f),
                    domeFill,
                    darken(domeFill, 0.3f)
                ),
                center = Offset(cx - r * 0.22f, cy - r * 0.28f),
                radius = r * 0.90f * scale
            ),
            radius = r * 0.82f * scale,
            center = center
        )

        // Specular top-left shine
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = if (pressed) 0.20f else 0.35f), Color.Transparent),
                center = Offset(cx - r * 0.30f, cy - r * 0.35f),
                radius = r * 0.30f
            ),
            radius = r * 0.30f,
            center = Offset(cx - r * 0.30f, cy - r * 0.35f)
        )

        // Colored rim — bright when idle, brighter when pressed
        drawCircle(
            color = accentColor.copy(alpha = if (pressed) 1.0f else 0.70f),
            radius = r * scale - 1.dp.toPx(),
            center = center,
            style = Stroke(width = if (pressed) 2.5f.dp.toPx() else 1.8f.dp.toPx())
        )

        // Label — colored to match accent (not plain white)
        val labelColor = if (pressed) Color.White else accentColor.copy(alpha = 0.95f)
        val measured = textMeasurer.measure(
            label,
            style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = labelColor)
        )
        drawText(
            textMeasurer = textMeasurer, text = label,
            topLeft = Offset(
                cx - measured.size.width / 2f,
                cy - measured.size.height / 2f + pressAnim * 1.5f
            ),
            style = TextStyle(
                fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = labelColor,
                shadow = Shadow(color = accentColor.copy(alpha = if (pressed) 0f else 0.8f), blurRadius = 8f)
            )
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// D-Pad  (cross shape, dark charcoal)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun DPad(
    up: Boolean, down: Boolean, left: Boolean, right: Boolean,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 48.dp,
    onDPadChange: (up: Boolean, down: Boolean, left: Boolean, right: Boolean) -> Unit
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        DPadButton("▲", up, buttonSize, topLeft = true, topRight = true) { onDPadChange(it, down, left, right) }
        Row {
            DPadButton("◄", left, buttonSize, topLeft = true, bottomLeft = true) { onDPadChange(up, down, it, right) }
            Spacer(Modifier.size(buttonSize))
            DPadButton("►", right, buttonSize, topRight = true, bottomRight = true) { onDPadChange(up, down, left, it) }
        }
        DPadButton("▼", down, buttonSize, bottomLeft = true, bottomRight = true) { onDPadChange(up, it, left, right) }
    }
}

@Composable
private fun DPadButton(
    label: String, pressed: Boolean, size: Dp,
    topLeft: Boolean = false, topRight: Boolean = false,
    bottomLeft: Boolean = false, bottomRight: Boolean = false,
    onStateChange: (Boolean) -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dpad_press"
    )
    Canvas(
        modifier = Modifier
            .size(size)
            .pointerInput(Unit) {
                detectTapGestures(onPress = { onStateChange(true); tryAwaitRelease(); onStateChange(false) })
            }
    ) {
        val w = this.size.width; val h = this.size.height; val r = 8.dp.toPx()
        val crTL = if (topLeft)     CornerRadius(r) else CornerRadius.Zero
        val crTR = if (topRight)    CornerRadius(r) else CornerRadius.Zero
        val crBR = if (bottomRight) CornerRadius(r) else CornerRadius.Zero
        val crBL = if (bottomLeft)  CornerRadius(r) else CornerRadius.Zero
        val path = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, crTL, crTR, crBR, crBL)) }

        // Shadow
        val sShift = 2.dp.toPx() * (1f - pressAnim * 0.6f)
        drawPath(Path().apply { addRoundRect(RoundRect(0f, sShift, w, h + sShift, crTL, crTR, crBR, crBL)) },
            color = Color.Black.copy(alpha = 0.5f - pressAnim * 0.2f))

        // Fill
        drawPath(path, brush = Brush.verticalGradient(
            colors = if (pressed) listOf(Color(0xFF3A3A42), Color(0xFF252530))
            else listOf(Color(0xFF28282E), Color(0xFF18181E))
        ))

        // Bevel top edge
        if (!pressed) drawPath(
            Path().apply { moveTo(if (topLeft) r else 0f, 0f); lineTo(if (topRight) w - r else w, 0f) },
            color = Color.White.copy(alpha = 0.15f), style = Stroke(width = 1.5f)
        )

        // Border
        drawPath(path, color = Color.White.copy(alpha = if (pressed) 0.25f else 0.14f), style = Stroke(width = 1f))

        // Label
        val lc = Color.White.copy(alpha = if (pressed) 1f else 0.60f)
        val m = textMeasurer.measure(label, style = TextStyle(fontSize = 15.sp, color = lc, fontWeight = FontWeight.Bold))
        drawText(textMeasurer, label,
            topLeft = Offset((w - m.size.width) / 2f, (h - m.size.height) / 2f + pressAnim * 1.5f),
            style = TextStyle(fontSize = 15.sp, color = lc, fontWeight = FontWeight.Bold))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Bumper button  (pill, orange accent to match reference)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun BumperButton(
    label: String, pressed: Boolean,
    modifier: Modifier = Modifier,
    width: Dp = 84.dp, height: Dp = 36.dp,
    scale: Float = 1f,
    onPress: () -> Unit, onRelease: () -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "bumper_press"
    )
    Canvas(
        modifier = modifier
            .size(width * scale, height * scale)
            .pointerInput(Unit) {
                detectTapGestures(onPress = { onPress(); tryAwaitRelease(); onRelease() })
            }
    ) {
        val w = this.size.width; val h = this.size.height
        val cornerR = CornerRadius(h / 2f)

        // Drop shadow
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.55f - pressAnim * 0.3f),
            topLeft = Offset(0f, 3.dp.toPx() * (1f - pressAnim * 0.8f)),
            size = Size(w, h), cornerRadius = cornerR
        )

        // Body — dark charcoal
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = if (pressed) listOf(Color(0xFF353540), Color(0xFF202028))
                else listOf(Color(0xFF2E2E3A), Color(0xFF1A1A24))
            ),
            size = Size(w, h), cornerRadius = cornerR
        )

        // Top bevel
        if (!pressed) drawRoundRect(
            brush = Brush.verticalGradient(colors = listOf(Color.White.copy(alpha = 0.18f), Color.Transparent)),
            size = Size(w, h * 0.40f), cornerRadius = cornerR
        )

        // Orange border (key difference from old design)
        drawRoundRect(
            color = OrangeAccent.copy(alpha = if (pressed) 0.90f else 0.55f),
            size = Size(w, h), cornerRadius = cornerR,
            style = Stroke(width = 1.8f)
        )

        // Label — orange tint
        val labelColor = if (pressed) Color.White else OrangeAccent.copy(alpha = 0.90f)
        val m = textMeasurer.measure(label,
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = labelColor))
        drawText(textMeasurer, label,
            topLeft = Offset((w - m.size.width) / 2f, (h - m.size.height) / 2f + pressAnim),
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = labelColor,
                shadow = Shadow(color = OrangeAccent.copy(alpha = 0.5f), blurRadius = 6f)))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Center button  (Select / Guide / Start)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun CenterButton(
    label: String, pressed: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    accentColor: Color = OrangeAccent,
    onPress: () -> Unit, onRelease: () -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh), label = "center_press"
    )
    Canvas(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) {
                detectTapGestures(onPress = { onPress(); tryAwaitRelease(); onRelease() })
            }
    ) {
        val cx = this.size.width / 2f; val cy = this.size.height / 2f
        val center = Offset(cx, cy); val r = minOf(cx, cy)
        val scale = 1f - pressAnim * 0.06f

        if (pressAnim > 0f) drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accentColor.copy(alpha = 0.35f * pressAnim), Color.Transparent),
                center = center, radius = r * 1.7f
            ), radius = r * 1.7f, center = center
        )

        drawCircle(color = Color.Black.copy(alpha = 0.5f - pressAnim * 0.3f),
            radius = r * scale, center = center + Offset(0f, 2.dp.toPx() * (1f - pressAnim * 0.7f)))

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF1A1A20), Color(0xFF0E0E16)),
                center = center, radius = r
            ), radius = r * scale, center = center
        )

        drawCircle(color = accentColor.copy(alpha = if (pressed) 0.95f else 0.50f),
            radius = r * scale - 0.5f, center = center,
            style = Stroke(width = if (pressed) 2f else 1.5f))

        val fontSize = if (label.length == 1 && label[0].code > 127) 14.sp else 12.sp
        val lc = accentColor.copy(alpha = if (pressed) 1f else 0.80f)
        val m = textMeasurer.measure(label,
            style = TextStyle(fontSize = fontSize, fontWeight = FontWeight.SemiBold, color = lc))
        drawText(textMeasurer, label,
            topLeft = Offset(cx - m.size.width / 2f, cy - m.size.height / 2f + pressAnim),
            style = TextStyle(fontSize = fontSize, fontWeight = FontWeight.SemiBold, color = lc))
    }
}

// ─── Color helpers ────────────────────────────────────────────────────────────

private fun lighten(color: Color, fraction: Float) = Color(
    red   = (color.red   + (1f - color.red)   * fraction).coerceIn(0f, 1f),
    green = (color.green + (1f - color.green) * fraction).coerceIn(0f, 1f),
    blue  = (color.blue  + (1f - color.blue)  * fraction).coerceIn(0f, 1f),
    alpha = color.alpha
)

private fun darken(color: Color, fraction: Float) = Color(
    red   = (color.red   * (1f - fraction)).coerceIn(0f, 1f),
    green = (color.green * (1f - fraction)).coerceIn(0f, 1f),
    blue  = (color.blue  * (1f - fraction)).coerceIn(0f, 1f),
    alpha = color.alpha
)