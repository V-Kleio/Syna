package com.lgtm.core.data.model

/** The single local account's UI-visible profile. Timestamps use Unix epoch milliseconds. */
data class DeviceProfile(
    val displayName: String,
    val createdAtMs: Long,
    val locationSharingEnabled: Boolean = false,
    val biometricUnlockEnabled: Boolean = false,
    val biometricPromptSeen: Boolean = false,
) {
    /** The database must enforce this singleton key. */
    val id: Int get() = ID

    companion object {
        const val ID = 1
    }
}

