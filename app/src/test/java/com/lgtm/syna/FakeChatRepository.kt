package com.lgtm.syna

import com.lgtm.core.data.model.DeliveryKey
import com.lgtm.core.data.model.DeliveryStatus
import com.lgtm.core.data.model.Message
import com.lgtm.core.data.model.MessageDelivery
import com.lgtm.core.data.model.MessageDirection
import com.lgtm.core.data.model.MessageSearchHit
import com.lgtm.core.data.model.MessageSearchPage
import com.lgtm.core.data.repository.ChatRepository
import com.lgtm.core.data.repository.MessageDeliveryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID

/** In-memory chat and delivery repositories for ViewModel and matcher tests. */
class FakeChatRepository : ChatRepository, MessageDeliveryRepository {

    private val timelines = MutableStateFlow<Map<UUID, List<Message>>>(emptyMap())
    private val deliveries = MutableStateFlow<Map<UUID, Map<UUID, MessageDelivery>>>(emptyMap())

    /** When set, [enqueueDirectMessage] throws instead of persisting. */
    var enqueueFailure: Throwable? = null

    /** Text of every message successfully enqueued, oldest first. */
    val enqueuedTexts = mutableListOf<String>()

    override fun observeDirectMessages(friendId: UUID): Flow<List<Message>> =
        timelines.map { it[friendId].orEmpty() }

    override fun observeLatestDirectMessages(): Flow<Map<UUID, Message>> =
        timelines.map { byFriend ->
            buildMap {
                byFriend.forEach { (friendId, messages) ->
                    latest(messages)?.let { put(friendId, it) }
                }
            }
        }

    override fun observeDirectDeliveries(friendId: UUID): Flow<Map<UUID, MessageDelivery>> =
        deliveries.map { it[friendId].orEmpty() }

    override fun searchMessages(query: String, offset: Int, pageSize: Int): Flow<MessageSearchPage> =
        timelines.map { byFriend ->
            val text = query.trim()
            if (text.isEmpty()) return@map MessageSearchPage.Empty
            val all = byFriend.flatMap { (friendId, messages) ->
                messages.filter { it.bodyText.contains(text, ignoreCase = true) }
                    .map { MessageSearchHit(friendId, it) }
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
        enqueueFailure?.let { throw it }
        require(text.isNotBlank()) { "Enter a message" }
        val now = System.currentTimeMillis()
        val message = Message(
            messageId = UUID.randomUUID(),
            conversationId = friendId,
            direction = MessageDirection.OUT,
            bodyText = text,
            sentAtMs = now,
            createdAtMs = now,
            replyToMessageId = replyToMessageId,
        )
        timelines.update { it + (friendId to (it[friendId].orEmpty() + message)) }
        deliveries.update { all ->
            val forFriend = all[friendId].orEmpty()
            val delivery = MessageDelivery(DeliveryKey(message.messageId, friendId))
            all + (friendId to (forFriend + (message.messageId to delivery)))
        }
        enqueuedTexts += text
        return message
    }

    /** Replaces a friend's timeline, for tests that need pre-existing history. */
    fun seedTimeline(friendId: UUID, messages: List<Message>) {
        timelines.update { it + (friendId to messages) }
    }

    /** Moves one outgoing message through the delivery states. */
    fun setDeliveryStatus(friendId: UUID, messageId: UUID, status: DeliveryStatus) {
        deliveries.update { all ->
            all.mapValues { (id, byMessage) ->
                if (id != friendId) {
                    byMessage
                } else {
                    byMessage + (
                        messageId to MessageDelivery(
                            key = DeliveryKey(messageId, friendId),
                            status = status,
                            deliveredAtMs = if (status == DeliveryStatus.DELIVERED) {
                                System.currentTimeMillis()
                            } else {
                                null
                            },
                        )
                    )
                }
            }
        }
    }

    private fun latest(messages: List<Message>): Message? =
        messages.maxWithOrNull(compareBy<Message> { it.createdAtMs }.thenBy { it.messageId })
}
