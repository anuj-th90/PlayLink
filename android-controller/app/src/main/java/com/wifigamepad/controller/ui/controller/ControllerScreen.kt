package com.wifigamepad.controller.ui.controller

import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import com.wifigamepad.controller.domain.model.ConnectionState
import com.wifigamepad.controller.ui.theme.*
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ControllerScreen(
    onDisconnected: () -> Unit,
    onBackToHome: () -> Unit,
    onNavigateCustomizer: () -> Unit,
    viewModel: ControllerViewModel = hiltViewModel()
) {
    val input       by viewModel.input.collectAsState()
    val connState   by viewModel.connectionState.collectAsState()
    val layout      by viewModel.layout.collectAsState()
    val latencyMs   by viewModel.latencyMs.collectAsState()
    val showLatency by viewModel.showLatency.collectAsState()

    var showMenu              by remember { mutableStateOf(false) }
    var showDisconnectConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(connState) {
        if (connState is ConnectionState.Disconnected || connState is ConnectionState.Error)
            onDisconnected()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDeep)
            .drawBehind { drawCircuitPattern() }
    ) {
        if (connState !is ConnectionState.Connected) {
            DisconnectedOverlay(onDisconnected); return@Box
        }

        // ── Triggers — absolute corners ───────────────────────────────────
        Box(modifier = Modifier.fillMaxSize()) {

            // LT — top-left corner
            AnalogTrigger(
                label = "LT", value = input.triggers.lt,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 0.dp, top = 0.dp)
                    .offset(layout.lt.offsetX.dp, layout.lt.offsetY.dp),
                scale = layout.lt.scaleX,
                onValueChange = viewModel::onLeftTrigger,
                onRelease = { viewModel.onLeftTrigger(0f) }
            )
            // RT — top-right corner
            AnalogTrigger(
                label = "RT", value = input.triggers.rt,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 0.dp, top = 0.dp)
                    .offset(layout.rt.offsetX.dp, layout.rt.offsetY.dp),
                scale = layout.rt.scaleX,
                onValueChange = viewModel::onRightTrigger,
                onRelease = { viewModel.onRightTrigger(0f) }
            )

            // ── Top bar ───────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 76.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // LB
                BumperButton(
                    label = "LB", pressed = input.buttons.lb,
                    modifier = Modifier.offset(layout.lb.offsetX.dp, layout.lb.offsetY.dp),
                    scale = layout.lb.scaleX,
                    onPress   = { viewModel.onButtonChanged(GamepadButton.LB, true) },
                    onRelease = { viewModel.onButtonChanged(GamepadButton.LB, false) }
                )

                // Centre: connection status + menu
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ConnectionDot(connState)
                    if (showLatency) LatencyBadge(latencyMs)
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier
                            .size(34.dp)
                            .background(SurfaceRaised, CircleShape)
                    ) {
                        Icon(Icons.Default.Menu, "Menu",
                            tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }

                // RB
                BumperButton(
                    label = "RB", pressed = input.buttons.rb,
                    modifier = Modifier.offset(layout.rb.offsetX.dp, layout.rb.offsetY.dp),
                    scale = layout.rb.scaleX,
                    onPress   = { viewModel.onButtonChanged(GamepadButton.RB, true) },
                    onRelease = { viewModel.onButtonChanged(GamepadButton.RB, false) }
                )
            }

            // ── Main body ─────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp)
                    .padding(top = 68.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left side: left stick (top) + DPad (bottom)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    VirtualJoystick(
                        size = (140 * layout.leftStick.scaleX).dp,
                        modifier = Modifier.offset(layout.leftStick.offsetX.dp, layout.leftStick.offsetY.dp),
                        onMove = viewModel::onLeftStick,
                        onRelease = viewModel::onLeftStickReleased,
                        onClick = {
                            viewModel.onButtonChanged(GamepadButton.LS, true)
                            viewModel.onButtonChanged(GamepadButton.LS, false)
                        }
                    )
                    DPad(
                        up = input.dpad.up, down = input.dpad.down,
                        left = input.dpad.left, right = input.dpad.right,
                        modifier = Modifier.offset(layout.dpad.offsetX.dp, layout.dpad.offsetY.dp),
                        buttonSize = (48 * layout.dpad.scaleX).dp,
                        onDPadChange = viewModel::onDPadChanged
                    )
                }

                // Centre cluster: Select / Guide / Start
                Column(
                    modifier = Modifier.width(90.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CenterButton("⊟", input.buttons.select,
                        size = (38 * layout.select.scaleX).dp,
                        accentColor = OrangeAccent,
                        modifier = Modifier.offset(layout.select.offsetX.dp, layout.select.offsetY.dp),
                        onPress   = { viewModel.onButtonChanged(GamepadButton.SELECT, true) },
                        onRelease = { viewModel.onButtonChanged(GamepadButton.SELECT, false) })
                    CenterButton("🎮", input.buttons.guide,
                        size = (46 * layout.guide.scaleX).dp,
                        accentColor = GreenAccent,
                        modifier = Modifier.offset(layout.guide.offsetX.dp, layout.guide.offsetY.dp),
                        onPress   = { viewModel.onButtonChanged(GamepadButton.GUIDE, true) },
                        onRelease = { viewModel.onButtonChanged(GamepadButton.GUIDE, false) })
                    CenterButton("⊞", input.buttons.start,
                        size = (38 * layout.start.scaleX).dp,
                        accentColor = OrangeAccent,
                        modifier = Modifier.offset(layout.start.offsetX.dp, layout.start.offsetY.dp),
                        onPress   = { viewModel.onButtonChanged(GamepadButton.START, true) },
                        onRelease = { viewModel.onButtonChanged(GamepadButton.START, false) })
                }

                // Right side: face buttons (top) + right stick (bottom)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    FaceButtonCluster(
                        aPressed = input.buttons.a, bPressed = input.buttons.b,
                        xPressed = input.buttons.x, yPressed = input.buttons.y,
                        onButton = viewModel::onButtonChanged,
                        btnSize  = (56 * layout.faceButtons.scaleX).dp,
                        modifier = Modifier.offset(layout.faceButtons.offsetX.dp, layout.faceButtons.offsetY.dp)
                    )
                    VirtualJoystick(
                        size = (140 * layout.rightStick.scaleX).dp,
                        modifier = Modifier.offset(layout.rightStick.offsetX.dp, layout.rightStick.offsetY.dp),
                        onMove = viewModel::onRightStick,
                        onRelease = viewModel::onRightStickReleased,
                        onClick = {
                            viewModel.onButtonChanged(GamepadButton.RS, true)
                            viewModel.onButtonChanged(GamepadButton.RS, false)
                        }
                    )
                }
            }
        }

        // ── Dialogs ───────────────────────────────────────────────────────
        if (showMenu) {
            ControllerMenuDialog(
                onDismiss    = { showMenu = false },
                onBack       = { showMenu = false; onBackToHome() },
                onCustomize  = { showMenu = false; onNavigateCustomizer() },
                onDisconnect = { showMenu = false; showDisconnectConfirm = true }
            )
        }
        if (showDisconnectConfirm) {
            DisconnectConfirmDialog(
                onConfirm = { showDisconnectConfirm = false; viewModel.disconnect() },
                onCancel  = { showDisconnectConfirm = false }
            )
        }
    }
}

