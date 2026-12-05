package com.lgtm.syna.ui.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Internet reachability, not the Syna transport state. The map's raster tiles need a
 * validated internet connection; Bluetooth/Wi-Fi Direct peers do not imply one.
 */
class ConnectivityObserver(context: Context) {
    private val manager = context.applicationContext
        .getSystemService(ConnectivityManager::class.java)

    fun isOnline(): Flow<Boolean> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(currentlyOnline())
            }

            override fun onLost(network: Network) {
                trySend(currentlyOnline())
            }

            override fun onCapabilitiesChanged(
                network: Network,
                capabilities: NetworkCapabilities,
            ) {
                trySend(currentlyOnline())
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { manager?.registerNetworkCallback(request, callback) }
        trySend(currentlyOnline())
        awaitClose {
            runCatching { manager?.unregisterNetworkCallback(callback) }
        }
    }.distinctUntilChanged()

    private fun currentlyOnline(): Boolean {
        val network = manager?.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}

/** Null until the first connectivity callback, then true/false. */
@Composable
fun rememberIsOnline(): State<Boolean?> {
    val context = LocalContext.current
    return produceState<Boolean?>(initialValue = null, context) {
        ConnectivityObserver(context).isOnline().collect { value = it }
    }
}
