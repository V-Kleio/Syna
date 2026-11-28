package com.lgtm.syna.ui.util

import com.lgtm.core.model.PeerId
import com.lgtm.core.network.fake.FakeIdentityManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IdentityFormatTest {

    private val peerId = PeerId("0123456789abcdef0123456789abcdef")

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

        assertNull(IdentityFormat.peerIdShort(identity))
        assertNull(IdentityFormat.fullPeerId(identity))
        assertNull(IdentityFormat.handle(identity))
        assertNull(IdentityFormat.publicKeyId(identity))
    }

    @Test
    fun formattedValuesFollowTheCreatedIdentity() {
        val identity = FakeIdentityManager()
        identity.createIdentity()
        val me = identity.myIdentity()

        assertEquals(
            me.peerId.value.take(16).uppercase().chunked(4).joinToString("-"),
            IdentityFormat.peerIdShort(identity),
        )
        assertEquals(me.peerId.value, IdentityFormat.fullPeerId(identity))
        assertEquals("@" + me.peerId.hint, IdentityFormat.handle(identity))
        assertEquals(
            me.publicKey.take(8)
                .joinToString("") { byte -> String.format("%02X", byte) }
                .chunked(4)
                .joinToString("-"),
            IdentityFormat.publicKeyId(identity),
        )
    }
}
