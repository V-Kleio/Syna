package com.lgtm.syna.ui.screen.onboarding

import com.lgtm.syna.FakeProfileRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingViewModelTest {

    @Test
    fun validNameAndPasswordRegisterATrimmedProfile() {
        val profile = FakeProfileRepository()
        val vm = OnboardingViewModel(profile)

        val result = runBlocking { vm.register("  Raven-1  ", "secret".toCharArray()) }

        assertTrue(result.isSuccess)
        assertEquals(1, profile.registerCalls)
        assertEquals("Raven-1", profile.lastRegisteredName)
        assertArrayEquals("secret".toCharArray(), profile.lastRegisterPassword)
    }

    @Test
    fun blankNameFailsWithoutCallingTheRepository() {
        val profile = FakeProfileRepository()
        val vm = OnboardingViewModel(profile)

        val result = runBlocking { vm.register("   ", "secret".toCharArray()) }

        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        assertEquals(0, profile.registerCalls)
    }

    @Test
    fun nameLongerThanSixtyFourCharactersFails() {
        val profile = FakeProfileRepository()
        val vm = OnboardingViewModel(profile)

        val result = runBlocking { vm.register("a".repeat(65), "secret".toCharArray()) }

        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        assertEquals(0, profile.registerCalls)
    }

    @Test
    fun emptyPasswordFailsWithoutCallingTheRepository() {
        val profile = FakeProfileRepository()
        val vm = OnboardingViewModel(profile)

        val result = runBlocking { vm.register("Raven-1", CharArray(0)) }

        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        assertEquals(0, profile.registerCalls)
    }

    @Test
    fun repositoryValidationErrorIsReturnedToTheUi() {
        val profile = FakeProfileRepository().apply {
            registerFailure = IllegalArgumentException("A profile already exists")
        }
        val vm = OnboardingViewModel(profile)

        val result = runBlocking { vm.register("Raven-1", "secret".toCharArray()) }

        assertEquals("A profile already exists", result.exceptionOrNull()?.message)
        assertEquals(1, profile.registerCalls)
    }

    @Test
    fun unexpectedRepositoryFailureIsReturnedAsAGenericFailure() {
        val profile = FakeProfileRepository().apply {
            registerFailure = IllegalStateException("database unavailable")
        }
        val vm = OnboardingViewModel(profile)

        val result = runBlocking { vm.register("Raven-1", "secret".toCharArray()) }

        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertEquals(1, profile.registerCalls)
    }
}
