package com.lgtm.core.network.fake

import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PublicIdentity
import com.lgtm.core.network.api.TrustStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory contacts for tests, previews and debug screens: what M2's Room-backed TrustStore does,
 * without a database. [add] is "I scanned their QR code".
 *
 * Trust is per key, like the real one: a contact is trusted only with the exact public key that
 * was scanned, so a stranger who copies a friend's PeerId is still rejected.
 */
class FakeTrustStore(vararg contacts: PublicIdentity) : TrustStore {

    private val contacts = MutableStateFlow(contacts.associate { it.peerId to it })

    fun add(identity: PublicIdentity) = contacts.update { it + (identity.peerId to identity) }

    /** "Delete friend". */
    fun remove(peerId: PeerId) = contacts.update { it - peerId }

    override suspend fun isTrusted(peerId: PeerId, publicKey: ByteArray): Boolean =
        contacts.value[peerId]?.publicKey?.contentEquals(publicKey) == true

    override suspend fun isMutual(peerId: PeerId): Boolean = contacts.value.containsKey(peerId)

    override val friends: Flow<Set<PeerId>> = this.contacts.map { it.keys }.distinctUntilChanged()
}
