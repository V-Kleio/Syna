package com.lgtm.core.network.crypto

import com.lgtm.core.network.api.FriendInvite
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.core.network.api.PublicIdentity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The real IdentityManager (plan section 4): one Android Keystore key per local account.
 * M2 creates one instance for the app: `KeystoreIdentityManager()`.
 *
 * Every accountId must match `[A-Za-z0-9_-]{1,64}` (a UUID fits); others throw IllegalArgumentException.
 */
class KeystoreIdentityManager internal constructor(
    private val store: IdentityKeyStore,
    private val keyGenDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : IdentityManager {

    constructor() : this(AndroidIdentityKeyStore())

    /** Two concurrent createIdentity calls for one account must not both generate a key. */
    private val createLock = Mutex()

    override fun hasIdentity(accountId: String): Boolean = store.has(requireValidAccountId(accountId))

    override suspend fun createIdentity(accountId: String): PublicIdentity {
        requireValidAccountId(accountId)
        return createLock.withLock {
            withContext(keyGenDispatcher) {
                // The Keystore would silently replace an existing alias, losing every friendship.
                check(!store.has(accountId)) { "Account $accountId already has an identity. Call wipe() first." }
                identityFrom(store.create(accountId))
            }
        }
    }

    override fun identityOf(accountId: String): PublicIdentity {
        val key = store.publicKey(requireValidAccountId(accountId))
            ?: error("No identity for account $accountId. Call createIdentity() first.")
        return identityFrom(key)
    }

    override fun qrPayload(accountId: String, displayName: String): String =
        QrCodec.encode(identityOf(accountId).publicKey, displayName)

    override fun parseQr(raw: String): Result<FriendInvite> =
        try {
            Result.success(QrCodec.decode(raw))
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        }

    override fun safetyCode(accountId: String, peer: PublicIdentity): String =
        safetyCode(identityOf(accountId).publicKey, peer.publicKey)

    override fun wipe(accountId: String) = store.delete(requireValidAccountId(accountId))

    private fun identityFrom(publicKey: ByteArray) = PublicIdentity(peerIdFor(publicKey), publicKey)
}
