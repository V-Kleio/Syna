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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Identity and live state for one saved contact. Contact data comes from the
 * real [ContactRepository]; presence and last location come from the real
 * network and last-known location repository.
 */
class PeerDetailsViewModel(
    private val contacts: ContactRepository,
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
    val friend: StateFlow<FriendContact?> = contacts.observeContacts()
        .map { list -> list.firstOrNull { it.activePeerId == peerId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _operationError = MutableStateFlow<String?>(null)
    val operationError: StateFlow<String?> = _operationError.asStateFlow()

    fun renameFriend(name: String, onResult: (Boolean) -> Unit = {}) {
        val friendId = friend.value?.friend?.friendId ?: return
        viewModelScope.launch {
            _operationError.value = null
            runCatching { contacts.renameFriend(friendId, name.trim()) }
                .onSuccess { onResult(true) }
                .onFailure { failure ->
                    _operationError.value = failure.message?.takeIf { it.isNotBlank() }
                        ?: "Could not rename this contact"
                    onResult(false)
                }
        }
    }

    fun clearOperationError() {
        _operationError.value = null
    }

    /** Removes the local contact and its chat data; the peer is never notified. */
    fun removeFriend(onDone: () -> Unit) {
        val friendId = friend.value?.friend?.friendId ?: return
        viewModelScope.launch {
            _operationError.value = null
            runCatching { contacts.deleteFriend(friendId) }
                .onSuccess { onDone() }
                .onFailure { failure ->
                    _operationError.value = failure.message?.takeIf { it.isNotBlank() }
                        ?: "Could not remove this contact"
                }
        }
    }

    fun restoreOriginalName() {
        val friendId = friend.value?.friend?.friendId ?: return
        viewModelScope.launch {
            _operationError.value = null
            runCatching { contacts.restoreFriendName(friendId) }
                .onFailure { failure ->
                    _operationError.value = failure.message?.takeIf { it.isNotBlank() }
                        ?: "Could not restore the original name"
                }
        }
    }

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
