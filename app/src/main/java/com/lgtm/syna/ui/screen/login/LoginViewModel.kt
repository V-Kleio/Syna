package com.lgtm.syna.ui.screen.login

import androidx.lifecycle.ViewModel
import com.lgtm.core.data.repository.ProfileRepository

/**
 * Password unlock for the local account (PLAN-ADDITIONS §3.1.6).
 *
 * The ViewModel never stores the password: the caller owns the [CharArray] and
 * clears it as soon as [unlock] returns. It deliberately knows nothing about the
 * transport, location, or remote storage.
 */
class LoginViewModel(
    private val profile: ProfileRepository,
) : ViewModel() {

    /** Returns false for a wrong password or a missing account. */
    suspend fun unlock(password: CharArray): Boolean = profile.login(password)

    /** Local convenience unlock after the platform biometric prompt succeeded. */
    suspend fun unlockWithBiometric(): Boolean = profile.unlockWithBiometric()

    suspend fun isBiometricUnlockEnabled(): Boolean = profile.isBiometricUnlockEnabled()

    /**
     * Recovery for a profile whose identity key no longer exists. The repository
     * moves the session to Unregistered, which sends the UI back to onboarding.
     */
    suspend fun resetLocalProfile() = profile.deleteAccount()
}
