package com.lgtm.core.network.session

import com.lgtm.core.network.InternalSynaApi
import com.lgtm.core.network.api.NetworkSession
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.api.PublicIdentity
import com.lgtm.core.network.crypto.SoftwareIdentityKeyStore
import com.lgtm.core.network.crypto.peerIdFor
import com.lgtm.core.network.fake.FakeTrustStore
import com.lgtm.core.network.transport.LoopbackAir
import com.lgtm.core.network.transport.TransportEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Plan 10.1 over LoopbackTransport, in virtual time: tie-break, handshake timeout, rate limit,
 * NOT_MUTUAL, deleted friend, walking out of range. Keys and crypto are real (software keys).
 */
@OptIn(InternalSynaApi::class, ExperimentalCoroutinesApi::class)
class SecureSynaNetworkTest {

    private val air = LoopbackAir()

    private inner class Phone(val name: String, test: TestScope) {
        private val keys = SoftwareIdentityKeyStore().also { it.create(name) }
        val identity = keys.publicKey(name)!!.let { PublicIdentity(peerIdFor(it), it) }
        val trust = FakeTrustStore()
        val transport = air.newPhone()
        val net = SecureSynaNetwork(transport, keys, test.backgroundScope, clock = { test.testScheduler.currentTime })
        val events = mutableListOf<TransportEvent>()

        init {
            test.backgroundScope.launch(UnconfinedTestDispatcher(test.testScheduler)) { transport.events.toList(events) }
        }

        fun scans(other: Phone) = trust.add(other.identity)
        fun start() = net.start(NetworkSession(name, trust))
        fun stateOf(other: Phone) = net.peers.value[other.identity.peerId]
        fun connections() = events.count { it is TransportEvent.Connected }
    }

    private fun TestScope.friends(): Pair<Phone, Phone> {
        val alice = Phone("alice", this)
        val bob = Phone("bob", this)
        alice.scans(bob)
        bob.scans(alice)
        return alice to bob
    }

    /** Run everything due within [ms] of virtual time. */
    private fun TestScope.wait(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    @Test
    fun `mutual friends reach SECURED at once, without waiting for the fallback`() = runTest {
        val (alice, bob) = friends()
        alice.start()
        bob.start()
        wait(1_000)

        assertEquals(NetworkStatus.Running, alice.net.status.value)
        assertEquals(PeerState.SECURED, alice.stateOf(bob))
        assertEquals(PeerState.SECURED, bob.stateOf(alice))
        assertEquals(1, alice.connections())                    // the tie-break: only one side dialled
    }

    @Test
    fun `glare - both sides think they dialled - still ends in one session`() = runTest {
        air.bothThinkTheyDialled = true
        val (alice, bob) = friends()
        alice.start()
        bob.start()
        wait(1_000)

        assertEquals(PeerState.SECURED, alice.stateOf(bob))
        assertEquals(PeerState.SECURED, bob.stateOf(alice))
    }

    @Test
    fun `strangers never connect`() = runTest {
        val alice = Phone("alice", this)
        val bob = Phone("bob", this)
        alice.start()
        bob.start()
        wait(120_000)

        assertEquals(0, alice.connections())
        assertTrue(alice.net.peers.value.isEmpty())
        assertTrue(bob.net.peers.value.isEmpty())
    }

    @Test
    fun `one-sided scan shows NOT_MUTUAL without redialling, then SECURED once they scan back`() = runTest {
        val alice = Phone("alice", this)
        val bob = Phone("bob", this)
        alice.scans(bob)                                        // T3: only alice scanned
        alice.start()
        bob.start()
        wait(11_000)                                            // alice may be the higher hint: fallback dial

        assertEquals(PeerState.NOT_MUTUAL, alice.stateOf(bob))
        assertTrue(bob.net.peers.value.isEmpty())               // alice is nobody to bob
        wait(120_000)
        assertEquals(1, alice.connections())                    // no retry loop

        bob.scans(alice)
        wait(11_000)
        assertEquals(PeerState.SECURED, alice.stateOf(bob))
        assertEquals(PeerState.SECURED, bob.stateOf(alice))
    }

    @Test
    fun `a stalled handshake times out and the rate limit allows 3 failures per minute`() = runTest {
        val (alice, bob) = friends()
        air.onTheAir = { _, _, _ -> null }                      // every handshake message is lost
        alice.start()
        bob.start()

        wait(5_000)
        assertEquals(PeerState.CONNECTING, alice.stateOf(bob))
        wait(60_000)                                            // t = 65 s
        assertEquals(3, alice.connections())                    // t = 0, 10, 20; then blocked
        assertEquals(PeerState.DISCOVERED, alice.stateOf(bob))
        wait(10_000)                                            // t = 75 s: the first failure (t = 10 s) expired at 70 s
        assertEquals(4, alice.connections())

        air.onTheAir = { _, _, bytes -> bytes }                 // the radio recovers
        wait(130_000)
        assertEquals(PeerState.SECURED, alice.stateOf(bob))
    }

    @Test
    fun `deleting a friend closes the session and they see NOT_MUTUAL`() = runTest {
        val (alice, bob) = friends()
        alice.start()
        bob.start()
        wait(1_000)

        alice.trust.remove(bob.identity.peerId)                 // T9
        wait(11_000)

        assertTrue(alice.net.peers.value.isEmpty())
        assertEquals(PeerState.NOT_MUTUAL, bob.stateOf(alice))
    }

    @Test
    fun `walking out of range gives LOST, coming back gives SECURED again`() = runTest {
        val (alice, bob) = friends()
        alice.start()
        bob.start()
        wait(1_000)

        air.setInRange(alice.transport, bob.transport, false)   // T5
        wait(1_000)
        assertEquals(PeerState.LOST, alice.stateOf(bob))
        assertEquals(PeerState.LOST, bob.stateOf(alice))

        air.setInRange(alice.transport, bob.transport, true)
        wait(11_000)
        assertEquals(PeerState.SECURED, alice.stateOf(bob))
        assertEquals(PeerState.SECURED, bob.stateOf(alice))
    }

    @Test
    fun `stop goes offline, and another account can start only after stop`() = runTest {
        val (alice, bob) = friends()
        alice.start()
        bob.start()
        wait(1_000)

        assertThrows(IllegalStateException::class.java) { alice.net.start(NetworkSession("carol", FakeTrustStore())) }
        alice.start()                                           // same account again: nothing happens

        alice.net.stop()
        wait(1_000)
        assertEquals(NetworkStatus.Stopped, alice.net.status.value)
        assertTrue(alice.net.peers.value.isEmpty())
        assertEquals(PeerState.LOST, bob.stateOf(alice))

        alice.start()
        wait(11_000)
        assertEquals(PeerState.SECURED, bob.stateOf(alice))
    }

    @Test
    fun `an account without an identity key fails to start`() = runTest {
        val alice = Phone("alice", this)
        alice.net.start(NetworkSession("nokey", FakeTrustStore()))
        runCurrent()
        assertTrue(alice.net.status.value is NetworkStatus.Failed)
    }
}
