package dev.noelnovo.plusboard.state

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import dev.noelnovo.plusboard.history.HistoryEntry
import dev.noelnovo.plusboard.history.HistoryManager
import dev.noelnovo.plusboard.logs.Log
import dev.noelnovo.plusboard.settings.Prefs
import dev.noelnovo.plusboard.sync.SyncService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DiscoveredDevice(
    val name: String,
    val host: String,
    val port: Int,
    val source: String,
    val tls: Boolean = false,
)

/** A nearby Wi-Fi Direct peer, before an IP endpoint exists. */
data class WifiDirectPeer(
    val name: String,
    val address: String,
    val status: Int,
    val isGroupOwner: Boolean,
)

/** App-wide state shared between the UI, service and tile. */
object AppState {

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val _starting = MutableStateFlow(false)
    val starting: StateFlow<Boolean> = _starting.asStateFlow()

    private val _stopping = MutableStateFlow(false)
    val stopping: StateFlow<Boolean> = _stopping.asStateFlow()

    private val _appMode = MutableStateFlow(Prefs.APP_MODE_CLIENT)
    val appMode: StateFlow<String> = _appMode.asStateFlow()

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _status = MutableStateFlow("Stopped")
    val status: StateFlow<String> = _status.asStateFlow()

    private val _serverName = MutableStateFlow<String?>(null)
    val serverName: StateFlow<String?> = _serverName.asStateFlow()

    private val _connectedIp = MutableStateFlow<String?>(null)
    val connectedIp: StateFlow<String?> = _connectedIp.asStateFlow()

    private val _transport = MutableStateFlow<String?>(null)
    val transport: StateFlow<String?> = _transport.asStateFlow()

    private val _serverClientCount = MutableStateFlow(0)
    val serverClientCount: StateFlow<Int> = _serverClientCount.asStateFlow()

    private val _history = MutableStateFlow<List<HistoryEntry>>(emptyList())
    val history: StateFlow<List<HistoryEntry>> = _history.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _discovered = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val discovered: StateFlow<List<DiscoveredDevice>> = _discovered.asStateFlow()

    private val _wifiDirectPeers = MutableStateFlow<List<WifiDirectPeer>>(emptyList())
    val wifiDirectPeers: StateFlow<List<WifiDirectPeer>> = _wifiDirectPeers.asStateFlow()

    /** True while Wi-Fi Direct mode is hosting and waiting for a peer. */
    private val _wifiDirectWaiting = MutableStateFlow(false)
    val wifiDirectWaiting: StateFlow<Boolean> = _wifiDirectWaiting.asStateFlow()

    /** Name of the peer currently being joined, for immediate UI feedback. */
    private val _wifiDirectConnectingPeer = MutableStateFlow<String?>(null)
    val wifiDirectConnectingPeer: StateFlow<String?> = _wifiDirectConnectingPeer.asStateFlow()

    /** Peer waiting for the user to choose a client certificate. */
    private val _pendingCertPeer = MutableStateFlow<WifiDirectPeer?>(null)
    val pendingCertPeer: StateFlow<WifiDirectPeer?> = _pendingCertPeer.asStateFlow()

    @Volatile
    var service: SyncService? = null
        private set

    /** True while the main activity is resumed. When foreground, ClipboardPusher
     * handles clipboard capture, so the accessibility service skips pushing to
     * avoid duplicate sends. */
    @Volatile
    var appInForeground = false

    /**
     * True when there is at least one peer to send clipboard content to.
     * In client mode this means the WebSocket connection is up.
     * In server mode this means at least one client is connected — the server
     * being "running" is not enough, as nobody would receive the content yet.
     * In Wi-Fi Direct mode this phone can be either of them.
     */
    val hasActivePeers: Boolean
        get() = hasPeers(_appMode.value, _connected.value, _serverClientCount.value)

    fun hasPeers(mode: String, connected: Boolean, clients: Int): Boolean = when (mode) {
        Prefs.APP_MODE_SERVER -> connected && clients > 0
        Prefs.APP_MODE_WIFI_DIRECT -> connected || clients > 0
        else -> connected
    }

    private val _accessibilityConnected = MutableStateFlow(false)

    /** True while the accessibility service reports itself connected. This can
     * differ from the system setting (an app update silently drops the binding),
     * so the UI can warn when capture is expected but not actually running. */
    val accessibilityConnected: StateFlow<Boolean> = _accessibilityConnected.asStateFlow()

