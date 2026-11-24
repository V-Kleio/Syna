package com.lgtm.core.network.protocol

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplayWindowTest {

    private val window = ReplayWindow()

    private fun accept(seq: Long): Boolean = window.canAccept(seq).also { if (it) window.markSeen(seq) }

    @Test
    fun `in-order frames are accepted once`() {
        for (seq in 0L..200L) assertTrue(accept(seq))
        assertFalse(accept(200))
        assertFalse(accept(150))
    }

    @Test
    fun `reordered frames inside the window are accepted once`() {
        assertTrue(accept(10))
        assertTrue(accept(7))
        assertTrue(accept(9))
        assertFalse(accept(7))
        assertTrue(accept(8))
        assertFalse(accept(10))
    }

    @Test
    fun `frames 64 or more behind the highest are dropped`() {
        assertTrue(accept(100))
        assertTrue(accept(100 - 63))          // oldest slot still inside the window
        assertFalse(window.canAccept(100 - 64))
        assertFalse(window.canAccept(0))
    }

    @Test
    fun `a big jump forgets the old window but keeps old seqs out`() {
        assertTrue(accept(1))
        assertTrue(accept(1_000))
        assertFalse(window.canAccept(1))
        assertTrue(accept(999))
        assertFalse(accept(999))
    }

    @Test
    fun `negative seq is never accepted`() {
        assertFalse(window.canAccept(-1))
    }
}
