package com.lgtm.core.network.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class FingerprintsTest {

    @Test
    fun `PeerId is the first 16 bytes of SHA-256 as lowercase hex`() {
        // SHA-256("abc") = ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad (FIPS 180-2 vector)
        assertEquals("ba7816bf8f01cfea414140de5dae2223", peerIdFor("abc".encodeToByteArray()).value)
    }

    @Test
    fun `safety code does not depend on argument order`() {
        val a = byteArrayOf(1, 2, 3)
        val b = byteArrayOf(-1, 2, 3)   // 0xff sorts after 0x01: bytes compare as unsigned
        assertEquals(safetyCode(a, b), safetyCode(b, a))
        assertNotEquals(safetyCode(a, b), safetyCode(a, a))
    }
}
