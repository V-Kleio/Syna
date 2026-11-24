package com.lgtm.core.network.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.ProviderException
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/**
 * Identity keys in the Android Keystore (plan section 4.1), alias `syna_identity_<accountId>`.
 *
 * The private key is created inside secure hardware and can never be exported; the app only gets a
 * handle to sign with. We ask for StrongBox (a separate security chip) first and fall back to the
 * TEE (the phone's normal secure area) when the phone has no StrongBox.
 *
 * No user authentication is required on the key: the background service must sign handshakes while
 * the screen is locked. App-level login (M2) guards the UI instead.
 */
internal class AndroidIdentityKeyStore : IdentityKeyStore {

    private val keyStore: KeyStore by lazy { KeyStore.getInstance(PROVIDER).apply { load(null) } }

    override fun has(accountId: String): Boolean = keyStore.containsAlias(alias(accountId))

    override fun create(accountId: String): ByteArray {
        val alias = alias(accountId)
        return try {
            generate(alias, strongBox = true)
        } catch (e: ProviderException) {
            // StrongBoxUnavailableException is a ProviderException. Some phones report a broken
            // StrongBox with a plain ProviderException instead, so treat both the same way.
            if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
            generate(alias, strongBox = false)
        }
    }

    override fun publicKey(accountId: String): ByteArray? =
        keyStore.getCertificate(alias(accountId))?.publicKey?.encoded

    override fun delete(accountId: String) {
        val alias = alias(accountId)
        if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
    }

    /** The private key never leaves secure hardware: the Keystore signs inside it and returns only the signature. */
    override fun sign(accountId: String, data: ByteArray): ByteArray {
        val key = keyStore.getKey(alias(accountId), null) as? PrivateKey
            ?: error("No identity key for account $accountId")
        return Signature.getInstance("SHA256withECDSA").run {
            initSign(key)
            update(data)
            sign()
        }
    }

    private fun generate(alias: String, strongBox: Boolean): ByteArray {
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setIsStrongBoxBacked(strongBox)
            .build()
        val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, PROVIDER)
        generator.initialize(spec)
        return generator.generateKeyPair().public.encoded
    }

    private fun alias(accountId: String) = "$ALIAS_PREFIX${requireValidAccountId(accountId)}"

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS_PREFIX = "syna_identity_"
    }
}
