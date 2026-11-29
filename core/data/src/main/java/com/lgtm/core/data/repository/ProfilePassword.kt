package com.lgtm.core.data.repository

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal object ProfilePassword {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 600_000
    private const val SALT_BYTES = 16
    private const val HASH_BYTES = 32
    private val random = SecureRandom()

    fun encode(password: CharArray): String {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val hash = derive(password, salt)
        val encoder = Base64.getEncoder()
        return try {
            listOf(ALGORITHM, ITERATIONS, encoder.encodeToString(salt), encoder.encodeToString(hash)).joinToString("$")
        } finally {
            hash.fill(0)
        }
    }

    fun matches(password: CharArray, encoded: String): Boolean {
        val parts = encoded.split('$')
        if (parts.size != 4 || parts[0] != ALGORITHM || parts[1] != ITERATIONS.toString()) return false
        val decoder = Base64.getDecoder()
        val (salt, expected) = try {
            decoder.decode(parts[2]) to decoder.decode(parts[3])
        } catch (_: IllegalArgumentException) {
            return false
        }
        try {
            if (salt.size != SALT_BYTES || expected.size != HASH_BYTES) return false
            val actual = derive(password, salt)
            return try {
                MessageDigest.isEqual(expected, actual)
            } finally {
                actual.fill(0)
            }
        } finally {
            expected.fill(0)
        }
    }

    private fun derive(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, ITERATIONS, HASH_BYTES * 8)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
