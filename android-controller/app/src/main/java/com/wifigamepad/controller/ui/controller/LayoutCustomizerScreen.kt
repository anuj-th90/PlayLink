package com.wifigamepad.controller.ui.controller

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.hilt.navigation.compose.hiltViewModel
import com.wifigamepad.controller.data.ButtonLayout
import com.wifigamepad.controller.data.ControllerLayout
import com.wifigamepad.controller.ui.theme.*
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

// ─── All individually draggable keys + display labels ────────────────────────

private val GROUP_LABELS = linkedMapOf(
    "lt"     to "Left Trigger (LT)",
    "rt"     to "Right Trigger (RT)",
    "lb"     to "Left Bumper (LB)",
    "rb"     to "Right Bumper (RB)",
    "select" to "Select Button",
    "guide"  to "Guide Button",
    "start"  to "Start Button",
    "lstick" to "Left Stick",
    "dpad"   to "D-Pad",
    "face"   to "Face Buttons (A/B/X/Y)",
    "rstick" to "Right Stick"
)

// ─── Screen ───────────────────────────────────────────────────────────────────

@Composable
fun LayoutCustomizerScreen(
    onBack: () -> Unit,
    viewModel: LayoutCustomizerViewModel = hiltViewModel()
) {
    val layout         by viewModel.layout.collectAsState()
    var selectedKey    by remember { mutableStateOf<String?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val selectedLabel  = selectedKey?.let { GROUP_LABELS[it] }
    val selectedLayout = selectedKey?.let { layout.forGroup(it) }

    Column(modifier = Modifier.fillMaxSize().background(BackgroundDeep)) {

        // ── Top bar ───────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BackgroundCard)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back",
                    tint = TextSecondary, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Customize Layout", fontSize = 15.sp,
                    fontWeight = FontWeight.Bold, color = TextPrimary)
                Text(
                    if (selectedKey == null)
                        "Tap any button to select  ·  drag to move"
                    else
                        "✦ ${selectedLabel}  ·  drag to move  ·  slider to resize",
                    fontSize = 10.sp,
                    color = if (selectedKey == null) TextMuted else GreenAccent,
                    maxLines = 1
                )
            }
            IconButton(onClick = { showResetConfirm = true }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.RestartAlt, "Reset All",
                    tint = TextMuted, modifier = Modifier.size(20.dp))
            }
        }

        // ── Canvas ────────────────────────────────────────────────────────
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
            val cW = maxWidth
            val cH = maxHeight
            val density = LocalDensity.current

            // Layer 1: real button composables (non-interactive preview)
            ControllerPreview(layout = layout, selectedKey = selectedKey)

            // Layer 2: transparent drag+tap overlays for every button
            DragOverlayLayer(
                layout      = layout,
                canvasW     = cW,
                canvasH     = cH,
                selectedKey = selectedKey,
                onSelect    = { key -> selectedKey = if (selectedKey == key) null else key },
                onDeselect  = { selectedKey = null },
                onDrag      = { key, dxDp, dyDp ->
                    val g = layout.forGroup(key)
                    viewModel.updateGroupOffset(key, g.offsetX + dxDp, g.offsetY + dyDp)
                }
            )
        }

        // ── Bottom tray ───────────────────────────────────────────────────
        AnimatedVisibility(selectedKey != null) {
            if (selectedKey != null && selectedLayout != null) {
                BottomSizeTray(
                    label          = selectedLabel ?: "",
                    layout         = selectedLayout,
                    onScaleChanged = { viewModel.updateGroupScale(selectedKey!!, it) },
                    onResetPos     = { viewModel.updateGroupOffset(selectedKey!!, 0f, 0f) }
                )
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor   = BackgroundCard,
            title   = { Text("Reset All?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text    = { Text("All positions and sizes return to default.", color = TextSecondary, fontSize = 13.sp) },
            confirmButton = {
                Button(onClick = { viewModel.resetLayout(); showResetConfirm = false },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("Reset All") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = TextSecondary)
                ) { Text("Cancel") }
            }
        )
    }
}

// ─── Layer 1: real button composables as a live preview ──────────────────────

