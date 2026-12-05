package com.wifigamepad.controller.ui.connection

import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.wifigamepad.controller.domain.model.ConnectionState
import com.wifigamepad.controller.domain.model.DiscoveredHost
import com.wifigamepad.controller.ui.theme.*

@OptIn(ExperimentalPermissionsApi::class, androidx.camera.core.ExperimentalGetImage::class)
@Composable
fun ConnectionScreen(
    deepLinkUri: Uri?,
    onConnected: () -> Unit,
    viewModel: ConnectionViewModel = hiltViewModel()
) {
    val ui by viewModel.ui.collectAsState()
    val cameraPermission = rememberPermissionState(android.Manifest.permission.CAMERA)

    // Handle incoming deep link
    LaunchedEffect(deepLinkUri) {
        deepLinkUri?.let { viewModel.handleDeepLink(it) }
    }

    // Navigate when connected
    LaunchedEffect(ui.connectionState) {
        if (ui.connectionState is ConnectionState.Connected) onConnected()
    }

    if (ui.showQrScanner) {
        if (cameraPermission.status.isGranted) {
            QrScannerView(
                onScanned = viewModel::onQrScanned,
                onDismiss = viewModel::toggleQrScanner
            )
        } else {
            LaunchedEffect(Unit) { cameraPermission.launchPermissionRequest() }
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDeep)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // ─── Header ──────────────────────────────────────────────────────
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()) {
                Text("🎮", fontSize = 48.sp)
                Spacer(Modifier.height(8.dp))
                Text(
                    "PlayLink",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = GreenAccent
                )
                Text(
                    "Connect to your PC",
                    fontSize = 14.sp,
                    color = TextSecondary
                )
            }

            // ─── Connection status banner ─────────────────────────────────
            AnimatedVisibility(ui.connectionState !is ConnectionState.Disconnected) {
                StatusBanner(ui.connectionState)
            }

            // ─── Error ───────────────────────────────────────────────────
            ui.errorMessage?.let { err ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = DangerRed.copy(alpha = 0.15f)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = DangerRed)
                        Text(err, color = DangerRed, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = viewModel::dismissError) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = DangerRed)
                        }
                    }
                }
            }

            // ─── PIN input (always visible) ───────────────────────────────
            SectionCard(title = "Pairing PIN") {
                Text(
                    "Enter the 4-digit PIN shown on the PC host app.",
                    fontSize = 12.sp, color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = ui.pin,
                    onValueChange = { if (it.length <= 4) viewModel.onPinChanged(it) },
                    label = { Text("PIN") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = playLinkTextFieldColors(),
                    textStyle = LocalTextStyle.current.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 24.sp,
                        letterSpacing = 8.sp,
                        color = GreenAccent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // ─── Discovered hosts ────────────────────────────────────────
            SectionCard(title = "Discovered PCs") {
                if (ui.discoveredHosts.isEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = GreenAccent
                        )
                        Text("Scanning local network…", fontSize = 13.sp, color = TextSecondary)
                    }
                } else {
                    ui.discoveredHosts.forEach { host ->
                        HostRow(
                            host = host,
                            onClick = { viewModel.connectToHost(host) },
                            enabled = ui.connectionState is ConnectionState.Disconnected
                                   || ui.connectionState is ConnectionState.Error
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }

            // ─── Action buttons ───────────────────────────────────────────
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = viewModel::toggleQrScanner,
                    colors = OutlinedButtonDefaults.outlinedButtonColors(contentColor = GreenAccent),
                    border = BorderStroke(1.dp, GreenAccent),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Scan QR")
                }
                OutlinedButton(
                    onClick = viewModel::toggleManualEntry,
                    colors = OutlinedButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                    border = BorderStroke(1.dp, BorderColor),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Manual IP")
                }
            }

            // ─── Manual IP entry ─────────────────────────────────────────
            AnimatedVisibility(ui.showManualEntry) {
                SectionCard(title = "Manual Connection") {
                    OutlinedTextField(
                        value = ui.manualIp,
                        onValueChange = viewModel::onManualIpChanged,
                        label = { Text("IP Address") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        colors = playLinkTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = ui.manualPort,
                        onValueChange = viewModel::onManualPortChanged,
                        label = { Text("Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = playLinkTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = viewModel::connectManually,
                        colors = ButtonDefaults.buttonColors(containerColor = GreenAccent, contentColor = Color.Black),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Connect", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // ─── Device name ─────────────────────────────────────────────
            SectionCard(title = "Device Name") {
                OutlinedTextField(
                    value = ui.deviceName,
                    onValueChange = viewModel::onDeviceNameChanged,
                    label = { Text("Your device name") },
                    singleLine = true,
                    colors = playLinkTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

// ─── Composable helpers ───────────────────────────────────────────────────────

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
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

@Composable
private fun HostRow(host: DiscoveredHost, onClick: () -> Unit, enabled: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceRaised)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Default.Computer, contentDescription = null, tint = GreenAccent)
        Column(modifier = Modifier.weight(1f)) {
            Text(host.name, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = TextPrimary)
            Text("${host.ip}:${host.port}", fontSize = 12.sp, color = TextSecondary,
                fontFamily = FontFamily.Monospace)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextMuted)
    }
}

@Composable
private fun StatusBanner(state: ConnectionState) {
    val (text, color) = when (state) {
        is ConnectionState.Connecting      -> "Connecting to ${state.host.ip}…" to TextSecondary
        is ConnectionState.PairingPending  -> "Verifying PIN…"                 to GreenAccent
        is ConnectionState.Connected       -> "Connected ✓"                    to GreenAccent
        is ConnectionState.Error           -> state.message                    to DangerRed
        ConnectionState.Disconnected       -> ""                               to TextMuted
    }
    if (text.isEmpty()) return
    Card(
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.12f)),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state is ConnectionState.Connecting || state is ConnectionState.PairingPending) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp, color = color)
            }
            Text(text, color = color, fontSize = 13.sp)
        }
    }
}

@Composable
fun playLinkTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = GreenAccent,
    unfocusedBorderColor = BorderColor,
    focusedLabelColor = GreenAccent,
    unfocusedLabelColor = TextMuted,
    cursorColor = GreenAccent,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
)
