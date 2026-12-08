package com.lgtm.syna

import com.lgtm.core.data.model.Friend
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.model.PairingState
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PublicIdentity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/** Minimal in-memory ContactRepository for ViewModel tests. */
class FakeContactRepository(
    initial: List<FriendContact> = emptyList(),
) : ContactRepository {

    private val contacts = MutableStateFlow(initial)

    /** When set, [addFromQr] throws instead of adding. */
    var addFailure: Throwable? = null

    /** The trimmed payload most recently handed to [addFromQr]. */
    var addedFromQr: String? = null
        private set

    /** Overrides the friend returned by a successful [addFromQr]. */
    var friendToReturn: Friend? = null

    override fun observeContacts(): Flow<List<FriendContact>> = contacts

    override suspend fun findByActivePeerId(peerId: PeerId): FriendContact? =
        contacts.value.firstOrNull { it.activePeerId == peerId }

    override suspend fun findByFriendId(friendId: UUID): FriendContact? =
        contacts.value.firstOrNull { it.friend.friendId == friendId }

    override suspend fun addIncomingRequest(identity: PublicIdentity, displayName: String): Friend {
        val friend = Friend(
            friendId = UUID.randomUUID(),
            displayName = displayName,
            addedAtMs = 0L,
            pairingState = PairingState.PENDING_IN,
        )
        contacts.update { it + FriendContact(friend, identity.peerId) }
        return friend
    }

    override suspend fun setPairingState(peerId: PeerId, state: PairingState) {
        contacts.update { list ->
            list.map {
                if (it.activePeerId == peerId) it.copy(friend = it.friend.copy(pairingState = state)) else it
            }
        }
    }

    override suspend fun addFromQr(rawQr: String): Friend {
        addedFromQr = rawQr
        addFailure?.let { throw it }
        val friend = friendToReturn ?: Friend(
            friendId = UUID.randomUUID(),
            displayName = "Added friend",
            addedAtMs = 0L,
        )
        contacts.update { it + FriendContact(friend, PeerId("peer-${friend.friendId}")) }
        return friend
    }

    override suspend fun renameFriend(friendId: UUID, displayName: String) {
        contacts.update { list ->
            list.map {
                if (it.friend.friendId == friendId) it.copy(friend = it.friend.copy(displayName = displayName)) else it
            }
        }
    }

    override suspend fun restoreFriendName(friendId: UUID) {
        contacts.update { list ->
            list.map {
                if (it.friend.friendId == friendId) {
                    it.copy(friend = it.friend.copy(displayName = it.friend.originalDisplayName))
                } else {
                    it
                }
            }
        }
    }

    override suspend fun deleteFriend(friendId: UUID) {
        contacts.update { list -> list.filterNot { it.friend.friendId == friendId } }
    }
}