@Composable
private fun ControllerPreview(layout: ControllerLayout, selectedKey: String?) {

    fun alpha(key: String) = if (selectedKey == null || selectedKey == key) 1f else 0.30f

    // Background
    Box(modifier = Modifier.fillMaxSize().background(
        Brush.radialGradient(listOf(BackgroundPanel, BackgroundDeep), radius = 1200f)))

    // ── Trigger / bumper row ──────────────────────────────────────────────
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        // LT
        AnalogTrigger("LT", 0f,
            modifier = Modifier.offset(layout.lt.offsetX.dp, layout.lt.offsetY.dp).alpha(alpha("lt")),
            scale = layout.lt.scaleX, onValueChange = {}, onRelease = {})
        // LB
        BumperButton("LB", false,
            modifier = Modifier.offset(layout.lb.offsetX.dp, layout.lb.offsetY.dp).alpha(alpha("lb")),
            scale = layout.lb.scaleX, onPress = {}, onRelease = {})

        Spacer(Modifier.weight(1f))  // menu area

        // RB
        BumperButton("RB", false,
            modifier = Modifier.offset(layout.rb.offsetX.dp, layout.rb.offsetY.dp).alpha(alpha("rb")),
            scale = layout.rb.scaleX, onPress = {}, onRelease = {})
        // RT
        AnalogTrigger("RT", 0f,
            modifier = Modifier.offset(layout.rt.offsetX.dp, layout.rt.offsetY.dp).alpha(alpha("rt")),
            scale = layout.rt.scaleX, onValueChange = {}, onRelease = {})
    }

    // ── Main body ─────────────────────────────────────────────────────────
    Row(
        modifier = Modifier.fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .padding(top = 100.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left column
        Column(modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            VirtualJoystick(size = (130 * layout.leftStick.scaleX).dp,
                modifier = Modifier.offset(layout.leftStick.offsetX.dp, layout.leftStick.offsetY.dp).alpha(alpha("lstick")),
                onMove = {_,_->}, onRelease = {})
            DPad(false, false, false, false,
                modifier = Modifier.offset(layout.dpad.offsetX.dp, layout.dpad.offsetY.dp).alpha(alpha("dpad")),
                buttonSize = (46 * layout.dpad.scaleX).dp,
                onDPadChange = {_,_,_,_->})
        }

        // Centre: each button individually
        Column(modifier = Modifier.width(100.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CenterButton("⊟", false,
                size = (38 * layout.select.scaleX).dp,
                modifier = Modifier.offset(layout.select.offsetX.dp, layout.select.offsetY.dp).alpha(alpha("select")),
                onPress = {}, onRelease = {})
            CenterButton("🎮", false,
                size = (44 * layout.guide.scaleX).dp,
                accentColor = GreenAccent,
                modifier = Modifier.offset(layout.guide.offsetX.dp, layout.guide.offsetY.dp).alpha(alpha("guide")),
                onPress = {}, onRelease = {})
            CenterButton("⊞", false,
                size = (38 * layout.start.scaleX).dp,
                modifier = Modifier.offset(layout.start.offsetX.dp, layout.start.offsetY.dp).alpha(alpha("start")),
                onPress = {}, onRelease = {})
        }

        // Right column
        Column(modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val btn = (54 * layout.faceButtons.scaleX).dp
            Box(modifier = Modifier
                    .offset(layout.faceButtons.offsetX.dp, layout.faceButtons.offsetY.dp)
                    .alpha(alpha("face"))
                    .size(btn * 3 + 8.dp),
                contentAlignment = Alignment.Center) {
                GamepadButtonCircle("Y", ButtonY,  false, Modifier.align(Alignment.TopCenter),    btn, {}, {})
                GamepadButtonCircle("X", ButtonX,  false, Modifier.align(Alignment.CenterStart),  btn, {}, {})
                GamepadButtonCircle("B", ButtonB,  false, Modifier.align(Alignment.CenterEnd),    btn, {}, {})
                GamepadButtonCircle("A", ButtonA,  false, Modifier.align(Alignment.BottomCenter), btn, {}, {})
            }
            VirtualJoystick(size = (130 * layout.rightStick.scaleX).dp,
                modifier = Modifier.offset(layout.rightStick.offsetX.dp, layout.rightStick.offsetY.dp).alpha(alpha("rstick")),
                onMove = {_,_->}, onRelease = {})
        }
    }
}

// ─── Layer 2: drag overlay per individual button ──────────────────────────────

@Composable
private fun DragOverlayLayer(
    layout: ControllerLayout,
    canvasW: Dp, canvasH: Dp,
    selectedKey: String?,
    onSelect: (String) -> Unit,
    onDeselect: () -> Unit,
    onDrag: (key: String, dxDp: Float, dyDp: Float) -> Unit
) {
    val density = LocalDensity.current

    // Single reusable overlay composable
    @Composable
    fun Overlay(key: String, anchorFx: Float, anchorFy: Float, baseW: Dp, baseH: Dp) {
        val g = layout.forGroup(key)
        val scale = g.scaleX.coerceIn(0.5f, 2f)
        val w = baseW * scale
        val h = baseH * scale
        val left = canvasW * anchorFx + g.offsetX.dp - w / 2
        val top  = canvasH * anchorFy + g.offsetY.dp - h / 2
        val isSelected = selectedKey == key

        Box(
            modifier = Modifier
                .absoluteOffset(left, top)
                .size(w, h)
                .then(if (isSelected)
                    Modifier.border(2.dp, GreenAccent, RoundedCornerShape(10.dp))
                else Modifier)
                .pointerInput(key, g.offsetX, g.offsetY) {
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitPointerEvent()
                            val dc = down.changes.firstOrNull() ?: continue
                            if (!dc.pressed) continue
                            dc.consume()
                            var moved = 0f
                            var dragging = false
                            loop@ while (true) {
                                val ev = awaitPointerEvent()
                                val mc = ev.changes.firstOrNull() ?: break@loop
                                if (!mc.pressed) {
                                    if (!dragging) {
                                        if (selectedKey == key) onDeselect() else onSelect(key)
                                    }
                                    break@loop
                                }
                                val delta = mc.positionChange()
                                moved += hypot(delta.x, delta.y)
                                if (moved > 10f) dragging = true
                                if (dragging) {
                                    mc.consume()
                                    if (selectedKey != key) onSelect(key)
                                    onDrag(key,
                                        with(density) { delta.x.toDp().value },
                                        with(density) { delta.y.toDp().value })
                                }
                            }
                        }
                    }
                }
        ) {
            if (isSelected) {
                Box(modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
                    .size(20.dp)
                    .background(GreenAccent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.OpenWith, null,
                        tint = Color.Black, modifier = Modifier.size(13.dp))
                }
            }
        }
    }

    // ── Trigger row (top ~15% of canvas) ─────────────────────────────────
    // LT: far left
    val ltH  = (84 * layout.lt.scaleX).dp
    Overlay("lt",  anchorFx = 0.07f, anchorFy = 0.10f, baseW = 52.dp,  baseH = 84.dp)
    // LB: next to LT
    Overlay("lb",  anchorFx = 0.20f, anchorFy = 0.10f, baseW = 80.dp,  baseH = 34.dp)
    // RB: next to RT on right
    Overlay("rb",  anchorFx = 0.80f, anchorFy = 0.10f, baseW = 80.dp,  baseH = 34.dp)
    // RT: far right
    Overlay("rt",  anchorFx = 0.93f, anchorFy = 0.10f, baseW = 52.dp,  baseH = 84.dp)

    // ── Left column ───────────────────────────────────────────────────────
    val lsSize = (130 * layout.leftStick.scaleX).dp
    Overlay("lstick", anchorFx = 0.14f, anchorFy = 0.45f, baseW = 130.dp, baseH = 130.dp)
    val dpSize = (138 * layout.dpad.scaleX).dp
    Overlay("dpad",   anchorFx = 0.14f, anchorFy = 0.78f, baseW = 138.dp, baseH = 138.dp)

    // ── Centre: individual select/guide/start ─────────────────────────────
    Overlay("select", anchorFx = 0.50f, anchorFy = 0.48f, baseW = 38.dp, baseH = 38.dp)
    Overlay("guide",  anchorFx = 0.50f, anchorFy = 0.60f, baseW = 44.dp, baseH = 44.dp)
    Overlay("start",  anchorFx = 0.50f, anchorFy = 0.72f, baseW = 38.dp, baseH = 38.dp)

    // ── Right column ──────────────────────────────────────────────────────
    val fbBtn = (54 * layout.faceButtons.scaleX)
    val fbSize = (fbBtn * 3 + 8f).dp
    Overlay("face",   anchorFx = 0.86f, anchorFy = 0.40f, baseW = fbSize, baseH = fbSize)
    val rsSize = (130 * layout.rightStick.scaleX).dp
    Overlay("rstick", anchorFx = 0.86f, anchorFy = 0.76f, baseW = 130.dp, baseH = 130.dp)
}