// ─── Circuit board background pattern ────────────────────────────────────────

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCircuitPattern() {
    val lineColor = Color(0xFF2E2E36)
    val dotColor  = Color(0xFF353540)
    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 1f)
    val w = size.width
    val h = size.height

    // Horizontal traces
    for (i in 0..8) {
        val y = h * i / 8f
        drawLine(lineColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
    }
    // Vertical traces
    for (i in 0..12) {
        val x = w * i / 12f
        drawLine(lineColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
    }
    // Junction dots at intersections (sparse)
    for (i in 1..7 step 2) {
        for (j in 1..11 step 3) {
            drawCircle(dotColor, radius = 3f, center = Offset(w * j / 12f, h * i / 8f))
        }
    }
}

// ─── Face button diamond ──────────────────────────────────────────────────────

@Composable
private fun FaceButtonCluster(
    aPressed: Boolean, bPressed: Boolean, xPressed: Boolean, yPressed: Boolean,
    onButton: (GamepadButton, Boolean) -> Unit,
    btnSize: androidx.compose.ui.unit.Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.size(btnSize * 3), contentAlignment = Alignment.Center) {
        GamepadButtonCircle("Y", ButtonY, yPressed, Modifier.align(Alignment.TopCenter),    btnSize, { onButton(GamepadButton.Y, true) }, { onButton(GamepadButton.Y, false) })
        GamepadButtonCircle("X", ButtonX, xPressed, Modifier.align(Alignment.CenterStart),  btnSize, { onButton(GamepadButton.X, true) }, { onButton(GamepadButton.X, false) })
        GamepadButtonCircle("B", ButtonB, bPressed, Modifier.align(Alignment.CenterEnd),    btnSize, { onButton(GamepadButton.B, true) }, { onButton(GamepadButton.B, false) })
        GamepadButtonCircle("A", ButtonA, aPressed, Modifier.align(Alignment.BottomCenter), btnSize, { onButton(GamepadButton.A, true) }, { onButton(GamepadButton.A, false) })
    }
}

