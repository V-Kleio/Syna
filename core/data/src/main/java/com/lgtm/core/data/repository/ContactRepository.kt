package com.lgtm.core.data.repository

import com.lgtm.core.data.model.Friend
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.model.PeerId
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** Owns contacts and QR-verified public identities for the unlocked account. */
interface ContactRepository {
    fun observeContacts(): Flow<List<FriendContact>>

    /** Finds the local contact associated with an active verified peer ID. */
    suspend fun findByActivePeerId(peerId: PeerId): FriendContact?

    /** Adds a verified contact locally. Scanning the same identity preserves its local name. */
    suspend fun addFromQr(rawQr: String): Friend

    suspend fun renameFriend(friendId: UUID, displayName: String)

    /** Deletes the local contact and removes its identity from the trust store. */
    suspend fun deleteFriend(friendId: UUID)
}
