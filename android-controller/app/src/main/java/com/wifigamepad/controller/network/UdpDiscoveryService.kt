package com.wifigamepad.controller.network

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import com.wifigamepad.controller.domain.model.DiscoveredHost
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UdpDiscoveryService @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
        private const val TAG = "UdpDiscovery"
        private const val DISCOVERY_PORT = 55557
        private const val TIMEOUT_MS = 10_000L
        private const val BUFFER_SIZE = 1024
    }

    private val _hosts = MutableStateFlow<List<DiscoveredHost>>(emptyList())
    val hosts: StateFlow<List<DiscoveredHost>> = _hosts.asStateFlow()

    /**
     * Listens for UDP beacons from PC hosts. Call this in a coroutine scope;
     * cancel the scope to stop listening.
     *
     * Acquires a MulticastLock so the Wi-Fi chip passes broadcast/multicast
     * packets up to the app (filtered out by default on Android).
     */
    suspend fun listen() = withContext(Dispatchers.IO) {
        val wifiManager = context.applicationContext
            .getSystemService(Context.WIFI_SERVICE) as WifiManager
        val multicastLock = wifiManager.createMulticastLock("playlink_discovery").apply {
            setReferenceCounted(false)
            acquire()
        }

        val socket = DatagramSocket(null).apply {
            reuseAddress = true
            broadcast = true          // receive subnet-directed broadcasts
            bind(InetSocketAddress(DISCOVERY_PORT))
            soTimeout = 2000
        }

        Log.i(TAG, "Listening for beacons on port $DISCOVERY_PORT")
        val buffer = ByteArray(BUFFER_SIZE)
        val packet = DatagramPacket(buffer, buffer.size)

        try {
            while (isActive) {
                try {
                    socket.receive(packet)
                    val json = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    processBeacon(json)
                } catch (_: java.net.SocketTimeoutException) {
                    pruneExpiredHosts()
                } catch (e: Exception) {
                    Log.w(TAG, "Receive error: ${e.message}")
                }
            }
        } finally {
            socket.close()
            multicastLock.release()
            Log.i(TAG, "UDP listener stopped")
        }
    }

    private fun processBeacon(json: String) {
        val beacon = runCatching {
            ProtocolJson.decodeFromString(DiscoveryBeacon.serializer(), json)
        }.getOrNull() ?: return

        if (beacon.type != "beacon") return

        val host = DiscoveredHost(
            name = beacon.name,
            ip = beacon.ip,
            port = beacon.port
        )

        _hosts.update { current ->
            val updated = current.toMutableList()
            val existing = updated.indexOfFirst { it.ip == host.ip }
            if (existing >= 0) {
                updated[existing] = host
            } else {
                updated.add(host)
                Log.i(TAG, "Discovered new host: ${host.name} at ${host.ip}:${host.port}")
            }
            updated
        }
    }

    private fun pruneExpiredHosts() {
        val now = System.currentTimeMillis()
        _hosts.update { current ->
            current.filter { now - it.lastSeenMs < TIMEOUT_MS }
        }
    }

    fun clearHosts() = _hosts.update { emptyList() }
}