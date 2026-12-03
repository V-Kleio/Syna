package com.lgtm.core.data.model

import java.util.UUID

data class DeliveryKey(val messageId: UUID, val recipientFriendId: UUID)

enum class DeliveryStatus { PENDING, SENT, DELIVERED }

/**
 * Delivery state for one outgoing message and one friend. For a direct conversation the
 * recipient must be the conversation's friend. SENT means handed to the network, and
 * DELIVERED means a valid acknowledgement arrived. DELIVERED is terminal.
 */
data class MessageDelivery(
    val key: DeliveryKey,
    val status: DeliveryStatus = DeliveryStatus.PENDING,
    val attemptCount: Int = 0,
    val lastAttemptAtMs: Long? = null,
    val deliveredAtMs: Long? = null,
) {
    init {
        require(attemptCount >= 0) { "Attempt count must be non-negative" }
        require((status == DeliveryStatus.DELIVERED) == (deliveredAtMs != null)) {
            "Delivery timestamp must match DELIVERED status"
        }
    }
}

/** An eligible delivery joined with the original outgoing content for a retry. */
data class OutboxEntry(val delivery: MessageDelivery, val message: Message)
