package com.lgtm.syna.ui.screen.onboarding

import androidx.lifecycle.ViewModel
import com.lgtm.core.data.repository.ProfileRepository

/**
 * Creates the local account backed by [ProfileRepository].
 *
 * Validation lives here so it can be tested without the Android framework; the
 * repository still enforces its own limits. The password array is owned by the
 * caller, which clears it once [register] returns.
 */
class OnboardingViewModel(
    private val profile: ProfileRepository,
) : ViewModel() {

    suspend fun register(displayName: String, password: CharArray): Result<Unit> {
        val name = displayName.trim()
        if (name.length !in MIN_NAME..MAX_NAME) {
            return Result.failure(IllegalArgumentException("Enter a name of 1–64 characters"))
        }
        if (password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a password"))
        }
        return runCatching { profile.register(name, password) }.map { }
    }

    private companion object {
        const val MIN_NAME = 1
        const val MAX_NAME = 64
    }
}
