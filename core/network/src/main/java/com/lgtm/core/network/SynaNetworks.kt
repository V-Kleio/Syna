package com.lgtm.core.network

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.util.Log
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.core.network.api.SynaNetwork
import com.lgtm.core.network.crypto.AndroidIdentityKeyStore
import com.lgtm.core.network.crypto.KeystoreIdentityManager
import com.lgtm.core.network.service.SynaNetworkService
import com.lgtm.core.network.service.followStatus
import com.lgtm.core.network.session.SecureSynaNetwork
import com.lgtm.core.network.transport.NearbyTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Where M2 gets the real network and identity manager (plan section 3). Previews and JVM tests
 * keep using FakeSynaNetwork / FakeIdentityManager.
 *
 * [network] is one instance per app process: Nearby allows one set of connections per app, so two
 * networks would fight over the radio. For the same reason, do not run the T1 raw-transport debug
 * screen while the network is started.
 *
 * While the network runs, a foreground service shows "Syna is online" and keeps the process alive
 * with the screen off (plan 8.1). It starts and stops by itself with the network status. M3: ask
 * for POST_NOTIFICATIONS (API 33+) before "Go online", or the notification stays hidden.
 */
object SynaNetworks {

    private const val TAG = "SynaNetwork"

    @Volatile
    private var instance: SynaNetwork? = null

    @OptIn(InternalSynaApi::class)
    fun network(context: Context): SynaNetwork = instance ?: synchronized(this) {
        instance ?: run {
            val app = context.applicationContext
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            SecureSynaNetwork(
                transport = NearbyTransport(app, autoDial = false),
                keys = AndroidIdentityKeyStore(),
                scope = scope,
                missingPermissions = { NearbyPermissions.missing(app) },
                bluetoothIsOff = { bluetoothIsOff(app) },
                log = { Log.d(TAG, it) },        // only states and short hints, never keys or messages
            ).also { network ->
                scope.followStatus(network.status, start = { SynaNetworkService.start(app) }, stop = { SynaNetworkService.stop(app) })
            }
        }.also { instance = it }
    }

    /** Keystore-backed identities: one key per local account (plan 4.6). */
    fun identityManager(): IdentityManager = KeystoreIdentityManager()

    @SuppressLint("MissingPermission") // Start checks BLUETOOTH_CONNECT before reading the adapter.
    private fun bluetoothIsOff(context: Context): Boolean = try {
        context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == false
    } catch (_: SecurityException) {
        false
    }
}
