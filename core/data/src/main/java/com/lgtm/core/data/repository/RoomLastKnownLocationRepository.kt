package com.lgtm.core.data.repository

import androidx.room.withTransaction
import com.lgtm.core.data.local.FriendLocationEntity
import com.lgtm.core.data.local.SynaDatabase
import com.lgtm.core.data.model.FriendLastLocation
import com.lgtm.core.data.model.isValidLocation
import com.lgtm.core.model.GeoFix
import com.lgtm.core.network.api.Incoming
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.util.UUID

internal class RoomLastKnownLocationRepository(
    private val database: SynaDatabase,
    private val profile: RoomProfileRepository,
) : LastKnownLocationRepository {
    private val dao = database.friendLocationDao()

    override fun observeLastKnownLocations(): Flow<Map<UUID, FriendLastLocation>> =
        observeUnlocked(emptyMap()) { dao.observeAll().map { rows -> rows.map { it.toLocation() }.associateBy { it.friendId } } }

    override fun observeLastKnownLocation(friendId: UUID): Flow<FriendLastLocation?> =
        observeUnlocked(null) { dao.observe(friendId.toString()).map { it?.toLocation() } }

    suspend fun saveIncoming(location: Incoming.Location, receivedAtMs: Long) {
        val fix = GeoFix(location.lat, location.lon, location.accuracyM, location.fixTime)
        if (!fix.isValidLocation()) return
        profile.ifUnlocked {
            database.withTransaction {
                val friend = database.friendDao().findByPeerId(location.from.value) ?: return@withTransaction
                val previous = dao.fixTime(friend.friendId)
                if (previous != null && previous >= fix.fixTime) return@withTransaction
                dao.upsert(FriendLocationEntity(friend.friendId, fix.lat, fix.lon, fix.accuracyM, fix.fixTime, receivedAtMs))
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> observeUnlocked(empty: T, query: () -> Flow<T>): Flow<T> = profile.session
        .map { it is AccountSession.Unlocked }.distinctUntilChanged()
        .flatMapLatest { if (it) query() else flowOf(empty) }
        .distinctUntilChanged()

    private fun FriendLocationEntity.toLocation() = FriendLastLocation(
        UUID.fromString(friendId), GeoFix(latitude, longitude, accuracyM, fixTimeMs), receivedAtMs,
    )
}
