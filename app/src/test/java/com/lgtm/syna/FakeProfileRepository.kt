package com.lgtm.syna

import com.lgtm.core.data.model.DeviceProfile
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.core.data.repository.ProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Minimal in-memory ProfileRepository for ViewModel tests. */
class FakeProfileRepository(
    private val expectedPassword: String = "secret",
    initialSession: AccountSession = AccountSession.Unregistered,
) : ProfileRepository {

    private val state = MutableStateFlow(initialSession)
    override val session: Flow<AccountSession> = state

    var registerCalls = 0
        private set
    var lastRegisteredName: String? = null
        private set
    var lastRegisterPassword: CharArray? = null
        private set

    var loginCalls = 0
        private set
    var biometricUnlockCalls = 0
        private set
    var biometricEnabled = false
        private set
    var biometricPromptSeen = false
        private set
    var deleteCalls = 0
        private set

    /** When set, register throws instead of creating a profile. */
    var registerFailure: Throwable? = null

    /** Overrides password matching when set. */
    var loginResult: Boolean? = null

    override suspend fun register(displayName: String, password: CharArray): DeviceProfile {
        registerCalls++
        lastRegisteredName = displayName
        lastRegisterPassword = password.copyOf()
        registerFailure?.let { throw it }
        val profile = DeviceProfile(displayName, createdAtMs = 0L)
        state.value = AccountSession.Unlocked(profile)
        return profile
    }

    override suspend fun login(password: CharArray): Boolean {
        loginCalls++
        val matches = loginResult ?: password.concatToString() == expectedPassword
        if (matches) {
            state.value = AccountSession.Unlocked(DeviceProfile("Raven-1", createdAtMs = 0L))
        }
        return matches
    }

    override suspend fun unlockWithBiometric(): Boolean {
        biometricUnlockCalls++
        if (!biometricEnabled) return false
        state.value = AccountSession.Unlocked(DeviceProfile("Raven-1", createdAtMs = 0L))
        return true
    }

    override suspend fun isBiometricUnlockEnabled(): Boolean = biometricEnabled

    override suspend fun setBiometricUnlockEnabled(enabled: Boolean) {
        biometricEnabled = enabled
        biometricPromptSeen = true
    }

    override suspend fun markBiometricPromptSeen() {
        biometricPromptSeen = true
    }

    override suspend fun renameDisplayName(displayName: String) = Unit

    override suspend fun qrPayload(): String = "syna://v1/test"

    override suspend fun logout() = Unit

    override suspend fun setLocationSharingEnabled(enabled: Boolean) = Unit

    override suspend fun deleteAccount() {
        deleteCalls++
        state.value = AccountSession.Unregistered
    }
}
