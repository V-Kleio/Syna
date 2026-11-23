package com.lgtm.core.network.crypto

import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import javax.crypto.KeyAgreement

/** The local account's long-term identity as the handshake sees it: its public key, and a way to sign. */
internal interface IdentitySigner {
    /** X.509-encoded P-256 public key. */
    val publicKey: ByteArray

    fun sign(data: ByteArray): ByteArray
}

/** Signs with [accountId]'s key in [store] (the Keystore on a phone, software keys in tests). */
internal class StoreSigner(private val store: IdentityKeyStore, private val accountId: String) : IdentitySigner {
    override val publicKey: ByteArray =
        store.publicKey(requireValidAccountId(accountId)) ?: error("No identity key for account $accountId")

    override fun sign(data: ByteArray): ByteArray = store.sign(accountId, data)
}

/**
 * A fresh software P-256 key pair for one handshake only (plan 5.2). Usable for exactly one ECDH:
 * after [agree] we drop the private key, which gives forward secrecy, meaning a phone stolen later
 * cannot decrypt sessions recorded earlier. (The JVM cannot wipe key objects; dropping the
 * reference is the best we can do.)
 */
internal class EphemeralKey private constructor(private var pair: KeyPair?) {

    val publicKey: ByteArray = pair!!.public.encoded

    /** ECDH with an already validated peer key. Returns the 32-byte shared secret Z. One use only. */
    fun agree(peer: ECPublicKey): ByteArray {
        val own = checkNotNull(pair) { "Ephemeral key already used" }
        pair = null
        return KeyAgreement.getInstance("ECDH").run {
            init(own.private)
            doPhase(peer, true)
            generateSecret()
        }
    }

    companion object {
        fun generate(): EphemeralKey =
            EphemeralKey(KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair())
    }
}
