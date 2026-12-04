package com.lgtm.syna.ui.screen.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.data.repository.AccountSession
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
import com.lgtm.syna.ui.util.RadarMath
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Node-identity data for the Profile screen (PLAN.md §2.8).
 *
 * Everything here is read from the real [IdentityManager] / [SynaNetwork] /
 * [LocationSource] instances. Fields this build cannot observe (RF wattage, map
 * cache size, firmware) are not exposed at all, so the screen cannot fake them.
 */
class SettingsViewModel(
    private val identity: IdentityManager,
    private val accountId: String,
    private val profile: ProfileRepository,
    private val network: SynaNetwork,
    contacts: ContactRepository,
    chat: ChatRepository,
    lastKnownLocations: LastKnownLocationRepository,
    location: LocationSource,
) : ViewModel() {

    val status: StateFlow<NetworkStatus> = network.status
    val peers: StateFlow<Map<PeerId, PeerState>> = network.peers

    /** Persisted preference for the unlocked account; this is what the switch edits. */
    val locationSharing: StateFlow<Boolean> = profile.session
        .map { (it as? AccountSession.Unlocked)?.profile?.locationSharingEnabled == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setLocationSharing(enabled: Boolean) {
        viewModelScope.launch { profile.setLocationSharingEnabled(enabled) }
    }

    /** The device's current fix, used for the live mesh-range reading. */
    val myLocation: StateFlow<GeoFix?> = location.updates()
        .map<GeoFix, GeoFix?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** One entry per conversation with a message; the UI labels this as threads. */
    val messageCount: StateFlow<Int> = chat.observeLatestDirectMessages()
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** SECURED peers only; this is never a fabricated node count. */
    val securedCount: StateFlow<Int> = network.peers
        .map { states -> states.values.count { it == PeerState.SECURED } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** Largest live contact distance, or null until both ends have a fix. */
    val maxRangeMeters: StateFlow<Double?> = combine(
        contacts.observeContacts(),
        lastKnownLocations.observeLastKnownLocations(),
        network.peers,
        myLocation,
    ) { contacts, locations, states, mine ->
        if (mine == null) {
            null
        } else {
            contacts.mapNotNull { contact ->
                val live = when (states[contact.activePeerId]) {
                    PeerState.SECURED, PeerState.CONNECTING, PeerState.DISCOVERED -> true
                    PeerState.LOST, PeerState.NOT_MUTUAL, null -> false
                }
                if (live) locations[contact.friend.friendId]?.fix else null
            }.maxOfOrNull { fix -> RadarMath.distanceMeters(mine, fix) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun hasIdentity(): Boolean = identity.hasIdentity(accountId)

    /**
     * First 8 public-key bytes, uppercase and grouped in fours
     * (`F92A-88C1-4B90-E07F`). An em dash keeps the row honest before onboarding.
     */
    fun peerIdHex(): String = IdentityFormat.publicKeyId(identity, accountId) ?: "—"

    /** `@elena.mesh` style handle derived from the peer-id hint. */
    fun handle(): String = IdentityFormat.handle(identity, accountId) ?: "@node"

    /** Real pairing payload, or null when there is no identity to share. */
    fun myQrPayload(displayName: String): String? =
        if (identity.hasIdentity(accountId)) identity.qrPayload(accountId, displayName) else null

    /** The only supported destructive action: removes the local identity key. */
    fun wipe() = identity.wipe(accountId)
}
