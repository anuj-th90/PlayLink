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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.wifigamepad.controller.ui.Routes
import com.wifigamepad.controller.ui.connection.SectionCard
import com.wifigamepad.controller.ui.connection.playLinkTextFieldColors
import com.wifigamepad.controller.ui.theme.*
import kotlin.math.roundToInt

// ─── SettingsTab ──────────────────────────────────────────────────────────────
// Content for the "Settings" bottom-nav tab in HomeScreen.
// Contains: Device Name, Joystick tuning, Layout Customizer shortcut, About.
// The Layout Customizer button navigates to the CUSTOMIZER route (landscape).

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
        // Title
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

        // ── Joystick Dead Zone ────────────────────────────────────────────
        SectionCard(title = "Joystick Dead Zone") {
            Text(
                "Minimum stick movement before input registers. " +
                "Increase if sticks drift when untouched.",
                fontSize = 12.sp, color = TextSecondary
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Slider(
                    value = ui.deadZone,
                    onValueChange = viewModel::onDeadZoneChanged,
                    valueRange = 0.0f..0.30f, steps = 29,
                    colors = SliderDefaults.colors(thumbColor = GreenAccent,
                        activeTrackColor = GreenAccent, inactiveTrackColor = BorderColor),
                    modifier = Modifier.weight(1f)
                )
                Text("${(ui.deadZone * 100).roundToInt()}%",
                    fontSize = 13.sp, color = GreenAccent, fontWeight = FontWeight.Medium,
                    modifier = Modifier.width(40.dp))
            }
        }

        // ── Sensitivity ───────────────────────────────────────────────────
        SectionCard(title = "Joystick Sensitivity") {
            Text(
                "Scales stick output. 1.0 = full range. " +
                "Lower values reduce maximum deflection.",
                fontSize = 12.sp, color = TextSecondary
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Slider(
                    value = ui.sensitivity,
                    onValueChange = viewModel::onSensitivityChanged,
                    valueRange = 0.2f..1.0f, steps = 7,
                    colors = SliderDefaults.colors(thumbColor = GreenAccent,
                        activeTrackColor = GreenAccent, inactiveTrackColor = BorderColor),
                    modifier = Modifier.weight(1f)
                )
                Text("×${"%.1f".format(ui.sensitivity)}",
                    fontSize = 13.sp, color = GreenAccent, fontWeight = FontWeight.Medium,
                    modifier = Modifier.width(40.dp))
            }
        }

        // ── Save ──────────────────────────────────────────────────────────
        Button(
            onClick = viewModel::save,
            colors = ButtonDefaults.buttonColors(containerColor = GreenAccent, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save Settings", fontWeight = FontWeight.Bold) }

        AnimatedVisibility(ui.saved) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Check, null, tint = GreenAccent, modifier = Modifier.size(16.dp))
                Text("Settings saved.", fontSize = 13.sp, color = GreenAccent)
            }
        }

        // ── Customize Layout (opens the landscape customizer) ─────────────
        SectionCard(title = "Controller Layout") {
            Text(
                "Reposition and resize each button group. " +
                "Changes apply immediately — you can customize before or during a session.",
                fontSize = 12.sp, color = TextSecondary
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { navController.navigate(Routes.CUSTOMIZER) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = SurfaceRaised,
                    contentColor   = TextPrimary
                ),
                border = BorderStroke(1.dp, BorderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Tune, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open Layout Customizer", fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.ChevronRight, null, tint = TextMuted,
                    modifier = Modifier.size(16.dp))
            }
        }

        // ── About ─────────────────────────────────────────────────────────
        SectionCard(title = "About") {
            listOf(
                "App"       to "PlayLink v1.0.0",
                "Protocol"  to "WebSocket + UDP / JSON v1",
                "Input rate" to "Up to 60 Hz",
                "WS Port"   to "55556",
                "UDP Port"  to "55557 (discovery)"
            ).forEach { (label, value) ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, fontSize = 12.sp, color = TextSecondary)
                    Text(value, fontSize = 12.sp, color = TextPrimary, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}