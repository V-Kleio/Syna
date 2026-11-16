package com.lgtm.syna.ui.screen.radar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.api.SendResult
import com.lgtm.core.network.fake.FakeFriend
import com.lgtm.core.network.fake.FakeSynaNetwork
import com.lgtm.core.sensors.HeadingSource
import com.lgtm.core.sensors.LocationSource
import com.lgtm.syna.ui.components.RadarBlip
import com.lgtm.syna.ui.util.RadarMath
import com.lgtm.syna.ui.util.peerStateColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RadarViewModel(
    private val network: FakeSynaNetwork,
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

    private val _pingStatus = MutableStateFlow<String?>(null)

    /** Transient confirmation line for the Ping action; null when idle. */
    val pingStatus: StateFlow<String?> = _pingStatus.asStateFlow()

    /**
     * Broadcast the current fix through the existing location API. Only 1:1
     * sends produce delivery reports, so the status reports nodes reached and
     * never claims an ACK.
     */
    fun ping() {
        val fix = myLocation.value
        if (fix == null) {
            _pingStatus.value = "Waiting for a location fix"
            return
        }
        viewModelScope.launch {
            val results = network.broadcastLocation(
                Outgoing.Location(fix.lat, fix.lon, fix.accuracyM, fix.fixTime),
            )
            val sent = results.values.count { it is SendResult.Sent }
            _pingStatus.value = "Ping broadcast to $sent node${if (sent == 1) "" else "s"}"
            delay(3_000)
            _pingStatus.value = null
        }
    }
}

/** One friend resolved against the live peer/location streams for the radar UI. */
data class RadarPeer(
    val friend: FakeFriend,
    val state: PeerState,
    val fix: GeoFix?,
    val distanceMeters: Double?,
    val bearingDeg: Float?,
    val accuracyM: Float?,
)

/** Resolve every scripted friend against the latest fixes; missing fixes stay null (rendered as "—"). */
fun radarPeers(
    my: GeoFix?,
    friends: List<FakeFriend>,
    locations: Map<PeerId, GeoFix>,
    peers: Map<PeerId, PeerState>,
): List<RadarPeer> = friends.map { friend ->
    val fix = locations[friend.peerId]
    val distance = if (my != null && fix != null) RadarMath.distanceMeters(my, fix) else null
    val bearing = if (my != null && fix != null) RadarMath.bearingDeg(my, fix) else null
    RadarPeer(
        friend = friend,
        state = peers[friend.peerId] ?: PeerState.LOST,
        fix = fix,
        distanceMeters = distance,
        bearingDeg = bearing,
        accuracyM = fix?.accuracyM,
    )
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
