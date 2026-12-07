package com.lgtm.syna.ui.screen.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.data.model.AttachmentUpload
import com.lgtm.core.data.model.DeliveryStatus
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.model.Message
import com.lgtm.core.data.model.MessageDelivery
import com.lgtm.core.data.model.MessageDirection
import com.lgtm.core.data.repository.AttachmentRepository
import com.lgtm.core.data.repository.ChatRepository
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.data.repository.LastKnownLocationRepository
import com.lgtm.core.data.repository.MessageDeliveryRepository
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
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

class ChatViewModel(
    contacts: ContactRepository,
    private val chat: ChatRepository,
    private val attachments: AttachmentRepository,
    deliveries: MessageDeliveryRepository,
    private val network: SynaNetwork,
    location: LocationSource,
    locations: LastKnownLocationRepository,
    val friendId: UUID,
) : ViewModel() {
    val peers: StateFlow<Map<PeerId, PeerState>> = network.peers

    /** The contact this thread belongs to; null only until the contacts query resolves. */
    val friend: StateFlow<FriendContact?> = contacts.observeContacts()
        .map { list -> list.firstOrNull { it.friend.friendId == friendId && it.friend.pairingState == com.lgtm.core.data.model.PairingState.MUTUAL } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Persisted direct messages, oldest first. */
    val messages: StateFlow<List<Message>> = chat.observeDirectMessages(friendId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Outgoing delivery state keyed by message id; incoming messages have no row. */
    val deliveries: StateFlow<Map<UUID, MessageDelivery>> =
        deliveries.observeDirectDeliveries(friendId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** The device's current fix, used for the live header distance and waypoint card. */
    val myLocation: StateFlow<GeoFix?> = location.updates()
        .map<GeoFix, GeoFix?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The contact's last saved fix; null until the radio delivers one. */
    val peerFix: StateFlow<GeoFix?> = locations.observeLastKnownLocation(friendId)
        .map { it?.fix }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _actionStatus = MutableStateFlow<String?>(null)

    /** Transient confirmation line for composer actions; null when idle. */
    val actionStatus: StateFlow<String?> = _actionStatus.asStateFlow()

    private val _sendError = MutableStateFlow<String?>(null)

    /** Queue failure from the local chat repository; null after a successful send. */
    val sendError: StateFlow<String?> = _sendError.asStateFlow()

    fun nameOf(): String = friend.value?.friend?.displayName ?: "Unknown contact"

    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { enqueue(trimmed) }
    }

    /** Persists an outgoing message and its PENDING delivery, surfacing repository errors. */
    internal suspend fun enqueue(text: String): Result<Message> {
        _sendError.value = null
        return runCatching { chat.enqueueDirectMessage(friendId, text) }
            .onFailure { failure ->
                _sendError.value = failure.message?.takeIf { it.isNotBlank() }
                    ?: "Could not queue message"
            }
    }

    /** Stores picked files as one message and lets the attachment worker own transport. */
    fun attachMany(files: List<AttachmentUpload>) {
        if (files.isEmpty()) return
        viewModelScope.launch {
            _sendError.value = null
            runCatching { attachments.enqueueAttachments(friendId, files) }
                .onFailure { failure ->
                    _sendError.value = failure.message?.takeIf { it.isNotBlank() }
                        ?: "Could not attach files"
                }
        }
    }

    fun attach(fileName: String, mimeType: String, bytes: ByteArray) {
        attachMany(listOf(AttachmentUpload(fileName, mimeType, bytes)))
    }

    suspend fun attachmentBytes(attachmentId: UUID): ByteArray? =
        attachments.attachmentBytes(attachmentId)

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

/** Incoming messages never show a delivery state; only outgoing rows have one. */
fun deliveryStatusFor(
    message: Message,
    deliveries: Map<UUID, MessageDelivery>,
): DeliveryStatus? = if (message.direction == MessageDirection.OUT) {
    deliveries[message.messageId]?.status
} else {
    null
}
