package com.lgtm.syna.ui.screen.peer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.fake.FakeSynaNetwork
import com.lgtm.core.sensors.LocationSource
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Identity and live state for one saved contact. Contact data comes from the
 * real [ContactRepository]; the fake network still supplies the scripted
 * presence and last location until the network phase lands.
 */
class PeerDetailsViewModel(
    contacts: ContactRepository,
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
    val friend: StateFlow<FriendContact?> = flow { emit(contacts.findByActivePeerId(peerId)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
