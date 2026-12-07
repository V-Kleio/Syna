package com.lgtm.core.network.protocol

import com.lgtm.core.network.api.PublicIdentity
import com.lgtm.core.network.api.TrustStore
import com.lgtm.core.network.crypto.EphemeralKey
import com.lgtm.core.network.crypto.Hkdf
import com.lgtm.core.network.crypto.IdentitySigner
import com.lgtm.core.network.crypto.P256
import com.lgtm.core.network.crypto.peerIdFor
import com.lgtm.core.network.crypto.sha256
import com.lgtm.core.model.PeerId
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey

/*
 * The 3-message authenticated handshake (plan 5.2 and 5.3), as two state machines: bytes in,
 * a [HandshakeStep] out. No I/O, threads or timers here; step 7 connects them to the transport
 * and adds the 10 s timeout and the rate limit (plan 5.5).
 *
 *   I -> R  HS1 = idPub_I ‖ ephPub_I ‖ nonce_I
 *   R -> I  HS2 = idPub_R ‖ ephPub_R ‖ nonce_R ‖ sig_R   sig_R = Sign_R("syna-v1-R" ‖ H(HS1 ‖ HS2 without sig_R))
 *   I -> R  HS3 = sig_I                                 sig_I = Sign_I("syna-v1-I" ‖ H(HS1 ‖ HS2))
 *
 * HS1/HS2/HS3 in the hashes are the complete frames (header + body) exactly as sent and received,
 * so nothing is re-encoded before a signature check (plan 6.1).
 */

/** A finished handshake: who is on the other end, and the channel for DATA frames. */
internal class SecureSession(val peer: PublicIdentity, val channel: SecureChannel)

internal sealed interface HandshakeStep {
    /** Send [bytes] and wait for the next frame. */
    class Send(val bytes: ByteArray) : HandshakeStep

    /** Done: send [bytes] first if not null, then use [session]. */
    class Secured(val session: SecureSession, val bytes: ByteArray?) : HandshakeStep

    /** Give up and disconnect, after sending [bytes] (a REJECT frame) if not null. */
    class Failed(val reason: HandshakeFailure, val bytes: ByteArray? = null) : HandshakeStep {
        override fun toString() = "Failed($reason)"
    }

    /** An early DATA frame: drop it and keep waiting (plan 5.2 step 6). */
    data object Ignored : HandshakeStep
}

internal enum class HandshakeFailure {
    /** We do not have their key as a contact. */
    NOT_TRUSTED,

    /** They do not have our key: shown as PeerState.NOT_MUTUAL ("ask them to scan your code"). */
    REJECTED_NOT_TRUSTED,

    UNSUPPORTED_VERSION,
    REJECTED_UNSUPPORTED_VERSION,

    /** The initiator reached a different friend than the one it meant to dial. */
    WRONG_PEER,

    BAD_SIGNATURE,

    /** A key that is not a valid P-256 point (invalid-curve attack, or garbage). */
    BAD_KEY,

    /** Our own identity came back to us (a reflected handshake). */
    SELF,

    MALFORMED,

    /** A frame that does not belong in this state. */
    UNEXPECTED,
}

private object Wire {
    const val KEY = P256.ENCODED_LENGTH                // 91
    const val NONCE = 32
    const val CORE = KEY + KEY + NONCE                 // 214: HS1 body, and HS2 body without sig
    const val MIN_SIG = 8
    const val MAX_SIG = 72                             // DER-encoded P-256 ECDSA signature

    val LABEL_R = "syna-v1-R".encodeToByteArray()
    val LABEL_I = "syna-v1-I".encodeToByteArray()
    val INFO_IR = "syna-v1 I->R".encodeToByteArray()
    val INFO_RI = "syna-v1 R->I".encodeToByteArray()

    const val REJECT_NOT_TRUSTED: Byte = 0x01
    const val REJECT_UNSUPPORTED_VERSION: Byte = 0x02

    fun reject(code: Byte) = Frame(FrameType.REJECT, 0, byteArrayOf(code)).encode()

    fun core(identity: ByteArray, ephemeral: ByteArray, nonce: ByteArray) = identity + ephemeral + nonce

    /** Plan 5.3. Z is wiped here. Returns (k_IR, k_RI). */
    fun deriveKeys(z: ByteArray, nonceI: ByteArray, nonceR: ByteArray, transcript: ByteArray): Pair<ByteArray, ByteArray> {
        val salt = nonceI + nonceR
        val kIR = Hkdf.sha256(z, salt, INFO_IR + transcript, SecureChannel.KEY_SIZE)
        val kRI = Hkdf.sha256(z, salt, INFO_RI + transcript, SecureChannel.KEY_SIZE)
        z.fill(0)
        return kIR to kRI
    }

    fun channel(sendKey: ByteArray, receiveKey: ByteArray): SecureChannel =
        SecureChannel(sendKey, receiveKey).also {
            sendKey.fill(0)
            receiveKey.fill(0)
        }
}

