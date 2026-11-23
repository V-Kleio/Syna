package com.lgtm.core.network.protocol

/**
 * Sliding replay window of 64 sequence numbers (plan 6.3), the same method as IPsec and DTLS.
 *
 * Remembers the highest seq seen and, in a 64-bit bitmap, which of the 63 before it were seen
 * (bit i set = seq `highest - i` seen). Accepts a seq above the highest, or inside the window and
 * not seen yet; drops everything else. That catches duplicates and replays but still allows frames
 * that arrive slightly out of order.
 *
 * Call [markSeen] only after the frame decrypted successfully, so forged frames cannot move the window.
 */
internal class ReplayWindow {
    private var highest = -1L
    private var seen = 0L

    fun canAccept(seq: Long): Boolean {
        if (seq < 0) return false
        if (seq > highest) return true
        val offset = highest - seq
        return offset < SIZE && (seen and (1L shl offset.toInt())) == 0L
    }

    fun markSeen(seq: Long) {
        require(canAccept(seq)) { "seq $seq was not acceptable" }
        if (seq > highest) {
            val shift = seq - highest
            seen = if (shift >= SIZE) 0L else seen shl shift.toInt()
            seen = seen or 1L
            highest = seq
        } else {
            seen = seen or (1L shl (highest - seq).toInt())
        }
    }

    companion object {
        const val SIZE = 64
    }
}
