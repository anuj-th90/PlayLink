package com.wifigamepad.controller.ui.connection

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wifigamepad.controller.data.PreferencesRepository
import com.wifigamepad.controller.domain.model.ConnectionState
import com.wifigamepad.controller.domain.model.DiscoveredHost
import com.wifigamepad.controller.network.GamepadWebSocketClient
import com.wifigamepad.controller.network.UdpDiscoveryService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConnectionUiState(
    val discoveredHosts: List<DiscoveredHost> = emptyList(),
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val manualIp: String = "",
    val manualPort: String = "55556",
    val pin: String = "",
    val deviceName: String = "",
    val showQrScanner: Boolean = false,
    val showManualEntry: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class ConnectionViewModel @Inject constructor(
    private val discovery: UdpDiscoveryService,
    private val wsClient: GamepadWebSocketClient,
    private val prefs: PreferencesRepository
) : ViewModel() {

    private val _ui = MutableStateFlow(ConnectionUiState())
    val ui: StateFlow<ConnectionUiState> = _ui.asStateFlow()

    val isConnected: Boolean
        get() = _ui.value.connectionState is ConnectionState.Connected

    init {
        wsClient.setScope(viewModelScope)

        // Load saved prefs
        viewModelScope.launch {
            combine(
                prefs.deviceName,
                prefs.lastIp,
                prefs.lastPort
            ) { name, ip, port -> Triple(name, ip, port) }.collect { (name, ip, port) ->
                _ui.update { it.copy(deviceName = name, manualIp = ip, manualPort = port) }
            }
        }

        // Mirror discovered hosts
        viewModelScope.launch {
            discovery.hosts.collect { hosts ->
                _ui.update { it.copy(discoveredHosts = hosts) }
            }
        }

        // Mirror connection state
        viewModelScope.launch {
            wsClient.connectionState.collect { state ->
                _ui.update { it.copy(connectionState = state) }
                if (state is ConnectionState.Error) {
                    _ui.update { it.copy(errorMessage = state.message) }
                }
            }
        }

        // Start UDP discovery
        viewModelScope.launch { discovery.listen() }
    }

    fun onManualIpChanged(ip: String) = _ui.update { it.copy(manualIp = ip, errorMessage = null) }
    fun onManualPortChanged(port: String) = _ui.update { it.copy(manualPort = port) }
    fun onPinChanged(pin: String) = _ui.update { it.copy(pin = pin) }
    fun onDeviceNameChanged(name: String) = _ui.update { it.copy(deviceName = name) }
    fun toggleManualEntry() = _ui.update { it.copy(showManualEntry = !it.showManualEntry) }
    fun toggleQrScanner() = _ui.update { it.copy(showQrScanner = !it.showQrScanner) }
    fun dismissError() = _ui.update { it.copy(errorMessage = null) }

    fun connectToHost(host: DiscoveredHost) {
        val state = _ui.value
        val pin = state.pin.trim()
        if (pin.length != 4) {
            _ui.update { it.copy(errorMessage = "Enter the 4-digit PIN shown on the PC") }
            return
        }
        viewModelScope.launch {
            prefs.saveLastHost(host.ip, host.port)
            prefs.saveDeviceName(state.deviceName)
        }
        wsClient.connect(host, pin, state.deviceName)
    }

    fun connectManually() {
        val state = _ui.value
        val ip = state.manualIp.trim()
        val port = state.manualPort.trim().toIntOrNull() ?: 55556
        val pin = state.pin.trim()

        if (ip.isEmpty()) {
            _ui.update { it.copy(errorMessage = "Enter a valid IP address") }
            return
        }
        if (pin.length != 4) {
            _ui.update { it.copy(errorMessage = "Enter the 4-digit PIN shown on the PC") }
            return
        }

        val host = DiscoveredHost(name = "Manual ($ip)", ip = ip, port = port)
        viewModelScope.launch { prefs.saveLastHost(ip, port) }
        wsClient.connect(host, pin, state.deviceName)
    }

    /** Handle wfgp://IP:PORT?pin=XXXX deep link from QR scan */
    fun handleDeepLink(uri: Uri) {
        val ip   = uri.host ?: return
        val port = uri.port.takeIf { it > 0 } ?: 55556
        val pin  = uri.getQueryParameter("pin") ?: return

        _ui.update { it.copy(pin = pin, manualIp = ip, manualPort = port.toString(), showQrScanner = false) }

        val host = DiscoveredHost(name = "QR Host ($ip)", ip = ip, port = port)
        wsClient.connect(host, pin, _ui.value.deviceName)
    }

    /** Called from QR scanner when a wfgp:// URI is decoded */
    fun onQrScanned(rawValue: String) {
        val uri = runCatching { Uri.parse(rawValue) }.getOrNull() ?: return
        if (uri.scheme != "wfgp") return
        handleDeepLink(uri)
    }

    fun disconnect() = wsClient.disconnect()

    override fun onCleared() {
        super.onCleared()
        discovery.clearHosts()
    }
}
