package com.lgtm.syna.ui.screen.radar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.fake.FakeFriend
import com.lgtm.core.network.fake.FakeSynaNetwork
import com.lgtm.core.sensors.HeadingSource
import com.lgtm.core.sensors.LocationSource
import com.lgtm.syna.ui.components.RadarBlip
import com.lgtm.syna.ui.util.RadarMath
import com.lgtm.syna.ui.util.peerStateColor
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class RadarViewModel(
    network: FakeSynaNetwork,
    heading: HeadingSource,
    location: LocationSource,
) : ViewModel() {
    val peers: StateFlow<Map<PeerId, PeerState>> = network.peers
    val lastLocations: StateFlow<Map<PeerId, GeoFix>> = network.lastLocations
    val friends: List<FakeFriend> = network.friends
    val headingDeg: StateFlow<Float> = heading.heading()
        .map { it.azimuthDeg }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0f)
    val myLocation: StateFlow<GeoFix?> = location.updates()
        .map<GeoFix, GeoFix?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** Friends plotted at their bearing from my position, coloured by peer state. */
fun radarBlips(
    my: GeoFix?,
    locations: Map<PeerId, GeoFix>,
    peers: Map<PeerId, PeerState>,
): List<RadarBlip> {
    if (my == null) return emptyList()
    return locations.mapNotNull { (peer, fix) ->
        RadarBlip(RadarMath.bearingDeg(my, fix), peerStateColor(peers[peer] ?: PeerState.LOST))
    }
}
