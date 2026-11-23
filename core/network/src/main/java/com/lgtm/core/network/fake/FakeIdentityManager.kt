package com.lgtm.core.network.fake

import com.lgtm.core.network.api.FriendInvite
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.core.network.api.PublicIdentity
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.UUID

/**
 * In-memory IdentityManager for M2's registration flow and M3's QR screens, one fake identity per
 * accountId (plan section 4.6). QR format here is fake ("syna://fake/<keyHex>/<name>"); the real one
 * is in plan section 4.3.
 */
class FakeIdentityManager : IdentityManager {

    private val identities = mutableMapOf<String, PublicIdentity>()

    override fun hasIdentity(accountId: String): Boolean = accountId in identities

    /** Throws if the account already has a key: a real Keystore would silently overwrite it. */
    override fun createIdentity(accountId: String): PublicIdentity {
        check(accountId !in identities) { "Account $accountId already has an identity. Call wipe() first." }
        return fakeIdentity("account:$accountId:${UUID.randomUUID()}").also { identities[accountId] = it }
    }

    override fun identityOf(accountId: String): PublicIdentity =
        identities[accountId] ?: error("No identity for account $accountId. Call createIdentity() first.")

    override fun qrPayload(accountId: String, displayName: String): String =
        "$PREFIX${identityOf(accountId).publicKey.toHex()}/${URLEncoder.encode(displayName, "UTF-8")}"

    override fun parseQr(raw: String): Result<FriendInvite> = runCatching {
        require(raw.startsWith(PREFIX)) { "Not a Syna code" }
        val parts = raw.removePrefix(PREFIX).split("/", limit = 2)
        require(parts.size == 2) { "Malformed Syna code" }
        val key = parts[0].hexToBytes()
        require(key.size == 32) { "Bad key length" }
        FriendInvite(PublicIdentity(peerIdFor(key), key), URLDecoder.decode(parts[1], "UTF-8"))
    }

    override fun safetyCode(accountId: String, peer: PublicIdentity): String {
        val mine = identityOf(accountId).publicKey.toHex()
        val theirs = peer.publicKey.toHex()
        val (first, second) = if (mine <= theirs) mine to theirs else theirs to mine
        val digest = sha256((first + second).hexToBytes())
        val n = digest.take(8).fold(0L) { acc, b -> (acc shl 8) or (b.toLong() and 0xff) }
        val digits = ((n and Long.MAX_VALUE) % 1_000_000_000_000L).toString().padStart(12, '0')
        return digits.chunked(4).joinToString(" ")
    }

    override fun wipe(accountId: String) {
        identities.remove(accountId)
    }

    private companion object {
        const val PREFIX = "syna://fake/"
    }
}
