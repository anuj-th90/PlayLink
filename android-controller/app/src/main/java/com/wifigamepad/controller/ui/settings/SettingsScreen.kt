package com.wifigamepad.controller.ui.settings

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.wifigamepad.controller.ui.connection.playLinkTextFieldColors
import com.wifigamepad.controller.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val ui by viewModel.ui.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDeep)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back",
                    tint = TextSecondary)
            }
            Text("Settings", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        }

        // Device name
        SettingsCard(title = "Device Name") {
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

        // Dead zone
        SettingsCard(title = "Joystick Dead Zone") {
            Text(
                "Minimum stick movement before input is registered. " +
                "Increase if sticks drift when untouched.",
                fontSize = 12.sp, color = TextSecondary
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Slider(
                    value = ui.deadZone,
                    onValueChange = viewModel::onDeadZoneChanged,
                    valueRange = 0.0f..0.30f,
                    steps = 29,
                    colors = SliderDefaults.colors(
                        thumbColor = GreenAccent,
                        activeTrackColor = GreenAccent,
                        inactiveTrackColor = BorderColor
                    ),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${(ui.deadZone * 100).roundToInt()}%",
                    fontSize = 13.sp,
                    color = GreenAccent,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.width(40.dp)
                )
            }
        }

        // Sensitivity
        SettingsCard(title = "Joystick Sensitivity") {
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
                    valueRange = 0.2f..1.0f,
                    steps = 7,
                    colors = SliderDefaults.colors(
                        thumbColor = GreenAccent,
                        activeTrackColor = GreenAccent,
                        inactiveTrackColor = BorderColor
                    ),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "×${"%.1f".format(ui.sensitivity)}",
                    fontSize = 13.sp,
                    color = GreenAccent,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.width(40.dp)
                )
            }
        }

        // Save button
        Button(
            onClick = viewModel::save,
            colors = ButtonDefaults.buttonColors(containerColor = GreenAccent, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save Settings", fontWeight = FontWeight.Bold)
        }

        // Saved confirmation
        AnimatedVisibility(ui.saved) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = GreenAccent,
                    modifier = Modifier.size(16.dp))
                Text("Settings saved.", fontSize = 13.sp, color = GreenAccent)
            }
        }

        // About
        SettingsCard(title = "About") {
            listOf(
                "App" to "PlayLink v1.0.0",
                "Protocol" to "WebSocket + UDP / JSON v1",
                "Input rate" to "Up to 60 Hz",
                "WS Port" to "55556",
                "UDP Port" to "55557 (discovery)"
            ).forEach { (label, value) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label, fontSize = 12.sp, color = TextSecondary)
                    Text(value, fontSize = 12.sp, color = TextPrimary, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = BackgroundCard),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, BorderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = TextPrimary)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}
