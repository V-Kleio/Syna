package com.lgtm.core.data.repository

import androidx.room.withTransaction
import com.lgtm.core.data.local.ConversationEntity
import com.lgtm.core.data.local.MessageDeliveryEntity
import com.lgtm.core.data.local.MessageEntity
import com.lgtm.core.data.local.SynaDatabase
import com.lgtm.core.data.model.DeliveryKey
import com.lgtm.core.data.model.DeliveryStatus
import com.lgtm.core.data.model.Message
import com.lgtm.core.data.model.MessageDelivery
import com.lgtm.core.data.model.MessageDirection
import com.lgtm.core.data.model.MessageSearchHit
import com.lgtm.core.data.model.MessageSearchPage
import com.lgtm.core.data.model.OutboxEntry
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
import java.util.UUID

internal class RoomChatRepository(
    private val database: SynaDatabase,
    private val profile: RoomProfileRepository,
) : ChatRepository, MessageDeliveryRepository, OutboxRepository {
    private val dao = database.chatDao()
    private val friends = database.friendDao()

    override fun observeDirectMessages(friendId: UUID): Flow<List<Message>> =
        observeUnlocked(emptyList()) { dao.observeTimeline(friendId.toString()).map { rows -> rows.map { it.toMessage() } } }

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

    override suspend fun enqueueDirectMessage(friendId: UUID, text: String): Message = profile.whileUnlocked {
        require(text.isNotBlank() && text.length <= Outgoing.Chat.MAX_CHAT_CHARS) { "Enter a message of up to 4000 characters" }
        database.withTransaction {
            val recipient = friendId.toString()
            check(friends.exists(recipient)) { "Contact does not exist" }
            val now = System.currentTimeMillis()
            val conversation = conversationFor(recipient, now)
            val message = MessageEntity(
                UUID.randomUUID().toString(), conversation.conversationId, null, "OUT", text, now, null, now,
            )
            dao.insertMessage(message)
            dao.insertDelivery(MessageDeliveryEntity(message.messageId, recipient))
            message.toMessage()
        }
    }

    internal suspend fun saveIncoming(chat: Incoming.Chat, receivedAtMs: Long): IncomingChatSaved? {
        val id = canonicalChatId(chat.messageId) ?: return null
        if (chat.text.length > Outgoing.Chat.MAX_CHAT_CHARS) return null
        return profile.ifUnlocked {
            database.withTransaction {
                val friend = friends.findByPeerId(chat.from.value) ?: return@withTransaction null
                if (dao.messageExists(id.toString())) return@withTransaction null
                val conversation = conversationFor(friend.friendId, receivedAtMs)
                dao.insertMessage(MessageEntity(
                    id.toString(), conversation.conversationId, friend.friendId, "IN", chat.text,
                    chat.sentAt, receivedAtMs, receivedAtMs,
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

    private fun MessageEntity.toMessage() = Message(
        UUID.fromString(messageId), UUID.fromString(conversationId), MessageDirection.valueOf(direction),
        bodyText, sentAtMs, createdAtMs, senderFriendId?.let(UUID::fromString), receivedAtMs,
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
