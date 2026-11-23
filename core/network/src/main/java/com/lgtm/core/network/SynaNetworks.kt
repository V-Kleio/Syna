package com.lgtm.core.network

import android.content.Context
import android.util.Log
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.core.network.api.SynaNetwork
import com.lgtm.core.network.crypto.AndroidIdentityKeyStore
import com.lgtm.core.network.crypto.KeystoreIdentityManager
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
 * screen while the network is started. From step 8 the foreground service holds this instance.
 */
object SynaNetworks {

    private const val TAG = "SynaNetwork"

    @Volatile
    private var instance: SynaNetwork? = null

    @OptIn(InternalSynaApi::class)
    fun network(context: Context): SynaNetwork = instance ?: synchronized(this) {
        instance ?: run {
            val app = context.applicationContext
            SecureSynaNetwork(
                transport = NearbyTransport(app, autoDial = false),
                keys = AndroidIdentityKeyStore(),
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
                missingPermissions = { NearbyPermissions.missing(app) },
                log = { Log.d(TAG, it) },        // only states and short hints, never keys or messages
            )
        }.also { instance = it }
    }

    /** Keystore-backed identities: one key per local account (plan 4.6). */
    fun identityManager(): IdentityManager = KeystoreIdentityManager()
}
