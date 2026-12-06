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

// ─────────────────────────────────────────────────────────────────────────────
// Face button  (circle with 3-D depth, glow, animated press)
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

    // Smooth press animation
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "press"
    )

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
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val center = Offset(cx, cy)
        val r = minOf(cx, cy)
        val scale = 1f - pressAnim * 0.07f          // shrinks slightly when pressed

        // ── Outer glow (bloom) ────────────────────────────────────────────
        if (pressAnim > 0f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.35f * pressAnim),
                        Color.Transparent
                    ),
                    center = center,
                    radius = r * 1.7f
                ),
                radius = r * 1.7f,
                center = center
            )
        }

        // ── Drop shadow (depth below button) ─────────────────────────────
        drawCircle(
            color = Color.Black.copy(alpha = 0.55f - pressAnim * 0.35f),
            radius = r * scale,
            center = center + Offset(0f, 3.dp.toPx() * (1f - pressAnim * 0.7f))
        )

        // ── Main fill — radial gradient for 3-D dome effect ──────────────
        val highlightColor = lighten(accentColor, 0.55f)
        val baseColor      = if (pressed) accentColor else accentColor.copy(alpha = 0.22f)
        val darkColor      = darken(accentColor, 0.55f)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    if (pressed) highlightColor else accentColor.copy(alpha = 0.35f),
                    baseColor,
                    if (pressed) darkColor else accentColor.copy(alpha = 0.08f)
                ),
                center = Offset(cx - r * 0.25f, cy - r * 0.3f),   // top-left highlight
                radius = r * 1.2f * scale
            ),
            radius = r * scale,
            center = center
        )

        // ── Inner specular highlight (top-left shine) ─────────────────────
        val shineFraction = if (pressed) 0.12f else 0.22f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (pressed) 0.25f else 0.40f),
                    Color.Transparent
                ),
                center = Offset(cx - r * 0.28f, cy - r * 0.32f),
                radius = r * shineFraction * 2f
            ),
            radius = r * shineFraction * 2f,
            center = Offset(cx - r * 0.28f, cy - r * 0.32f)
        )

        // ── Rim border ────────────────────────────────────────────────────
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    accentColor.copy(alpha = if (pressed) 1.0f else 0.5f),
                    darken(accentColor, 0.3f).copy(alpha = if (pressed) 0.9f else 0.3f),
                    accentColor.copy(alpha = if (pressed) 1.0f else 0.5f)
                ),
                center = center
            ),
            radius = r * scale - 1.dp.toPx(),
            center = center,
            style = Stroke(width = if (pressed) 2.5f.dp.toPx() else 1.5f.dp.toPx())
        )

        // ── Label ─────────────────────────────────────────────────────────
        val labelColor = if (pressed) Color.White else Color.White.copy(alpha = 0.90f)
        val measured = textMeasurer.measure(
            label,
            style = TextStyle(
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = labelColor
            )
        )
        drawText(
            textMeasurer = textMeasurer,
            text = label,
            topLeft = Offset(
                cx - measured.size.width / 2f,
                cy - measured.size.height / 2f + pressAnim * 1.5f
            ),
            style = TextStyle(
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = labelColor,
                shadow = if (pressed) null else Shadow(
                    color = accentColor.copy(alpha = 0.6f),
                    blurRadius = 6f
                )
            )
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// D-Pad  (cross shape with 3-D extrusion)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun DPad(
    up: Boolean, down: Boolean, left: Boolean, right: Boolean,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 46.dp,
    onDPadChange: (up: Boolean, down: Boolean, left: Boolean, right: Boolean) -> Unit
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        DPadButton("▲", up, buttonSize,
            topLeft = true, topRight = true) { onDPadChange(it, down, left, right) }
        Row {
            DPadButton("◄", left, buttonSize,
                topLeft = true, bottomLeft = true) { onDPadChange(up, down, it, right) }
            Spacer(Modifier.size(buttonSize))   // center void
            DPadButton("►", right, buttonSize,
                topRight = true, bottomRight = true) { onDPadChange(up, down, left, it) }
        }
        DPadButton("▼", down, buttonSize,
            bottomLeft = true, bottomRight = true) { onDPadChange(up, it, left, right) }
    }
}

