package com.lgtm.core.data.model

import com.lgtm.core.network.api.Outgoing
import java.util.UUID

enum class MessageDirection { IN, OUT }

/**
 * Persisted chat content. [messageId] stays stable across retries and duplicate incoming
 * messages. [sentAtMs] comes from the sender, [receivedAtMs] is the local receipt time,
 * and [createdAtMs] is the local insertion time used for the timeline.
 *
 * For incoming direct chat, persistence must verify that [senderFriendId] matches the friend
 * on the conversation. Outgoing rows represent the local user.
 */
data class Message(
    val messageId: UUID,
    val conversationId: UUID,
    val direction: MessageDirection,
    val bodyText: String,
    val sentAtMs: Long,
    val createdAtMs: Long,
    val senderFriendId: UUID? = null,
    val receivedAtMs: Long? = null,
    val attachments: List<Attachment> = emptyList(),
    val replyToMessageId: UUID? = null,
) {
    /** Compatibility accessor for the common one-file case. */
    val attachment: Attachment? get() = attachments.firstOrNull()

    init {
        require(bodyText.length <= Outgoing.Chat.MAX_CHAT_CHARS) {
            "Chat text must be at most ${Outgoing.Chat.MAX_CHAT_CHARS} characters"
        }
        require(
            when (direction) {
                MessageDirection.IN -> senderFriendId != null && receivedAtMs != null
                MessageDirection.OUT -> senderFriendId == null && receivedAtMs == null
            },
        ) { "Sender and receipt timestamp are required for incoming messages only" }
    }
}
