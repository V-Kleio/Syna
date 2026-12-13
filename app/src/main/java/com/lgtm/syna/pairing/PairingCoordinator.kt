package com.lgtm.syna.pairing

import com.lgtm.core.data.model.Friend
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.model.PairingState
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.data.repository.ProfileRepository
import com.lgtm.core.network.api.PairingEvent
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.api.PublicIdentity
import com.lgtm.core.network.api.SendResult
import com.lgtm.core.network.api.SynaNetwork
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * One pairing operation shared by every screen and by the app-level overlay.
 *
 * The coordinator, not a screen ViewModel, owns the pending request and the
 * pairing-listening window. That is what lets a scan keep waiting after the user
 * closes the dialog or leaves the pair screen.
 */
sealed interface PairingUiState {
    data object Idle : PairingUiState

    data class Waiting(
        val contact: FriendContact,
        val requestSent: Boolean,
    ) : PairingUiState

    data class Incoming(val request: PairingEvent.Request) : PairingUiState

    data class Accepted(val contact: FriendContact) : PairingUiState

    data class Declined(val name: String, val byMe: Boolean = false) : PairingUiState

    data class Cancelled(val name: String, val byMe: Boolean = false) : PairingUiState

    data class Expired(val name: String) : PairingUiState

    data class Error(val message: String) : PairingUiState
}

