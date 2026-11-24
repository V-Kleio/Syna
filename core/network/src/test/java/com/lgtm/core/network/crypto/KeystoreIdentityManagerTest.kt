package com.lgtm.core.network.crypto

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The real manager logic over software keys (the Keystore itself is tested on a phone, in androidTest). */
class KeystoreIdentityManagerTest {

    private val ids = KeystoreIdentityManager(SoftwareIdentityKeyStore())

    @Test
    fun `two accounts get different PeerIds`() = runTest {
        val a = ids.createIdentity("alice")
        val b = ids.createIdentity("bob")

        assertNotEquals(a.peerId, b.peerId)
        assertEquals(a, ids.identityOf("alice"))
        assertEquals(b, ids.identityOf("bob"))
        assertEquals(P256.ENCODED_LENGTH, a.publicKey.size)
    }

    @Test
    fun `wipe removes only that account`() = runTest {
        ids.createIdentity("alice")
        val b = ids.createIdentity("bob")

        ids.wipe("alice")

        assertFalse(ids.hasIdentity("alice"))
        assertTrue(ids.hasIdentity("bob"))
        assertEquals(b, ids.identityOf("bob"))
        assertThrows(IllegalStateException::class.java) { ids.identityOf("alice") }
    }

    @Test
    fun `creating twice for one account fails, after wipe it gives a new key`() = runTest {
        val first = ids.createIdentity("alice")
        assertTrue(runCatching { ids.createIdentity("alice") }.exceptionOrNull() is IllegalStateException)

        ids.wipe("alice")
        assertNotEquals(first.peerId, ids.createIdentity("alice").peerId)
    }

    @Test
    fun `concurrent creates for one account make exactly one key`() = runTest {
        // Real threads (Dispatchers.IO) and a slow store: without the Mutex both calls would see
        // "no key yet" and the second would silently replace the first.
        val inner = SoftwareIdentityKeyStore()
        val slow = object : IdentityKeyStore by inner {
            override fun create(accountId: String): ByteArray {
                Thread.sleep(200)
                return inner.create(accountId)
            }
        }
        val manager = KeystoreIdentityManager(slow)
        val results = List(2) { async(Dispatchers.Default) { runCatching { manager.createIdentity("alice") } } }.awaitAll()

        assertEquals(1, results.count { it.isSuccess })
        assertEquals(results.first { it.isSuccess }.getOrThrow(), manager.identityOf("alice"))
    }

    @Test
    fun `QR round trip carries the account's own identity`() = runTest {
        val a = ids.createIdentity("alice")
        ids.createIdentity("bob")

        val invite = ids.parseQr(ids.qrPayload("alice", "  Alice K/1 ")).getOrThrow()

        assertEquals(a, invite.identity)
        assertEquals("Alice K/1", invite.displayName)
    }

    @Test
    fun `parseQr returns failure instead of throwing`() {
        assertTrue(ids.parseQr("hello").isFailure)
    }

    @Test
    fun `safety code is the same from both accounts`() = runTest {
        val a = ids.createIdentity("alice")
        val b = ids.createIdentity("bob")

        val code = ids.safetyCode("alice", b)
        assertEquals(code, ids.safetyCode("bob", a))
        assertTrue(Regex("""\d{4} \d{4} \d{4}""").matches(code))
    }

    @Test
    fun `unsafe accountIds are rejected`() {
        for (bad in listOf("", "a b", "../x", "é", "x".repeat(65))) {
            assertThrows(IllegalArgumentException::class.java) { ids.hasIdentity(bad) }
        }
        assertFalse(ids.hasIdentity("0b9f6c1e-3c1a-4d1e-9f53-2a7d1c0e8b11"))
    }
}
