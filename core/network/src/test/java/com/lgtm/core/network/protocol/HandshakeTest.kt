package com.lgtm.core.network.protocol

import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PublicIdentity
import com.lgtm.core.network.api.TrustStore
import com.lgtm.core.network.crypto.EphemeralKey
import com.lgtm.core.network.crypto.IdentitySigner
import com.lgtm.core.network.crypto.P256
import com.lgtm.core.network.crypto.SoftwareIdentityKeyStore
import com.lgtm.core.network.crypto.StoreSigner
import com.lgtm.core.network.crypto.peerIdFor
import com.lgtm.core.network.protocol.HandshakeFailure.BAD_KEY
import com.lgtm.core.network.protocol.HandshakeFailure.BAD_SIGNATURE
import com.lgtm.core.network.protocol.HandshakeFailure.MALFORMED
import com.lgtm.core.network.protocol.HandshakeFailure.NOT_TRUSTED
import com.lgtm.core.network.protocol.HandshakeFailure.REJECTED_NOT_TRUSTED
import com.lgtm.core.network.protocol.HandshakeFailure.REJECTED_UNSUPPORTED_VERSION
import com.lgtm.core.network.protocol.HandshakeFailure.SELF
import com.lgtm.core.network.protocol.HandshakeFailure.UNEXPECTED
import com.lgtm.core.network.protocol.HandshakeFailure.UNSUPPORTED_VERSION
import com.lgtm.core.network.protocol.HandshakeFailure.WRONG_PEER
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Plan 10.1: the happy path and every attack from plan 5.4, driving the two state machines directly.
 * The "attacker" is whoever sits between them and changes, swaps or replays bytes.
 */
class HandshakeTest {

    /** A person with a software identity key and a contact list. */
    private class Person(name: String) {
        private val store = SoftwareIdentityKeyStore().also { it.create(name) }
        val signer: IdentitySigner = StoreSigner(store, name)
        val identity = PublicIdentity(peerIdFor(signer.publicKey), signer.publicKey)
        val contacts = mutableSetOf<PeerId>()

        val trust = object : TrustStore {
            override suspend fun isTrusted(peerId: PeerId, publicKey: ByteArray) =
                peerId in contacts && peerIdFor(publicKey) == peerId
        }

        fun scans(other: Person) {
            contacts += other.identity.peerId
        }

        fun dials(expected: PeerId? = null) = InitiatorHandshake(signer, trust, expected)
        fun answers() = ResponderHandshake(signer, trust)
    }

    private val alice = Person("alice")
    private val bob = Person("bob")
    private val mallory = Person("mallory")

    private fun friends(a: Person, b: Person) {
        a.scans(b)
        b.scans(a)
    }

    private class Outcome(val initiator: HandshakeStep?, val responder: HandshakeStep, val wire: List<ByteArray>)

    /** Runs a full handshake. [tamper] may change message n (1 = HS1, 2 = HS2 or REJECT, 3 = HS3) in flight. */
    private suspend fun run(
        i: InitiatorHandshake,
        r: ResponderHandshake,
        tamper: (n: Int, bytes: ByteArray) -> ByteArray = { _, b -> b },
    ): Outcome {
        val wire = mutableListOf<ByteArray>()
        val hs1 = tamper(1, i.start()).also { wire += it }
        val r1 = r.onFrame(hs1)
        val reply = when (r1) {
            is HandshakeStep.Send -> r1.bytes
            is HandshakeStep.Failed -> r1.bytes ?: return Outcome(null, r1, wire)
            else -> fail("unexpected $r1") as Nothing
        }
        val i1 = i.onFrame(tamper(2, reply).also { wire += it })
        if (i1 !is HandshakeStep.Secured) return Outcome(i1, r1, wire)
        val r2 = r.onFrame(tamper(3, i1.bytes!!).also { wire += it })
        return Outcome(i1, r2, wire)
    }

    private fun HandshakeStep?.failure(): HandshakeFailure? = (this as? HandshakeStep.Failed)?.reason
    private fun HandshakeStep?.session(): SecureSession = (this as HandshakeStep.Secured).session

    private fun ByteArray.flip(byteIndex: Int, bit: Int = 0) =
        copyOf().also { it[byteIndex] = (it[byteIndex].toInt() xor (1 shl bit)).toByte() }

    /** Replaces bytes [at, at + with.size) of a frame. */
    private fun ByteArray.splice(at: Int, with: ByteArray) = copyOf().also { with.copyInto(it, at) }

    private val header = Frame.HEADER_SIZE
    private val key = P256.ENCODED_LENGTH
    private val offCurve: ByteArray get() = EphemeralKey.generate().publicKey.flip(key - 1)

    // ------------------------------------------------------------------ happy path