class PairingCoordinator(
    private val profile: ProfileRepository,
    private val contacts: ContactRepository,
    private val network: SynaNetwork,
    private val scope: CoroutineScope,
    private val radioReady: () -> Boolean = { true },
    private val log: (String) -> Unit = {},
) {
    private val _state = MutableStateFlow<PairingUiState>(PairingUiState.Idle)
    val state: StateFlow<PairingUiState> = _state.asStateFlow()

    private val _dialogVisible = MutableStateFlow(false)
    val dialogVisible: StateFlow<Boolean> = _dialogVisible.asStateFlow()

    private var pending: Pending? = null
    private var eventsJob: Job? = null
    private var expiryJob: Job? = null
    private var retryJob: Job? = null

    private data class Pending(
        val friendId: UUID,
        val peerId: com.lgtm.core.model.PeerId,
        val name: String,
    )

    private companion object {
        const val REQUEST_TTL_MS = 120_000L
    }

    /** Starts the app-wide pairing listener. Idempotent. */
    fun start() {
        if (eventsJob != null) return
        network.setPairingActive(true)
        eventsJob = scope.launch {
            network.pairingEvents.collect(::onEvent)
        }
    }

    /** Stops listening when the account is locked or the radio cannot run. */
    fun stop() {
        eventsJob?.cancel()
        eventsJob = null
        network.setPairingActive(false)
        reset()
    }

    suspend fun myPayload(): String = profile.qrPayload()

    /**
     * Stores a scanned QR as PENDING_OUT and starts the request. The network
     * queues the signed request if the link is not secured yet.
     */
    suspend fun scan(raw: String): Result<Friend> {
        if (!radioReady()) {
            val error = IllegalStateException(
                "Bluetooth is off. Turn it on to find and pair with someone nearby.",
            )
            log("scan blocked: Bluetooth is off")
            return Result.failure(error)
        }
        return runCatching {
            retryJob?.cancel()
            expiryJob?.cancel()
            pending?.let { old -> contacts.deleteFriend(old.friendId) }
            pending = null
            val friend = contacts.addFromQr(raw.trim())
            val contact = contacts.findByFriendId(friend.friendId)
                ?: error("The scanned contact was not stored")
            pending = Pending(friend.friendId, contact.activePeerId, friend.displayName)
            _state.value = PairingUiState.Waiting(contact, requestSent = false)
            _dialogVisible.value = true
            val myName = (profile.session.first() as? AccountSession.Unlocked)?.profile?.displayName
                ?.takeIf { it.isNotBlank() }
                ?: "Syna"
            val result = network.requestPairing(contact.activePeerId, myName)
            _state.value = PairingUiState.Waiting(
                contact = contact,
                requestSent = result is SendResult.Sent,
            )
            log("scan stored ${contact.activePeerId.hint}; request=${if (result is SendResult.Sent) "sent" else "queued"}")
            if (result !is SendResult.Sent) armRetry(contact)
            armExpiry()
            friend
        }.onFailure { error ->
            _state.value = PairingUiState.Error(error.message ?: "Could not add that contact")
            _dialogVisible.value = true
        }
    }

    suspend fun accept(request: PairingEvent.Request): Result<Unit> = runCatching {
        val result = network.acceptPairing(request.from, request.nonce)
        if (result !is SendResult.Sent) {
            error("Could not send the pairing accept")
        }
        contacts.addIncomingRequest(
            PublicIdentity(request.from, request.publicKey),
            request.displayName,
        )
        contacts.setPairingState(request.from, PairingState.MUTUAL)
        network.refreshTrust()
        val contact = contacts.findByActivePeerId(request.from)
            ?: error("The paired contact was not stored")
        expiryJob?.cancel()
        retryJob?.cancel()
        _state.value = PairingUiState.Accepted(contact)
        _dialogVisible.value = true
    }.onFailure { error ->
        _state.value = PairingUiState.Error(error.message ?: "Could not accept the request")
        _dialogVisible.value = true
    }

    suspend fun decline(request: PairingEvent.Request) {
        network.declinePairing(request.from, request.nonce)
        expiryJob?.cancel()
        retryJob?.cancel()
        _state.value = PairingUiState.Declined(request.displayName, byMe = true)
        _dialogVisible.value = true
    }

    /** Cancels our outgoing request and asks the other phone to dismiss it. */
    suspend fun cancel() {
        val active = pending
        if (active == null) {
            clear()
            return
        }
        network.cancelPairing(active.peerId)
        contacts.deleteFriend(active.friendId)
        pending = null
        expiryJob?.cancel()
        retryJob?.cancel()
        _state.value = PairingUiState.Cancelled(active.name, byMe = true)
        _dialogVisible.value = true
    }

    fun dismiss() {
        _dialogVisible.value = false
    }

    fun open() {
        if (_state.value !is PairingUiState.Idle) _dialogVisible.value = true
    }

    /** Closes a terminal status without starting another operation. */
    fun clear() {
        pending = null
        expiryJob?.cancel()
        retryJob?.cancel()
        _state.value = PairingUiState.Idle
        _dialogVisible.value = false
    }

    fun reset() {
        pending = null
        expiryJob?.cancel()
        retryJob?.cancel()
        _state.value = PairingUiState.Idle
        _dialogVisible.value = false
    }

    private fun armRetry(contact: FriendContact) {
        retryJob?.cancel()
        retryJob = scope.launch {
            network.peers.collect { peers ->
                if (_state.value !is PairingUiState.Waiting) return@collect
                if (peers[contact.activePeerId] == PeerState.CONNECTING) {
                    network.requestPairing(contact.activePeerId, contact.friend.displayName)
                    retryJob?.cancel()
                }
            }
        }
    }

    private fun armExpiry() {
        expiryJob?.cancel()
        val active = pending ?: return
        expiryJob = scope.launch {
            kotlinx.coroutines.delay(REQUEST_TTL_MS)
            if (_state.value is PairingUiState.Waiting) {
                network.cancelPairing(active.peerId)
                contacts.deleteFriend(active.friendId)
                pending = null
                retryJob?.cancel()
                _state.value = PairingUiState.Expired(active.name)
                _dialogVisible.value = true
            }
        }
    }

    private suspend fun onEvent(event: PairingEvent) {
        when (event) {
            is PairingEvent.Request -> {
                _state.value = PairingUiState.Incoming(event)
                _dialogVisible.value = true
            }

            is PairingEvent.Accepted -> {
                contacts.setPairingState(event.from, PairingState.MUTUAL)
                network.refreshTrust()
                val contact = contacts.findByActivePeerId(event.from)
                pending = null
                expiryJob?.cancel()
                retryJob?.cancel()
                log("pairing accepted by ${event.from.hint}")
                if (contact != null) {
                    _state.value = PairingUiState.Accepted(contact)
                } else {
                    _state.value = PairingUiState.Error("The paired contact was not stored")
                }
                _dialogVisible.value = true
            }

            is PairingEvent.Declined -> {
                val name = pending?.name ?: "The other person"
                pending?.let { contacts.deleteFriend(it.friendId) }
                pending = null
                expiryJob?.cancel()
                retryJob?.cancel()
                _state.value = PairingUiState.Declined(name)
                _dialogVisible.value = true
            }

            is PairingEvent.Cancelled -> {
                val name = pending?.name
                    ?: (_state.value as? PairingUiState.Incoming)?.request?.displayName
                    ?: "The other person"
                pending?.let { contacts.deleteFriend(it.friendId) }
                pending = null
                expiryJob?.cancel()
                retryJob?.cancel()
                _state.value = PairingUiState.Cancelled(name)
                _dialogVisible.value = true
            }
        }
    }
}
