package com.lgtm.core.data.repository

import androidx.room.withTransaction
import com.lgtm.core.data.local.DeviceProfileEntity
import com.lgtm.core.data.local.SynaDatabase
import com.lgtm.core.data.model.DeviceProfile
import com.lgtm.core.network.api.IdentityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal const val LOCAL_ACCOUNT_ID = "device_profile_1"

internal class RoomProfileRepository(
    private val database: SynaDatabase,
    private val identity: IdentityManager,
) : ProfileRepository {
    private val dao = database.deviceProfileDao()
    private val mutex = Mutex()
    private val state = MutableStateFlow<AccountSession>(AccountSession.Loading)

    override val session: Flow<AccountSession> = state.onStart {
        mutex.withLock {
            if (state.value == AccountSession.Loading) refreshLockedState()
        }
    }

    override suspend fun register(displayName: String, password: CharArray): DeviceProfile = mutex.withLock {
        check(dao.find() == null) { "A profile already exists" }
        val name = validatedName(displayName)
        require(password.isNotEmpty()) { "Enter a password" }
        val hash = withContext(Dispatchers.Default) { ProfilePassword.encode(password) }
        withContext(Dispatchers.IO) {
            if (identity.hasIdentity(LOCAL_ACCOUNT_ID)) identity.wipe(LOCAL_ACCOUNT_ID)
            identity.createIdentity(LOCAL_ACCOUNT_ID)
        }
        val row = DeviceProfileEntity(
            DeviceProfile.ID,
            hash,
            name,
            locationSharingEnabled = true,
            createdAtMs = System.currentTimeMillis(),
        )
        withContext(NonCancellable) {
            dao.insert(row)
            unlock(row.toProfile())
        }
    }

    override suspend fun login(password: CharArray): Boolean = mutex.withLock {
        val row = dao.find() ?: return@withLock false
        val matches = withContext(Dispatchers.Default) { ProfilePassword.matches(password, row.passwordHash) }
        if (!matches) return@withLock false
        if (!hasIdentity()) {
            state.value = AccountSession.MissingIdentity
            return@withLock false
        }
        unlock(row.toProfile())
        true
    }

    override suspend fun unlockWithBiometric(): Boolean = mutex.withLock {
        val row = dao.find() ?: return@withLock false
        if (!row.biometricUnlockEnabled) return@withLock false
        if (!hasIdentity()) {
            state.value = AccountSession.MissingIdentity
            return@withLock false
        }
        unlock(row.toProfile())
        true
    }

    override suspend fun isBiometricUnlockEnabled(): Boolean = mutex.withLock {
        dao.find()?.biometricUnlockEnabled == true
    }

    override suspend fun setBiometricUnlockEnabled(enabled: Boolean) = mutex.withLock {
        val profile = unlockedProfile()
        withContext(NonCancellable) {
            dao.setBiometricUnlock(enabled)
            unlock(profile.copy(biometricUnlockEnabled = enabled, biometricPromptSeen = true))
        }
        Unit
    }

    override suspend fun markBiometricPromptSeen() = mutex.withLock {
        val profile = unlockedProfile()
        withContext(NonCancellable) {
            dao.markBiometricPromptSeen()
            unlock(profile.copy(biometricPromptSeen = true))
        }
        Unit
    }

    override suspend fun logout() = mutex.withLock { refreshLockedState() }

    override suspend fun renameDisplayName(displayName: String) = mutex.withLock {
        val profile = unlockedProfile()
        val name = validatedName(displayName)
        withContext(NonCancellable) {
            dao.rename(name)
            unlock(profile.copy(displayName = name))
        }
        Unit
    }

    override suspend fun qrPayload(): String = mutex.withLock {
        val name = unlockedProfile().displayName
        withContext(Dispatchers.IO) { identity.qrPayload(LOCAL_ACCOUNT_ID, name) }
    }

    override suspend fun setLocationSharingEnabled(enabled: Boolean) = mutex.withLock {
        val profile = unlockedProfile()
        withContext(NonCancellable) {
            dao.setLocationSharing(enabled)
            unlock(profile.copy(locationSharingEnabled = enabled))
        }
        Unit
    }

    override suspend fun deleteAccount() = mutex.withLock {
        check(
            state.value is AccountSession.Unlocked ||
                state.value == AccountSession.Locked ||
                state.value == AccountSession.MissingIdentity,
        ) { "Unlock your profile before deleting it" }
        withContext(NonCancellable) {
            state.value = AccountSession.Locked
            database.withTransaction {
                database.friendDao().deleteAll()
                dao.delete()
            }
            state.value = AccountSession.Unregistered
            withContext(Dispatchers.IO) { identity.wipe(LOCAL_ACCOUNT_ID) }
        }
    }

    internal suspend fun <T> whileUnlocked(block: suspend () -> T): T = mutex.withLock {
        unlockedProfile()
        block()
    }

    internal suspend fun <T> ifUnlocked(block: suspend () -> T): T? = mutex.withLock {
        if (state.value is AccountSession.Unlocked) block() else null
    }

    private suspend fun refreshLockedState() {
        state.value = when {
            dao.find() == null -> AccountSession.Unregistered
            hasIdentity() -> AccountSession.Locked
            else -> AccountSession.MissingIdentity
        }
    }

    private suspend fun hasIdentity(): Boolean =
        withContext(Dispatchers.IO) { identity.hasIdentity(LOCAL_ACCOUNT_ID) }

    private fun unlockedProfile(): DeviceProfile =
        checkNotNull((state.value as? AccountSession.Unlocked)?.profile) { "Unlock your profile first" }

    private fun unlock(profile: DeviceProfile): DeviceProfile {
        state.value = AccountSession.Unlocked(profile)
        return profile
    }

    private fun DeviceProfileEntity.toProfile() = DeviceProfile(
        displayName = displayName,
        createdAtMs = createdAtMs,
        locationSharingEnabled = locationSharingEnabled,
        biometricUnlockEnabled = biometricUnlockEnabled,
        biometricPromptSeen = biometricPromptSeen,
    )
}

internal fun validatedName(displayName: String): String {
    val name = displayName.trim()
    require(name.length in 1..64 && name.none { it.isISOControl() }) { "Enter a name of 1–64 characters" }
    return name
}
