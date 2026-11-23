package com.lgtm.core.data

import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.NetworkSession
import com.lgtm.core.network.api.SynaNetwork
import com.lgtm.core.network.api.TrustStore
import com.lgtm.core.sensors.LocationSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * W1 placeholder owned by M2. Its only job is to prove the dependency rules from plan section 2
 * compile: :core:data can see :core:network's API, :core:sensors and :core:model.
 *
 * M2: delete this file once real repositories exist.
 */
internal class ModuleWiring(
    val network: SynaNetwork,
    val location: LocationSource,
) {
    /** Sketch of what M2 will build on Room's contacts table in W2. */
    val trustStore: TrustStore = object : TrustStore {
        override suspend fun isTrusted(peerId: PeerId, publicKey: ByteArray): Boolean = false

        // Real version: a Room query such as `SELECT peerId FROM contacts` returning Flow<List<String>>.
        override val friends: Flow<Set<PeerId>> = flowOf(emptySet())
    }

    /** Sketch of login (plan 4.6): build the session, then network.start(it). Logout: network.stop(). */
    fun sessionFor(accountId: String): NetworkSession = NetworkSession(accountId, trustStore)
}
