package com.lgtm.syna.ui.util

import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.IdentityManager
import java.util.Locale

/**
 * One rendering of the local identity, shared by Profile and Settings so the two
 * screens cannot drift (PLAN-ADDITIONS §3.2.7).
 *
 * Profile shows the peer ID; Settings keeps its public-key ID. These are different
 * identifiers and must stay different.
 */
object IdentityFormat {

    /** First 16 peer-id hex characters, grouped: `F92A-88C1-4B90-E07F`. */
    fun peerIdShort(identity: IdentityManager, accountId: String): String? =
        if (identity.hasIdentity(accountId)) peerIdShort(identity.identityOf(accountId).peerId) else null

    fun peerIdShort(peerId: PeerId): String = groupHex(peerId.value.take(16))

    /** The full 32-character peer ID. */
    fun fullPeerId(identity: IdentityManager, accountId: String): String? =
        if (identity.hasIdentity(accountId)) identity.identityOf(accountId).peerId.value else null

    /** `@elena` style handle derived from the first peer-id bytes. */
    fun handle(identity: IdentityManager, accountId: String): String? =
        if (identity.hasIdentity(accountId)) handle(identity.identityOf(accountId).peerId) else null

    fun handle(peerId: PeerId): String = "@" + peerId.hint.lowercase(Locale.US)

    /** First 8 public-key bytes, grouped in fours: `F92A-88C1-4B90-E07F`. */
    fun publicKeyId(identity: IdentityManager, accountId: String): String? =
        if (identity.hasIdentity(accountId)) publicKeyId(identity.identityOf(accountId).publicKey) else null

    fun publicKeyId(publicKey: ByteArray): String =
        groupHex(publicKey.take(8).joinToString("") { byte -> String.format(Locale.US, "%02X", byte) })

    private fun groupHex(hex: String): String = hex.uppercase(Locale.US).chunked(4).joinToString("-")
}
