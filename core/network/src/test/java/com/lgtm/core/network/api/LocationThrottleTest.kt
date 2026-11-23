package com.lgtm.core.network.api

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationThrottleTest {

    private val throttle = LocationThrottle()
    private val metreOfLatitude = 1.0 / 111_195                // degrees per metre going north

    private fun fixNorth(metres: Double) = Outgoing.Location(37.5665 + metres * metreOfLatitude, 126.978, 5f, 0)

    @Test
    fun `sends the first fix, then on 10 m of movement or every 30 s`() {
        assertTrue(throttle.shouldSend(fixNorth(0.0), nowMs = 0))
        assertFalse(throttle.shouldSend(fixNorth(5.0), nowMs = 5_000))      // 5 m: not yet
        assertTrue(throttle.shouldSend(fixNorth(11.0), nowMs = 10_000))     // 11 m from the last sent
        assertFalse(throttle.shouldSend(fixNorth(11.0), nowMs = 39_999))    // standing still
        assertTrue(throttle.shouldSend(fixNorth(11.0), nowMs = 40_000))     // 30 s heartbeat
    }

    @Test
    fun `reset sends the next fix at once`() {
        throttle.shouldSend(fixNorth(0.0), nowMs = 0)
        throttle.reset()
        assertTrue(throttle.shouldSend(fixNorth(0.0), nowMs = 1))
    }
}
