package com.lgtm.core.data.repository

import com.lgtm.core.data.model.Message
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** Provides offline direct chat history and enqueueing for the unlocked account. */
interface ChatRepository {
    /** Observes a friend's timeline, oldest first by local creation time and message UUID. */
    fun observeDirectMessages(friendId: UUID): Flow<List<Message>>

    /** Observes the latest message per friend using the same ordering as the timeline. */
    fun observeLatestDirectMessages(): Flow<Map<UUID, Message>>

    /**
     * Resolves or creates the friend's direct conversation and inserts the outgoing message
     * plus its PENDING delivery in one transaction. Returns the persisted message with its
     * generated UUID. A successful return means the message is queued for delivery.
     */
    suspend fun enqueueDirectMessage(friendId: UUID, text: String): Message
}
