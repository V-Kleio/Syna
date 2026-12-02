package com.lgtm.core.data.repository

import com.lgtm.core.data.model.FriendLastLocation
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** Provides saved locations independently of the friends' current connection status. */
interface LastKnownLocationRepository {
    fun observeLastKnownLocations(): Flow<Map<UUID, FriendLastLocation>>

    /** Emits null when the account is locked or the friend has no saved location. */
    fun observeLastKnownLocation(friendId: UUID): Flow<FriendLastLocation?>
}
