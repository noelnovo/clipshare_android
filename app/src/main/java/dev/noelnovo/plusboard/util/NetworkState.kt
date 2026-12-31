package dev.noelnovo.plusboard.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** What the help needs to know about the network of this phone. */
data class NetworkState(val onLocalNetwork: Boolean, val vpn: Boolean) {
    companion object {
        fun of(networks: Collection<NetworkCapabilities>) = NetworkState(
            onLocalNetwork = networks.any {
                !it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                    (it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                        it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
            },
            vpn = networks.any { it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) },
        )
    }
}

/** Follows the network while the caller is on screen. */
@Composable
fun rememberNetworkState(): State<NetworkState> {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(ConnectivityManager::class.java) }
    val state = remember(manager) { mutableStateOf(NetworkState.of(currentNetworks(manager).values)) }
    DisposableEffect(manager) {
        val known = currentNetworks(manager).toMutableMap()
        // Android calls these one at a time, on its own thread.
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                known[network] = capabilities
                state.value = NetworkState.of(known.values)
            }

            override fun onLost(network: Network) {
                known.remove(network)
                state.value = NetworkState.of(known.values)
            }
        }
        // A request leaves VPNs out unless told otherwise.
        val request = NetworkRequest.Builder()
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        manager.registerNetworkCallback(request, callback)
        onDispose { manager.unregisterNetworkCallback(callback) }
    }
    return state
}

@Suppress("DEPRECATION") // There is no other way to list the networks at once.
private fun currentNetworks(manager: ConnectivityManager): Map<Network, NetworkCapabilities> =
    manager.allNetworks.mapNotNull { network ->
        manager.getNetworkCapabilities(network)?.let { network to it }
    }.toMap()
