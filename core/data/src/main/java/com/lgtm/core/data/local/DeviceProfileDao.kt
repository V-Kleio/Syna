package com.lgtm.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
internal interface DeviceProfileDao {
    @Query("SELECT * FROM device_profile WHERE id = 1")
    suspend fun find(): DeviceProfileEntity?

    @Insert
    suspend fun insert(profile: DeviceProfileEntity)

    @Query("UPDATE device_profile SET display_name = :name WHERE id = 1")
    suspend fun rename(name: String)

    @Query("UPDATE device_profile SET location_sharing_enabled = :enabled WHERE id = 1")
    suspend fun setLocationSharing(enabled: Boolean)

    @Query("UPDATE device_profile SET biometric_unlock_enabled = :enabled, biometric_prompt_seen = 1 WHERE id = 1")
    suspend fun setBiometricUnlock(enabled: Boolean)

    @Query("UPDATE device_profile SET biometric_prompt_seen = 1 WHERE id = 1")
    suspend fun markBiometricPromptSeen()

    @Query("DELETE FROM device_profile WHERE id = 1")
    suspend fun delete()
}
