package com.lgtm.core.network.session

import org.junit.Assert.assertEquals
import org.junit.Test

class BackoffTest {

    @Test
    fun `doubles from 1 s up to 30 s and resets on success`() {
        val backoff = Backoff()
        assertEquals(0, backoff.delayMs("a1b2c3d4"))

        val seen = (1..7).map { backoff.failed("a1b2c3d4"); backoff.delayMs("a1b2c3d4") }
        assertEquals(listOf(1_000L, 2_000, 4_000, 8_000, 16_000, 30_000, 30_000), seen)
        assertEquals(0, backoff.delayMs("ffff0000"))             // per friend

        backoff.succeeded("a1b2c3d4")
        assertEquals(0, backoff.delayMs("a1b2c3d4"))
    }
}
