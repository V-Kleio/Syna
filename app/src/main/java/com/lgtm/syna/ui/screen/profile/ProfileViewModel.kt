package com.lgtm.syna.ui.screen.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.fake.FakeSynaNetwork
import com.lgtm.core.sensors.LocationSource
import com.lgtm.syna.ui.util.IdentityFormat
import com.lgtm.syna.ui.util.ProfileStats
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Who the user is on this mesh: identity formatting plus the live personal stats
 * shown on the Profile tab (PLAN-ADDITIONS §3.2.7).
 *
 * Technical node data (RF telemetry, protocol, storage, toggles) deliberately
 * stays in [com.lgtm.syna.ui.screen.settings.SettingsViewModel].
 */
class ProfileViewModel(
    private val identity: IdentityManager,
    private val accountId: String,
    network: FakeSynaNetwork,
    location: LocationSource,
) : ViewModel() {

    val status: StateFlow<NetworkStatus> = network.status
    val peers: StateFlow<Map<PeerId, PeerState>> = network.peers

    /** Real scripted transcript size; 0 when nothing has been exchanged yet. */
    val messageCount: StateFlow<Int> = network.transcript
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** SECURED peers only; never a fabricated node count. */
    val securedCount: StateFlow<Int> = network.peers
        .map { states -> states.values.count { it == PeerState.SECURED } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val myLocation: StateFlow<GeoFix?> = location.updates()
        .map<GeoFix, GeoFix?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Closest fix among peers that are actually live. LOST and NOT_MUTUAL fixes are
     * excluded so the `live fix` caption is always true.
     */
    val nearestMeters: StateFlow<Double?> = combine(
        network.lastLocations,
        network.peers,
        myLocation,
    ) { locations, states, mine ->
        val liveFixes = locations
            .filterKeys { peer ->
                when (states[peer]) {
                    PeerState.SECURED, PeerState.CONNECTING, PeerState.DISCOVERED -> true
                    PeerState.LOST, PeerState.NOT_MUTUAL, null -> false
                }
            }
            .values
        ProfileStats.nearestMeters(mine, liveFixes)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The real local contact count (2 today); never hardcoded in the UI. */
    val friendCount: Int = network.friends.size

    fun hasIdentity(): Boolean = identity.hasIdentity(accountId)

    fun peerIdShort(): String? = IdentityFormat.peerIdShort(identity, accountId)

    fun fullPeerId(): String? = IdentityFormat.fullPeerId(identity, accountId)

    fun handle(): String? = IdentityFormat.handle(identity, accountId)

    /** Real pairing payload, or null when there is no identity to share. */
    fun qrPayload(name: String): String? =
        if (identity.hasIdentity(accountId)) identity.qrPayload(accountId, name) else null
}
