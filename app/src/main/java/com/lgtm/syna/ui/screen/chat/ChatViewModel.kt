package com.lgtm.syna.ui.screen.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.api.SendResult
import com.lgtm.core.network.fake.FakeChatLine
import com.lgtm.core.network.fake.FakeSynaNetwork
import com.lgtm.core.sensors.LocationSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class ChatViewModel(
    private val network: FakeSynaNetwork,
    location: LocationSource,
    private val peer: PeerId,
) : ViewModel() {
    val peers: StateFlow<Map<PeerId, PeerState>> = network.peers

    val lines: StateFlow<List<FakeChatLine>> = network.transcript
        .map { it.filter { line -> line.peer == peer } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The device's current fix, used for the live header distance and waypoint card. */
    val myLocation: StateFlow<GeoFix?> = location.updates()
        .map<GeoFix, GeoFix?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The peer's last shared fix; null until the radio delivers one. */
    val peerFix: StateFlow<GeoFix?> = network.lastLocations
        .map { it[peer] }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _actionStatus = MutableStateFlow<String?>(null)

    /** Transient confirmation line for composer actions; null when idle. */
    val actionStatus: StateFlow<String?> = _actionStatus.asStateFlow()

    fun nameOf(peerId: PeerId): String = network.nameOf(peerId)

    fun send(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            network.send(peer, Outgoing.Chat(UUID.randomUUID().toString(), text, System.currentTimeMillis()))
        }
    }

    /**
     * Broadcast the current fix through the existing location API. Only 1:1
     * sends produce delivery reports, so this never claims an ACK.
     */
    fun broadcastLocation() {
        val fix = myLocation.value
        if (fix == null) {
            _actionStatus.value = "Waiting for a location fix"
            return
        }
        viewModelScope.launch {
            val results = network.broadcastLocation(
                Outgoing.Location(fix.lat, fix.lon, fix.accuracyM, fix.fixTime),
            )
            val sent = results.values.count { it is SendResult.Sent }
            _actionStatus.value = "Location broadcast to $sent node${if (sent == 1) "" else "s"}"
            delay(3_000)
            _actionStatus.value = null
        }
    }
}
