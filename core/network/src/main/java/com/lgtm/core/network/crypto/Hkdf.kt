package com.lgtm.core.network.crypto

/**
 * HKDF-SHA256 (RFC 5869), through Tink. HKDF turns a raw shared secret (the ECDH output) into
 * clean, independent keys: "extract" mixes the secret with a salt, "expand" stretches it into as
 * many bytes as needed, and a different `info` label gives an unrelated key.
 *
 * Tink's computeHkdf does extract + expand in one call. Calling it twice with the same salt and
 * secret but different `info` gives the same result as one extract and two expands (plan 5.3).
 */
internal object Hkdf {
    fun sha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray =
        com.google.crypto.tink.subtle.Hkdf.computeHkdf("HMACSHA256", ikm, salt, info, length)
}
