package com.lgtm.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "device_profile")
internal data class DeviceProfileEntity(
    @PrimaryKey val id: Int,
    @ColumnInfo(name = "password_hash") val passwordHash: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "location_sharing_enabled", defaultValue = "0")
    val locationSharingEnabled: Boolean = false,
    @ColumnInfo(name = "biometric_unlock_enabled", defaultValue = "0")
    val biometricUnlockEnabled: Boolean = false,
    @ColumnInfo(name = "biometric_prompt_seen", defaultValue = "0")
    val biometricPromptSeen: Boolean = false,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
)
