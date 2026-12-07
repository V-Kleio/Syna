package com.lgtm.syna.ui.screen.pair

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.data.model.Friend
import com.lgtm.core.data.model.PairingState
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.data.repository.ProfileRepository
import com.lgtm.core.network.api.PairingEvent
import com.lgtm.core.network.api.PublicIdentity
import com.lgtm.core.network.api.SendResult
import com.lgtm.core.network.api.SynaNetwork
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * QR-first pairing with a mutual accept.
 *
 * A scan only creates PENDING_OUT and sends a signed request. The contact becomes
 * MUTUAL when the other phone sends PairAccept. Incoming requests are accepted
 * explicitly by this phone, never automatically.
 */
class PairViewModel(
    private val profile: ProfileRepository,
    private val contacts: ContactRepository,
    private val network: SynaNetwork,
    /** Tests pass an Unconfined scope; production uses the ViewModel scope. */
    private val eventScope: CoroutineScope? = null,
) : ViewModel() {

    private val _incoming = MutableStateFlow<PairingEvent.Request?>(null)
    val incoming: StateFlow<PairingEvent.Request?> = _incoming.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    init {
        network.setPairingActive(true)
        (eventScope ?: viewModelScope).launch {
            network.pairingEvents.collect { event ->
                when (event) {
                    is PairingEvent.Request -> _incoming.value = event
                    is PairingEvent.Accepted -> {
                        contacts.setPairingState(event.from, PairingState.MUTUAL)
                        _notice.value = "Pairing accepted"
                        _incoming.value = null
                    }
                    is PairingEvent.Declined -> {
                        contacts.setPairingState(event.from, PairingState.PENDING_OUT)
                        _notice.value = "Pairing declined"
                        _incoming.value = null
                    }
                }
            }
        }
    }

    suspend fun myPayload(): String = profile.qrPayload()

    /** Stores the scan as pending and asks the other phone to accept it. */
    suspend fun addFriend(raw: String): Result<Friend> = runCatching {
        val friend = contacts.addFromQr(raw.trim())
        val contact = contacts.findByFriendId(friend.friendId)
        if (contact != null) {
            val sent = network.requestPairing(contact.activePeerId, friend.displayName)
            if (sent !is SendResult.Sent) {
                _notice.value = "Waiting for ${friend.displayName} to be nearby"
            }
        }
        friend
    }

    suspend fun accept(request: PairingEvent.Request): Result<Unit> = runCatching {
        contacts.addIncomingRequest(
            PublicIdentity(request.from, request.publicKey),
            request.displayName,
        )
        contacts.setPairingState(request.from, PairingState.MUTUAL)
        val result = network.acceptPairing(request.from, request.nonce)
        if (result !is SendResult.Sent) {
            throw IllegalStateException("Could not send the pairing accept")
        }
        _incoming.value = null
        _notice.value = "Paired with ${request.displayName}"
    }

    suspend fun decline(request: PairingEvent.Request) {
        network.declinePairing(request.from, request.nonce)
        _incoming.value = null
        _notice.value = "Pairing declined"
    }

    fun dismissIncoming() {
        _incoming.value = null
    }

    fun clearNotice() {
        _notice.value = null
    }

    override fun onCleared() {
        network.setPairingActive(false)
        super.onCleared()
    }
}
