package com.lgtm.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
internal interface FriendDao {
    @Query("SELECT * FROM friends ORDER BY added_at_ms, friend_id")
    fun observeAll(): Flow<List<FriendEntity>>

    @Query("SELECT * FROM friends WHERE peer_id = :peerId")
    suspend fun findByPeerId(peerId: String): FriendEntity?

    @Query("SELECT * FROM friends WHERE friend_id = :friendId")
    suspend fun findByFriendId(friendId: String): FriendEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM friends WHERE friend_id = :friendId)")
    suspend fun exists(friendId: String): Boolean

    @Insert
    suspend fun insert(friend: FriendEntity)

    @Query("UPDATE friends SET display_name = :name WHERE friend_id = :friendId")
    suspend fun rename(friendId: String, name: String): Int

    @Query("UPDATE friends SET display_name = original_display_name WHERE friend_id = :friendId")
    suspend fun restoreOriginalName(friendId: String): Int

    @Query("UPDATE friends SET pairing_state = :state WHERE peer_id = :peerId")
    suspend fun setPairingState(peerId: String, state: String): Int

    @Query("SELECT * FROM friends WHERE peer_id = :peerId")
    suspend fun findByPeerIdForUpdate(peerId: String): FriendEntity?

    @Query("DELETE FROM friends WHERE friend_id = :friendId")
    suspend fun delete(friendId: String)

    @Query("DELETE FROM friends")
    suspend fun deleteAll()
}
