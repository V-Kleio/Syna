package com.lgtm.core.network.protocol

import java.nio.ByteBuffer

/**
 * One Nearby BYTES payload (plan 6.1):
 *
 *     offset 0  version  1 byte   0x01
 *     offset 1  type     1 byte   see [FrameType]
 *     offset 2  seq      8 bytes  big-endian; 0 for handshake frames
 *     offset 10 body     n bytes
 */
internal class Frame(val type: FrameType, val seq: Long, body: ByteArray) {
    private val bodyBytes = body.copyOf()
    val body: ByteArray get() = bodyBytes.copyOf()
    val header: ByteArray get() = header(type, seq)

    fun encode(): ByteArray = header + bodyBytes

    override fun toString() = "Frame($type, seq=$seq, ${bodyBytes.size} body bytes)"

    companion object {
        const val VERSION: Byte = 0x01
        const val HEADER_SIZE = 10

        fun header(type: FrameType, seq: Long): ByteArray {
            require(seq >= 0) { "seq must be >= 0" }
            return ByteBuffer.allocate(HEADER_SIZE).put(VERSION).put(type.code).putLong(seq).array()
        }

        /** Never throws: untrusted bytes from the radio map to a [Decoded] result. */
        fun decode(bytes: ByteArray): Decoded {
            if (bytes.size < HEADER_SIZE) return Decoded.Malformed
            if (bytes[0] != VERSION) return Decoded.UnsupportedVersion(bytes[0].toInt() and 0xff)
            val type = FrameType.of(bytes[1]) ?: return Decoded.Malformed
            val seq = ByteBuffer.wrap(bytes, 2, 8).long
            if (seq < 0) return Decoded.Malformed   // top bit set: never sent by us (counters stop far below)
            return Decoded.Ok(Frame(type, seq, bytes.copyOfRange(HEADER_SIZE, bytes.size)))
        }
    }

    sealed interface Decoded {
        data class Ok(val frame: Frame) : Decoded
        data class UnsupportedVersion(val version: Int) : Decoded
        data object Malformed : Decoded
    }
}

internal enum class FrameType(val code: Byte) {
    HS1(0x01),
    HS2(0x02),
    HS3(0x03),
    REJECT(0x04),
    DATA(0x10);

    companion object {
        fun of(code: Byte): FrameType? = entries.firstOrNull { it.code == code }
    }
}
