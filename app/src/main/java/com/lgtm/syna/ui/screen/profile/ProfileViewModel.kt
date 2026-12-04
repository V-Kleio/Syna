package com.lgtm.syna.ui.screen.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.data.repository.ChatRepository
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.data.repository.LastKnownLocationRepository
import com.lgtm.core.data.repository.ProfileRepository
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.api.SynaNetwork
import com.lgtm.core.sensors.LocationSource
import com.lgtm.syna.ui.util.IdentityFormat
import com.lgtm.syna.ui.util.ProfileStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Who the user is on this mesh: identity formatting plus the live personal stats
 * shown on the Profile tab (PLAN-ADDITIONS §3.2.7).
 *
 * Technical node data (RF telemetry, protocol, storage, toggles) deliberately
 * stays in [com.lgtm.syna.ui.screen.settings.SettingsViewModel].
 */
class ProfileViewModel(
    profile: ProfileRepository,
    private val identity: IdentityManager,
    private val accountId: String,
    contacts: ContactRepository,
    network: SynaNetwork,
    chat: ChatRepository,
    lastKnownLocations: LastKnownLocationRepository,
    location: LocationSource,
) : ViewModel() {

    val status: StateFlow<NetworkStatus> = network.status
    val peers: StateFlow<Map<PeerId, PeerState>> = network.peers

    /** One entry per conversation with a message; the UI labels this as threads. */
    val messageCount: StateFlow<Int> = chat.observeLatestDirectMessages()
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
     * Closest fix among contacts that are actually live. LOST and NOT_MUTUAL fixes
     * are excluded so the `live fix` caption is always true.
     */
    val nearestMeters: StateFlow<Double?> = combine(
        contacts.observeContacts(),
        lastKnownLocations.observeLastKnownLocations(),
        network.peers,
        myLocation,
    ) { contacts, locations, states, mine ->
        val liveFixes = contacts.mapNotNull { contact ->
            val live = when (states[contact.activePeerId]) {
                PeerState.SECURED, PeerState.CONNECTING, PeerState.DISCOVERED -> true
                PeerState.LOST, PeerState.NOT_MUTUAL, null -> false
            }
            if (live) locations[contact.friend.friendId]?.fix else null
        }
        ProfileStats.nearestMeters(mine, liveFixes)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The real local contact count; never hardcoded in the UI. */
    val friendCount: StateFlow<Int> = contacts.observeContacts()
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _qrPayload = MutableStateFlow<String?>(null)

    /** Real pairing payload for the unlocked profile; null while unavailable. */
    val qrPayload: StateFlow<String?> = _qrPayload.asStateFlow()

    init {
        viewModelScope.launch {
            _qrPayload.value = runCatching { profile.qrPayload() }.getOrNull()
        }
    }

    fun hasIdentity(): Boolean = identity.hasIdentity(accountId)

    fun peerIdShort(): String? = IdentityFormat.peerIdShort(identity, accountId)

    fun fullPeerId(): String? = IdentityFormat.fullPeerId(identity, accountId)

    fun handle(): String? = IdentityFormat.handle(identity, accountId)
}
