package com.lgtm.core.data.integration

import java.util.UUID

/** An initial attempt and one retry per message for the lifetime of one secured connection. */
internal class OutboxRetryWindow(private val retryDelayMs: Long) {
    private val attempted = mutableMapOf<UUID, Long>()

    fun isEligible(id: UUID, now: Long): Boolean = (attempted[id] ?: Long.MIN_VALUE) <= now

    fun recordAttempt(id: UUID, now: Long) {
        attempted[id] = if (id in attempted) Long.MAX_VALUE else now + retryDelayMs
    }

    fun discard(id: UUID) {
        attempted[id] = Long.MAX_VALUE
    }

    fun retain(ids: Set<UUID>) {
        attempted.keys.retainAll(ids)
    }

    fun nextRetryAt(): Long? = attempted.values.filter { it != Long.MAX_VALUE }.minOrNull()
}
