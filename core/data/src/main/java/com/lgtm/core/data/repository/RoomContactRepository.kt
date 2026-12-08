package com.lgtm.core.data.repository

import androidx.room.withTransaction
import com.lgtm.core.data.local.FriendEntity
import com.lgtm.core.data.local.SynaDatabase
import com.lgtm.core.data.model.Friend
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.model.PairingState
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.core.network.api.PublicIdentity
import com.lgtm.core.network.api.TrustStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

internal class RoomContactRepository(
    private val database: SynaDatabase,
    private val profile: RoomProfileRepository,
    private val identity: IdentityManager,
) : ContactRepository, TrustStore {
    private val dao = database.friendDao()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeContacts(): Flow<List<FriendContact>> = profile.session.flatMapLatest { session ->
        if (session is AccountSession.Unlocked) {
            dao.observeAll().map { rows -> rows.map { it.toContact() } }
        } else {
            flowOf(emptyList())
        }
    }.distinctUntilChanged()

    override val friends: Flow<Set<PeerId>> = observeContacts()
        .map { contacts -> contacts.mapTo(mutableSetOf()) { it.activePeerId }.toSet() }
        .distinctUntilChanged()

    override suspend fun findByActivePeerId(peerId: PeerId): FriendContact? = profile.ifUnlocked {
        dao.findByPeerId(peerId.value)?.toContact()
    }

    override suspend fun findByFriendId(friendId: UUID): FriendContact? = profile.ifUnlocked {
        dao.findByFriendId(friendId.toString())?.toContact()
    }

    override suspend fun isTrusted(peerId: PeerId, publicKey: ByteArray): Boolean = profile.ifUnlocked {
        dao.findByPeerId(peerId.value)?.publicKeyDer?.contentEquals(publicKey) == true
    } ?: false

    override suspend fun isMutual(peerId: PeerId): Boolean = profile.ifUnlocked {
        dao.findByPeerId(peerId.value)?.pairingState == PairingState.MUTUAL.name
    } ?: false

    override suspend fun addFromQr(rawQr: String): Friend = profile.whileUnlocked {
        val invite = withContext(Dispatchers.IO) {
            identity.parseQr(rawQr).getOrThrow().also {
                require(it.identity.peerId != identity.identityOf(LOCAL_ACCOUNT_ID).peerId) {
                    "You cannot add your own invitation"
                }
            }
        }
        val peerId = invite.identity.peerId.value
        val key = invite.identity.publicKey
        database.withTransaction {
            val existing = dao.findByPeerId(peerId)
            if (existing != null) {
                check(existing.publicKeyDer.contentEquals(key)) { "A different key already uses this peer ID" }
                existing.toFriend()
            } else {
                val row = FriendEntity(
                    friendId = UUID.randomUUID().toString(),
                    peerId = peerId,
                    publicKeyDer = key,
                    displayName = invite.displayName,
                    originalDisplayName = invite.displayName,
                    addedAtMs = System.currentTimeMillis(),
                    pairingState = PairingState.PENDING_OUT.name,
                )
                dao.insert(row)
                row.toFriend()
            }
        }
    }

    override suspend fun addIncomingRequest(identity: PublicIdentity, displayName: String): Friend =
        profile.whileUnlocked {
            val peerId = identity.peerId.value
            val key = identity.publicKey
            database.withTransaction {
                val existing = dao.findByPeerId(peerId)
                if (existing != null) {
                    check(existing.publicKeyDer.contentEquals(key)) { "A different key already uses this peer ID" }
                    if (existing.pairingState != PairingState.MUTUAL.name) {
                        dao.setPairingState(peerId, PairingState.PENDING_IN.name)
                        existing.copy(
                            displayName = displayName.take(64),
                            originalDisplayName = displayName.take(64),
                            pairingState = PairingState.PENDING_IN.name,
                        ).toFriend()
                    } else {
                        existing.toFriend()
                    }
                } else {
                    val row = FriendEntity(
                        friendId = UUID.randomUUID().toString(),
                        peerId = peerId,
                        publicKeyDer = key,
                        displayName = displayName.take(64),
                        originalDisplayName = displayName.take(64),
                        addedAtMs = System.currentTimeMillis(),
                        pairingState = PairingState.PENDING_IN.name,
                    )
                    dao.insert(row)
                    row.toFriend()
                }
            }
        }

    override suspend fun setPairingState(peerId: PeerId, state: PairingState) = profile.whileUnlocked {
        check(dao.setPairingState(peerId.value, state.name) == 1) { "Contact does not exist" }
    }

    override suspend fun renameFriend(friendId: UUID, displayName: String) = profile.whileUnlocked {
        check(dao.rename(friendId.toString(), validatedName(displayName)) == 1) { "Contact does not exist" }
    }

    override suspend fun restoreFriendName(friendId: UUID) = profile.whileUnlocked {
        check(dao.restoreOriginalName(friendId.toString()) == 1) { "Contact does not exist" }
    }

    override suspend fun deleteFriend(friendId: UUID) = profile.whileUnlocked {
        dao.delete(friendId.toString())
    }

    private fun FriendEntity.toFriend() = Friend(
        friendId = UUID.fromString(friendId),
        displayName = displayName,
        originalDisplayName = originalDisplayName,
        addedAtMs = addedAtMs,
        pairingState = runCatching { PairingState.valueOf(pairingState) }.getOrDefault(PairingState.MUTUAL),
    )
    private fun FriendEntity.toContact() = FriendContact(toFriend(), PeerId(peerId))
}