    @Test
    fun `friends reach SECURED and exchange 1000 messages each way`() = runTest {
        friends(alice, bob)
        val out = run(alice.dials(bob.identity.peerId), bob.answers())

        val a = out.initiator.session()
        val b = out.responder.session()
        assertEquals(bob.identity, a.peer)
        assertEquals(alice.identity, b.peer)
        assertNull((out.responder as HandshakeStep.Secured).bytes)

        repeat(1_000) { n ->
            val ab = b.channel.open(a.channel.seal("a$n".encodeToByteArray()))
            val ba = a.channel.open(b.channel.seal("b$n".encodeToByteArray()))
            assertEquals("a$n", (ab as SecureChannel.Opened.Ok).plaintext.decodeToString())
            assertEquals("b$n", (ba as SecureChannel.Opened.Ok).plaintext.decodeToString())
        }
    }

    @Test
    fun `wire sizes match the plan`() = runTest {
        friends(alice, bob)
        val wire = run(alice.dials(), bob.answers()).wire
        assertEquals(header + 214, wire[0].size)
        assertTrue(wire[1].size in header + 214 + 8..header + 214 + 72)
        assertTrue(wire[2].size in header + 8..header + 72)
    }

    @Test
    fun `every session has fresh keys`() = runTest {
        friends(alice, bob)
        val first = run(alice.dials(), bob.answers())
        val second = run(alice.dials(), bob.answers())
        val frame = first.initiator.session().channel.seal("old".encodeToByteArray())
        assertEquals(
            SecureChannel.Opened.Dropped(SecureChannel.DropReason.BAD_TAG),
            second.responder.session().channel.open(frame),
        )
    }

    // ------------------------------------------------------------------ trust

    @Test
    fun `responder does not know the initiator - REJECT NOT_TRUSTED, shown as NOT_MUTUAL`() = runTest {
        alice.scans(bob)                      // only one side scanned
        val out = run(alice.dials(), bob.answers())
        assertEquals(NOT_TRUSTED, out.responder.failure())
        assertEquals(REJECTED_NOT_TRUSTED, out.initiator.failure())
    }

    @Test
    fun `initiator does not know the responder`() = runTest {
        bob.scans(alice)
        val out = run(alice.dials(), bob.answers())
        assertEquals(NOT_TRUSTED, out.initiator.failure())
        assertFalse(out.responder is HandshakeStep.Secured)
    }

    @Test
    fun `initiator reached a different friend than it dialled`() = runTest {
        friends(alice, bob)
        friends(alice, mallory)
        val out = run(alice.dials(expected = bob.identity.peerId), mallory.answers())
        assertEquals(WRONG_PEER, out.initiator.failure())
    }

    // ------------------------------------------------------------------ tampering

    @Test
    fun `flipping a bit anywhere in HS1, HS2 or HS3 never gives a session`() = runTest {
        friends(alice, bob)
        // DER signatures are 70-72 bytes, so HS2 and HS3 sizes vary per run: go to the largest size
        // and skip runs where the chosen byte does not exist (nothing was tampered with).
        for (message in 1..3) {
            for (index in 0 until header + 214 + 72) {
                var tampered = false
                val out = run(alice.dials(), bob.answers()) { n, bytes ->
                    if (n == message && index < bytes.size) {
                        tampered = true
                        bytes.flip(index, bit = index % 8)
                    } else {
                        bytes
                    }
                }
                if (!tampered) continue
                val where = "message $message, byte $index"
                assertFalse(where, out.responder is HandshakeStep.Secured)
                if (message < 3) assertFalse(where, out.initiator is HandshakeStep.Secured)
            }
        }
    }

    @Test
    fun `bad signatures are rejected`() = runTest {
        friends(alice, bob)
        val badSigR = run(alice.dials(), bob.answers()) { n, b -> if (n == 2) b.flip(b.size - 1) else b }
        assertEquals(BAD_SIGNATURE, badSigR.initiator.failure())

        val badSigI = run(alice.dials(), bob.answers()) { n, b -> if (n == 3) b.flip(b.size - 1) else b }
        assertEquals(BAD_SIGNATURE, badSigI.responder.failure())
    }

    @Test
    fun `swapped ephemeral keys break the signatures`() = runTest {
        friends(alice, bob)
        val evil = EphemeralKey.generate().publicKey
        val inHs1 = run(alice.dials(), bob.answers()) { n, b -> if (n == 1) b.splice(header + key, evil) else b }
        assertEquals(BAD_SIGNATURE, inHs1.initiator.failure())
        assertFalse(inHs1.responder is HandshakeStep.Secured)

        val inHs2 = run(alice.dials(), bob.answers()) { n, b -> if (n == 2) b.splice(header + key, evil) else b }
        assertEquals(BAD_SIGNATURE, inHs2.initiator.failure())
    }

    @Test
    fun `swapping in another trusted identity breaks the signature`() = runTest {
        friends(alice, bob)
        friends(alice, mallory)              // Alice trusts Mallory too, but Bob signed HS2
        val out = run(alice.dials(), bob.answers()) { n, b ->
            if (n == 2) b.splice(header, mallory.signer.publicKey) else b
        }
        assertEquals(BAD_SIGNATURE, out.initiator.failure())
    }

