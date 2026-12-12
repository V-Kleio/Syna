package com.lgtm.core.data.repository

import androidx.room.withTransaction
import com.lgtm.core.data.local.AttachmentChunkEntity
import com.lgtm.core.data.local.AttachmentEntity
import com.lgtm.core.data.local.AttachmentProgressRow
import com.lgtm.core.data.local.ConversationEntity
import com.lgtm.core.data.local.MessageDeliveryEntity
import com.lgtm.core.data.local.MessageEntity
import com.lgtm.core.data.local.PendingAttachmentChunkRow
import com.lgtm.core.data.local.SynaDatabase
import com.lgtm.core.data.model.DeliveryKey
import com.lgtm.core.data.model.DeliveryStatus
import com.lgtm.core.data.model.Message
import com.lgtm.core.data.model.MessageDelivery
import com.lgtm.core.data.model.MessageDirection
import com.lgtm.core.data.model.MessageSearchHit
import com.lgtm.core.data.model.MessageSearchPage
import com.lgtm.core.data.model.OutboxEntry
import com.lgtm.core.data.model.Attachment
import com.lgtm.core.data.model.AttachmentChunk
import com.lgtm.core.data.model.AttachmentKind
import com.lgtm.core.data.model.AttachmentPolicy
import com.lgtm.core.data.model.AttachmentStatus
import com.lgtm.core.data.model.AttachmentUpload
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.Incoming
import com.lgtm.core.network.api.Outgoing
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.io.ByteArrayOutputStream
import java.util.UUID

