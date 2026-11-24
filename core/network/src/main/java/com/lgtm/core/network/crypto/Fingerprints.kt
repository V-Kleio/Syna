package com.lgtm.core.network.crypto

import com.lgtm.core.model.PeerId
import java.security.MessageDigest

// PeerId and safety code (plan section 4.2). Pure Kotlin + JCA, shared by the real and the fake
// IdentityManager so both derive exactly the same values.

internal fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)

internal fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

/** First 16 bytes of SHA-256(X.509 public key), as 32 lowercase hex characters. */
internal fun peerIdFor(publicKey: ByteArray): PeerId = PeerId(sha256(publicKey).copyOf(16).toHex())

/**
 * SHA-256 of the two public keys, sorted and concatenated, reduced to 12 digits shown as
 * "1234 5678 9012". Sorting makes both phones compute the same number.
 */
internal fun safetyCode(a: ByteArray, b: ByteArray): String {
    val (first, second) = if (compareUnsigned(a, b) <= 0) a to b else b to a
    val digest = sha256(first + second)
    val n = digest.take(8).fold(0L) { acc, byte -> (acc shl 8) or (byte.toLong() and 0xff) }
    val digits = ((n and Long.MAX_VALUE) % 1_000_000_000_000L).toString().padStart(12, '0')
    return digits.chunked(4).joinToString(" ")
}

/** Lexicographic order of bytes read as 0..255 (the same order as comparing their hex strings). */
private fun compareUnsigned(a: ByteArray, b: ByteArray): Int {
    for (i in 0 until minOf(a.size, b.size)) {
        val diff = (a[i].toInt() and 0xff) - (b[i].toInt() and 0xff)
        if (diff != 0) return diff
    }
    return a.size - b.size
}
