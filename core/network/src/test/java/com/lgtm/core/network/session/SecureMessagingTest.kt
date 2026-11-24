package com.lgtm.core.network.session

import com.lgtm.core.network.InternalSynaApi
import com.lgtm.core.network.api.DeliveryReport
import com.lgtm.core.network.api.Incoming
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.api.SendResult
import com.lgtm.core.network.protocol.Frame
import com.lgtm.core.network.protocol.FrameType
import com.lgtm.core.network.transport.LoopbackAir
import com.lgtm.core.network.transport.TransportEvent
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plan 9.1 and 10.1 over LoopbackTransport: chat, ACKs, delivery reports, locations, tampering. */
@OptIn(InternalSynaApi::class)
class SecureMessagingTest {

    private val air = LoopbackAir()

    private fun chat(n: Int, text: String = "hi $n") = Outgoing.Chat("msg-$n", text, sentAt = 1_000L + n)

    /** Two friends, both collecting incoming, SECURED. */
    private fun TestScope.securedFriends(): Pair<Phone, Phone> {
        val (alice, bob) = friends(air)
        alice.collectIncoming()
        bob.collectIncoming()
        alice.start()
        bob.start()
        wait(1_000)
        assertEquals(PeerState.SECURED, alice.stateOf(bob))
        return alice to bob
    }

    private fun isData(bytes: ByteArray) = (Frame.decode(bytes) as? Frame.Decoded.Ok)?.frame?.type == FrameType.DATA

    @Test
    fun `a chat arrives decrypted and the sender gets a delivery report`() = runTest {
        val (alice, bob) = securedFriends()

        assertEquals(SendResult.Sent, alice.net.send(bob.peerId, chat(1, "Where are you? 어디야?")))
        wait(100)

        assertEquals(listOf(Incoming.Chat(alice.peerId, "msg-1", "Where are you? 어디야?", 1_001)), bob.received)
        assertEquals(listOf(DeliveryReport(bob.peerId, "msg-1", delivered = true)), alice.reports)
        wait(20_000)
        assertEquals(1, alice.reports.size)                      // no late "not delivered"
    }

    @Test
    fun `1000 messages each way arrive in order and are all acknowledged`() = runTest {
        val (alice, bob) = securedFriends()

        for (n in 1..1_000) {
            assertEquals(SendResult.Sent, alice.net.send(bob.peerId, chat(n)))
            assertEquals(SendResult.Sent, bob.net.send(alice.peerId, chat(n)))
        }
        wait(1_000)

        assertEquals((1..1_000).map { "msg-$it" }, bob.received.map { (it as Incoming.Chat).messageId })
        assertEquals((1..1_000).map { "msg-$it" }, alice.received.map { (it as Incoming.Chat).messageId })
        assertTrue(alice.reports.all { it.delivered } && alice.reports.size == 1_000)
        assertTrue(bob.reports.all { it.delivered } && bob.reports.size == 1_000)
    }

    @Test
    fun `sending to someone not SECURED is NotConnected, not an error`() = runTest {
        val (alice, bob) = friends(air)
        assertEquals(SendResult.NotConnected, alice.net.send(bob.peerId, chat(1)))   // not started

        alice.start()
        wait(1_000)                                              // bob is offline
        assertEquals(SendResult.NotConnected, alice.net.send(bob.peerId, chat(1)))
        assertEquals(emptyMap<Any, Any>(), alice.net.broadcastLocation(Outgoing.Location(1.0, 2.0, 3f, 4)))
    }

    @Test
    fun `an invalid message is an Error and does not break the session`() = runTest {
        val (alice, bob) = securedFriends()
        assertTrue(alice.net.send(bob.peerId, Outgoing.Chat(" ", "blank id", 1)) is SendResult.Error)
        assertEquals(SendResult.Sent, alice.net.send(bob.peerId, chat(1)))
        wait(100)
        assertEquals(1, bob.received.size)
    }

    @Test
    fun `no ACK within 10 s reports not delivered`() = runTest {
        val (alice, bob) = securedFriends()
        air.onTheAir = { from, _, bytes -> if (from == bob.transport.id) null else bytes }   // ACKs are lost

        alice.net.send(bob.peerId, chat(1))
        wait(9_000)
        assertTrue(alice.reports.isEmpty())
        wait(2_000)

        assertEquals(listOf(DeliveryReport(bob.peerId, "msg-1", delivered = false)), alice.reports)
        assertEquals(1, bob.received.size)                       // it did arrive; only the ACK was lost
    }

    @Test
    fun `a resent messageId is emitted and ACKed again, so M2 decides about duplicates`() = runTest {
        val (alice, bob) = securedFriends()
        alice.net.send(bob.peerId, chat(1))
        wait(100)
        alice.net.send(bob.peerId, chat(1))                      // outbox retry after a lost ACK
        wait(100)

        assertEquals(2, bob.received.size)
        assertEquals(2, alice.reports.count { it.delivered })
    }

