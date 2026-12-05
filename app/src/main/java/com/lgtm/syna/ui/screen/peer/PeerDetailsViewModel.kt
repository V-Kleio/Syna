package com.lgtm.syna.ui.screen.peer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.model.FriendLastLocation
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.data.repository.LastKnownLocationRepository
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.api.SynaNetwork
import com.lgtm.core.sensors.LocationSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Identity and live state for one saved contact. Contact data comes from the
 * real [ContactRepository]; presence and last location come from the real
 * network and last-known location repository.
 */
class PeerDetailsViewModel(
    contacts: ContactRepository,
    network: SynaNetwork,
    locations: LastKnownLocationRepository,
    location: LocationSource,
    val peerId: PeerId,
) : ViewModel() {

    val peers: StateFlow<Map<PeerId, PeerState>> = network.peers

    /** The device's current fix; used for the live distance/bearing line. */
    val myLocation: StateFlow<GeoFix?> = location.updates()
        .map<GeoFix, GeoFix?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Null when this peer is not in the local contact list. */
    val friend: StateFlow<FriendContact?> = flow { emit(contacts.findByActivePeerId(peerId)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The contact's most recent saved fix, once the contact resolves. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val lastLocation: StateFlow<FriendLastLocation?> = friend
        .map { it?.friend?.friendId }
        .distinctUntilChanged()
        .flatMapLatest { friendId ->
            if (friendId == null) flowOf(null) else locations.observeLastKnownLocation(friendId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
