package com.lgtm.core.network.crypto

import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.concurrent.ConcurrentHashMap

/**
 * Where identity key pairs live, one per local account (plan sections 2 and 4.6).
 * The real one is [AndroidIdentityKeyStore]; [SoftwareIdentityKeyStore] lets JVM tests and the fake
 * use ordinary software keys.
 *
 * Callers validate accountId first (see [requireValidAccountId]).
 */
internal interface IdentityKeyStore {
    fun has(accountId: String): Boolean

    /** Generates a new P-256 signing key pair and returns the X.509-encoded public key. Slow. */
    fun create(accountId: String): ByteArray

    /** X.509-encoded public key, or null if the account has no key. */
    fun publicKey(accountId: String): ByteArray?

    fun delete(accountId: String)

    /** ECDSA P-256 with SHA-256 over [data], DER-encoded. @throws IllegalStateException if there is no key. */
    fun sign(accountId: String, data: ByteArray): ByteArray
}

private val ACCOUNT_ID = Regex("[A-Za-z0-9_-]{1,64}")

/** accountId becomes part of a Keystore alias, so keep it to a safe character set. A UUID fits. */
internal fun requireValidAccountId(accountId: String): String {
    require(ACCOUNT_ID.matches(accountId)) { "accountId must match ${ACCOUNT_ID.pattern}" }
    return accountId
}

/** In-memory software keys. For JVM tests and FakeIdentityManager only: nothing is protected. */
internal class SoftwareIdentityKeyStore : IdentityKeyStore {
    private val keys = ConcurrentHashMap<String, KeyPair>()

    override fun has(accountId: String): Boolean = keys.containsKey(accountId)

    override fun create(accountId: String): ByteArray {
        val generator = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }
        val pair = generator.generateKeyPair()
        keys[accountId] = pair
        return pair.public.encoded
    }

    override fun publicKey(accountId: String): ByteArray? = keys[accountId]?.public?.encoded

    override fun delete(accountId: String) {
        keys.remove(accountId)
    }

    override fun sign(accountId: String, data: ByteArray): ByteArray {
        val pair = keys[accountId] ?: error("No identity key for account $accountId")
        return Signature.getInstance("SHA256withECDSA").run {
            initSign(pair.private)
            update(data)
            sign()
        }
    }
}