    fun onAccessibilityConnected() {
        _accessibilityConnected.value = true
    }

    fun onAccessibilityDisconnected() {
        _accessibilityConnected.value = false
    }

    fun startSync(ctx: Context) {
        if (_starting.value || _running.value || _stopping.value) return
        _starting.value = true
        _running.value = true
        _status.value = "Starting..."
        _lastError.value = null
        Log.i("AppState", "startSync")
        ctx.startForegroundService(Intent(ctx, SyncService::class.java))
    }

    fun stopSync(ctx: Context) {
        if (!_running.value && !_starting.value) return
        _stopping.value = true
        _starting.value = false
        _running.value = false
        _status.value = "Stopping..."
        _connected.value = false
        _serverName.value = null
        _connectedIp.value = null
        _transport.value = null
        _serverClientCount.value = 0
        _wifiDirectWaiting.value = false
        _wifiDirectConnectingPeer.value = null
        _pendingCertPeer.value = null
        _wifiDirectPeers.value = emptyList()
        Log.i("AppState", "stopSync")
        ctx.stopService(Intent(ctx, SyncService::class.java))
    }

    /**
     * Stop the service and start it again once the old instance has actually
     * finished. Calling stopSync() and startSync() back-to-back is a no-op
     * because startSync refuses to run while the stop is in flight.
     */
    fun restartSync(ctx: Context) {
        if (!_running.value && !_starting.value) {
            startSync(ctx)
            return
        }
        stopSync(ctx)
        val handler = Handler(Looper.getMainLooper())
        val startWhenStopped = object : Runnable {
            override fun run() {
                if (_stopping.value) {
                    handler.postDelayed(this, 200)
                } else {
                    startSync(ctx)
                }
            }
        }
        handler.postDelayed(startWhenStopped, 200)
    }

    fun setAppMode(mode: String) {
        _appMode.value = mode
    }

    fun onServiceStarted(s: SyncService) {
        service = s
        _starting.value = false
        _running.value = true
        Log.i("AppState", "service started")
    }

    fun onServiceStopped() {
        service = null
        _starting.value = false
        _stopping.value = false
        _running.value = false
        _connected.value = false
        _serverName.value = null
        _connectedIp.value = null
        _transport.value = null
        _serverClientCount.value = 0
        _wifiDirectWaiting.value = false
        _wifiDirectConnectingPeer.value = null
        _pendingCertPeer.value = null
        _wifiDirectPeers.value = emptyList()
        _status.value = "Stopped"
        Log.i("AppState", "service stopped")
    }

    fun onConnecting() {
        _connected.value = false
        _status.value = "Connecting..."
        Log.i("AppState", "connecting")
    }

    fun onSearching() {
        _connected.value = false
        _status.value = "Searching for servers..."
        Log.i("AppState", "searching")
    }

    fun onConnected(name: String, host: String, transport: String? = null) {
        _connected.value = true
        _serverName.value = name
        _connectedIp.value = host
        _transport.value = transport
        _wifiDirectConnectingPeer.value = null
        _pendingCertPeer.value = null
        _status.value = "Connected to $name"
        _lastError.value = null
        Log.i("AppState", "connected to $name at $host")
    }

    fun onDisconnected(reason: String?) {
        _connected.value = false
        _serverName.value = null
        _transport.value = null
        _wifiDirectConnectingPeer.value = null
        _status.value = if (reason.isNullOrBlank()) "Disconnected" else "Disconnected: $reason"
        Log.i("AppState", "disconnected: ${reason ?: "unknown"}")
    }

    fun onReconnecting(attempt: Int) {
        _connected.value = false
        _status.value = "Reconnecting (attempt $attempt)..."
        Log.i("AppState", "reconnecting attempt $attempt")
    }

    fun onError(msg: String?) {
        _lastError.value = msg
        if (msg != null && !_connected.value) {
            _status.value = "Error: $msg"
        }
        if (msg != null) Log.e("AppState", "error: $msg")
    }

    /** A connection attempt failed. The app keeps trying, so the status stays as it is. */
    fun onConnectFailed(reason: String) {
        _lastError.value = reason
        Log.w("AppState", "connect failed: $reason")
    }

    fun onServerStarted(port: Int) {
        _connected.value = true
        _status.value = "Server running on :$port"
        _lastError.value = null
        Log.i("AppState", "server started on port $port")
    }

    fun onServerClientCountChanged(count: Int) {
        _serverClientCount.value = count
    }