internal class RoomChatRepository(
    private val database: SynaDatabase,
    private val profile: RoomProfileRepository,
) : ChatRepository, MessageDeliveryRepository, OutboxRepository, AttachmentRepository {
    private val dao = database.chatDao()
    private val attachments = database.attachmentDao()
    private val friends = database.friendDao()

    override fun observeDirectMessages(friendId: UUID): Flow<List<Message>> =
        observeUnlocked(emptyList()) {
            combine(
                dao.observeTimeline(friendId.toString()),
                attachments.observeForFriend(friendId.toString()),
            ) { rows, attachmentRows ->
                val byMessage = attachmentRows.groupBy { it.attachment.messageId }
                    .mapValues { (_, group) ->
                        group.sortedBy { it.attachment.createdAtMs }.map { it.toAttachment() }
                    }
                rows.map { row -> row.toMessage().copy(attachments = byMessage[row.messageId].orEmpty()) }
            }
        }

    override fun observeLatestDirectMessages(): Flow<Map<UUID, Message>> =
        observeUnlocked(emptyMap()) { dao.observeLatest().map { rows -> rows.associate { UUID.fromString(it.friendId) to it.message.toMessage() } } }

    override fun searchMessages(query: String, offset: Int, pageSize: Int): Flow<MessageSearchPage> {
        val text = query.trim()
        if (text.isEmpty()) return flowOf(MessageSearchPage.Empty)
        val pattern = likePattern(text)
        val limit = pageSize.coerceIn(1, 100)
        val start = offset.coerceAtLeast(0)
        return observeUnlocked(MessageSearchPage.Empty) {
            combine(
                dao.observeSearch(pattern, limit, start),
                dao.observeSearchCounts(pattern),
            ) { rows, counts ->
                val hits = rows.map {
                    MessageSearchHit(UUID.fromString(it.friendId), it.message.toMessage())
                }
                MessageSearchPage(
                    hits = hits,
                    totalChats = counts.totalChats,
                    totalMessages = counts.totalMessages,
                    hasMore = start + hits.size < counts.totalMessages,
                )
            }
        }
    }

    override fun observeDirectDeliveries(friendId: UUID): Flow<Map<UUID, MessageDelivery>> =
        observeUnlocked(emptyMap()) {
            dao.observeDeliveries(friendId.toString()).map { rows -> rows.map { it.toDelivery() }.associateBy { it.key.messageId } }
        }

    override suspend fun enqueueDirectMessage(
        friendId: UUID,
        text: String,
        replyToMessageId: UUID?,
    ): Message = profile.whileUnlocked {
        require(text.isNotBlank() && text.length <= Outgoing.Chat.MAX_CHAT_CHARS) { "Enter a message of up to 4000 characters" }
        database.withTransaction {
            val recipient = friendId.toString()
            check(friends.exists(recipient)) { "Contact does not exist" }
            check(friends.findByFriendId(recipient)?.pairingState == "MUTUAL") {
                "Accept the pairing request before sending messages"
            }
            val now = System.currentTimeMillis()
            val conversation = conversationFor(recipient, now)
            val replyId = replyToMessageId?.takeIf { id ->
                dao.findMessage(id.toString())?.conversationId == conversation.conversationId
            }
            val message = MessageEntity(
                UUID.randomUUID().toString(), conversation.conversationId, null, "OUT", text, now, null, now,
                replyId?.toString(),
            )
            dao.insertMessage(message)
            dao.insertDelivery(MessageDeliveryEntity(message.messageId, recipient))
            message.toMessage()
        }
    }

    // ------------------------------------------------------------------ attachments

    override fun observeAttachments(friendId: UUID): Flow<Map<UUID, List<Attachment>>> =
        observeUnlocked(emptyMap()) {
            attachments.observeForFriend(friendId.toString()).map { rows ->
                rows.groupBy { UUID.fromString(it.attachment.messageId) }
                    .mapValues { (_, group) ->
                        group.sortedBy { it.attachment.createdAtMs }.map { it.toAttachment() }
                    }
            }
        }

    override suspend fun enqueueAttachments(
        friendId: UUID,
        uploads: List<AttachmentUpload>,
    ): Message = profile.whileUnlocked {
        require(uploads.isNotEmpty() && uploads.size <= AttachmentPolicy.MAX_FILES_PER_MESSAGE) {
            "Attach between 1 and ${AttachmentPolicy.MAX_FILES_PER_MESSAGE} files"
        }
        require(uploads.sumOf { it.bytes.size.toLong() } <= AttachmentPolicy.MAX_TOTAL_BYTES_PER_MESSAGE) {
            "The selected files are too large together"
        }
        uploads.forEach { AttachmentPolicy.requireValid(it.fileName, it.mimeType, it.bytes) }
        database.withTransaction {
            val recipient = friendId.toString()
            check(friends.exists(recipient)) { "Contact does not exist" }
            check(friends.findByFriendId(recipient)?.pairingState == "MUTUAL") {
                "Accept the pairing request before sending files"
            }
            val now = System.currentTimeMillis()
            val conversation = conversationFor(recipient, now)
            val messageId = UUID.randomUUID()
            val body = uploads.joinToString(", ") { it.fileName }

            dao.insertMessage(
                MessageEntity(
                    messageId.toString(), conversation.conversationId, null, "OUT",
                    body, now, null, now,
                ),
            )
            val queued = uploads.mapIndexed { index, upload ->
                val attachmentId = UUID.randomUUID()
                val mime = AttachmentPolicy.normalizeMime(upload.mimeType)
                val kind = checkNotNull(AttachmentPolicy.kindFor(mime)) { "Unsupported file type" }
                val chunkCount = AttachmentPolicy.chunkCount(upload.bytes.size.toLong())
                val sha256 = AttachmentPolicy.sha256(upload.bytes)
                val attachment = AttachmentEntity(
                    attachmentId.toString(), messageId.toString(), upload.fileName, mime,
                    upload.bytes.size.toLong(), sha256, kind.name, AttachmentStatus.PENDING.name,
                    chunkCount, AttachmentPolicy.CHUNK_BYTES, now + index,
                )
                attachments.insertAttachment(attachment)
                attachments.insertChunks(
                    (0 until chunkCount).map { index ->
                        val start = index * AttachmentPolicy.CHUNK_BYTES
                        val end = minOf(start + AttachmentPolicy.CHUNK_BYTES, upload.bytes.size)
                        AttachmentChunkEntity(attachmentId.toString(), index, upload.bytes.copyOfRange(start, end))
                    },
                )
                attachment.toAttachment(0, 0)
            }
            dao.findMessage(messageId.toString())?.toMessage()?.copy(attachments = queued)
                ?: error("Queued attachment message disappeared")
        }
    }

    override suspend fun attachmentBytes(attachmentId: UUID): ByteArray? = profile.ifUnlocked {
        val entity = attachments.findAttachment(attachmentId.toString()) ?: return@ifUnlocked null
        val chunks = attachments.chunks(attachmentId.toString())
        if (chunks.size != entity.chunkCount) return@ifUnlocked null
        val output = ByteArrayOutputStream(entity.byteSize.toInt())
        for (chunk in chunks) output.write(chunk.data)
        output.toByteArray()
    }

    override suspend fun pendingAttachmentChunks(friendId: UUID): List<AttachmentChunk> =
        profile.ifUnlocked {
            attachments.pendingChunks(friendId.toString()).map { it.toChunk() }
        } ?: emptyList()

    override suspend fun acknowledgeAttachmentChunk(
        attachmentId: UUID,
        chunkIndex: Int,
        receivedAtMs: Long,
    ) {
        profile.ifUnlocked {
            database.withTransaction {
                attachments.markChunkAcked(attachmentId.toString(), chunkIndex)
                val entity = attachments.findAttachment(attachmentId.toString()) ?: return@withTransaction
                if (attachments.doneChunks(attachmentId.toString()) >= entity.chunkCount &&
                    entity.status == AttachmentStatus.PENDING.name
                ) {
                    attachments.setStatus(attachmentId.toString(), AttachmentStatus.SENT.name)
                }
            }
        }
    }

    override suspend fun acknowledgeAttachmentReceipt(
        attachmentId: UUID,
        ok: Boolean,
        reason: String?,
        receivedAtMs: Long,
    ) {
        profile.ifUnlocked {
            database.withTransaction {
                val entity = attachments.findAttachment(attachmentId.toString()) ?: return@withTransaction
                if (entity.status != AttachmentStatus.PENDING.name &&
                    entity.status != AttachmentStatus.SENT.name
                ) {
                    return@withTransaction
                }
                if (ok) {
                    attachments.setStatus(attachmentId.toString(), AttachmentStatus.DELIVERED.name)
                } else {
                    attachments.setStatus(
                        attachmentId.toString(),
                        AttachmentStatus.FAILED.name,
                        reason?.take(200) ?: "Receiver could not verify the file",
                    )
                }
            }
        }
    }

    override suspend fun saveIncomingAttachmentChunk(
        from: PeerId,
        chunk: AttachmentChunk,
        receivedAtMs: Long,
    ): IncomingAttachmentSaved? = profile.ifUnlocked {
        if (!chunk.isValidIncoming()) return@ifUnlocked null
        database.withTransaction {
            val friend = friends.findByPeerId(from.value) ?: return@withTransaction null
            val attachmentId = chunk.attachmentId.toString()
            val existing = attachments.findAttachment(attachmentId)
            if (existing?.status == AttachmentStatus.RECEIVED.name) return@withTransaction null
            if (existing != null && existing.messageId != chunk.messageId.toString()) {
                return@withTransaction null
            }
            if (existing == null) {
                if (attachments.countForMessage(chunk.messageId.toString()) >= AttachmentPolicy.MAX_FILES_PER_MESSAGE) {
                    return@withTransaction null
                }
                if (!dao.messageExists(chunk.messageId.toString())) {
                    val conversation = conversationFor(friend.friendId, receivedAtMs)
                    dao.insertMessage(
                        MessageEntity(
                            chunk.messageId.toString(), conversation.conversationId, friend.friendId, "IN",
                            chunk.fileName, chunk.sentAtMs, receivedAtMs, receivedAtMs,
                        ),
                    )
                }
                val kind = AttachmentPolicy.kindFor(chunk.mimeType) ?: return@withTransaction null
                attachments.insertAttachment(
                    AttachmentEntity(
                        attachmentId, chunk.messageId.toString(), chunk.fileName,
                        AttachmentPolicy.normalizeMime(chunk.mimeType), chunk.byteSize, chunk.sha256,
                        kind.name, AttachmentStatus.RECEIVING.name, chunk.count,
                        AttachmentPolicy.CHUNK_BYTES, receivedAtMs,
                    ),
                )
            }
            attachments.insertChunk(
                AttachmentChunkEntity(attachmentId, chunk.index, chunk.data, acked = 1),
            )
            val done = attachments.doneChunks(attachmentId)
            val complete = done >= chunk.count
            var ok = false
            var error: String? = null
            if (complete) {
                val received = attachments.chunks(attachmentId)
                val output = ByteArrayOutputStream(chunk.byteSize.toInt())
                received.forEach { output.write(it.data) }
                val actual = output.toByteArray()
                ok = AttachmentPolicy.sha256(actual) == chunk.sha256
                if (ok) {
                    attachments.setStatus(attachmentId, AttachmentStatus.RECEIVED.name)
                } else {
                    error = "File integrity check failed"
                    attachments.setStatus(attachmentId, AttachmentStatus.FAILED.name, error)
                }
            }
            IncomingAttachmentSaved(
                friendId = UUID.fromString(friend.friendId),
                displayName = friend.displayName,
                attachmentId = chunk.attachmentId,
                messageId = chunk.messageId,
                fileName = chunk.fileName,
                complete = complete,
                ok = ok,
                error = error,
            )
        }
    }

    private fun AttachmentChunk.isValidIncoming(): Boolean {
        if (count <= 0 || index !in 0 until count) return false
        if (count != AttachmentPolicy.chunkCount(byteSize)) return false
        if (data.isEmpty() || data.size > AttachmentPolicy.CHUNK_BYTES) return false
        val limit = AttachmentPolicy.limitFor(mimeType) ?: return false
        if (byteSize <= 0L || byteSize > limit) return false
        return sha256.length == 64 && sha256.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }

    internal suspend fun saveIncoming(chat: Incoming.Chat, receivedAtMs: Long): IncomingChatSaved? {
        val id = canonicalChatId(chat.messageId) ?: return null
        if (chat.text.length > Outgoing.Chat.MAX_CHAT_CHARS) return null
        return profile.ifUnlocked {
            database.withTransaction {
                val friend = friends.findByPeerId(chat.from.value) ?: return@withTransaction null
                if (dao.messageExists(id.toString())) return@withTransaction null
                val conversation = conversationFor(friend.friendId, receivedAtMs)
                val replyId = chat.replyTo
                    ?.let(::canonicalChatId)
                    ?.takeIf { reply ->
                        dao.findMessage(reply.toString())?.conversationId == conversation.conversationId
                    }
                dao.insertMessage(MessageEntity(
                    id.toString(), conversation.conversationId, friend.friendId, "IN", chat.text,
                    chat.sentAt, receivedAtMs, receivedAtMs, replyId?.toString(),
                ))
                IncomingChatSaved(UUID.fromString(friend.friendId), friend.displayName)
            }
        }
    }

    override fun observeUnacknowledged(recipientFriendId: UUID): Flow<List<OutboxEntry>> =
        dao.observeOutbox(recipientFriendId.toString()).map { rows ->
            rows.map { OutboxEntry(it.delivery.toDelivery(), it.message.toMessage()) }
        }

    override suspend fun beginAttempt(key: DeliveryKey, expectedPeerId: PeerId, attemptedAtMs: Long): Int? = profile.ifUnlocked {
        database.withTransaction {
            val id = key.messageId.toString()
            val friendId = key.recipientFriendId.toString()
            if (dao.recordAttempt(id, friendId, expectedPeerId.value, attemptedAtMs) == 1) {
                dao.findAttemptCount(id, friendId)
            } else null
        }
    }

    override suspend fun markSent(key: DeliveryKey, expectedPeerId: PeerId, attemptCount: Int) {
        profile.ifUnlocked {
            dao.markSent(key.messageId.toString(), key.recipientFriendId.toString(), expectedPeerId.value, attemptCount)
        }
    }

    override suspend fun acknowledge(messageId: UUID, acknowledgedPeerId: PeerId, receivedAtMs: Long) {
        profile.ifUnlocked { dao.acknowledge(messageId.toString(), acknowledgedPeerId.value, receivedAtMs) }
    }

    private suspend fun conversationFor(friendId: String, now: Long): ConversationEntity =
        dao.findConversation(friendId) ?: ConversationEntity(UUID.randomUUID().toString(), friendId, now)
            .also { dao.insertConversation(it) }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> observeUnlocked(empty: T, query: () -> Flow<T>): Flow<T> = profile.session
        .map { it is AccountSession.Unlocked }.distinctUntilChanged()
        .flatMapLatest { if (it) query() else flowOf(empty) }

    private fun AttachmentEntity.toAttachment(doneChunks: Int, doneBytes: Long) = Attachment(
        id = UUID.fromString(attachmentId),
        messageId = UUID.fromString(messageId),
        fileName = fileName,
        mimeType = mimeType,
        byteSize = byteSize,
        sha256 = sha256,
        kind = AttachmentKind.valueOf(kind),
        status = AttachmentStatus.valueOf(status),
        chunkCount = chunkCount,
        chunkSize = chunkSize,
        transferredBytes = doneBytes,
        error = error,
    )

    private fun AttachmentProgressRow.toAttachment() = attachment.toAttachment(doneChunks, doneBytes)

    private fun PendingAttachmentChunkRow.toChunk() = AttachmentChunk(
        attachmentId = UUID.fromString(attachment.attachmentId),
        messageId = UUID.fromString(attachment.messageId),
        fileName = attachment.fileName,
        mimeType = attachment.mimeType,
        byteSize = attachment.byteSize,
        sha256 = attachment.sha256,
        index = chunkIndex,
        count = attachment.chunkCount,
        data = data,
        sentAtMs = sentAtMs,
    )

    private fun MessageEntity.toMessage() = Message(
        UUID.fromString(messageId), UUID.fromString(conversationId), MessageDirection.valueOf(direction),
        bodyText, sentAtMs, createdAtMs, senderFriendId?.let(UUID::fromString), receivedAtMs,
        replyToMessageId = replyToMessageId?.let(UUID::fromString),
    )

    private fun MessageDeliveryEntity.toDelivery() = MessageDelivery(
        DeliveryKey(UUID.fromString(messageId), UUID.fromString(recipientFriendId)), DeliveryStatus.valueOf(status),
        attemptCount, lastAttemptAtMs, deliveredAtMs,
    )
}

internal data class IncomingChatSaved(val friendId: UUID, val displayName: String)

internal fun canonicalChatId(value: String): UUID? {
    if (value.length != 36) return null
    return try {
        UUID.fromString(value).takeIf { it.toString().equals(value, ignoreCase = true) }
    } catch (_: IllegalArgumentException) {
        null
    }
}

/** Escapes SQL LIKE wildcards and wraps the query for substring matching. */
internal fun likePattern(query: String): String {
    val escaped = query
        .replace("^", "^^")
        .replace("%", "^%")
        .replace("_", "^_")
    return "%$escaped%"
}
