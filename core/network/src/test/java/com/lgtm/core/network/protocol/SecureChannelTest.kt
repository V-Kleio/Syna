package com.lgtm.core.network.protocol

import com.lgtm.core.network.protocol.SecureChannel.DropReason
import com.lgtm.core.network.protocol.SecureChannel.Opened
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SecureChannelTest {

    private val kAB = ByteArray(32) { it.toByte() }
    private val kBA = ByteArray(32) { (100 + it).toByte() }

    // A sends with kAB and receives with kBA; B is the mirror image.
    private fun alice() = SecureChannel(sendKey = kAB, receiveKey = kBA)
    private fun bob() = SecureChannel(sendKey = kBA, receiveKey = kAB)

    private fun Opened.text(): String = when (this) {
        is Opened.Ok -> plaintext.decodeToString()
        else -> fail("expected Ok, got $this") as Nothing
    }

    @Test
    fun `1000 messages each way`() {
        val a = alice()
        val b = bob()
        repeat(1_000) { i ->
            assertEquals("a$i", b.open(a.seal("a$i".encodeToByteArray())).text())
            assertEquals("b$i", a.open(b.seal("b$i".encodeToByteArray())).text())
        }
    }

    @Test
    fun `seq counts up from 0 and equal plaintexts encrypt differently`() {
        val a = alice()
        val f0 = a.seal("same".encodeToByteArray())
        val f1 = a.seal("same".encodeToByteArray())
        assertEquals(0L, (Frame.decode(f0) as Frame.Decoded.Ok).frame.seq)
        assertEquals(1L, (Frame.decode(f1) as Frame.Decoded.Ok).frame.seq)
        assertFalse(f0.copyOfRange(10, f0.size).contentEquals(f1.copyOfRange(10, f1.size)))
    }

    @Test
    fun `flipping any single bit of a frame is detected`() {
        val frame = alice().seal("hi".encodeToByteArray())
        for (bit in 0 until frame.size * 8) {
            val tampered = frame.copyOf()
            tampered[bit / 8] = (tampered[bit / 8].toInt() xor (1 shl (bit % 8))).toByte()
            val result = bob().open(tampered)
            assertTrue("bit $bit: $result", result !is Opened.Ok)
        }
        assertEquals("hi", bob().open(frame).text())   // the untouched frame still opens
    }

    @Test
    fun `a frame cannot be opened by its own sender or with another key`() {
        val a = alice()
        val frame = a.seal("hi".encodeToByteArray())
        assertEquals(Opened.Dropped(DropReason.BAD_TAG), a.open(frame))       // reflected back to A
        val stranger = SecureChannel(sendKey = kBA, receiveKey = ByteArray(32) { 7 })
        assertEquals(Opened.Dropped(DropReason.BAD_TAG), stranger.open(frame))
    }

    @Test
    fun `replayed and duplicated frames are dropped`() {
        val a = alice()
        val b = bob()
        val frame = a.seal("once".encodeToByteArray())
        assertEquals("once", b.open(frame).text())
        assertEquals(Opened.Dropped(DropReason.REPLAY), b.open(frame))
    }

    @Test
    fun `reordered frames are accepted, too-old ones are dropped`() {
        val a = alice()
        val b = bob()
        val frames = List(70) { a.seal("m$it".encodeToByteArray()) }
        assertEquals("m2", b.open(frames[2]).text())
        assertEquals("m0", b.open(frames[0]).text())
        assertEquals("m1", b.open(frames[1]).text())
        assertEquals("m69", b.open(frames[69]).text())
        assertEquals(Opened.Dropped(DropReason.REPLAY), b.open(frames[3]))   // 66 behind: outside the window
        assertEquals("m10", b.open(frames[10]).text())
    }

    @Test
    fun `a forged frame does not move the replay window`() {
        val a = alice()
        val b = bob()
        val real = a.seal("real".encodeToByteArray())
        val forged = Frame.header(FrameType.DATA, 1_000) + ByteArray(20)
        assertEquals(Opened.Dropped(DropReason.BAD_TAG), b.open(forged))
        assertEquals("real", b.open(real).text())     // seq 0 is still acceptable
    }

    @Test
    fun `three bad tags close the channel`() {
        val a = alice()
        val b = bob()
        val good = a.seal("good".encodeToByteArray())
        val bad = good.copyOf().also { it[it.size - 1] = (it[it.size - 1].toInt() xor 1).toByte() }

        assertEquals(Opened.Dropped(DropReason.BAD_TAG), b.open(bad))
        assertEquals(Opened.Dropped(DropReason.BAD_TAG), b.open(bad))
        assertEquals(Opened.Closed, b.open(bad))
        assertTrue(b.isClosed)
        assertEquals(Opened.Closed, b.open(good))
        assertThrows(IllegalStateException::class.java) { b.seal("x".encodeToByteArray()) }
    }

    @Test
    fun `non-DATA and malformed frames are dropped without counting as tag failures`() {
        val b = bob()
        repeat(5) {
            assertEquals(Opened.Dropped(DropReason.NOT_DATA), b.open(Frame(FrameType.HS1, 0, ByteArray(5)).encode()))
            assertEquals(Opened.Dropped(DropReason.MALFORMED), b.open(ByteArray(3)))
        }
        assertFalse(b.isClosed)
    }

    @Test
    fun `close wipes the channel`() {
        val a = alice()
        a.close()
        assertThrows(IllegalStateException::class.java) { a.seal(ByteArray(1)) }
        assertArrayEquals(ByteArray(32) { it.toByte() }, kAB)   // the caller's array is a separate copy
    }

    @Test
    fun `send and receive keys must differ`() {
        assertThrows(IllegalArgumentException::class.java) { SecureChannel(kAB, kAB.copyOf()) }
    }
}