    fun onReceived(ctx: Context, text: String, from: String) {
        val entry = HistoryManager.addText(
            ctx = ctx,
            text = text,
            from = from,
            incoming = true,
        )
        _history.value = listOf(entry) + _history.value
    }

    fun onReceivedImage(ctx: Context, bytes: ByteArray, mime: String, from: String): HistoryEntry? {
        val entry = HistoryManager.addImage(
            ctx = ctx,
            bytes = bytes,
            mime = mime,
            from = from,
            incoming = true,
        )
        if (entry != null) {
            _history.value = listOf(entry) + _history.value
        }
        return entry
    }

    fun onSent(ctx: Context, text: String) {
        val entry = HistoryManager.addText(
            ctx = ctx,
            text = text,
            from = Prefs.deviceName(ctx),
            incoming = false,
        )
        _history.value = listOf(entry) + _history.value
    }

    fun onSentImage(ctx: Context, bytes: ByteArray, mime: String) {
        val entry = HistoryManager.addImage(
            ctx = ctx,
            bytes = bytes,
            mime = mime,
            from = Prefs.deviceName(ctx),
            incoming = false,
        )
        if (entry != null) {
            _history.value = listOf(entry) + _history.value
        }
    }

    fun loadHistory(ctx: Context) {
        _history.value = HistoryManager.load(ctx)
    }

    fun clearHistory(ctx: Context) {
        _history.value = emptyList()
        HistoryManager.clear(ctx)
    }

    fun setDiscovered(devices: List<DiscoveredDevice>) {
        _discovered.value = devices
    }

    fun setWifiDirectPeers(peers: List<WifiDirectPeer>) {
        _wifiDirectPeers.value = peers.sortedBy { it.name.lowercase() }
    }

    /** Host state: this device is advertising and waiting for a P2P client. */
    fun onWifiDirectWaiting() {
        _connected.value = false
        _serverName.value = null
        _connectedIp.value = null
        _transport.value = "wifi_direct"
        _wifiDirectWaiting.value = true
        _wifiDirectConnectingPeer.value = null
        val pending = _pendingCertPeer.value
        _status.value = if (pending != null) {
            "Choose a certificate for ${pending.name}"
        } else {
            "Waiting for nearby devices"
        }
        _lastError.value = null
        Log.i("AppState", "wifi direct waiting")
    }

    /** Client state: this device is joining the selected P2P peer. */
    fun onWifiDirectConnecting(peerName: String) {
        _connected.value = false
        _serverName.value = null
        _connectedIp.value = null
        _transport.value = "wifi_direct"
        _wifiDirectWaiting.value = false
        _wifiDirectConnectingPeer.value = peerName
        _status.value = "Connecting to $peerName..."
        Log.i("AppState", "wifi direct connecting to $peerName")
    }

    fun onWifiDirectFailed(message: String) {
        _wifiDirectWaiting.value = false
        _wifiDirectConnectingPeer.value = null
        _connected.value = false
        _status.value = "Wi-Fi Direct: $message"
        _lastError.value = message
        Log.w("AppState", "wifi direct failed: $message")
    }

    /** A peer needs a client-certificate choice before it can be joined. */
    fun onCertificateRequired(peer: WifiDirectPeer) {
        _pendingCertPeer.value = peer
        _wifiDirectConnectingPeer.value = null
        _status.value = "Choose a certificate for ${peer.name}"
        Log.i("AppState", "certificate required for ${peer.name} (${peer.address})")
    }

    fun clearPendingCert() {
        _pendingCertPeer.value = null
        if (_status.value.startsWith("Choose a certificate")) {
            _status.value = if (_wifiDirectWaiting.value) "Waiting for nearby devices" else "Ready"
        }
    }

    internal fun resetForTesting() {
        _running.value = false
        _starting.value = false
        _stopping.value = false
        _appMode.value = Prefs.APP_MODE_CLIENT
        _connected.value = false
        _status.value = "Stopped"
        _serverName.value = null
        _connectedIp.value = null
        _transport.value = null
        _serverClientCount.value = 0
        _history.value = emptyList()
        _lastError.value = null
        _discovered.value = emptyList()
        _wifiDirectPeers.value = emptyList()
        _wifiDirectWaiting.value = false
        _wifiDirectConnectingPeer.value = null
        _pendingCertPeer.value = null
        _accessibilityConnected.value = false
        service = null
        appInForeground = false
    }

    internal fun setRunningForTesting(running: Boolean) {
        _running.value = running
    }
}
