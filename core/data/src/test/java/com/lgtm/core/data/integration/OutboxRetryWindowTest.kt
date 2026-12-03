package com.lgtm.core.data.integration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class OutboxRetryWindowTest {
    @Test
    fun oneRetryIsEligibleAfterTheDelayAndTheNextConnectionResetsTheLimit() {
        val id = UUID.randomUUID()
        val window = OutboxRetryWindow(11_000L)
        assertTrue(window.isEligible(id, 100))
        window.recordAttempt(id, 100)
        assertFalse(window.isEligible(id, 11_099))
        assertEquals(11_100L, window.nextRetryAt())
        assertTrue(window.isEligible(id, 11_100))
        window.recordAttempt(id, 11_100)
        assertFalse(window.isEligible(id, 30_000))
        assertNull(window.nextRetryAt())
        assertTrue(OutboxRetryWindow(11_000L).isEligible(id, 30_000))
    }

    @Test
    fun acknowledgedRowsDoNotKeepTheirRetryTimer() {
        val id = UUID.randomUUID()
        val window = OutboxRetryWindow(11_000L)
        window.recordAttempt(id, 100)
        window.retain(emptySet())
        assertNull(window.nextRetryAt())
    }
}
