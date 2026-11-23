package com.lgtm.core.network.protocol

import java.nio.ByteBuffer
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * An established session with one friend: AES-256-GCM DATA frames (plan 6.2 and 6.3).
 *
 * - One key per direction (from the handshake), so both sides can count seq from 0.
 * - GCM nonce = 4 zero bytes ‖ seq. seq only goes up, so a (key, nonce) pair is never reused,
 *   which is the one rule GCM must never break.
 * - AAD (authenticated but not encrypted) = the 10-byte header: changing version, type or seq in
 *   transit makes the tag check fail.
 * - 3 tag failures close the channel; the caller then disconnects and handshakes again.
 *
 * Thread-safe. Never log what goes in or comes out of here.
 */
internal class SecureChannel(sendKey: ByteArray, receiveKey: ByteArray) {

    init {
        require(sendKey.size == KEY_SIZE && receiveKey.size == KEY_SIZE) { "AES-256 keys must be 32 bytes" }
        require(!sendKey.contentEquals(receiveKey)) { "Send and receive keys must differ" }
    }

    private val sendKey = sendKey.copyOf()
    private val receiveKey = receiveKey.copyOf()
    private var nextSendSeq = 0L
    private val window = ReplayWindow()
    private var tagFailures = 0

    var isClosed = false
        @Synchronized get
        private set

    /** Encrypts [plaintext] into a complete DATA frame. @throws IllegalStateException when closed or worn out. */
    @Synchronized
    fun seal(plaintext: ByteArray): ByteArray {
        check(!isClosed) { "Channel is closed" }
        check(nextSendSeq <= MAX_SEQ) { "Too many frames on one key; handshake again" }
        val seq = nextSendSeq++
        val header = Frame.header(FrameType.DATA, seq)
        val cipher = cipher(Cipher.ENCRYPT_MODE, sendKey, seq, header)
        return header + cipher.doFinal(plaintext)
    }

    /** Checks and decrypts one received frame. Never throws for bad input. */
    @Synchronized
    fun open(bytes: ByteArray): Opened {
        if (isClosed) return Opened.Closed
        val frame = when (val decoded = Frame.decode(bytes)) {
            is Frame.Decoded.Ok -> decoded.frame
            else -> return Opened.Dropped(DropReason.MALFORMED)
        }
        if (frame.type != FrameType.DATA) return Opened.Dropped(DropReason.NOT_DATA)
        if (!window.canAccept(frame.seq)) return Opened.Dropped(DropReason.REPLAY)

        val plaintext = try {
            cipher(Cipher.DECRYPT_MODE, receiveKey, frame.seq, frame.header).doFinal(frame.body)
        } catch (e: AEADBadTagException) {
            if (++tagFailures >= MAX_TAG_FAILURES) {
                close()
                return Opened.Closed
            }
            return Opened.Dropped(DropReason.BAD_TAG)
        }
        window.markSeen(frame.seq)
        return Opened.Ok(plaintext)
    }

    /**
     * Ends the session (plan 6.5). The key arrays are zeroed; copies the JVM made inside Cipher
     * objects cannot be wiped reliably, so we only drop our references to them.
     */
    @Synchronized
    fun close() {
        isClosed = true
        sendKey.fill(0)
        receiveKey.fill(0)
    }

    private fun cipher(mode: Int, key: ByteArray, seq: Long, aad: ByteArray): Cipher {
        val nonce = ByteBuffer.allocate(NONCE_SIZE).putInt(0).putLong(seq).array()
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
            updateAAD(aad)
        }
    }

    sealed interface Opened {
        class Ok(val plaintext: ByteArray) : Opened {
            override fun toString() = "Ok(${plaintext.size} bytes)"
        }
        data class Dropped(val reason: DropReason) : Opened
        /** Closed now or earlier: disconnect and handshake again. */
        data object Closed : Opened
    }

    enum class DropReason { MALFORMED, NOT_DATA, REPLAY, BAD_TAG }

    companion object {
        const val KEY_SIZE = 32
        const val TAG_BITS = 128
        private const val NONCE_SIZE = 12
        const val MAX_TAG_FAILURES = 3

        /** Far below any GCM limit; a session never gets near it, but the check costs nothing. */
        const val MAX_SEQ = (1L shl 32) - 1
    }
}
