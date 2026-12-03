package com.lgtm.core.data.repository

import com.lgtm.core.data.model.DeliveryKey
import com.lgtm.core.data.model.MessageDelivery
import com.lgtm.core.data.model.OutboxEntry
import com.lgtm.core.model.PeerId
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** Read access to per-recipient delivery state for chat UI. */
interface MessageDeliveryRepository {
    /** Observes outgoing delivery state for a friend, keyed by message UUID. */
    fun observeDirectDeliveries(friendId: UUID): Flow<Map<UUID, MessageDelivery>>
}

/** Session worker access to pending and unacknowledged outgoing deliveries. */
internal interface OutboxRepository {
    /**
     * Observes PENDING and SENT rows ordered by message creation time and message UUID.
     * Emissions include messages enqueued while the recipient is already secured.
     */
    fun observeUnacknowledged(recipientFriendId: UUID): Flow<List<OutboxEntry>>

    /**
     * Atomically records an attempt for an eligible delivery whose recipient is still
     * associated with [expectedPeerId]. Returns the incremented attempt count, or null if
     * the row no longer qualifies. The worker serializes sends for each friend.
     */
    suspend fun beginAttempt(key: DeliveryKey, expectedPeerId: PeerId, attemptedAtMs: Long): Int?

    /**
     * Applies a successful network handoff only if the attempt number and active peer still
     * match. DELIVERED is preserved. A failure or timeout leaves the row eligible for retry.
     */
    suspend fun markSent(key: DeliveryKey, expectedPeerId: PeerId, attemptCount: Int)

    /**
     * Accepts a positive ACK only when [acknowledgedPeerId] maps to the delivery recipient's
     * current verified identity and an outgoing attempt exists. An ACK can arrive before
     * [markSent]. Duplicate ACKs preserve the first delivery timestamp.
     */
    suspend fun acknowledge(messageId: UUID, acknowledgedPeerId: PeerId, receivedAtMs: Long)
}
