package com.wifigamepad.controller.ui.controller

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SignalWifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.wifigamepad.controller.domain.model.ConnectionState
import com.wifigamepad.controller.ui.theme.*

@Composable
fun ControllerScreen(
    onDisconnected: () -> Unit,
    viewModel: ControllerViewModel = hiltViewModel()
) {
    val input by viewModel.input.collectAsState()
    val connState by viewModel.connectionState.collectAsState()

    // Navigate back when disconnected
    LaunchedEffect(connState) {
        if (connState is ConnectionState.Disconnected || connState is ConnectionState.Error) {
            onDisconnected()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(BackgroundPanel, BackgroundDeep),
                    radius = 1200f
                )
            )
    ) {
        // ─── Disconnected overlay ─────────────────────────────────────────
        if (connState !is ConnectionState.Connected) {
            DisconnectedOverlay(onDisconnected = onDisconnected)
            return@Box
        }

        // ─── Main controller layout ───────────────────────────────────────
        // Top row: LT | LB | [connection dot] | RB | RT
        // Middle row: [Left stick + DPad] | [center buttons] | [face buttons + Right stick]

        Column(modifier = Modifier.fillMaxSize()) {

            // ── Top bar: triggers and bumpers ─────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left side: LT + LB
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom) {
                    AnalogTrigger(
                        label = "LT",
                        value = input.triggers.lt,
                        onValueChange = viewModel::onLeftTrigger,
                        onRelease = { viewModel.onLeftTrigger(0f) }
                    )
                    BumperButton(
                        label = "LB",
                        pressed = input.buttons.lb,
                        onPress = { viewModel.onButtonChanged(GamepadButton.LB, true) },
                        onRelease = { viewModel.onButtonChanged(GamepadButton.LB, false) }
                    )
                }

                // Connection indicator
                ConnectionDot(connState)

                // Right side: RB + RT
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom) {
                    BumperButton(
                        label = "RB",
                        pressed = input.buttons.rb,
                        onPress = { viewModel.onButtonChanged(GamepadButton.RB, true) },
                        onRelease = { viewModel.onButtonChanged(GamepadButton.RB, false) }
                    )
                    AnalogTrigger(
                        label = "RT",
                        value = input.triggers.rt,
                        onValueChange = viewModel::onRightTrigger,
                        onRelease = { viewModel.onRightTrigger(0f) }
                    )
                }
            }

            // ── Main controller body ──────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // ── Left side: Left stick + D-pad ─────────────────────────
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    VirtualJoystick(
                        size = 130.dp,
                        onMove = { x, y -> viewModel.onLeftStick(x, y) },
                        onRelease = viewModel::onLeftStickReleased,
                        onClick = { viewModel.onButtonChanged(GamepadButton.LS, true)
                                    viewModel.onButtonChanged(GamepadButton.LS, false) }
                    )
                    DPad(
                        up = input.dpad.up,
                        down = input.dpad.down,
                        left = input.dpad.left,
                        right = input.dpad.right,
                        onDPadChange = viewModel::onDPadChanged
                    )
                }

                // ── Center: Select / Guide / Start ────────────────────────
                Column(
                    modifier = Modifier.width(100.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CenterButton(
                        label = "⊟",
                        pressed = input.buttons.select,
                        onPress = { viewModel.onButtonChanged(GamepadButton.SELECT, true) },
                        onRelease = { viewModel.onButtonChanged(GamepadButton.SELECT, false) }
                    )
                    // PlayLink / Guide button
                    CenterButton(
                        label = "🎮",
                        pressed = input.buttons.guide,
                        size = 44.dp,
                        accentColor = GreenAccent,
                        onPress = { viewModel.onButtonChanged(GamepadButton.GUIDE, true) },
                        onRelease = { viewModel.onButtonChanged(GamepadButton.GUIDE, false) }
                    )
                    CenterButton(
                        label = "⊞",
                        pressed = input.buttons.start,
                        onPress = { viewModel.onButtonChanged(GamepadButton.START, true) },
                        onRelease = { viewModel.onButtonChanged(GamepadButton.START, false) }
                    )
                }

                // ── Right side: Face buttons + Right stick ────────────────
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Face buttons in Xbox diamond arrangement
                    FaceButtonCluster(
                        aPressed = input.buttons.a,
                        bPressed = input.buttons.b,
                        xPressed = input.buttons.x,
                        yPressed = input.buttons.y,
                        onButton = { btn, pressed -> viewModel.onButtonChanged(btn, pressed) }
                    )
                    VirtualJoystick(
                        size = 130.dp,
                        onMove = { x, y -> viewModel.onRightStick(x, y) },
                        onRelease = viewModel::onRightStickReleased,
                        onClick = { viewModel.onButtonChanged(GamepadButton.RS, true)
                                    viewModel.onButtonChanged(GamepadButton.RS, false) }
                    )
                }
            }
        }
    }
}