// ─── Bottom size tray ─────────────────────────────────────────────────────────

@Composable
private fun BottomSizeTray(
    label: String, layout: ButtonLayout,
    onScaleChanged: (Float) -> Unit, onResetPos: () -> Unit
) {
    val pct = (layout.scaleX * 100).roundToInt()
    val hasMoved = abs(layout.offsetX) > 1f || abs(layout.offsetY) > 1f

    Surface(color = BackgroundCard, tonalElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {

            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Tune, null, tint = GreenAccent, modifier = Modifier.size(16.dp))
                Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    color = TextPrimary, modifier = Modifier.weight(1f))
                AnimatedVisibility(hasMoved) {
                    TextButton(onClick = onResetPos,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = TextMuted)) {
                        Icon(Icons.Default.MyLocation, null, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset position", fontSize = 11.sp)
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Size", fontSize = 11.sp, color = TextSecondary, modifier = Modifier.width(28.dp))
                Text("50%", fontSize = 10.sp, color = TextMuted)
                Slider(value = layout.scaleX, onValueChange = onScaleChanged,
                    valueRange = 0.5f..2.0f, steps = 29,
                    colors = SliderDefaults.colors(thumbColor = GreenAccent,
                        activeTrackColor = GreenAccent, inactiveTrackColor = BorderColor),
                    modifier = Modifier.weight(1f))
                Text("200%", fontSize = 10.sp, color = TextMuted)
                Box(modifier = Modifier
                    .background(GreenAccent.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)) {
                    Text("${pct}%", fontSize = 11.sp, color = GreenAccent, fontWeight = FontWeight.Bold)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0.75f to "75%", 1.0f to "100%", 1.25f to "125%", 1.5f to "150%", 1.75f to "175%")
                    .forEach { (v, lbl) ->
                        val active = abs(layout.scaleX - v) < 0.01f
                        OutlinedButton(onClick = { onScaleChanged(v) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (active) GreenAccent else TextMuted,
                                containerColor = if (active) GreenAccent.copy(0.1f) else Color.Transparent),
                            border = BorderStroke(1.dp, if (active) GreenAccent else BorderColor)) {
                            Text(lbl, fontSize = 10.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
            }
        }
    }
}