    // ------------------------------------------------------------------ replay and reflection

    @Test
    fun `HS2 replayed from an old session is rejected`() = runTest {
        friends(alice, bob)
        val oldHs2 = run(alice.dials(), bob.answers()).wire[1]
        val out = run(alice.dials(), bob.answers()) { n, b -> if (n == 2) oldHs2 else b }
        assertEquals(BAD_SIGNATURE, out.initiator.failure())
    }

    @Test
    fun `HS1 and HS3 replayed from an old session are rejected`() = runTest {
        friends(alice, bob)
        val old = run(alice.dials(), bob.answers()).wire
        val bobAgain = bob.answers()
        assertTrue(bobAgain.onFrame(old[0]) is HandshakeStep.Send)          // Bob cannot tell yet...
        assertEquals(BAD_SIGNATURE, bobAgain.onFrame(old[2]).failure())     // ...but his new nonce breaks the old sig_I
    }

    @Test
    fun `R's own signature reflected back as HS3 is rejected`() = runTest {
        friends(alice, bob)
        val r = bob.answers()
        val hs2 = (r.onFrame(alice.dials().start()) as HandshakeStep.Send).bytes
        val sigR = hs2.copyOfRange(header + 214, hs2.size)
        assertEquals(BAD_SIGNATURE, r.onFrame(Frame(FrameType.HS3, 0, sigR).encode()).failure())
    }

    @Test
    fun `our own identity coming back is rejected`() = runTest {
        alice.scans(alice)                    // even if, by mistake, we "trust" ourselves
        val reflected = alice.dials().start()
        assertEquals(SELF, alice.answers().onFrame(reflected).failure())
        assertEquals(SELF, run(alice.dials(), alice.answers()).responder.failure())
    }

    // ------------------------------------------------------------------ invalid input

    @Test
    fun `points that are not on P-256 are rejected before any crypto`() = runTest {
        friends(alice, bob)
        for (offset in listOf(header, header + key)) {          // identity key, then ephemeral key
            val out = run(alice.dials(), bob.answers()) { n, b -> if (n == 1) b.splice(offset, offCurve) else b }
            assertEquals(BAD_KEY, out.responder.failure())
            assertNull((out.responder as HandshakeStep.Failed).bytes)   // Bob signed nothing
        }
        val inHs2 = run(alice.dials(), bob.answers()) { n, b -> if (n == 2) b.splice(header + key, offCurve) else b }
        assertEquals(BAD_KEY, inHs2.initiator.failure())
    }

    @Test
    fun `unknown version gets REJECT UNSUPPORTED_VERSION`() = runTest {
        friends(alice, bob)
        val out = run(alice.dials(), bob.answers()) { n, b -> if (n == 1) b.copyOf().also { it[0] = 2 } else b }
        assertEquals(UNSUPPORTED_VERSION, out.responder.failure())
        assertNotNull((out.responder as HandshakeStep.Failed).bytes)
        assertEquals(REJECTED_UNSUPPORTED_VERSION, out.initiator.failure())
    }

    @Test
    fun `truncated or padded handshake frames are malformed`() = runTest {
        friends(alice, bob)
        val hs1 = alice.dials().start()
        assertEquals(MALFORMED, bob.answers().onFrame(hs1.copyOf(hs1.size - 1)).failure())
        assertEquals(MALFORMED, bob.answers().onFrame(hs1 + 0).failure())
        assertEquals(MALFORMED, run(alice.dials(), bob.answers()) { n, b -> if (n == 2) b + ByteArray(80) else b }.initiator.failure())
    }

    // ------------------------------------------------------------------ order of frames

    @Test
    fun `DATA before HS3 is ignored and the handshake still completes`() = runTest {
        friends(alice, bob)
        val i = alice.dials()
        val r = bob.answers()
        val hs2 = (r.onFrame(i.start()) as HandshakeStep.Send).bytes
        assertEquals(HandshakeStep.Ignored, r.onFrame(Frame(FrameType.DATA, 0, ByteArray(30)).encode()))
        val hs3 = (i.onFrame(hs2) as HandshakeStep.Secured).bytes!!
        assertTrue(r.onFrame(hs3) is HandshakeStep.Secured)
    }

    @Test
    fun `frames in the wrong order fail`() = runTest {
        friends(alice, bob)
        val old = run(alice.dials(), bob.answers()).wire
        assertEquals(UNEXPECTED, bob.answers().onFrame(old[2]).failure())   // HS3 first
        assertEquals(UNEXPECTED, bob.answers().onFrame(old[1]).failure())   // HS2 to a responder

        val r = bob.answers()
        r.onFrame(alice.dials().start())
        assertEquals(UNEXPECTED, r.onFrame(alice.dials().start()).failure()) // second HS1
        assertEquals(UNEXPECTED, r.onFrame(old[2]).failure())                // and nothing after a failure
    }
}
