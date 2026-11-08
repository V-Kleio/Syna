package com.lgtm.core.network.fake

import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PublicIdentity
import java.security.MessageDigest

internal fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)

internal fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

internal fun String.hexToBytes(): ByteArray {
    require(length % 2 == 0) { "odd hex length" }
    return ByteArray(length / 2) { i -> substring(2 * i, 2 * i + 2).toInt(16).toByte() }
}

/** Same rule the real IdentityManager will use: first 16 bytes of SHA-256(public key), as hex. */
internal fun peerIdFor(publicKey: ByteArray): PeerId = PeerId(sha256(publicKey).copyOf(16).toHex())

/** A deterministic fake identity. The "key" is just 32 bytes derived from [seed]; no real crypto. */
internal fun fakeIdentity(seed: String): PublicIdentity {
    val key = sha256("syna-fake-key:$seed".encodeToByteArray())
    return PublicIdentity(peerIdFor(key), key)
}