    @Test
    fun `a replayed frame is dropped`() = runTest {
        val (alice, bob) = securedFriends()
        var captured: ByteArray? = null
        air.onTheAir = { from, _, bytes -> bytes.also { if (from == alice.transport.id && isData(it)) captured = it } }

        alice.net.send(bob.peerId, chat(1))
        wait(100)
        alice.transport.send(bob.transport.id, captured!!)       // the attacker sends it again
        wait(100)

        assertEquals(1, bob.received.size)
        assertEquals(PeerState.SECURED, bob.stateOf(alice))
    }

    @Test
    fun `tampered frames are dropped and the third one closes the session`() = runTest {
        val (alice, bob) = securedFriends()
        var tamper = true
        air.onTheAir = { from, _, bytes ->
            if (tamper && from == alice.transport.id && isData(bytes)) bytes.also { it[it.size - 1] = (it.last() + 1).toByte() } else bytes
        }

        alice.net.send(bob.peerId, chat(1))
        alice.net.send(bob.peerId, chat(2))
        wait(100)
        assertTrue(bob.received.isEmpty())
        assertEquals(PeerState.SECURED, bob.stateOf(alice))      // two bad tags: still open

        tamper = false
        alice.net.send(bob.peerId, chat(3))
        wait(100)
        assertEquals(listOf("msg-3"), bob.received.map { (it as Incoming.Chat).messageId })

        tamper = true
        alice.net.send(bob.peerId, chat(4))                      // third bad tag: bob hangs up
        wait(100)
        assertEquals(1, bob.events.count { it is TransportEvent.Disconnected })

        tamper = false
        wait(15_000)                                             // a fresh handshake, new keys
        assertEquals(PeerState.SECURED, alice.stateOf(bob))
        assertEquals(SendResult.Sent, alice.net.send(bob.peerId, chat(5)))
        wait(100)
        assertEquals(listOf("msg-3", "msg-5"), bob.received.map { (it as Incoming.Chat).messageId })
    }

    @Test
    fun `a location goes to every SECURED friend and is not ACKed`() = runTest {
        val (alice, bob) = friends(air)
        val carol = Phone("carol", air, this)
        alice.scans(carol)
        carol.scans(alice)
        for (phone in listOf(alice, bob, carol)) {
            phone.collectIncoming()
            phone.start()
        }
        wait(1_000)

        val fix = Outgoing.Location(37.5665, 126.978, 8.5f, 1_762_650_000_000)
        alice.net.setLocationSharing(true)
        val results = alice.net.broadcastLocation(fix)
        wait(100)

        assertEquals(mapOf(bob.peerId to SendResult.Sent, carol.peerId to SendResult.Sent), results)
        val expected = Incoming.Location(alice.peerId, 37.5665, 126.978, 8.5f, 1_762_650_000_000)
        assertEquals(listOf(expected), bob.received)
        assertEquals(listOf(expected), carol.received)
        assertTrue(alice.reports.isEmpty())
    }

    @Test
    fun `nothing is sent while location sharing is off, and stop switches it off`() = runTest {
        val (alice, bob) = securedFriends()
        val fix = Outgoing.Location(1.0, 2.0, 3f, 4)

        val results = alice.net.broadcastLocation(fix)
        wait(100)
        assertTrue(results.getValue(bob.peerId) is SendResult.Error)       // consent checked here too
        assertTrue(bob.received.isEmpty())

        alice.net.setLocationSharing(true)
        alice.net.stop()
        assertEquals(false, alice.net.locationSharing.value)             // logout ends sharing
    }

    @Test
    fun `an older fix arriving late is dropped, until the next session`() = runTest {
        val (alice, bob) = securedFriends()
        alice.net.setLocationSharing(true)

        alice.net.broadcastLocation(Outgoing.Location(1.0, 1.0, 5f, fixTime = 2_000))
        alice.net.broadcastLocation(Outgoing.Location(9.0, 9.0, 5f, fixTime = 1_000))   // older
        alice.net.broadcastLocation(Outgoing.Location(2.0, 2.0, 5f, fixTime = 3_000))
        wait(100)
        assertEquals(listOf(2_000L, 3_000L), bob.received.map { (it as Incoming.Location).fixTime })

        // Alice's clock jumped back. After a reconnect her fixes are believed again.
        air.setInRange(alice.transport, bob.transport, false)
        wait(1_000)
        air.setInRange(alice.transport, bob.transport, true)
        wait(12_000)
        alice.net.broadcastLocation(Outgoing.Location(3.0, 3.0, 5f, fixTime = 500))
        wait(100)
        assertEquals(500L, (bob.received.last() as Incoming.Location).fixTime)
    }

    @Test
    fun `a chat nobody collects is not ACKed, so the sender keeps it in the outbox`() = runTest {
        val (alice, bob) = friends(air)                          // bob's app forgot to collect incoming
        alice.start()
        bob.start()
        wait(1_000)

        alice.net.send(bob.peerId, chat(1))
        wait(11_000)

        assertEquals(listOf(DeliveryReport(bob.peerId, "msg-1", delivered = false)), alice.reports)
    }
}