// ─── Face button diamond ──────────────────────────────────────────────────────

@Composable
private fun FaceButtonCluster(
    aPressed: Boolean,
    bPressed: Boolean,
    xPressed: Boolean,
    yPressed: Boolean,
    onButton: (GamepadButton, Boolean) -> Unit
) {
    val btnSize = 54.dp
    val spacing = 4.dp

    Box(
        modifier = Modifier.size(btnSize * 3 + spacing * 2),
        contentAlignment = Alignment.Center
    ) {
        // Y – top
        GamepadButtonCircle(
            label = "Y", accentColor = ButtonY, pressed = yPressed, size = btnSize,
            modifier = Modifier.align(Alignment.TopCenter),
            onPress = { onButton(GamepadButton.Y, true) },
            onRelease = { onButton(GamepadButton.Y, false) }
        )
        // X – left
        GamepadButtonCircle(
            label = "X", accentColor = ButtonX, pressed = xPressed, size = btnSize,
            modifier = Modifier.align(Alignment.CenterStart),
            onPress = { onButton(GamepadButton.X, true) },
            onRelease = { onButton(GamepadButton.X, false) }
        )
        // B – right
        GamepadButtonCircle(
            label = "B", accentColor = ButtonB, pressed = bPressed, size = btnSize,
            modifier = Modifier.align(Alignment.CenterEnd),
            onPress = { onButton(GamepadButton.B, true) },
            onRelease = { onButton(GamepadButton.B, false) }
        )
        // A – bottom
        GamepadButtonCircle(
            label = "A", accentColor = ButtonA, pressed = aPressed, size = btnSize,
            modifier = Modifier.align(Alignment.BottomCenter),
            onPress = { onButton(GamepadButton.A, true) },
            onRelease = { onButton(GamepadButton.A, false) }
        )
    }
}

// ─── Helpers ──────────────────────────────────────────────────────────────────

@Composable
private fun ConnectionDot(state: ConnectionState) {
    val color = when (state) {
        is ConnectionState.Connected -> GreenAccent
        else -> DangerRed
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, shape = androidx.compose.foundation.shape.CircleShape)
        )
        Text(
            text = if (state is ConnectionState.Connected) "Connected" else "…",
            fontSize = 11.sp,
            color = color
        )
    }
}

@Composable
private fun DisconnectedOverlay(onDisconnected: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.SignalWifiOff,
                contentDescription = null,
                tint = DangerRed,
                modifier = Modifier.size(64.dp)
            )
            Text("Disconnected", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text("The connection to the PC was lost.", fontSize = 14.sp, color = TextSecondary)
            Button(
                onClick = onDisconnected,
                colors = ButtonDefaults.buttonColors(containerColor = GreenAccent, contentColor = Color.Black)
            ) {
                Text("Back to Connection Screen", fontWeight = FontWeight.Bold)
            }
        }
    }
}