@Composable
private fun DPadButton(
    label: String,
    pressed: Boolean,
    size: Dp,
    topLeft: Boolean = false,
    topRight: Boolean = false,
    bottomLeft: Boolean = false,
    bottomRight: Boolean = false,
    onStateChange: (Boolean) -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dpad_press"
    )
    val cornerR = 8.dp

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
        val w = this.size.width
        val h = this.size.height
        val r = cornerR.toPx()

        // Build path with selective rounded corners
        val crTL = if (topLeft)     CornerRadius(r) else CornerRadius.Zero
        val crTR = if (topRight)    CornerRadius(r) else CornerRadius.Zero
        val crBR = if (bottomRight) CornerRadius(r) else CornerRadius.Zero
        val crBL = if (bottomLeft)  CornerRadius(r) else CornerRadius.Zero

        val path = Path().apply {
            addRoundRect(RoundRect(0f, 0f, w, h, crTL, crTR, crBR, crBL))
        }

        // Shadow
        val shadowShift = 2.dp.toPx() * (1f - pressAnim * 0.6f)
        drawPath(
            path = Path().apply {
                addRoundRect(RoundRect(0f, shadowShift, w, h + shadowShift, crTL, crTR, crBR, crBL))
            },
            color = Color.Black.copy(alpha = 0.4f - pressAnim * 0.2f)
        )

        // Fill gradient
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                colors = if (pressed) listOf(
                    Color(0xFF4A4A5A),
                    Color(0xFF2A2A3A)
                ) else listOf(
                    Color(0xFF2E2E3E),
                    Color(0xFF1A1A26)
                )
            )
        )

        // Top edge highlight (3-D bevel)
        if (!pressed) {
            drawPath(
                path = Path().apply {
                    moveTo(if (topLeft) r else 0f, 0f)
                    lineTo(if (topRight) w - r else w, 0f)
                },
                color = Color.White.copy(alpha = 0.18f),
                style = Stroke(width = 1.5f)
            )
        }

        // Border
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (pressed) 0.3f else 0.20f),
                    Color.White.copy(alpha = if (pressed) 0.15f else 0.07f)
                )
            ),
            style = Stroke(width = 1.dp.toPx())
        )

        // Label
        val labelColor = if (pressed) Color.White else Color.White.copy(alpha = 0.65f)
        val measured = textMeasurer.measure(
            label,
            style = TextStyle(fontSize = 15.sp, color = labelColor, fontWeight = FontWeight.Bold)
        )
        drawText(
            textMeasurer = textMeasurer,
            text = label,
            topLeft = Offset(
                (w - measured.size.width) / 2f,
                (h - measured.size.height) / 2f + pressAnim * 1.5f
            ),
            style = TextStyle(fontSize = 15.sp, color = labelColor, fontWeight = FontWeight.Bold)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Bumper button  (wide pill, 3-D bevel)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun BumperButton(
    label: String,
    pressed: Boolean,
    modifier: Modifier = Modifier,
    width: Dp = 80.dp,
    height: Dp = 34.dp,
    scale: Float = 1f,
    onPress: () -> Unit,
    onRelease: () -> Unit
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
                detectTapGestures(
                    onPress = {
                        onPress()
                        tryAwaitRelease()
                        onRelease()
                    }
                )
            }
    ) {
        val w = this.size.width
        val h = this.size.height
        val cornerR = CornerRadius(h / 2f)       // full pill

        // Drop shadow
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.5f - pressAnim * 0.3f),
            topLeft = Offset(0f, 3.dp.toPx() * (1f - pressAnim * 0.8f)),
            size = Size(w, h),
            cornerRadius = cornerR
        )

        // Body fill
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = if (pressed) listOf(Color(0xFF3A3A4A), Color(0xFF252535))
                else listOf(Color(0xFF32324A), Color(0xFF1C1C2E))
            ),
            size = Size(w, h),
            cornerRadius = cornerR
        )

        // Top bevel highlight
        if (!pressed) {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.22f),
                        Color.Transparent
                    )
                ),
                size = Size(w, h * 0.45f),
                cornerRadius = cornerR
            )
        }

        // Border with gradient shimmer
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (pressed) 0.4f else 0.28f),
                    Color(0xFF4A4A6A).copy(alpha = if (pressed) 0.5f else 0.35f),
                    Color.White.copy(alpha = if (pressed) 0.3f else 0.18f)
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            size = Size(w, h),
            cornerRadius = cornerR,
            style = Stroke(width = 1.5f)
        )

        // Label
        val labelColor = if (pressed) Color.White else Color.White.copy(alpha = 0.80f)
        val measured = textMeasurer.measure(
            label,
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = labelColor)
        )
        drawText(
            textMeasurer = textMeasurer,
            text = label,
            topLeft = Offset(
                (w - measured.size.width) / 2f,
                (h - measured.size.height) / 2f + pressAnim * 1f
            ),
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = labelColor)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Center button  (Select / Guide / Start — small circles)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun CenterButton(
    label: String,
    pressed: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    accentColor: Color = Color.White,
    onPress: () -> Unit,
    onRelease: () -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "center_press"
    )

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
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val center = Offset(cx, cy)
        val r = minOf(cx, cy)
        val scale = 1f - pressAnim * 0.06f

        // Glow
        if (pressAnim > 0f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.30f * pressAnim),
                        Color.Transparent
                    ),
                    center = center, radius = r * 1.6f
                ),
                radius = r * 1.6f, center = center
            )
        }

        // Shadow
        drawCircle(
            color = Color.Black.copy(alpha = 0.5f - pressAnim * 0.3f),
            radius = r * scale,
            center = center + Offset(0f, 2.dp.toPx() * (1f - pressAnim * 0.7f))
        )

        // Fill
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = if (pressed) 0.55f else 0.20f),
                    accentColor.copy(alpha = if (pressed) 0.25f else 0.06f)
                ),
                center = Offset(cx - r * 0.2f, cy - r * 0.2f),
                radius = r * scale
            ),
            radius = r * scale, center = center
        )

        // Top shine
        drawCircle(
            color = Color.White.copy(alpha = if (pressed) 0.15f else 0.28f),
            radius = r * 0.38f * scale,
            center = Offset(cx - r * 0.22f, cy - r * 0.25f)
        )

        // Border
        drawCircle(
            color = accentColor.copy(alpha = if (pressed) 0.80f else 0.40f),
            radius = r * scale - 0.5f,
            center = center,
            style = Stroke(width = if (pressed) 2f else 1.5f)
        )

        // Label
        val fontSize = when {
            label.length == 1 && label[0].code > 127 -> 14.sp   // emoji/symbol
            else -> 12.sp
        }
        val labelColor = accentColor.copy(alpha = if (pressed) 1f else 0.75f)
        val measured = textMeasurer.measure(
            label,
            style = TextStyle(fontSize = fontSize, fontWeight = FontWeight.SemiBold, color = labelColor)
        )
        drawText(
            textMeasurer = textMeasurer,
            text = label,
            topLeft = Offset(
                cx - measured.size.width / 2f,
                cy - measured.size.height / 2f + pressAnim * 1f
            ),
            style = TextStyle(fontSize = fontSize, fontWeight = FontWeight.SemiBold, color = labelColor)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Color helpers
// ─────────────────────────────────────────────────────────────────────────────

private fun lighten(color: Color, fraction: Float): Color = Color(
    red   = (color.red   + (1f - color.red)   * fraction).coerceIn(0f, 1f),
    green = (color.green + (1f - color.green) * fraction).coerceIn(0f, 1f),
    blue  = (color.blue  + (1f - color.blue)  * fraction).coerceIn(0f, 1f),
    alpha = color.alpha
)

private fun darken(color: Color, fraction: Float): Color = Color(
    red   = (color.red   * (1f - fraction)).coerceIn(0f, 1f),
    green = (color.green * (1f - fraction)).coerceIn(0f, 1f),
    blue  = (color.blue  * (1f - fraction)).coerceIn(0f, 1f),
    alpha = color.alpha
)