package com.lgtm.core.network.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameTest {

    @Test
    fun `header layout is version, type, big-endian seq`() {
        val bytes = Frame(FrameType.DATA, 0x0102030405060708L, byteArrayOf(9, 9)).encode()
        assertArrayEquals(byteArrayOf(1, 0x10, 1, 2, 3, 4, 5, 6, 7, 8, 9, 9), bytes)
    }

    @Test
    fun `round trip`() {
        val decoded = Frame.decode(Frame(FrameType.HS2, 0, byteArrayOf(1, 2, 3)).encode())
        val frame = (decoded as Frame.Decoded.Ok).frame
        assertEquals(FrameType.HS2, frame.type)
        assertEquals(0L, frame.seq)
        assertArrayEquals(byteArrayOf(1, 2, 3), frame.body)
    }

    @Test
    fun `empty body is allowed`() {
        assertTrue(Frame.decode(Frame.header(FrameType.HS3, 0)) is Frame.Decoded.Ok)
    }

    @Test
    fun `bad input never throws`() {
        assertEquals(Frame.Decoded.Malformed, Frame.decode(ByteArray(0)))
        assertEquals(Frame.Decoded.Malformed, Frame.decode(ByteArray(9) { 1 }))
        assertEquals(Frame.Decoded.UnsupportedVersion(2), Frame.decode(byteArrayOf(2, 0x10, 0, 0, 0, 0, 0, 0, 0, 0)))
        assertEquals(Frame.Decoded.Malformed, Frame.decode(byteArrayOf(1, 0x7f, 0, 0, 0, 0, 0, 0, 0, 0)))
        assertEquals(Frame.Decoded.Malformed, Frame.decode(byteArrayOf(1, 0x10, -128, 0, 0, 0, 0, 0, 0, 0)))
    }
}