/** The three keys at the start of HS1 and HS2, already validated. */
private class Core(val identity: ByteArray, val identityKey: ECPublicKey, val ephemeralKey: ECPublicKey, val nonce: ByteArray) {
    val peerId: PeerId = peerIdFor(identity)

    companion object {
        /** null if any key is not a valid P-256 point. */
        fun parse(body: ByteArray): Core? {
            val identity = body.copyOfRange(0, Wire.KEY)
            val identityKey = P256.decodeOrNull(identity) ?: return null
            val ephemeralKey = P256.decodeOrNull(body.copyOfRange(Wire.KEY, 2 * Wire.KEY)) ?: return null
            return Core(identity, identityKey, ephemeralKey, body.copyOfRange(2 * Wire.KEY, Wire.CORE))
        }
    }
}

/**
 * The phone that dialled. Call [start] once and send its bytes, then pass every received frame to
 * [onFrame] until it returns Secured or Failed.
 *
 * @param expectedPeer the friend we meant to dial (from the advertised friend hint), or null for any trusted friend.
 */
internal class InitiatorHandshake(
    private val me: IdentitySigner,
    private val trustStore: TrustStore,
    private val expectedPeer: PeerId? = null,
    private val random: SecureRandom = SecureRandom(),
) {
    private var hs1: ByteArray? = null
    private var nonce: ByteArray? = null
    private var ephemeral: EphemeralKey? = null
    private var finished = false

    fun start(): ByteArray {
        check(hs1 == null) { "start() already called" }
        val eph = EphemeralKey.generate().also { ephemeral = it }
        val nonce = ByteArray(Wire.NONCE).also(random::nextBytes).also { this.nonce = it }
        return Frame(FrameType.HS1, 0, Wire.core(me.publicKey, eph.publicKey, nonce)).encode().also { hs1 = it }
    }

    /** Waits for HS2 (or REJECT). TrustStore is asked before any signature is checked. */
    suspend fun onFrame(bytes: ByteArray): HandshakeStep {
        val hs1 = checkNotNull(hs1) { "Call start() first" }
        if (finished) return HandshakeStep.Failed(HandshakeFailure.UNEXPECTED)

        val frame = when (val decoded = Frame.decode(bytes)) {
            is Frame.Decoded.Ok -> decoded.frame
            is Frame.Decoded.UnsupportedVersion -> return fail(HandshakeFailure.UNSUPPORTED_VERSION)
            Frame.Decoded.Malformed -> return fail(HandshakeFailure.MALFORMED)
        }
        when (frame.type) {
            FrameType.HS2 -> Unit
            FrameType.REJECT -> return fail(rejectReason(frame.body))
            FrameType.DATA -> return HandshakeStep.Ignored
            else -> return fail(HandshakeFailure.UNEXPECTED)
        }
        val body = frame.body
        if (frame.seq != 0L || body.size < Wire.CORE + Wire.MIN_SIG || body.size > Wire.CORE + Wire.MAX_SIG) {
            return fail(HandshakeFailure.MALFORMED)
        }
        val peer = Core.parse(body) ?: return fail(HandshakeFailure.BAD_KEY)
        if (peer.identity.contentEquals(me.publicKey)) return fail(HandshakeFailure.SELF)
        if (expectedPeer != null && peer.peerId != expectedPeer) return fail(HandshakeFailure.WRONG_PEER)
        if (!trustStore.isTrusted(peer.peerId, peer.identity)) return fail(HandshakeFailure.NOT_TRUSTED)

        val hs2WithoutSig = bytes.copyOfRange(0, Frame.HEADER_SIZE + Wire.CORE)
        val sigR = body.copyOfRange(Wire.CORE, body.size)
        if (!P256.verify(peer.identityKey, Wire.LABEL_R + sha256(hs1 + hs2WithoutSig), sigR)) {
            return fail(HandshakeFailure.BAD_SIGNATURE)
        }

        val transcript = sha256(hs1 + bytes)
        val hs3 = Frame(FrameType.HS3, 0, me.sign(Wire.LABEL_I + transcript)).encode()
        val z = checkNotNull(ephemeral).agree(peer.ephemeralKey)
        val (kIR, kRI) = Wire.deriveKeys(z, checkNotNull(nonce), peer.nonce, transcript)
        finish()
        val session = SecureSession(PublicIdentity(peer.peerId, peer.identity), Wire.channel(sendKey = kIR, receiveKey = kRI))
        return HandshakeStep.Secured(session, hs3)
    }

    private fun rejectReason(body: ByteArray) = when (body.singleOrNull()) {
        Wire.REJECT_NOT_TRUSTED -> HandshakeFailure.REJECTED_NOT_TRUSTED
        Wire.REJECT_UNSUPPORTED_VERSION -> HandshakeFailure.REJECTED_UNSUPPORTED_VERSION
        else -> HandshakeFailure.MALFORMED
    }

    private fun fail(reason: HandshakeFailure): HandshakeStep.Failed {
        finish()
        return HandshakeStep.Failed(reason)
    }

    private fun finish() {
        finished = true
        ephemeral = null
    }
}

