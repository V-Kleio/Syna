package com.lgtm.core.data.repository

import com.lgtm.core.data.model.Friend
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.model.PairingState
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PublicIdentity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** Owns contacts and QR-verified public identities for the unlocked account. */
interface ContactRepository {
    fun observeContacts(): Flow<List<FriendContact>>

    /** Finds the local contact associated with an active verified peer ID. */
    suspend fun findByActivePeerId(peerId: PeerId): FriendContact?

    suspend fun findByFriendId(friendId: UUID): FriendContact?

    /** Adds a scanned invite as PENDING_OUT; it becomes mutual only after an accept. */
    suspend fun addFromQr(rawQr: String): Friend

    /** Stores an incoming request before the user accepts it. */
    suspend fun addIncomingRequest(identity: PublicIdentity, displayName: String): Friend

    suspend fun setPairingState(peerId: PeerId, state: PairingState)

    suspend fun renameFriend(friendId: UUID, displayName: String)

    /** Restores the name stored when the contact was first paired. */
    suspend fun restoreFriendName(friendId: UUID)

    /** Deletes the local contact and removes its identity from the trust store. */
    suspend fun deleteFriend(friendId: UUID)
}
