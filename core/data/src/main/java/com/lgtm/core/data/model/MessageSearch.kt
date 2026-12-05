package com.lgtm.core.data.model

import java.util.UUID

/** One persisted message that matched a search, plus the friend whose thread owns it. */
data class MessageSearchHit(
    val friendId: UUID,
    val message: Message,
)

/**
 * A page of local message search results.
 *
 * [totalChats] and [totalMessages] are the full counts for the query, not counts of
 * this page, so the UI can show an honest "1 of N chats" counter while paging.
 */
data class MessageSearchPage(
    val hits: List<MessageSearchHit>,
    val totalChats: Int,
    val totalMessages: Int,
    val hasMore: Boolean,
) {
    companion object {
        val Empty = MessageSearchPage(emptyList(), 0, 0, false)
    }
}