// ─── Menu dialog ──────────────────────────────────────────────────────────────

@Composable
private fun ControllerMenuDialog(
    onDismiss: () -> Unit, onBack: () -> Unit,
    onCustomize: () -> Unit, onDisconnect: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(colors = CardDefaults.cardColors(containerColor = BackgroundCard),
            shape = RoundedCornerShape(16.dp), modifier = Modifier.width(260.dp)) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("PlayLink", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Spacer(Modifier.height(4.dp))
                MenuBtn(Icons.Default.Tune, "Customize Layout", onCustomize)
                MenuBtn(Icons.AutoMirrored.Filled.ArrowBack, "Back to Home", onBack)
                HorizontalDivider(color = BorderColor, modifier = Modifier.padding(vertical = 4.dp))
                TextButton(onClick = onDisconnect, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(contentColor = DangerRed)) {
                    Icon(Icons.Default.WifiOff, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Disconnect", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), fontSize = 14.sp)
                }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(contentColor = TextMuted)) {
                    Text("Cancel", fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun MenuBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.textButtonColors(contentColor = TextPrimary)) {
        Icon(icon, null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), fontSize = 14.sp)
        Icon(Icons.Default.ChevronRight, null, tint = TextMuted, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun DisconnectConfirmDialog(onConfirm: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(onDismissRequest = onCancel, containerColor = BackgroundCard,
        title   = { Text("Disconnect?", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text    = { Text("This will end the connection to your PC.", color = TextSecondary, fontSize = 13.sp) },
        confirmButton = {
            Button(onClick = onConfirm, colors = ButtonDefaults.buttonColors(containerColor = DangerRed)) { Text("Disconnect") }
        },
        dismissButton = {
            TextButton(onClick = onCancel, colors = ButtonDefaults.textButtonColors(contentColor = TextSecondary)) { Text("Stay Connected") }
        }
    )
}

// ─── Helpers ──────────────────────────────────────────────────────────────────

@Composable
private fun ConnectionDot(state: ConnectionState) {
    val color = if (state is ConnectionState.Connected) GreenAccent else DangerRed
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
        Text(if (state is ConnectionState.Connected) "Connected" else "…", fontSize = 11.sp, color = color)
    }
}

/**
 * Round-trip latency to the PC, measured from the existing ping/pong
 * heartbeat (sent every few seconds — see GamepadWebSocketClient) rather than
 * per-input, so this is a coarse "is the link currently healthy" indicator,
 * not a live per-frame figure. Only shown when the user enables
 * Settings → "Show latency" (prefs.showLatency); null while no pong has
 * arrived yet for this session (right after connecting).
 */
@Composable
private fun LatencyBadge(latencyMs: Long?) {
    val color = when {
        latencyMs == null -> TextSecondary
        latencyMs <= 50L   -> GreenAccent
        latencyMs <= 120L  -> OrangeAccent
        else               -> DangerRed
    }
    Text(
        text = latencyMs?.let { "${it}ms" } ?: "—",
        fontSize = 11.sp,
        color = color,
        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
    )
}

@Composable
private fun DisconnectedOverlay(onDisconnected: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(Icons.Default.SignalWifiOff, null, tint = DangerRed, modifier = Modifier.size(64.dp))
            Text("Disconnected", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text("The connection to the PC was lost.", fontSize = 14.sp, color = TextSecondary)
            Button(onClick = onDisconnected,
                colors = ButtonDefaults.buttonColors(containerColor = GreenAccent, contentColor = Color.Black)) {
                Text("Back to Connection Screen", fontWeight = FontWeight.Bold)
            }
        }
    }
}