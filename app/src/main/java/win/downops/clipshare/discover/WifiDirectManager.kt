package win.downops.clipshare.discover

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import win.downops.clipshare.logs.Log

/**
 * Manages a Wi-Fi Direct P2P group for server mode.
 * Creates an autonomous group so the Go server on a PC can connect to the
 * phone's P2P network without a router.
 *
 * The group owner IP is always 192.168.49.1 (Android P2P spec).
 */
class WifiDirectManager(private val context: Context) {

    var onGroupFormed: ((String) -> Unit)? = null
    var onGroupRemoved: (() -> Unit)? = null

    private val manager: WifiP2pManager? =
        context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel: WifiP2pManager.Channel? = null
    private var receiver: BroadcastReceiver? = null
    private var deviceName: String = ""

    private val intentFilter = IntentFilter().apply {
        addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
        addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
    }

    @SuppressLint("MissingPermission")
    fun start(name: String) {
        deviceName = name
        val mgr = manager ?: run {
            Log.w("WifiDirect", "WifiP2pManager not available")
            return
        }
        val ch = mgr.initialize(context, context.mainLooper, null)
        channel = ch

        val recv = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.action) {
                    WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                        mgr.requestConnectionInfo(ch) { info ->
                            if (info.groupFormed && info.isGroupOwner) {
                                val ip = info.groupOwnerAddress?.hostAddress ?: P2P_GROUP_OWNER_IP
                                Log.i("WifiDirect", "P2P group formed, owner IP: $ip")
                                onGroupFormed?.invoke(ip)
                            } else if (!info.groupFormed) {
                                Log.i("WifiDirect", "P2P group removed")
                                onGroupRemoved?.invoke()
                            }
                        }
                    }
                    WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION -> {
                        Log.d("WifiDirect", "this device changed")
                    }
                }
            }
        }
        receiver = recv
        context.registerReceiver(recv, intentFilter)

        createGroup(mgr, ch)
    }

    @SuppressLint("MissingPermission")
    private fun createGroup(mgr: WifiP2pManager, ch: WifiP2pManager.Channel) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val config = WifiP2pConfig.Builder()
                .setNetworkName("DIRECT-CS-$deviceName".take(32))
                .setPassphrase(P2P_PASSPHRASE)
                .build()
            mgr.createGroup(ch, config, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    Log.i("WifiDirect", "createGroup (API 29+) succeeded")
                }
                override fun onFailure(reason: Int) {
                    Log.w("WifiDirect", "createGroup (API 29+) failed: reason=$reason")
                }
            })
        } else {
            @Suppress("DEPRECATION")
            mgr.createGroup(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    Log.i("WifiDirect", "createGroup succeeded")
                }
                override fun onFailure(reason: Int) {
                    Log.w("WifiDirect", "createGroup failed: reason=$reason")
                }
            })
        }
    }

    fun stop() {
        val mgr = manager ?: return
        val ch = channel ?: return
        mgr.removeGroup(ch, object : WifiP2pManager.ActionListener {
            override fun onSuccess() { Log.i("WifiDirect", "P2P group removed") }
            override fun onFailure(reason: Int) { Log.w("WifiDirect", "removeGroup failed: reason=$reason") }
        })
        receiver?.let { context.unregisterReceiver(it) }
        receiver = null
        channel = null
    }

    companion object {
        const val P2P_GROUP_OWNER_IP = "192.168.49.1"
        private const val P2P_PASSPHRASE = "clipshare-p2p"
    }
}
