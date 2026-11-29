package com.lgtm.core.data.repository

import com.lgtm.core.data.model.DeviceProfile
import kotlinx.coroutines.flow.Flow

/** In-memory access state for the account on this installation. */
sealed interface AccountSession {
    data object Loading : AccountSession
    data object Unregistered : AccountSession
    data object Locked : AccountSession
    data object MissingIdentity : AccountSession
    data class Unlocked(val profile: DeviceProfile) : AccountSession
}

/** Owns registration, local authentication and profile settings for the singleton account. */
interface ProfileRepository {
    /** Emits the current session on collection and subsequent changes, including profile edits. */
    val session: Flow<AccountSession>

    /** Creates an identity and unlocks a new local profile. The caller clears its password buffer. */
    suspend fun register(displayName: String, password: CharArray): DeviceProfile

    /**
     * Unlocks the account when the password matches. Returns false for
     * invalid credentials or a missing account. Both credential operations leave the caller
     * responsible for clearing its password buffer and must never retain or log plaintext.
     */
    suspend fun login(password: CharArray): Boolean

    suspend fun renameDisplayName(displayName: String)

    /** Returns the current identity's invitation using the saved display name. */
    suspend fun qrPayload(): String

    /** Locks account access and stops session work while preserving the profile and history. */
    suspend fun logout()

    /** Changes the persisted preference for the unlocked account. The initial value is false. */
    suspend fun setLocationSharingEnabled(enabled: Boolean)

    /** Stops session work, clears account data and wipes the identity with retryable cleanup. */
    suspend fun deleteAccount()
}
