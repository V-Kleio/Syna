package com.lgtm.core.network.session

import org.junit.Assert.assertEquals
import org.junit.Test

class FailureWindowTest {

    private var now = 0L
    private val window = FailureWindow(clock = { now })

    @Test
    fun `three failures in a minute block until the oldest expires`() {
        window.record("ep1")
        now = 10_000
        window.record("ep1")
        now = 20_000
        assertEquals(0, window.waitMs("ep1"))
        window.record("ep1")

        assertEquals(40_000, window.waitMs("ep1"))          // the first failure (t=0) expires at t=60s
        assertEquals(0, window.waitMs("ep2"))               // per endpoint
        now = 60_000
        assertEquals(0, window.waitMs("ep1"))
    }
}
