package com.lgtm.core.network.session

import com.lgtm.core.network.InternalSynaApi
import com.lgtm.core.network.api.NetworkSession
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.PairingEvent
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.fake.FakeTrustStore
import com.lgtm.core.network.transport.LoopbackAir
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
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

    private fun TestScope.friends() = friends(air)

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
        val alice = Phone("alice", air, this)
        val bob = Phone("bob", air, this)
        alice.start()
        bob.start()
        wait(120_000)

        assertEquals(0, alice.connections())
        assertTrue(alice.net.peers.value.isEmpty())
        assertTrue(bob.net.peers.value.isEmpty())
    }

    @Test
    fun `a pairing request waits for an explicit accept`() = runTest {
        val alice = Phone("alice", air, this)
        val bob = Phone("bob", air, this)
        alice.scans(bob)
        bob.pairingActive()
        alice.start()
        bob.start()
        wait(11_000)

        assertEquals(com.lgtm.core.network.api.SendResult.Sent, alice.net.requestPairing(bob.peerId, "alice"))
        wait(1_000)
        val request = bob.pairing.filterIsInstance<PairingEvent.Request>().single()
        assertEquals("alice", request.displayName)

        assertEquals(com.lgtm.core.network.api.SendResult.Sent, bob.net.acceptPairing(alice.peerId, request.nonce))
        wait(1_000)
        assertTrue(alice.pairing.any { it is PairingEvent.Accepted })
    }

    @Test
    fun `a re-pair request from an existing friend is surfaced`() = runTest {
        val (alice, bob) = friends()
        alice.start()
        bob.start()
        wait(1_000)
        assertEquals(PeerState.SECURED, alice.stateOf(bob))

        assertEquals(
            com.lgtm.core.network.api.SendResult.Sent,
            alice.net.requestPairing(bob.peerId, "alice"),
        )
        wait(1_000)

        val request = bob.pairing.filterIsInstance<PairingEvent.Request>().single()
        assertEquals("alice", request.displayName)
    }

    @Test
    fun `a request made before the link is ready is queued and delivered once it secures`() = runTest {
        val alice = Phone("alice", air, this)
        val bob = Phone("bob", air, this)
        alice.scans(bob)
        bob.pairingActive()
        alice.start()
        bob.start()

        assertEquals(
            com.lgtm.core.network.api.SendResult.NotConnected,
            alice.net.requestPairing(bob.peerId, "alice"),
        )
        wait(11_000)

        val request = bob.pairing.filterIsInstance<PairingEvent.Request>().single()
        assertEquals("alice", request.displayName)
        assertEquals(com.lgtm.core.network.api.SendResult.Sent, bob.net.acceptPairing(alice.peerId, request.nonce))
        wait(1_000)
        assertTrue(alice.pairing.any { it is PairingEvent.Accepted })
    }

    @Test
    fun `cancelling a pending request closes the receiver dialog`() = runTest {
        val alice = Phone("alice", air, this)
        val bob = Phone("bob", air, this)
        alice.scans(bob)
        bob.pairingActive()
        alice.start()
        bob.start()
        wait(11_000)

        assertEquals(com.lgtm.core.network.api.SendResult.Sent, alice.net.requestPairing(bob.peerId, "alice"))
        wait(1_000)
        val request = bob.pairing.filterIsInstance<PairingEvent.Request>().single()
        assertEquals(com.lgtm.core.network.api.SendResult.Sent, alice.net.cancelPairing(bob.peerId))
        wait(1_000)

        assertTrue(bob.pairing.any { it is PairingEvent.Cancelled && it.nonce == request.nonce })
    }

    @Test
    fun `one-sided scan shows NOT_MUTUAL without redialling, then SECURED once they scan back`() = runTest {
        val alice = Phone("alice", air, this)
        val bob = Phone("bob", air, this)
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
    fun `missing permissions are reported and the radio stays off until a restart`() = runTest {
        var missing = listOf("android.permission.BLUETOOTH_SCAN")
        val alice = Phone("alice", air, this, missingPermissions = { missing })
        alice.start()
        runCurrent()
        assertEquals(NetworkStatus.MissingPermissions(missing), alice.net.status.value)
        assertTrue(alice.events.isEmpty())                      // the transport never started

        missing = emptyList()                                   // the user granted them
        alice.net.stop()
        alice.start()
        runCurrent()
        assertEquals(NetworkStatus.Running, alice.net.status.value)
    }

    @Test
    fun `bluetooth off blocks discovery until it is enabled and the network is restarted`() = runTest {
        var bluetoothOff = true
        val alice = Phone("alice", air, this, bluetoothIsOff = { bluetoothOff })
        alice.start()
        runCurrent()
        assertEquals(NetworkStatus.BluetoothOff, alice.net.status.value)
        assertTrue(alice.events.isEmpty())

        bluetoothOff = false
        alice.net.stop()
        alice.start()
        runCurrent()
        assertEquals(NetworkStatus.Running, alice.net.status.value)
    }

    @Test
    fun `an account without an identity key fails to start`() = runTest {
        val alice = Phone("alice", air, this)
        alice.net.start(NetworkSession("nokey", FakeTrustStore()))
        runCurrent()
        assertTrue(alice.net.status.value is NetworkStatus.Failed)
    }
}
