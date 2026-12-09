package com.lgtm.core.data.integration

import java.util.UUID

/** Repeats an unacknowledged message with capped exponential backoff. */
internal class OutboxRetryWindow(
    private val retryDelayMs: Long,
    private val maxRetryDelayMs: Long = 60_000L,
) {
    private val attempted = mutableMapOf<UUID, Long>()
    private val delays = mutableMapOf<UUID, Long>()

    fun isEligible(id: UUID, now: Long): Boolean = (attempted[id] ?: Long.MIN_VALUE) <= now

    fun recordAttempt(id: UUID, now: Long) {
        val delay = if (id in attempted) {
            ((delays[id] ?: retryDelayMs) * 2).coerceAtMost(maxRetryDelayMs)
        } else {
            retryDelayMs
        }
        delays[id] = delay
        attempted[id] = now + delay
    }

    fun discard(id: UUID) {
        attempted[id] = Long.MAX_VALUE
        delays.remove(id)
    }

    fun retain(ids: Set<UUID>) {
        attempted.keys.retainAll(ids)
        delays.keys.retainAll(ids)
    }

    fun nextRetryAt(): Long? = attempted.values.filter { it != Long.MAX_VALUE }.minOrNull()
}
