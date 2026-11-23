package com.lgtm.core.network.fake

import com.lgtm.core.model.PeerId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FakeTrustStoreTest {

    private val bob = fakeIdentity("bob")
    private val carol = fakeIdentity("carol")

    @Test
    fun `trusts only the exact key that was scanned`() = runTest {
        val store = FakeTrustStore(bob)
        assertTrue(store.isTrusted(bob.peerId, bob.publicKey))
        assertFalse(store.isTrusted(bob.peerId, carol.publicKey))      // right PeerId, wrong key
        assertFalse(store.isTrusted(carol.peerId, carol.publicKey))
    }

    @Test
    fun `friends emits the current set at once and on every change`() = runTest {
        val store = FakeTrustStore(bob)
        val seen = mutableListOf<Set<PeerId>>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { store.friends.toList(seen) }

        store.add(carol)
        store.add(carol)                                                 // no change, no emission
        store.remove(bob.peerId)

        assertEquals(
            listOf(setOf(bob.peerId), setOf(bob.peerId, carol.peerId), setOf(carol.peerId)),
            seen,
        )
        assertFalse(store.isTrusted(bob.peerId, bob.publicKey))           // deleted friend
    }
}
