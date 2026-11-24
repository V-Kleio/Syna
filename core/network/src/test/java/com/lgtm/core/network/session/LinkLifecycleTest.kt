package com.lgtm.core.network.session

import com.lgtm.core.network.InternalSynaApi
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.api.SendResult
import com.lgtm.core.network.transport.LoopbackAir
import com.lgtm.core.network.transport.TransportEvent
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Plan 7.4 and step 9 over LoopbackTransport, in virtual time: pings, silence timeout, backoff. */
@OptIn(InternalSynaApi::class)
class LinkLifecycleTest {

    private val air = LoopbackAir()

    private fun TestScope.securedFriends(): Pair<Phone, Phone> {
        val (alice, bob) = friends(air)
        alice.collectIncoming()
        bob.collectIncoming()
        alice.start()
        bob.start()
        wait(500)
        assertEquals(PeerState.SECURED, alice.stateOf(bob))
        return alice to bob
    }

    @Test
    fun `an idle link stays SECURED for an hour thanks to pings`() = runTest {
        val (alice, bob) = securedFriends()
        wait(60 * 60 * 1_000)

        assertEquals(PeerState.SECURED, alice.stateOf(bob))
        assertEquals(PeerState.SECURED, bob.stateOf(alice))
        assertEquals(1, alice.connections())                    // never dropped
    }

    @Test
    fun `a silent link is closed after 45 s`() = runTest {
        val (alice, bob) = securedFriends()
        air.onTheAir = { _, _, _ -> null }                      // the link is up, but nothing gets through

        wait(30_000)                                            // t = 30.5 s: two pings missed
        assertEquals(PeerState.SECURED, alice.stateOf(bob))
        wait(15_000)                                            // t = 45.5 s: the third check closes it
        assertEquals(1, alice.events.count { it is TransportEvent.Disconnected })
        // Discovery still sees bob, so alice shows him nearby and redials (DISCOVERED, not LOST).
        assertNotEquals(PeerState.SECURED, alice.stateOf(bob))
    }

    @Test
    fun `a friend who went silent and out of range shows LOST`() = runTest {
        val (alice, bob) = securedFriends()
        air.onTheAir = { _, _, _ -> null }
        wait(45_000)                                            // closed for silence

        air.setInRange(alice.transport, bob.transport, false)
        wait(1_000)
        assertEquals(PeerState.LOST, alice.stateOf(bob))
        assertEquals(PeerState.LOST, bob.stateOf(alice))
    }

    @Test
    fun `a forged frame does not keep a dead link alive`() = runTest {
        val (alice, bob) = securedFriends()
        air.onTheAir = { _, _, _ -> null }

        // An attacker keeps sending alice garbage that looks like DATA; it fails the GCM check.
        repeat(9) {
            wait(5_000)
            bob.transport.send(alice.transport.id, byteArrayOf(1, 0x10, 0, 0, 0, 0, 0, 0, 0, it.toByte()) + ByteArray(32))
        }
        wait(1_000)                                             // t = 46.5 s
        assertNotEquals(PeerState.SECURED, alice.stateOf(bob))
    }

    @Test
    fun `reconnects back off - 1 s after the first drop - and reset after success`() = runTest {
        val (alice, bob) = securedFriends()

        repeat(2) {                                             // the second round shows the reset
            air.setInRange(alice.transport, bob.transport, false)
            wait(1_000)
            air.setInRange(alice.transport, bob.transport, true)
            wait(500)
            assertEquals(PeerState.DISCOVERED, alice.stateOf(bob))   // still waiting out the 1 s
            wait(1_000)
            assertEquals(PeerState.SECURED, alice.stateOf(bob))
        }
        assertEquals(SendResult.Sent, alice.net.send(bob.peerId, Outgoing.Chat("m1", "back", 1)))
    }

    @Test
    fun `refused dials wait 1, 2, 4, 8, 16, then 30 s`() = runTest {
        val (alice, bob) = friends(air)
        val lower = if (alice.peerId.hint < bob.peerId.hint) alice else bob   // the side that dials at once
        val attempts = mutableListOf<Long>()
        air.allowConnect = { from, _ ->
            if (from == lower.transport.id) attempts += testScheduler.currentTime
            false                                               // the radio refuses every request
        }
        alice.start()
        bob.start()
        wait(150_000)

        val gaps = attempts.zipWithNext { a, b -> b - a }.take(7)
        assertEquals(listOf(1_000L, 2_000, 4_000, 8_000, 16_000, 30_000, 30_000), gaps)
    }
}
