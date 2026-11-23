package com.lgtm.core.network.fake

import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.NetworkSession
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.api.TrustStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FakeSynaNetworkTest {

    private val trustAll = object : TrustStore {
        override suspend fun isTrusted(peerId: PeerId, publicKey: ByteArray) = true
    }

    private fun session(accountId: String) = NetworkSession(accountId, trustAll)

    // runTest uses virtual time: advanceTimeBy skips the fake's delays instantly.
    // backgroundScope is cancelled when the test ends, so the endless script cannot leak.

    @Test
    fun `start then stop leaves no peers`() = runTest {
        val network = FakeSynaNetwork(backgroundScope)

        network.start(session("alice"))
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(NetworkStatus.Running, network.status.value)
        assertTrue(network.peers.value.values.all { it == PeerState.SECURED })
        assertEquals(network.friends.size, network.peers.value.size)

        network.stop()
        advanceTimeBy(10_000)
        runCurrent()
        assertTrue(network.peers.value.isEmpty())
        assertEquals(NetworkStatus.Stopped, network.status.value)
    }

    @Test
    fun `switching account requires stop first`() = runTest {
        val network = FakeSynaNetwork(backgroundScope)
        network.start(session("alice"))

        network.start(session("alice")) // same account again: no-op
        assertThrows(IllegalStateException::class.java) { network.start(session("bob")) }

        network.stop()
        network.start(session("bob"))
        assertEquals(NetworkStatus.Running, network.status.value)
    }
}
