package com.lgtm.syna.ui.screen.peer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.fake.FakeFriend
import com.lgtm.core.network.fake.FakeSynaNetwork
import com.lgtm.core.sensors.LocationSource
import com.lgtm.syna.ui.util.IdentityFormat
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Trust data for one peer: the real [IdentityManager.safetyCode] plus the public
 * key id, live state and location. Every identity call is guarded because the
 * fake key is in-memory and can be absent after a wipe (PLAN-ADDITIONS §7).
 */
class PeerDetailsViewModel(
    private val identity: IdentityManager,
    private val accountId: String,
    network: FakeSynaNetwork,
    location: LocationSource,
    val peerId: PeerId,
) : ViewModel() {

    val peers: StateFlow<Map<PeerId, PeerState>> = network.peers
    val lastLocations: StateFlow<Map<PeerId, GeoFix>> = network.lastLocations

    /** The device's current fix; used for the live distance/bearing line. */
    val myLocation: StateFlow<GeoFix?> = location.updates()
        .map<GeoFix, GeoFix?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Null when this peer is not in the local contact list. */
    val friend: FakeFriend? = network.friends.firstOrNull { it.peerId == peerId }

    fun hasIdentity(): Boolean = identity.hasIdentity(accountId)

    fun displayName(): String = friend?.displayName ?: peerId.hint

    /**
     * Twelve digits in three groups, identical on both phones. Returns null when
     * either the local key or the contact is missing; the UI must not call
     * `safetyCode` unguarded.
     */
    fun safetyCode(): String? {
        val contact = friend ?: return null
        if (!identity.hasIdentity(accountId)) return null
        return runCatching { identity.safetyCode(accountId, contact.identity) }.getOrNull()
    }

    /** First 8 public-key bytes, grouped; null for an unknown peer. */
    fun publicKeyId(): String? =
        friend?.let { IdentityFormat.publicKeyId(it.identity.publicKey) }
}
