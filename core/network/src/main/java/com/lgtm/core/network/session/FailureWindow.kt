package com.lgtm.core.network.session

/**
 * Rate limit for handshakes (plan 5.5): at most [limit] failures per key within [windowMs].
 * A failure is any connection that ended before it was secured. Not thread-safe: used only from
 * the network's command loop.
 */
internal class FailureWindow(
    private val clock: () -> Long,
    private val limit: Int = 3,
    private val windowMs: Long = 60_000,
) {
    private val failures = mutableMapOf<String, ArrayDeque<Long>>()

    fun record(key: String) {
        prune(key).addLast(clock())
    }

    /** 0 if another attempt is allowed now, else how many ms until it is. */
    fun waitMs(key: String): Long {
        val times = prune(key)
        return if (times.size < limit) 0 else times.first() + windowMs - clock()
    }

    private fun prune(key: String): ArrayDeque<Long> {
        val times = failures.getOrPut(key) { ArrayDeque() }
        val now = clock()
        while (times.isNotEmpty() && times.first() + windowMs <= now) times.removeFirst()
        return times
    }
}
