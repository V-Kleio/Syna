package com.lgtm.syna.ui.screen.login

import com.lgtm.core.network.fake.FakeIdentityManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginViewModelTest {

    private val accountId = "test-account"

    @Test
    fun noIdentitySignInCreatesOneAndReturnsARealPayload() {
        val identity = FakeIdentityManager()
        val vm = LoginViewModel(identity, accountId)

        assertFalse(vm.hasIdentity())
        assertNull(vm.peerIdShort())
        assertNull(vm.fullPeerId())
        assertNull(vm.handle())

        val result = runBlocking { vm.signIn("  Raven-1  ") }

        assertTrue(result.isSuccess)
        assertTrue(vm.hasIdentity())
        assertNotNull(vm.peerIdShort())
        assertNotNull(vm.fullPeerId())
        assertNotNull(vm.handle())
        assertTrue(identity.qrPayload(accountId, "Raven-1").startsWith("syna://v1/"))
    }

    @Test
    fun signInDoesNotRotateAKeyThatAlreadyExists() {
        val identity = FakeIdentityManager()
        val first = runBlocking { identity.createIdentity(accountId) }
        val vm = LoginViewModel(identity, accountId)

        assertTrue(runBlocking { vm.signIn("Another name") }.isSuccess)

        assertEquals(first.peerId, identity.identityOf(accountId).peerId)
    }

    @Test
    fun replaceCreatesANewLocalKey() {
        val identity = FakeIdentityManager()
        val first = runBlocking { identity.createIdentity(accountId) }
        val vm = LoginViewModel(identity, accountId)

        assertTrue(runBlocking { vm.replace("Raven-1") }.isSuccess)

        assertNotEquals(first.peerId, identity.identityOf(accountId).peerId)
    }

    @Test
    fun blankCallsignNeverCreatesAKey() {
        val identity = FakeIdentityManager()
        val vm = LoginViewModel(identity, accountId)

        assertTrue(runBlocking { vm.signIn("   ") }.isFailure)
        assertFalse(vm.hasIdentity())
    }

    @Test
    fun emptyExistingNameFallsBackToLocalNode() {
        val vm = LoginViewModel(FakeIdentityManager(), accountId)

        assertEquals("Local Node", vm.existingName(""))
        assertEquals("Raven-1", vm.existingName("  Raven-1  "))
    }

    @Test
    fun callsignIsLimitedToTwentyFourCharacters() {
        val vm = LoginViewModel(FakeIdentityManager(), accountId)

        assertEquals(24, vm.existingName("a".repeat(40)).length)
    }
}