/**
 * The phone that was dialled. Pass every received frame to [onFrame]: it answers HS1 with HS2
 * (or a REJECT), then turns a valid HS3 into a session.
 */
internal class ResponderHandshake(
    private val me: IdentitySigner,
    private val trustStore: TrustStore,
    private val random: SecureRandom = SecureRandom(),
    /** Pairing mode: let an unknown key finish the handshake, but the network limits it to pair frames. */
    private val allowUnknown: Boolean = false,
) {
    private enum class State { AWAIT_HS1, AWAIT_HS3, FINISHED }

    private var state = State.AWAIT_HS1
    private var hs1: ByteArray? = null
    private var hs2: ByteArray? = null
    private var peer: Core? = null
    private var nonce: ByteArray? = null
    private var ephemeral: EphemeralKey? = null

    suspend fun onFrame(bytes: ByteArray): HandshakeStep {
        if (state == State.FINISHED) return HandshakeStep.Failed(HandshakeFailure.UNEXPECTED)
        val frame = when (val decoded = Frame.decode(bytes)) {
            is Frame.Decoded.Ok -> decoded.frame
            is Frame.Decoded.UnsupportedVersion ->
                return fail(HandshakeFailure.UNSUPPORTED_VERSION, Wire.reject(Wire.REJECT_UNSUPPORTED_VERSION))
            Frame.Decoded.Malformed -> return fail(HandshakeFailure.MALFORMED)
        }
        if (frame.type == FrameType.DATA) return HandshakeStep.Ignored   // nothing is trusted before HS3
        return when (state) {
            State.AWAIT_HS1 -> if (frame.type == FrameType.HS1) onHs1(frame, bytes) else fail(HandshakeFailure.UNEXPECTED)
            State.AWAIT_HS3 -> if (frame.type == FrameType.HS3) onHs3(frame) else fail(HandshakeFailure.UNEXPECTED)
            State.FINISHED -> error("unreachable")
        }
    }

    private suspend fun onHs1(frame: Frame, bytes: ByteArray): HandshakeStep {
        if (frame.seq != 0L || frame.body.size != Wire.CORE) return fail(HandshakeFailure.MALFORMED)
        val peer = Core.parse(frame.body) ?: return fail(HandshakeFailure.BAD_KEY)
        if (peer.identity.contentEquals(me.publicKey)) return fail(HandshakeFailure.SELF)
        if (!allowUnknown && !trustStore.isTrusted(peer.peerId, peer.identity)) {
            return fail(HandshakeFailure.NOT_TRUSTED, Wire.reject(Wire.REJECT_NOT_TRUSTED))
        }

        val eph = EphemeralKey.generate()
        val nonce = ByteArray(Wire.NONCE).also(random::nextBytes)
        val hs2WithoutSig = Frame(FrameType.HS2, 0, Wire.core(me.publicKey, eph.publicKey, nonce)).encode()
        val hs2 = hs2WithoutSig + me.sign(Wire.LABEL_R + sha256(bytes + hs2WithoutSig))

        this.hs1 = bytes.copyOf()
        this.hs2 = hs2
        this.peer = peer
        this.nonce = nonce
        this.ephemeral = eph
        state = State.AWAIT_HS3
        return HandshakeStep.Send(hs2)
    }

    private fun onHs3(frame: Frame): HandshakeStep {
        val sigI = frame.body
        if (frame.seq != 0L || sigI.size < Wire.MIN_SIG || sigI.size > Wire.MAX_SIG) return fail(HandshakeFailure.MALFORMED)
        val peer = checkNotNull(peer)
        val transcript = sha256(checkNotNull(hs1) + checkNotNull(hs2))
        if (!P256.verify(peer.identityKey, Wire.LABEL_I + transcript, sigI)) return fail(HandshakeFailure.BAD_SIGNATURE)

        val z = checkNotNull(ephemeral).agree(peer.ephemeralKey)
        val (kIR, kRI) = Wire.deriveKeys(z, peer.nonce, checkNotNull(nonce), transcript)
        finish()
        val session = SecureSession(PublicIdentity(peer.peerId, peer.identity), Wire.channel(sendKey = kRI, receiveKey = kIR))
        return HandshakeStep.Secured(session, bytes = null)
    }

    private fun fail(reason: HandshakeFailure, reject: ByteArray? = null): HandshakeStep.Failed {
        finish()
        return HandshakeStep.Failed(reason, reject)
    }

    private fun finish() {
        state = State.FINISHED
        ephemeral = null
        hs1 = null
        hs2 = null
    }
}
