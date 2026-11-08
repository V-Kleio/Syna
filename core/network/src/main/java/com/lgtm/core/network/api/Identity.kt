package com.lgtm.core.network.api

import com.lgtm.core.model.PeerId

/**
 * Who am I, and turning a scanned QR code into a trusted friend (plan section 4).
 * Real implementation (Android Keystore) arrives in W2; use FakeIdentityManager until then.
 */
interface IdentityManager {
    fun hasIdentity(): Boolean

    /** Called once, by M2, at registration. Creates the Keystore key. */
    fun createIdentity(): PublicIdentity

    fun myIdentity(): PublicIdentity

    /** Text to render as a QR image (M3). */
    fun myQrPayload(displayName: String): String

    /** Validates format and version; M2 stores the result as a contact. */
    fun parseQr(raw: String): Result<FriendInvite>

    /** 12 digits in groups of four, identical on both phones. */
    fun safetyCode(peer: PublicIdentity): String

    /** "Delete account": removes the identity key. */
    fun wipe()
}

/** Implemented by M2 on top of the Room contacts table (plan section 2, dependency inversion). */
interface TrustStore {
    suspend fun isTrusted(peerId: PeerId, publicKey: ByteArray): Boolean
}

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
