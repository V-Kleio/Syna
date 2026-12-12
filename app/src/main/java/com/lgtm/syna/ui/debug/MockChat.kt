package com.lgtm.syna.ui.debug

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.data.model.Attachment
import com.lgtm.core.data.model.AttachmentChunk
import com.lgtm.core.data.model.AttachmentPolicy
import com.lgtm.core.data.model.AttachmentStatus
import com.lgtm.core.data.model.AttachmentUpload
import com.lgtm.core.data.model.DeliveryKey
import com.lgtm.core.data.model.DeliveryStatus
import com.lgtm.core.data.model.Friend
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.model.Message
import com.lgtm.core.data.model.MessageDelivery
import com.lgtm.core.data.model.MessageDirection
import com.lgtm.core.data.model.MessageSearchHit
import com.lgtm.core.data.model.MessageSearchPage
import com.lgtm.core.data.model.PairingState
import com.lgtm.core.data.repository.AttachmentRepository
import com.lgtm.core.data.repository.ChatRepository
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.data.repository.IncomingAttachmentSaved
import com.lgtm.core.data.repository.MessageDeliveryRepository
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PublicIdentity
import com.lgtm.core.network.fake.FakeFriend
import com.lgtm.core.network.fake.FakeSynaNetwork
import com.lgtm.syna.ui.screen.chat.ChatScreenContent
import com.lgtm.syna.ui.screen.chat.ChatViewModel
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Debug-only one-person chat. The real [ChatScreenContent] is used, but every repository
 * is in memory, so there is no Room write, no radio, and no second phone.
 */
@Composable
fun MockChatScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val friend = DebugFixtures.mina
    val store = remember(friend.friend.friendId) {
        MockChatStore(scope, friend.friend.friendId)
    }
    val contacts = remember(friend) { MockContactRepository(friend) }
    val network = remember {
        val fakeFriend = FakeFriend(
            identity = PublicIdentity(DebugFixtures.minaPeerId, ByteArray(0)),
            displayName = friend.friend.displayName,
            greeting = "",
            home = GeoFix(lat = 37.6588, lon = 126.9778, accuracyM = 8f, fixTime = 0L),
        )
        FakeSynaNetwork(scope, friends = listOf(fakeFriend)).apply { seedDemo() }
    }
    var showPeerDetails by remember { mutableStateOf(false) }
    val vm = viewModel(key = "mock-chat-${friend.friend.friendId}") {
        ChatViewModel(
            contacts = contacts,
            chat = store,
            attachments = store,
            deliveries = store,
            network = network,
            friendId = friend.friend.friendId,
        )
    }

    ChatScreenContent(
        vm = vm,
        friendId = friend.friend.friendId,
        onBack = onBack,
        onTrack = {},
        onOpenPeerDetails = { showPeerDetails = true },
    )

    if (showPeerDetails) {
        MockPeerDetailsDialog(
            friend = friend,
            onDismiss = { showPeerDetails = false },
        )
    }
}

@Composable
private fun MockPeerDetailsDialog(
    friend: FriendContact,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SynaSurfaceHigh,
        title = { Text(friend.friend.displayName, style = SynaType.Title, color = SynaTextHi) },
        text = {
            Column {
                Text("Peer ID", style = SynaType.Caption, color = SynaTextLo)
                Spacer(Modifier.height(4.dp))
                Text(friend.activePeerId.value, style = SynaType.MonoMeta, color = SynaTextHi)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Debug mock contact. No Room, network, or second device is used.",
                    style = SynaType.Body,
                    color = SynaTextLo,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = SynaTextHi)
            }
        },
    )
}

/** A fixed contact, without touching the trust store. */
private class MockContactRepository(
    private val contact: FriendContact,
) : ContactRepository {
    private val state = MutableStateFlow(listOf(contact))

    override fun observeContacts(): Flow<List<FriendContact>> = state

    override suspend fun findByActivePeerId(peerId: PeerId): FriendContact? =
        contact.takeIf { it.activePeerId == peerId }

    override suspend fun findByFriendId(friendId: UUID): FriendContact? =
        contact.takeIf { it.friend.friendId == friendId }

    override suspend fun addFromQr(rawQr: String): Friend =
        error("Mock chat does not create contacts")

    override suspend fun addIncomingRequest(identity: PublicIdentity, displayName: String): Friend =
        error("Mock chat does not create contacts")

    override suspend fun setPairingState(peerId: PeerId, state: PairingState) = Unit

    override suspend fun renameFriend(friendId: UUID, displayName: String) = Unit

    override suspend fun restoreFriendName(friendId: UUID) = Unit

    override suspend fun deleteFriend(friendId: UUID) = Unit
}

