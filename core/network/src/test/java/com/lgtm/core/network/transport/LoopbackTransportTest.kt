package com.lgtm.core.network.transport

import com.lgtm.core.network.InternalSynaApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The fake must behave like Nearby, or every test built on it lies. */
@OptIn(InternalSynaApi::class, ExperimentalCoroutinesApi::class)
class LoopbackTransportTest {

    private val air = LoopbackAir()
    private val a = air.newPhone()
    private val b = air.newPhone()

    /** Collect a phone's events from now on, without missing any. */
    private fun TestScope.record(t: Transport): List<TransportEvent> {
        val seen = mutableListOf<TransportEvent>()
        backgroundScope.launchUnconfined(this) { t.events.toList(seen) }
        return seen
    }

    private fun CoroutineScope.launchUnconfined(test: TestScope, block: suspend CoroutineScope.() -> Unit) =
        launch(UnconfinedTestDispatcher(test.testScheduler), block = block)

    @Test
    fun `started phones in range discover each other`() = runTest {
        val c = air.newPhone()
        air.setInRange(a, c, false)
        a.start("aaaa")
        b.start("bbbb")
        c.start("cccc")

        assertEquals(setOf(b.id), a.endpoints.value.keys)
        assertEquals("bbbb", a.endpoints.value.getValue(b.id).name)
        assertEquals(setOf(a.id, c.id), b.endpoints.value.keys)
        assertEquals(setOf(b.id), c.endpoints.value.keys)
    }

    @Test
    fun `connect links both sides and bytes flow in order`() = runTest {
        val seenA = record(a)
        val seenB = record(b)
        a.start("aaaa")
        b.start("bbbb")

        assertTrue(a.connect(b.id).isSuccess)
        assertTrue(a.connect(b.id).isSuccess)            // already connected: success, no second event
        b.send(a.id, byteArrayOf(1))
        b.send(a.id, byteArrayOf(2))

        assertEquals(listOf(TransportEvent.Connected(b.id, "bbbb", outgoing = true)), seenA.filterIsInstance<TransportEvent.Connected>())
        assertEquals(listOf(TransportEvent.Connected(a.id, "aaaa", outgoing = false)), seenB.filterIsInstance<TransportEvent.Connected>())
        assertEquals(listOf(1.toByte(), 2.toByte()), seenA.filterIsInstance<TransportEvent.BytesReceived>().map { it.bytes.single() })
        assertEquals(EndpointState.CONNECTED, b.endpoints.value.getValue(a.id).state)
    }

    @Test
    fun `the air can tamper with or drop payloads`() = runTest {
        val seenB = record(b)
        a.start("aaaa")
        b.start("bbbb")
        a.connect(b.id)
        air.onTheAir = { _, _, bytes -> if (bytes[0] == 0.toByte()) null else bytes.also { it[0] = 9 } }

        a.send(b.id, byteArrayOf(0))
        a.send(b.id, byteArrayOf(5))

        assertEquals(listOf(9.toByte()), seenB.filterIsInstance<TransportEvent.BytesReceived>().map { it.bytes.single() })
    }

    @Test
    fun `send needs a connection`() = runTest {
        a.start("aaaa")
        b.start("bbbb")
        assertTrue(a.send(b.id, byteArrayOf(1)).isFailure)
        assertTrue(a.connect("nobody").isFailure)
    }

    @Test
    fun `hanging up, walking apart and stopping drop the link on both sides`() = runTest {
        val seenA = record(a)
        val seenB = record(b)
        a.start("aaaa")
        b.start("bbbb")

        a.connect(b.id)
        a.disconnect(b.id)                               // the side that hangs up hears it too
        assertEquals(1, seenA.count { it is TransportEvent.Disconnected })
        assertEquals(1, seenB.count { it is TransportEvent.Disconnected })
        assertEquals(EndpointState.DISCOVERED, a.endpoints.value.getValue(b.id).state)

        a.connect(b.id)
        air.setInRange(a, b, false)
        assertEquals(2, seenB.count { it is TransportEvent.Disconnected })
        assertEquals(listOf(TransportEvent.EndpointLost(a.id)), seenB.filterIsInstance<TransportEvent.EndpointLost>())
        assertTrue(b.endpoints.value.isEmpty())

        air.setInRange(a, b, true)                       // back in range: found again
        a.connect(b.id)
        b.stop()
        assertEquals(3, seenA.count { it is TransportEvent.Disconnected })
        assertTrue(a.endpoints.value.isEmpty())
        assertEquals(TransportEvent.Stopped, seenB.last())
    }
}
