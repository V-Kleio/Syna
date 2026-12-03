package com.lgtm.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "friend_last_locations",
    foreignKeys = [ForeignKey(entity = FriendEntity::class, parentColumns = ["friend_id"], childColumns = ["friend_id"], onDelete = ForeignKey.CASCADE)],
)
internal data class FriendLocationEntity(
    @PrimaryKey @ColumnInfo(name = "friend_id") val friendId: String,
    val latitude: Double,
    val longitude: Double,
    @ColumnInfo(name = "accuracy_m") val accuracyM: Float,
    @ColumnInfo(name = "fix_time_ms") val fixTimeMs: Long,
    @ColumnInfo(name = "received_at_ms") val receivedAtMs: Long,
)

@Dao
internal interface FriendLocationDao {
    @Query("SELECT * FROM friend_last_locations")
    fun observeAll(): Flow<List<FriendLocationEntity>>

    @Query("SELECT * FROM friend_last_locations WHERE friend_id = :friendId")
    fun observe(friendId: String): Flow<FriendLocationEntity?>

    @Query("SELECT fix_time_ms FROM friend_last_locations WHERE friend_id = :friendId")
    suspend fun fixTime(friendId: String): Long?

    @Upsert
    suspend fun upsert(fix: FriendLocationEntity)
}
