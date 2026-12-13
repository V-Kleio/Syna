package com.lgtm.core.data.integration

import android.os.SystemClock
import com.lgtm.core.data.model.AttachmentChunk
import com.lgtm.core.data.model.OutboxEntry
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.core.data.repository.AttachmentRepository
import com.lgtm.core.data.repository.RoomChatRepository
import com.lgtm.core.data.repository.RoomContactRepository
import com.lgtm.core.data.repository.RoomLastKnownLocationRepository
import com.lgtm.core.data.repository.RoomProfileRepository
import com.lgtm.core.data.repository.canonicalChatId
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.Incoming
import com.lgtm.core.network.api.NetworkSession
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.api.SendResult
import com.lgtm.core.network.api.SynaNetwork
import com.lgtm.core.sensors.LocationSource
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import java.util.UUID

internal class ChatConnection(
    private val network: SynaNetwork,
    private val profile: RoomProfileRepository,
    private val contacts: RoomContactRepository,
    private val chat: RoomChatRepository,
    private val attachments: AttachmentRepository,
    private val locations: RoomLastKnownLocationRepository,
    private val locationSource: LocationSource,
    private val onNewMessage: suspend (friendId: UUID, senderName: String, text: String, sentAtMs: Long) -> Unit = { _, _, _, _ -> },
    // Allow the network's 10-second acknowledgement timeout to elapse before retrying.
    private val retryDelayMs: Long = 11_000,
) {
    suspend fun run(session: NetworkSession) = coroutineScope {
        val listeners = mutableListOf(
            launch(start = CoroutineStart.UNDISPATCHED) {
                network.incoming.collect { event ->
                    val receivedAt = System.currentTimeMillis()
                    when (event) {
                        is Incoming.Chat -> chat.saveIncoming(event, receivedAt)?.let { saved ->
                            onNewMessage(saved.friendId, saved.displayName, event.text, event.sentAt)
                        }
                        is Incoming.Location -> locations.saveIncoming(event, receivedAt)
                        is Incoming.Attachment -> {
                            attachments.saveIncomingAttachmentChunk(event.from, event.toChunk(), receivedAt)
                                ?.takeIf { it.complete }
                                ?.let { saved ->
                                    network.send(
                                        event.from,
                                        Outgoing.AttachmentReceipt(
                                            saved.attachmentId.toString(),
                                            saved.messageId.toString(),
                                            saved.ok,
                                            saved.error,
                                        ),
                                    )
                                    onNewMessage(
                                        saved.friendId, saved.displayName,
                                        "Sent you a file: ${saved.fileName}", event.sentAt,
                                    )
                                }
                        }
                        is Incoming.AttachmentReceipt -> {
                            canonicalChatId(event.attachmentId)?.let { attachmentId ->
                                attachments.acknowledgeAttachmentReceipt(
                                    attachmentId,
                                    event.ok,
                                    event.reason,
                                    receivedAt,
                                )
                            }
                        }
                    }
                }
            },
            launch(start = CoroutineStart.UNDISPATCHED) {
                network.deliveryReports.collect { report ->
                    if (report.delivered) {
                        val ack = parseAttachmentAck(report.messageId)
                        if (ack != null) {
                            attachments.acknowledgeAttachmentChunk(ack.first, ack.second, System.currentTimeMillis())
                        } else {
                            canonicalChatId(report.messageId)?.let { chat.acknowledge(it, report.to, System.currentTimeMillis()) }
                        }
                    }
                }
            },
        )
        var started = false
        try {
            network.start(session)
            started = true
            listeners += launch { watchSecuredContacts() }
            listeners += launch { LocationSharing(network, profile, locationSource).run() }
            merge(
                profile.session.filter { it !is AccountSession.Unlocked }.map { Unit },
                network.status.dropWhile { it == NetworkStatus.Stopped }.filter { it == NetworkStatus.Stopped }.map { Unit },
            ).first()
        } finally {
            listeners.forEach { it.cancel() }
            if (started) network.stop()
            withContext(NonCancellable) { listeners.joinAll() }
        }
    }

    private suspend fun watchSecuredContacts() = coroutineScope {
        val workers = mutableMapOf<Pair<PeerId, UUID>, Job>()
        combine(network.peers, contacts.observeContacts()) { peers, saved ->
            saved.filter { peers[it.activePeerId] == PeerState.SECURED }
                .map { it.activePeerId to it.friend.friendId }.toSet()
        }.collect { secured ->
            for (gone in workers.keys - secured) workers.remove(gone)?.cancelAndJoin()
            for ((peer, friend) in secured - workers.keys) workers[peer to friend] = launch { drain(peer, friend) }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun drain(peerId: PeerId, friendId: UUID) = coroutineScope {
        val attachmentWorker = launch { drainAttachments(peerId, friendId) }
        val changes = Channel<List<OutboxEntry>>(Channel.CONFLATED)
        val observer = launch { chat.observeUnacknowledged(friendId).collect { changes.send(it) } }
        val window = OutboxRetryWindow(retryDelayMs)
        try {
            var queue = changes.receive()
            while (true) {
                queue = changes.tryReceive().getOrNull() ?: queue
                window.retain(queue.mapTo(mutableSetOf()) { it.message.messageId })
                val now = SystemClock.elapsedRealtime()
                val ready = queue.firstOrNull { window.isEligible(it.message.messageId, now) }
                if (ready == null) {
                    val next = window.nextRetryAt()
                    queue = if (next == null) changes.receive() else select {
                        changes.onReceive { it }
                        onTimeout((next - SystemClock.elapsedRealtime()).coerceAtLeast(0L)) { queue }
                    }
                    continue
                }

                val attempt = chat.beginAttempt(ready.delivery.key, peerId, System.currentTimeMillis())
                val message = ready.message
                if (attempt == null) {
                    window.discard(message.messageId)
                    continue
                }
                val result = network.send(
                    peerId,
                    Outgoing.Chat(
                        message.messageId.toString(),
                        message.bodyText,
                        message.sentAtMs,
                        message.replyToMessageId?.toString(),
                    ),
                )
                window.recordAttempt(message.messageId, SystemClock.elapsedRealtime())
                if (result == SendResult.Sent) chat.markSent(ready.delivery.key, peerId, attempt)
            }
        } finally {
            attachmentWorker.cancel()
            observer.cancel()
            changes.cancel()
        }
    }

    /**
     * Sends one pending chunk at a time. A missing ACK leaves the row pending, so the next
     * pass retries it; duplicates are harmless because the receiver stores by chunk index.
     */
    private suspend fun drainAttachments(peerId: PeerId, friendId: UUID) {
        while (true) {
            try {
                val chunk = attachments.pendingAttachmentChunks(friendId).firstOrNull()
                if (chunk == null) {
                    delay(800)
                    continue
                }
                val result = network.send(peerId, chunk.toOutgoing())
                when {
                    result is SendResult.Sent -> awaitChunkAck(friendId, chunk)
                    result is SendResult.Error -> delay(2_000)
                    else -> delay(1_000)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                delay(2_000)
            }
        }
    }

    /**
     * The sender may only advance after this chunk is acknowledged. Sending the next
     * chunk every 80 ms used to retransmit the same chunk several times while its ACK
     * was still in flight, flooding the link and leaving the progress bar near zero.
     */
    private suspend fun awaitChunkAck(friendId: UUID, chunk: AttachmentChunk) {
        val deadline = SystemClock.elapsedRealtime() + CHUNK_ACK_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val stillPending = attachments.pendingAttachmentChunks(friendId).any {
                it.attachmentId == chunk.attachmentId && it.index == chunk.index
            }
            if (!stillPending) return
            delay(100)
        }
    }

    private companion object {
        const val CHUNK_ACK_TIMEOUT_MS = 5_000L
    }
}

private fun AttachmentChunk.toOutgoing() = Outgoing.Attachment(
    attachmentId.toString(), messageId.toString(), fileName, mimeType, byteSize, sha256,
    index, count, data, sentAtMs,
)

private fun Incoming.Attachment.toChunk() = AttachmentChunk(
    UUID.fromString(attachmentId), UUID.fromString(messageId), fileName, mimeType, byteSize,
    sha256, index, count, data, sentAt,
)

private fun parseAttachmentAck(id: String): Pair<UUID, Int>? {
    if (!id.startsWith("att:")) return null
    val parts = id.split(':')
    if (parts.size != 3) return null
    val attachmentId = runCatching { UUID.fromString(parts[1]) }.getOrNull() ?: return null
    val index = parts[2].toIntOrNull() ?: return null
    return attachmentId to index
}
