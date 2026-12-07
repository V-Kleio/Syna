package com.lgtm.core.network.api

import com.lgtm.core.model.PeerId
import kotlinx.coroutines.flow.Flow

/**
 * Identity keys and QR friend exchange (plan section 4). One identity per local account (4.6):
 * the real implementation keeps one Keystore key per account, alias `syna_identity_<accountId>`.
 * Real implementation: crypto.KeystoreIdentityManager. Previews and JVM tests: fake.FakeIdentityManager.
 */
interface IdentityManager {
    fun hasIdentity(accountId: String): Boolean

    /**
     * Called once per account, by M2, at registration. Fails if the account already has a key.
     * Suspends because Keystore key generation can take seconds (StrongBox); it runs off the main thread.
     */
    suspend fun createIdentity(accountId: String): PublicIdentity

    fun identityOf(accountId: String): PublicIdentity

    /** Text to render as a QR image (M3). */
    fun qrPayload(accountId: String, displayName: String): String

    /** Validates format and version; M2 stores the result as a contact of the logged-in account. */
    fun parseQr(raw: String): Result<FriendInvite>

    /** 12 digits in groups of four, identical on both phones. */
    fun safetyCode(accountId: String, peer: PublicIdentity): String

    /** "Delete account": removes that account's identity key only. */
    fun wipe(accountId: String)
}

/**
 * Implemented by M2 on top of the Room contacts table (plan section 2, dependency inversion).
 * Answers for the logged-in account's contacts only. Test and preview stand-in: fake.FakeTrustStore.
 */
interface TrustStore {
    /** The final check in every handshake: is this exact key a contact I scanned? */
    suspend fun isTrusted(peerId: PeerId, publicKey: ByteArray): Boolean

    /** True only after both phones accepted the pair request. */
    suspend fun isMutual(peerId: PeerId): Boolean

    /**
     * PeerIds of every contact I scanned (added Nov 23). Must emit the current set as soon as it is
     * collected and again on every change; a Room `Flow` query does both. The network uses it to
     * recognise friends' hints before connecting (plan 7.1), to retry NOT_MUTUAL friends after a
     * change (7.3), and to close the session of a deleted friend (T9). It only decides whom to
     * dial: [isTrusted] still decides whom to trust.
     */
    val friends: Flow<Set<PeerId>>
}

/**
 * Who is logged in. Built by M2 after a successful login and handed to [SynaNetwork.start]
 * (plan section 4.6). [trustStore] answers for this account's contacts only.
 */
data class NetworkSession(val accountId: String, val trustStore: TrustStore)

/**
 * A public identity: the PeerId plus the X.509-encoded P-256 public key it was derived from.
 * Not a data class because arrays need content equality.
 */
class PublicIdentity(val peerId: PeerId, publicKey: ByteArray) {
    private val key: ByteArray = publicKey.copyOf()

    /** A copy; the original cannot be changed from outside. */
    val publicKey: ByteArray get() = key.copyOf()

    override fun equals(other: Any?): Boolean =
        other is PublicIdentity && other.peerId == peerId && other.key.contentEquals(key)

    override fun hashCode(): Int = 31 * peerId.hashCode() + key.contentHashCode()

    override fun toString(): String = "PublicIdentity(${peerId.hint}…, ${key.size} bytes)"
}

data class FriendInvite(val identity: PublicIdentity, val displayName: String)
