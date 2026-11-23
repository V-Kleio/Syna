package com.lgtm.core.network.fake

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeIdentityManagerTest {

    private val ids = FakeIdentityManager()

    @Test
    fun `two accounts get different PeerIds`() {
        val a = ids.createIdentity("alice")
        val b = ids.createIdentity("bob")

        assertNotEquals(a.peerId, b.peerId)
        assertEquals(a, ids.identityOf("alice"))
        assertEquals(b, ids.identityOf("bob"))
    }

    @Test
    fun `wipe removes only that account`() {
        ids.createIdentity("alice")
        val b = ids.createIdentity("bob")

        ids.wipe("alice")

        assertFalse(ids.hasIdentity("alice"))
        assertTrue(ids.hasIdentity("bob"))
        assertEquals(b, ids.identityOf("bob"))
        assertThrows(IllegalStateException::class.java) { ids.identityOf("alice") }
    }

    @Test
    fun `creating twice for one account fails, after wipe it gives a new key`() {
        val first = ids.createIdentity("alice")
        assertThrows(IllegalStateException::class.java) { ids.createIdentity("alice") }

        ids.wipe("alice")
        val second = ids.createIdentity("alice")
        assertNotEquals(first.peerId, second.peerId)
    }

    @Test
    fun `QR round trip carries the account's own identity`() {
        val a = ids.createIdentity("alice")
        ids.createIdentity("bob")

        val invite = ids.parseQr(ids.qrPayload("alice", "Alice K/1")).getOrThrow()

        assertEquals(a, invite.identity)
        assertEquals("Alice K/1", invite.displayName)
    }

    @Test
    fun `safety code is the same from both accounts`() {
        val a = ids.createIdentity("alice")
        val b = ids.createIdentity("bob")

        val code = ids.safetyCode("alice", b)
        assertEquals(code, ids.safetyCode("bob", a))
        assertTrue(Regex("""\d{4} \d{4} \d{4}""").matches(code))
    }
}
