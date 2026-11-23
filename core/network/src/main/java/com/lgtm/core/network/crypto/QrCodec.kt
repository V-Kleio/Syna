package com.lgtm.core.network.crypto

import com.lgtm.core.network.api.FriendInvite
import com.lgtm.core.network.api.PublicIdentity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Base64

/**
 * QR payload v1 (plan section 4.3):
 *
 *     syna://v1/<base64url(JSON)>      JSON = { "v": 1, "pk": "<base64url X.509 key>", "name": "<display name>" }
 *
 * base64url is base64 with '-' and '_' instead of '+' and '/', and no '=' padding, so the text is
 * safe inside a URI. Unknown JSON fields are ignored, so v1 readers survive extra fields.
 */
internal object QrCodec {

    const val MAX_NAME_CHARS = 64
    private const val PREFIX = "syna://"
    private const val VERSION = 1
    private const val MAX_RAW_CHARS = 1_024

    @Serializable
    private data class Body(val v: Int, val pk: String, val name: String)

    private val json = Json { ignoreUnknownKeys = true }
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder = Base64.getUrlDecoder()

    fun encode(publicKey: ByteArray, displayName: String): String {
        val name = checkName(displayName)
        val body = json.encodeToString(Body.serializer(), Body(VERSION, encoder.encodeToString(publicKey), name))
        return "${PREFIX}v$VERSION/${encoder.encodeToString(body.encodeToByteArray())}"
    }

    /** @throws IllegalArgumentException (or its subclass SerializationException) on any bad input. */
    fun decode(raw: String): FriendInvite {
        val text = raw.trim()
        require(text.length <= MAX_RAW_CHARS) { "Code is too long" }
        require(text.startsWith(PREFIX)) { "Not a Syna code" }
        val rest = text.removePrefix(PREFIX)
        val slash = rest.indexOf('/')
        require(slash > 0) { "Malformed Syna code" }
        require(rest.substring(0, slash) == "v$VERSION") { "Unsupported Syna code version: ${rest.substring(0, slash)}" }

        val body = json.decodeFromString(Body.serializer(), decoder.decode(rest.substring(slash + 1)).decodeToString())
        require(body.v == VERSION) { "Unsupported Syna code version: ${body.v}" }
        val key = decoder.decode(body.pk)
        P256.decodePublicKey(key)                      // throws unless it is a valid P-256 point
        return FriendInvite(PublicIdentity(peerIdFor(key), key), checkName(body.name))
    }

    /** Trimmed, 1..64 chars, no control characters (no newlines that could fake extra UI lines). */
    private fun checkName(displayName: String): String {
        val name = displayName.trim()
        require(name.isNotEmpty()) { "Display name is empty" }
        require(name.length <= MAX_NAME_CHARS) { "Display name is longer than $MAX_NAME_CHARS chars" }
        require(name.none { it.isISOControl() }) { "Display name contains control characters" }
        return name
    }
}
