package com.lgtm.syna.ui.screen.login

import com.lgtm.core.network.fake.FakeIdentityManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginViewModelTest {

    @Test
    fun noIdentitySignInCreatesOneAndReturnsARealPayload() {
        val identity = FakeIdentityManager()
        val vm = LoginViewModel(identity)

        assertFalse(vm.hasIdentity())
        assertNull(vm.peerIdShort())
        assertNull(vm.fullPeerId())
        assertNull(vm.handle())

        val result = vm.signIn("  Raven-1  ")

        assertTrue(result.isSuccess)
        assertTrue(vm.hasIdentity())
        assertNotNull(vm.peerIdShort())
        assertNotNull(vm.fullPeerId())
        assertNotNull(vm.handle())
        assertTrue(identity.myQrPayload("Raven-1").startsWith("syna://fake/"))
    }

    @Test
    fun signInDoesNotRotateAKeyThatAlreadyExists() {
        val identity = FakeIdentityManager()
        val first = identity.createIdentity()
        val vm = LoginViewModel(identity)

        assertTrue(vm.signIn("Another name").isSuccess)

        assertEquals(first.peerId, identity.myIdentity().peerId)
    }

    @Test
    fun replaceCreatesANewLocalKey() {
        val identity = FakeIdentityManager()
        val first = identity.createIdentity()
        val vm = LoginViewModel(identity)

        assertTrue(vm.replace("Raven-1").isSuccess)

        assertNotEquals(first.peerId, identity.myIdentity().peerId)
    }

    @Test
    fun blankCallsignNeverCreatesAKey() {
        val identity = FakeIdentityManager()
        val vm = LoginViewModel(identity)

        assertTrue(vm.signIn("   ").isFailure)
        assertFalse(vm.hasIdentity())
    }

    @Test
    fun emptyExistingNameFallsBackToLocalNode() {
        val vm = LoginViewModel(FakeIdentityManager())

        assertEquals("Local Node", vm.existingName(""))
        assertEquals("Raven-1", vm.existingName("  Raven-1  "))
    }

    @Test
    fun callsignIsLimitedToTwentyFourCharacters() {
        val vm = LoginViewModel(FakeIdentityManager())

        assertEquals(24, vm.existingName("a".repeat(40)).length)
    }
}
