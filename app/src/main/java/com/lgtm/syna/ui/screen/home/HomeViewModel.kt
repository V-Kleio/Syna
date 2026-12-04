package com.lgtm.syna.ui.screen.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.model.FriendLastLocation
import com.lgtm.core.data.model.Message
import com.lgtm.core.data.repository.ChatRepository
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.data.repository.LastKnownLocationRepository
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.api.SendResult
import com.lgtm.core.network.api.SynaNetwork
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

class HomeViewModel(
    private val network: SynaNetwork,
    location: LocationSource,
    private val identity: IdentityManager,
    private val accountId: String,
    contacts: ContactRepository,
    chat: ChatRepository,
    lastKnownLocations: LastKnownLocationRepository,
) : ViewModel() {
    val status: StateFlow<NetworkStatus> = network.status
    val peers: StateFlow<Map<PeerId, PeerState>> = network.peers

    /** Latest saved fix per contact, joined to contacts by friend id in the UI. */
    val locations: StateFlow<Map<UUID, FriendLastLocation>> = lastKnownLocations.observeLastKnownLocations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Real QR-verified contacts for the unlocked account. */
    val friends: StateFlow<List<FriendContact>> = contacts.observeContacts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Latest persisted message per friend, used for row snippets and times. */
    val latest: StateFlow<Map<UUID, Message>> = chat.observeLatestDirectMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** The device's current fix, used for live row distances and check-in broadcasts. */
    val myLocation: StateFlow<GeoFix?> = location.updates()
        .map<GeoFix, GeoFix?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _checkInMessage = MutableStateFlow<String?>(null)

    /** Transient confirmation line for the check-in ribbon; null when idle. */
    val checkInMessage: StateFlow<String?> = _checkInMessage.asStateFlow()

    fun nameOf(peer: PeerId): String =
        friends.value.firstOrNull { it.activePeerId == peer }?.friend?.displayName ?: peer.hint

    /**
     * The real QR payload when an identity exists. Null means the node has not
     * completed onboarding, so the caller can show an honest explanation instead
     * of a placeholder QR.
     */
    fun myQrPayload(name: String): String? =
        if (identity.hasIdentity(accountId)) identity.qrPayload(accountId, name) else null

    /**
     * Broadcast the current fix with the real [SynaNetwork.broadcastLocation]
     * API. Only 1:1 sends have delivery reports, so this reports how many nodes the
     * radio accepted the broadcast for, never a fake ACK.
     */
    fun checkIn() {
        val fix = myLocation.value
        if (fix == null) {
            _checkInMessage.value = "Waiting for a location fix"
            return
        }
        viewModelScope.launch {
            val results = network.broadcastLocation(
                Outgoing.Location(fix.lat, fix.lon, fix.accuracyM, fix.fixTime),
            )
            val sent = results.values.count { it is SendResult.Sent }
            _checkInMessage.value = "Location broadcast to $sent node${if (sent == 1) "" else "s"}"
            delay(3_000)
            _checkInMessage.value = null
        }
    }
}
