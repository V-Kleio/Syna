package com.lgtm.core.network.fake

import com.lgtm.core.network.api.FriendInvite
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.core.network.api.PublicIdentity
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.UUID

/**
 * In-memory IdentityManager for M2's registration flow and M3's QR screens until W2.
 * QR format here is fake ("syna://fake/<keyHex>/<name>"); the real one is in plan section 4.3.
 */
class FakeIdentityManager : IdentityManager {

    private var me: PublicIdentity? = null

    override fun hasIdentity(): Boolean = me != null

    override fun createIdentity(): PublicIdentity =
        fakeIdentity("me:${UUID.randomUUID()}").also { me = it }

    override fun myIdentity(): PublicIdentity =
        me ?: error("No identity yet. Call createIdentity() first.")

    override fun myQrPayload(displayName: String): String =
        "$PREFIX${myIdentity().publicKey.toHex()}/${URLEncoder.encode(displayName, "UTF-8")}"

    override fun parseQr(raw: String): Result<FriendInvite> = runCatching {
        require(raw.startsWith(PREFIX)) { "Not a Syna code" }
        val parts = raw.removePrefix(PREFIX).split("/", limit = 2)
        require(parts.size == 2) { "Malformed Syna code" }
        val key = parts[0].hexToBytes()
        require(key.size == 32) { "Bad key length" }
        FriendInvite(PublicIdentity(peerIdFor(key), key), URLDecoder.decode(parts[1], "UTF-8"))
    }

    override fun safetyCode(peer: PublicIdentity): String {
        val mine = myIdentity().publicKey.toHex()
        val theirs = peer.publicKey.toHex()
        val (first, second) = if (mine <= theirs) mine to theirs else theirs to mine
        val digest = sha256((first + second).hexToBytes())
        val n = digest.take(8).fold(0L) { acc, b -> (acc shl 8) or (b.toLong() and 0xff) }
        val digits = ((n and Long.MAX_VALUE) % 1_000_000_000_000L).toString().padStart(12, '0')
        return digits.chunked(4).joinToString(" ")
    }

    override fun wipe() {
        me = null
    }

    private companion object {
        const val PREFIX = "syna://fake/"
    }
}
