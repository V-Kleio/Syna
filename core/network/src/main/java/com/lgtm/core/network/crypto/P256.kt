package com.lgtm.core.network.crypto

import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.Signature
import java.security.SignatureException
import java.security.interfaces.ECPublicKey
import java.security.spec.ECFieldFp
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.X509EncodedKeySpec

/**
 * Strict decoding of P-256 public keys from untrusted input (QR codes now, handshake messages later).
 *
 * Why the extra checks: a key on another curve, or a point that is not on P-256 at all, can make
 * ECDH leak bits of our private key ("invalid curve attack"). Some JCA providers check this while
 * decoding and some do not, so we check it ourselves. P-256 has cofactor 1, so "on the curve" is enough.
 */
internal object P256 {

    /** Length of an X.509 (SubjectPublicKeyInfo) encoded, uncompressed P-256 public key. */
    const val ENCODED_LENGTH = 91

    val params: ECParameterSpec by lazy {
        AlgorithmParameters.getInstance("EC")
            .apply { init(ECGenParameterSpec("secp256r1")) }
            .getParameterSpec(ECParameterSpec::class.java)
    }

    /** @throws IllegalArgumentException if [x509] is not a valid P-256 public key. */
    fun decodePublicKey(x509: ByteArray): ECPublicKey {
        require(x509.size == ENCODED_LENGTH) { "Public key must be $ENCODED_LENGTH bytes, was ${x509.size}" }
        val key = try {
            KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(x509))
        } catch (e: GeneralSecurityException) {
            throw IllegalArgumentException("Malformed public key", e)
        }
        require(key is ECPublicKey) { "Not an EC public key" }
        require(isP256(key.params)) { "Public key is not on curve P-256" }
        require(isOnCurve(key.w)) { "Public key point is not on curve P-256" }
        return key
    }

    /** ECDSA-SHA256 check. A malformed signature is simply "not valid", never an exception. */
    fun verify(publicKey: ECPublicKey, data: ByteArray, signature: ByteArray): Boolean =
        try {
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(publicKey)
                update(data)
                verify(signature)
            }
        } catch (e: SignatureException) {
            false
        }

    /** [decodePublicKey], but null instead of an exception. */
    fun decodeOrNull(x509: ByteArray): ECPublicKey? =
        try {
            decodePublicKey(x509)
        } catch (e: IllegalArgumentException) {
            null
        }

    private fun isP256(other: ECParameterSpec): Boolean =
        other.curve == params.curve &&
            other.generator == params.generator &&
            other.order == params.order &&
            other.cofactor == params.cofactor

    /** y^2 == x^3 + a*x + b (mod p), with 0 <= x, y < p and not the point at infinity. */
    private fun isOnCurve(point: ECPoint): Boolean {
        if (point == ECPoint.POINT_INFINITY) return false
        val p = (params.curve.field as ECFieldFp).p
        val x = point.affineX
        val y = point.affineY
        if (x.signum() < 0 || x >= p || y.signum() < 0 || y >= p) return false
        val left = y.modPow(TWO, p)
        val right = x.modPow(THREE, p).add(params.curve.a.multiply(x)).add(params.curve.b).mod(p)
        return left == right
    }

    private val TWO = BigInteger.valueOf(2)
    private val THREE = BigInteger.valueOf(3)
}
