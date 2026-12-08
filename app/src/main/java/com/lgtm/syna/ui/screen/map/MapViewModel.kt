package com.lgtm.syna.ui.screen.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.model.FriendFinderState
import com.lgtm.core.data.model.FriendLastLocation
import com.lgtm.core.data.repository.ChatRepository
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.data.repository.LastKnownLocationRepository
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.Heading
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.api.SynaNetwork
import com.lgtm.core.sensors.HeadingSource
import com.lgtm.core.sensors.LocationSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class MapViewModel(
    private val network: SynaNetwork,
    location: LocationSource,
    heading: HeadingSource,
    contacts: ContactRepository,
    private val chat: ChatRepository,
    lastKnownLocations: LastKnownLocationRepository,
    private val observeFinder: (UUID) -> Flow<FriendFinderState>,
) : ViewModel() {
    val peers: StateFlow<Map<PeerId, PeerState>> = network.peers
    val friends: StateFlow<List<FriendContact>> = contacts.observeContacts()
        .map { list -> list.filter { it.friend.pairingState == com.lgtm.core.data.model.PairingState.MUTUAL } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Latest saved fix per contact, joined to contacts by friend id in the UI. */
    val locations: StateFlow<Map<UUID, FriendLastLocation>> = lastKnownLocations.observeLastKnownLocations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val headingDeg: StateFlow<Float?> = heading.heading()
        .map<Heading, Float?> { it.azimuthDeg }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val myLocation: StateFlow<GeoFix?> = location.updates()
        .map<GeoFix, GeoFix?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Finder data (saved fix, distance and screen-relative arrow) for one contact. */
    fun finder(friendId: UUID): Flow<FriendFinderState> = observeFinder(friendId)

    private val _pingStatus = MutableStateFlow<String?>(null)

    /** Transient confirmation line for the track-mode Ping action; null when idle. */
    val pingStatus: StateFlow<String?> = _pingStatus.asStateFlow()

    /**
     * Queues a real chat message to the tracked contact. It goes through the normal
     * persisted outbox, so the receiver sees it as a message and it survives a temporary
     * disconnect. "Queued" is used because the repository cannot promise delivery yet.
     */
    fun ping(friendId: UUID) {
        viewModelScope.launch {
            _pingStatus.value = null
            runCatching { chat.enqueueDirectMessage(friendId, "Ping") }
                .onSuccess { _pingStatus.value = "Ping queued" }
                .onFailure { failure ->
                    _pingStatus.value = failure.message?.takeIf { it.isNotBlank() }
                        ?: "Could not send ping"
                }
            delay(3_000)
            _pingStatus.value = null
        }
    }
}
