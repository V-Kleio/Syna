package com.lgtm.core.network.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import java.util.Base64

/** Plan 4.3: parseQr rejects unknown versions, malformed keys and points not on P-256. */
class QrCodecTest {

    private val key = ecKey("secp256r1")
    private val b64 = Base64.getUrlEncoder().withoutPadding()

    private fun ecKey(curve: String): ByteArray =
        KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec(curve)) }.generateKeyPair().public.encoded

    /** Builds a code by hand so tests can put anything inside. */
    private fun code(json: String, version: String = "v1") = "syna://$version/${b64.encodeToString(json.encodeToByteArray())}"

    private fun body(pk: ByteArray, name: String = "Mina", v: Int = 1) =
        """{"v":$v,"pk":"${b64.encodeToString(pk)}","name":"$name"}"""

    private fun assertRejected(raw: String) {
        assertThrows(IllegalArgumentException::class.java) { QrCodec.decode(raw) }
    }

    @Test
    fun `round trip`() {
        val raw = QrCodec.encode(key, "Mina")
        val invite = QrCodec.decode(raw)

        assertTrue(raw.startsWith("syna://v1/"))
        assertTrue("QR text should stay short, was ${raw.length}", raw.length <= 260)
        assertTrue(key.contentEquals(invite.identity.publicKey))
        assertEquals(peerIdFor(key), invite.identity.peerId)
        assertEquals("Mina", invite.displayName)
    }

    @Test
    fun `unknown JSON fields are ignored`() {
        val json = body(key).dropLast(1) + ""","future":true}"""
        assertEquals("Mina", QrCodec.decode(code(json)).displayName)
    }

    @Test
    fun `wrong prefix or garbage is rejected`() {
        assertRejected("https://example.com")
        assertRejected("syna://")
        assertRejected("syna://v1/")
        assertRejected("syna://v1/!!!not-base64!!!")
        assertRejected(code("not json"))
        assertRejected(code("""{"v":1}"""))
        assertRejected("syna://v1/" + "A".repeat(2_000))
    }

    @Test
    fun `unknown version is rejected`() {
        assertRejected(code(body(key), version = "v2"))
        assertRejected(code(body(key, v = 2)))
    }

    @Test
    fun `key on another curve is rejected`() {
        assertRejected(code(body(ecKey("secp384r1"))))
    }

    @Test
    fun `point not on P-256 is rejected`() {
        val tampered = key.copyOf().also { it[it.size - 1] = (it[it.size - 1].toInt() xor 0x01).toByte() }
        assertRejected(code(body(tampered)))
    }

    @Test
    fun `truncated or random key is rejected`() {
        assertRejected(code(body(key.copyOf(60))))
        assertRejected(code(body(ByteArray(P256.ENCODED_LENGTH) { 7 })))
    }

    @Test
    fun `bad display names are rejected`() {
        assertRejected(code(body(key, name = "   ")))
        assertRejected(code(body(key, name = "x".repeat(QrCodec.MAX_NAME_CHARS + 1))))
        assertRejected(code(body(key, name = "Mina\\nSafety code verified")))
        assertThrows(IllegalArgumentException::class.java) { QrCodec.encode(key, "") }
    }
}
