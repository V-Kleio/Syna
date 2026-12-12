package com.lgtm.core.data.repository

import com.lgtm.core.data.model.Message
import com.lgtm.core.data.model.MessageSearchHit
import com.lgtm.core.data.model.MessageSearchPage
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** Provides offline direct chat history and enqueueing for the unlocked account. */
interface ChatRepository {
    /** Observes a friend's timeline, oldest first by local creation time and message UUID. */
    fun observeDirectMessages(friendId: UUID): Flow<List<Message>>

    /** Observes the latest message per friend using the same ordering as the timeline. */
    fun observeLatestDirectMessages(): Flow<Map<UUID, Message>>

    /**
     * Searches persisted direct-message bodies for [query], newest first.
     *
     * [totalChats] and [totalMessages] describe the full match set while [pageSize]
     * and [offset] bound only the returned page. A blank query returns
     * [MessageSearchPage.Empty] without touching the database.
     */
    fun searchMessages(
        query: String,
        offset: Int = 0,
        pageSize: Int = 30,
    ): Flow<MessageSearchPage>

    /**
     * Resolves or creates the friend's direct conversation and inserts the outgoing message
     * plus its PENDING delivery in one transaction. Returns the persisted message with its
     * generated UUID. A successful return means the message is queued for delivery.
     */
    suspend fun enqueueDirectMessage(
        friendId: UUID,
        text: String,
        replyToMessageId: UUID? = null,
    ): Message
}
