package com.wifigamepad.controller.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.wifigamepad.controller.data.InputRate
import com.wifigamepad.controller.data.TriggerMode
import com.wifigamepad.controller.ui.Routes
import com.wifigamepad.controller.ui.connection.SectionCard
import com.wifigamepad.controller.ui.connection.playLinkTextFieldColors
import com.wifigamepad.controller.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun SettingsTab(
    navController: NavController,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val ui by viewModel.ui.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text("Settings", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextPrimary)

        // ── Device Name ───────────────────────────────────────────────────
        SectionCard(title = "Device Name") {
            Text("Shown on the PC when you connect.", fontSize = 12.sp, color = TextSecondary)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = ui.deviceName,
                onValueChange = viewModel::onDeviceNameChanged,
                label = { Text("Device name") },
                singleLine = true,
                colors = playLinkTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // ── Controller Layout ─────────────────────────────────────────────
        SectionCard(title = "Controller Layout") {
            Text(
                "Reposition and resize each button group to fit your grip.",
                fontSize = 12.sp, color = TextSecondary
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { navController.navigate(Routes.CUSTOMIZER) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = SurfaceRaised, contentColor = TextPrimary
                ),
                border = BorderStroke(1.dp, BorderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Tune, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open Layout Customizer", fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.ChevronRight, null, tint = TextMuted, modifier = Modifier.size(16.dp))
            }
        }

        // ── Joystick ──────────────────────────────────────────────────────
        SectionCard(title = "Joystick") {
            SliderRow(
                label = "Dead Zone",
                hint = "Minimum movement before input registers. Increase if sticks drift.",
                value = ui.deadZone,
                onValueChange = viewModel::onDeadZoneChanged,
                range = 0f..0.30f, steps = 29,
                display = "${(ui.deadZone * 100).roundToInt()}%"
            )
            Spacer(Modifier.height(16.dp))
            SliderRow(
                label = "Sensitivity",
                hint = "Scales stick output. 1.0 = full range.",
                value = ui.sensitivity,
                onValueChange = viewModel::onSensitivityChanged,
                range = 0.2f..1.0f, steps = 7,
                display = "×${"%.1f".format(ui.sensitivity)}"
            )
            Spacer(Modifier.height(16.dp))
            ToggleRow(
                label = "Swap Sticks (Southpaw)",
                hint = "Move left stick to right side and vice versa.",
                checked = ui.swapSticks,
                onCheckedChange = viewModel::onSwapSticksChanged
            )
            Spacer(Modifier.height(8.dp))
            ToggleRow(
                label = "Invert Left Stick Y",
                hint = "Flip up/down on the left stick.",
                checked = ui.invertLeftY,
                onCheckedChange = viewModel::onInvertLeftYChanged
            )
            Spacer(Modifier.height(8.dp))
            ToggleRow(
                label = "Invert Right Stick Y",
                hint = "Flip up/down on the right stick.",
                checked = ui.invertRightY,
                onCheckedChange = viewModel::onInvertRightYChanged
            )
        }

        // ── Triggers ──────────────────────────────────────────────────────
        SectionCard(title = "Triggers") {
            Text("Trigger Input Mode", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                "Analog: full pressure range. Digital: on/off like a button.",
                fontSize = 12.sp, color = TextSecondary
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TriggerMode.entries.forEach { mode ->
                    val selected = ui.triggerMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.onTriggerModeChanged(mode) },
                        label = { Text(mode.label, fontSize = 13.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GreenAccent.copy(alpha = 0.18f),
                            selectedLabelColor     = GreenAccent,
                            containerColor         = SurfaceRaised,
                            labelColor             = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true, selected = selected,
                            selectedBorderColor = GreenAccent,
                            borderColor = BorderColor
                        )
                    )
                }
            }
        }

        // ── Input Rate ────────────────────────────────────────────────────
        SectionCard(title = "Input Rate") {
            Text(
                "How often gamepad state is sent to the PC per second. " +
                "Higher rates are smoother but use more bandwidth.",
                fontSize = 12.sp, color = TextSecondary
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                InputRate.entries.forEach { rate ->
                    val selected = ui.inputRate == rate
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.onInputRateChanged(rate) },
                        label = { Text(rate.label, fontSize = 12.sp) },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GreenAccent.copy(alpha = 0.18f),
                            selectedLabelColor     = GreenAccent,
                            containerColor         = SurfaceRaised,
                            labelColor             = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true, selected = selected,
                            selectedBorderColor = GreenAccent,
                            borderColor = BorderColor
                        )
                    )
                }
            }
        }

        // ── Feedback & Display ────────────────────────────────────────────
        SectionCard(title = "Feedback & Display") {
            ToggleRow(
                label = "Vibration / Haptics",
                hint = "Vibrate on button press (requires device support).",
                checked = ui.vibration,
                onCheckedChange = viewModel::onVibrationChanged,
                icon = Icons.Default.Vibration
            )
            Spacer(Modifier.height(8.dp))
            ToggleRow(
                label = "Keep Screen On",
                hint = "Prevent screen from sleeping while the controller is active.",
                checked = ui.keepScreenOn,
                onCheckedChange = viewModel::onKeepScreenOnChanged,
                icon = Icons.Default.BrightnessMedium
            )
            Spacer(Modifier.height(8.dp))
            ToggleRow(
                label = "Show Latency HUD",
                hint = "Display live round-trip latency on the controller screen.",
                checked = ui.showLatency,
                onCheckedChange = viewModel::onShowLatencyChanged,
                icon = Icons.Default.Speed
            )
        }

        // ── Save ──────────────────────────────────────────────────────────
        Button(
            onClick = viewModel::save,
            colors = ButtonDefaults.buttonColors(
                containerColor = GreenAccent, contentColor = Color.Black
            ),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save Settings", fontWeight = FontWeight.Bold) }

        AnimatedVisibility(ui.saved) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Check, null, tint = GreenAccent, modifier = Modifier.size(16.dp))
                Text("Settings saved.", fontSize = 13.sp, color = GreenAccent)
            }
        }

        // ── About ─────────────────────────────────────────────────────────
        SectionCard(title = "About") {
            listOf(
                "App"        to "PlayLink v1.0.0",
                "Protocol"   to "WebSocket + UDP / JSON v1",
                "Input rate" to "${ui.inputRate.hz} Hz (active)",
                "WS Port"    to "55556",
                "UDP Port"   to "55557 (discovery)"
            ).forEach { (label, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label, fontSize = 12.sp, color = TextSecondary)
                    Text(value, fontSize = 12.sp, color = TextPrimary, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

// ─── Shared row components ────────────────────────────────────────────────────

@Composable
private fun SliderRow(
    label: String, hint: String,
    value: Float, onValueChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>, steps: Int,
    display: String
) {
    Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
    Text(hint, fontSize = 11.sp, color = TextSecondary)
    Spacer(Modifier.height(6.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Slider(
            value = value, onValueChange = onValueChange,
            valueRange = range, steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = GreenAccent,
                activeTrackColor = GreenAccent,
                inactiveTrackColor = BorderColor
            ),
            modifier = Modifier.weight(1f)
        )
        Text(
            display, fontSize = 13.sp, color = GreenAccent,
            fontWeight = FontWeight.Medium, modifier = Modifier.width(44.dp)
        )
    }
}

@Composable
private fun ToggleRow(
    label: String, hint: String,
    checked: Boolean, onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (checked) GreenAccent else TextMuted,
                modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
            Text(hint, fontSize = 11.sp, color = TextSecondary)
        }
        Switch(
            checked = checked, onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = GreenAccent,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SurfaceRaised,
                uncheckedBorderColor = BorderColor
            )
        )
    }
}