/**
 * In-memory chat, delivery and attachment repositories. Text and files are only local;
 * delivery states are simulated so the bubble ticks remain useful in the mock.
 */
internal class MockChatStore(
    private val scope: CoroutineScope,
    private val friendId: UUID,
) : ChatRepository, MessageDeliveryRepository, AttachmentRepository {
    private val now = System.currentTimeMillis()
    private val incoming = Message(
        messageId = UUID.randomUUID(),
        conversationId = friendId,
        direction = MessageDirection.IN,
        bodyText = "Are you near the north gate?",
        sentAtMs = now - 4 * 60_000L,
        createdAtMs = now - 4 * 60_000L,
        senderFriendId = friendId,
        receivedAtMs = now - 4 * 60_000L + 250L,
    )
    private val short = outgoing("Two minutes away.", now - 3 * 60_000L)
    private val long = outgoing(
        "Long message: the trail forks after the creek, so take the left path where " +
            "the old fence starts. I will wait by the north gate until the radio picks " +
            "you up again.",
        now - 2 * 60_000L,
    )
    private val queued = outgoing("Queued until the next hop comes back.", now - 30_000L)

    private val timelines = MutableStateFlow<Map<UUID, List<Message>>>(
        mapOf(friendId to listOf(incoming, short, long, queued)),
    )
    private val deliveries = MutableStateFlow<Map<UUID, Map<UUID, MessageDelivery>>>(
        mapOf(
            friendId to mapOf(
                short.messageId to delivery(short.messageId, DeliveryStatus.DELIVERED),
                long.messageId to delivery(long.messageId, DeliveryStatus.SENT),
                queued.messageId to delivery(queued.messageId, DeliveryStatus.PENDING),
            ),
        ),
    )
    private val attachmentRows = MutableStateFlow<Map<UUID, List<Attachment>>>(emptyMap())
    private val attachmentBytes = mutableMapOf<UUID, ByteArray>()

    override fun observeDirectMessages(friendId: UUID): Flow<List<Message>> =
        timelines.map { it[friendId].orEmpty() }

    override fun observeLatestDirectMessages(): Flow<Map<UUID, Message>> =
        timelines.map { byFriend -> byFriend.mapValues { (_, messages) -> messages.last() } }

    override fun observeDirectDeliveries(friendId: UUID): Flow<Map<UUID, MessageDelivery>> =
        deliveries.map { it[friendId].orEmpty() }

    override fun searchMessages(query: String, offset: Int, pageSize: Int): Flow<MessageSearchPage> =
        timelines.map { byFriend ->
            val text = query.trim()
            if (text.isEmpty()) return@map MessageSearchPage.Empty
            val all = byFriend.flatMap { (id, messages) ->
                messages.filter { it.bodyText.contains(text, ignoreCase = true) }
                    .map { MessageSearchHit(id, it) }
            }.sortedByDescending { it.message.createdAtMs }
            val page = all.drop(offset).take(pageSize.coerceIn(1, 100))
            MessageSearchPage(
                hits = page,
                totalChats = all.map { it.friendId }.distinct().size,
                totalMessages = all.size,
                hasMore = offset + page.size < all.size,
            )
        }

    override suspend fun enqueueDirectMessage(
        friendId: UUID,
        text: String,
        replyToMessageId: UUID?,
    ): Message {
        require(text.isNotBlank()) { "Enter a message" }
        val message = outgoing(text.trim(), System.currentTimeMillis(), replyToMessageId)
        append(message)
        scheduleDelivery(message.messageId)
        return message
    }

    override suspend fun enqueueAttachments(
        friendId: UUID,
        uploads: List<AttachmentUpload>,
    ): Message {
        require(uploads.isNotEmpty()) { "Choose at least one file" }
        require(uploads.size <= AttachmentPolicy.MAX_FILES_PER_MESSAGE) {
            "Attach at most ${AttachmentPolicy.MAX_FILES_PER_MESSAGE} files"
        }
        require(uploads.sumOf { it.bytes.size.toLong() } <= AttachmentPolicy.MAX_TOTAL_BYTES_PER_MESSAGE) {
            "The selected files are too large together"
        }
        val messageId = UUID.randomUUID()
        val rows = uploads.map { upload ->
            AttachmentPolicy.requireValid(upload.fileName, upload.mimeType, upload.bytes)
            val id = UUID.randomUUID()
            attachmentBytes[id] = upload.bytes
            Attachment(
                id = id,
                messageId = messageId,
                fileName = upload.fileName,
                mimeType = upload.mimeType,
                byteSize = upload.bytes.size.toLong(),
                sha256 = AttachmentPolicy.sha256(upload.bytes),
                kind = AttachmentPolicy.kindFor(upload.mimeType)
                    ?: error("Unsupported file type"),
                status = AttachmentStatus.PENDING,
                chunkCount = AttachmentPolicy.chunkCount(upload.bytes.size.toLong()),
                chunkSize = AttachmentPolicy.CHUNK_BYTES,
                transferredBytes = 0L,
            )
        }
        val message = Message(
            messageId = messageId,
            conversationId = friendId,
            direction = MessageDirection.OUT,
            bodyText = "",
            sentAtMs = System.currentTimeMillis(),
            createdAtMs = System.currentTimeMillis(),
            attachments = rows,
        )
        append(message)
        attachmentRows.update { it + (friendId to (it[friendId].orEmpty() + rows)) }
        scheduleDelivery(message.messageId)
        return message
    }

    override fun observeAttachments(friendId: UUID): Flow<Map<UUID, List<Attachment>>> =
        attachmentRows.map { rows ->
            rows[friendId].orEmpty().groupBy { it.messageId }
        }

    override suspend fun attachmentBytes(attachmentId: UUID): ByteArray? =
        attachmentBytes[attachmentId]

    override suspend fun pendingAttachmentChunks(friendId: UUID): List<AttachmentChunk> = emptyList()

    override suspend fun acknowledgeAttachmentChunk(
        attachmentId: UUID,
        chunkIndex: Int,
        receivedAtMs: Long,
    ) = Unit

    override suspend fun acknowledgeAttachmentReceipt(
        attachmentId: UUID,
        ok: Boolean,
        reason: String?,
        receivedAtMs: Long,
    ) = Unit

    override suspend fun saveIncomingAttachmentChunk(
        from: PeerId,
        chunk: AttachmentChunk,
        receivedAtMs: Long,
    ): IncomingAttachmentSaved? = null

    private fun outgoing(text: String, atMs: Long, replyToMessageId: UUID? = null) = Message(
        messageId = UUID.randomUUID(),
        conversationId = friendId,
        direction = MessageDirection.OUT,
        bodyText = text,
        sentAtMs = atMs,
        createdAtMs = atMs,
        replyToMessageId = replyToMessageId,
    )

    private fun append(message: Message) {
        timelines.update { it + (friendId to (it[friendId].orEmpty() + message)) }
        deliveries.update { all ->
            all + (friendId to (all[friendId].orEmpty() + (message.messageId to delivery(message.messageId, DeliveryStatus.PENDING))))
        }
    }

    private fun scheduleDelivery(messageId: UUID) {
        scope.launch {
            delay(650)
            setDelivery(messageId, DeliveryStatus.SENT)
            delay(900)
            setDelivery(messageId, DeliveryStatus.DELIVERED)
        }
    }

    private fun setDelivery(messageId: UUID, status: DeliveryStatus) {
        deliveries.update { all ->
            val forFriend = all[friendId].orEmpty()
            all + (friendId to (forFriend + (messageId to delivery(messageId, status))))
        }
        if (status == DeliveryStatus.DELIVERED) {
            timelines.update { all ->
                all.mapValues { (_, messages) ->
                    messages.map { message ->
                        if (message.messageId != messageId) {
                            message
                        } else {
                            message.copy(
                                attachments = message.attachments.map {
                                    if (it.status == AttachmentStatus.PENDING) {
                                        it.copy(status = AttachmentStatus.DELIVERED, transferredBytes = it.byteSize)
                                    } else {
                                        it
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    private fun delivery(messageId: UUID, status: DeliveryStatus) = MessageDelivery(
        key = DeliveryKey(messageId, friendId),
        status = status,
        deliveredAtMs = if (status == DeliveryStatus.DELIVERED) System.currentTimeMillis() else null,
    )
}
