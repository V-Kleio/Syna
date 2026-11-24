package com.lgtm.core.network.session

/**
 * Reconnect backoff (plan 7.4): after a failed or dropped connection, wait 1 s, then 2 s, 4 s, ...
 * up to 30 s before dialling that friend again; back to no wait after a success. Keyed by friend
 * hint, because the same phone comes back under a new endpoint ID. Not thread-safe: used only
 * from the network's command loop.
 */
internal class Backoff(
    private val firstMs: Long = 1_000,
    private val maxMs: Long = 30_000,
) {
    private val delays = mutableMapOf<String, Long>()

    /** How long to wait before the next attempt; 0 if the last one did not fail. */
    fun delayMs(key: String): Long = delays[key] ?: 0

    fun failed(key: String) {
        delays[key] = ((delays[key] ?: 0) * 2).coerceIn(firstMs, maxMs)
    }

    fun succeeded(key: String) {
        delays.remove(key)
    }
}
