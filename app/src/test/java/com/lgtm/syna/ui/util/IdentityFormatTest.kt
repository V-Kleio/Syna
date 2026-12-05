package com.lgtm.syna.ui.util

import com.lgtm.core.model.PeerId
import com.lgtm.core.network.fake.FakeIdentityManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IdentityFormatTest {

    private val peerId = PeerId("0123456789abcdef0123456789abcdef")
    private val accountId = "test-account"

    @Test
    fun peerIdShortGroupsFirstSixteenHexInFours() {
        assertEquals("0123-4567-89AB-CDEF", IdentityFormat.peerIdShort(peerId))
    }

    @Test
    fun handleUsesFirstEightLowercaseHex() {
        assertEquals("@01234567", IdentityFormat.handle(peerId))
    }

    @Test
    fun publicKeyIdGroupsFirstEightBytes() {
        val key = ByteArray(32) { index -> (index + 1).toByte() }
        assertEquals("0102-0304-0506-0708", IdentityFormat.publicKeyId(key))
    }

    @Test
    fun emptyIdentityHasNoFormattedValues() {
        val identity = FakeIdentityManager()

        assertNull(IdentityFormat.peerIdShort(identity, accountId))
        assertNull(IdentityFormat.fullPeerId(identity, accountId))
        assertNull(IdentityFormat.handle(identity, accountId))
        assertNull(IdentityFormat.publicKeyId(identity, accountId))
    }

    @Test
    fun formattedValuesFollowTheCreatedIdentity() {
        val identity = FakeIdentityManager()
        runBlocking { identity.createIdentity(accountId) }
        val me = identity.identityOf(accountId)

        assertEquals(
            me.peerId.value.take(16).uppercase().chunked(4).joinToString("-"),
            IdentityFormat.peerIdShort(identity, accountId),
        )
        assertEquals(me.peerId.value, IdentityFormat.fullPeerId(identity, accountId))
        assertEquals("@" + me.peerId.hint, IdentityFormat.handle(identity, accountId))
        assertEquals(
            me.publicKey.take(8)
                .joinToString("") { byte -> String.format("%02X", byte) }
                .chunked(4)
                .joinToString("-"),
            IdentityFormat.publicKeyId(identity, accountId),
        )
    }
}
