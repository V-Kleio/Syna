package com.lgtm.syna.ui.screen.login

import com.lgtm.syna.FakeProfileRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginViewModelTest {

    @Test
    fun unlockReturnsTrueForTheMatchingPassword() {
        val profile = FakeProfileRepository(expectedPassword = "secret")
        val vm = LoginViewModel(profile)

        val unlocked = runBlocking { vm.unlock("secret".toCharArray()) }

        assertTrue(unlocked)
        assertEquals(1, profile.loginCalls)
    }

    @Test
    fun unlockReturnsFalseForAWrongPassword() {
        val profile = FakeProfileRepository(expectedPassword = "secret")
        val vm = LoginViewModel(profile)

        val unlocked = runBlocking { vm.unlock("wrong".toCharArray()) }

        assertFalse(unlocked)
        assertEquals(1, profile.loginCalls)
    }

    @Test
    fun biometricUnlockBypassesThePasswordEntry() {
        val profile = FakeProfileRepository(initialSession = com.lgtm.core.data.repository.AccountSession.Locked)
        runBlocking { profile.setBiometricUnlockEnabled(true) }
        val vm = LoginViewModel(profile)

        val unlocked = runBlocking { vm.unlockWithBiometric() }

        assertTrue(unlocked)
        assertEquals(1, profile.biometricUnlockCalls)
        assertEquals(0, profile.loginCalls)
    }

    @Test
    fun biometricUnlockRequiresTheSetting() {
        val profile = FakeProfileRepository(initialSession = com.lgtm.core.data.repository.AccountSession.Locked)
        val vm = LoginViewModel(profile)

        val unlocked = runBlocking { vm.unlockWithBiometric() }

        assertFalse(unlocked)
        assertEquals(1, profile.biometricUnlockCalls)
    }

    @Test
    fun resetLocalProfileDeletesTheAccount() {
        val profile = FakeProfileRepository()
        val vm = LoginViewModel(profile)

        runBlocking { vm.resetLocalProfile() }

        assertEquals(1, profile.deleteCalls)
    }
}
