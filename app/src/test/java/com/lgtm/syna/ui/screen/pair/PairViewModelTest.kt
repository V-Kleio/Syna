package com.lgtm.syna.ui.screen.pair

import com.lgtm.core.network.fake.FakeIdentityManager
import com.lgtm.syna.ui.components.PairValidation
import com.lgtm.syna.ui.util.IdentityFormat
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PairViewModelTest {

    private val accountId = "test-account"

    private fun friendPayload(name: String = "Raven-1"): String = runBlocking {
        val friend = FakeIdentityManager()
        friend.createIdentity(accountId)
        friend.qrPayload(accountId, name)
    }

    @Test
    fun validateAcceptsARealPayloadWithoutSaving() {
        val vm = PairViewModel(FakeIdentityManager(), accountId)
        val payload = friendPayload("Raven-1")
        val expectedPeer = FakeIdentityManager().parseQr(payload).getOrThrow().identity.peerId

        val result = vm.validate(payload)

        assertTrue(result is PairValidation.Valid)
        result as PairValidation.Valid
        assertEquals("Raven-1", result.displayName)
        assertEquals(IdentityFormat.peerIdShort(expectedPeer), result.peerIdShort)
    }

    @Test
    fun validateRejectsGarbage() {
        val vm = PairViewModel(FakeIdentityManager(), accountId)

        assertEquals(PairValidation.Invalid, vm.validate("not a syna code"))
    }

    @Test
    fun validateRejectsBlankInput() {
        val vm = PairViewModel(FakeIdentityManager(), accountId)

        assertEquals(PairValidation.Invalid, vm.validate("   "))
    }

    @Test
    fun validateTrimsSurroundingWhitespace() {
        val vm = PairViewModel(FakeIdentityManager(), accountId)
        val payload = friendPayload("Mira")

        val result = vm.validate("  $payload  ")

        assertTrue(result is PairValidation.Valid)
        assertEquals("Mira", (result as PairValidation.Valid).displayName)
    }

    @Test
    fun qrPayloadIsNullWithoutIdentity() {
        val vm = PairViewModel(FakeIdentityManager(), accountId)

        assertNull(vm.qrPayload("Explorer"))
        assertTrue(!vm.hasIdentity())
    }

    @Test
    fun qrPayloadUsesTheLocalIdentity() {
        val identity = FakeIdentityManager()
        runBlocking { identity.createIdentity(accountId) }
        val vm = PairViewModel(identity, accountId)

        val payload = vm.qrPayload("Explorer")

        assertNotNull(payload)
        assertTrue(payload!!.startsWith("syna://v1/"))
        assertTrue(vm.hasIdentity())
    }
}
