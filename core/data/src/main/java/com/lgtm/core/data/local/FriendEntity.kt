package com.lgtm.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "friends", indices = [Index(value = ["peer_id"], unique = true)])
internal data class FriendEntity(
    @PrimaryKey @ColumnInfo(name = "friend_id") val friendId: String,
    @ColumnInfo(name = "peer_id") val peerId: String,
    @ColumnInfo(name = "public_key_der") val publicKeyDer: ByteArray,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "original_display_name", defaultValue = "''") val originalDisplayName: String,
    @ColumnInfo(name = "added_at_ms") val addedAtMs: Long,
    @ColumnInfo(name = "pairing_state", defaultValue = "'MUTUAL'") val pairingState: String = "MUTUAL",
)
