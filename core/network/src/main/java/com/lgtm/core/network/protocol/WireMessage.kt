package com.lgtm.core.network.protocol

import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.Incoming
import com.lgtm.core.network.api.Outgoing
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import java.util.Base64

/**
 * The plaintext inside a DATA frame (plan 6.4). JSON with short keys; "k" says which kind:
 *
 *     { "k": "chat", "id": "<uuid>", "t": 1762650000000, "text": "Where are you?" }
 *     { "k": "loc",  "lat": 37.5665, "lon": 126.978, "acc": 8.5, "t": 1762650000000 }
 *     { "k": "ack",  "id": "<uuid>" }
 *     { "k": "ping" }
 *
 * Unknown kinds and unknown fields are ignored, so a newer app can add things without breaking
 * older phones. Everything here has already passed the GCM check, but it is still validated:
 * a friend's phone with a bug should not be able to crash ours.
 */
internal sealed interface WireMessage {
    data class Chat(
        val id: String,
        val sentAt: Long,
        val text: String,
        val replyTo: String? = null,
    ) : WireMessage
    data class Location(val lat: Double, val lon: Double, val accuracyM: Float, val fixTime: Long) : WireMessage
    data class Attachment(
        val attachmentId: String,
        val messageId: String,
        val fileName: String,
        val mimeType: String,
        val byteSize: Long,
        val sha256: String,
        val index: Int,
        val count: Int,
        val data: ByteArray,
        val sentAt: Long,
    ) : WireMessage {
        val chunkId: String get() = "att:$attachmentId:$index"
    }
    data class AttachmentReceipt(
        val attachmentId: String,
        val messageId: String,
        val ok: Boolean,
        val reason: String? = null,
    ) : WireMessage
    data class PairRequest(val displayName: String, val nonce: String, val expiresAt: Long) : WireMessage
    data class PairAccept(val nonce: String) : WireMessage
    data class PairDecline(val nonce: String) : WireMessage
    data class PairCancel(val nonce: String) : WireMessage
    data class Ack(val id: String) : WireMessage
    data object Ping : WireMessage
}

internal object WireCodec {

    const val MAX_ID_CHARS = 64

    sealed interface Decoded {
        data class Ok(val message: WireMessage) : Decoded

        /** A kind this version does not know: ignore it (plan 6.4). */
        data class UnknownKind(val kind: String) : Decoded

        data object Malformed : Decoded
    }

    // Wire shapes with the short JSON names. "k" is added and read separately.
    @Serializable private class ChatBody(
        val id: String,
        @SerialName("t") val sentAt: Long,
        val text: String,
        @SerialName("rto") val replyTo: String? = null,
    )

    @Serializable private class LocBody(val lat: Double, val lon: Double, @SerialName("acc") val accuracyM: Float, @SerialName("t") val fixTime: Long)

    @Serializable private class AttachmentBody(
        @SerialName("aid") val attachmentId: String,
        @SerialName("mid") val messageId: String,
        val name: String,
        val mime: String,
        val size: Long,
        val sha: String,
        val index: Int,
        val count: Int,
        val data: String,
        @SerialName("t") val sentAt: Long,
    )

    @Serializable private class AckBody(val id: String)

    @Serializable private class AttachmentReceiptBody(
        @SerialName("aid") val attachmentId: String,
        @SerialName("mid") val messageId: String,
        val ok: Boolean,
        val err: String? = null,
    )

    @Serializable private class PairRequestBody(
        val name: String,
        val nonce: String,
        @SerialName("exp") val expiresAt: Long,
    )

    @Serializable private class PairNonceBody(val nonce: String)

    private val json = Json { ignoreUnknownKeys = true }

    /** @throws IllegalArgumentException if the message breaks the rules [decode] enforces. */
    fun encode(message: WireMessage): ByteArray {
        require(isValid(message)) { "Invalid ${message::class.simpleName}" }
        val obj = when (message) {
            is WireMessage.Chat -> withKind(
                "chat",
                ChatBody.serializer(),
                ChatBody(message.id, message.sentAt, message.text, message.replyTo),
            )
            is WireMessage.Location -> withKind(
                "loc", LocBody.serializer(), LocBody(message.lat, message.lon, message.accuracyM, message.fixTime),
            )
            is WireMessage.Attachment -> withKind(
                "att",
                AttachmentBody.serializer(),
                AttachmentBody(
                    message.attachmentId, message.messageId, message.fileName, message.mimeType,
                    message.byteSize, message.sha256, message.index, message.count,
                    Base64.getEncoder().encodeToString(message.data), message.sentAt,
                ),
            )
            is WireMessage.Ack -> withKind("ack", AckBody.serializer(), AckBody(message.id))
            is WireMessage.AttachmentReceipt -> withKind(
                "atr",
                AttachmentReceiptBody.serializer(),
                AttachmentReceiptBody(message.attachmentId, message.messageId, message.ok, message.reason),
            )
            is WireMessage.PairRequest -> withKind(
                "pair",
                PairRequestBody.serializer(),
                PairRequestBody(message.displayName, message.nonce, message.expiresAt),
            )
            is WireMessage.PairAccept -> withKind("pacc", PairNonceBody.serializer(), PairNonceBody(message.nonce))
            is WireMessage.PairDecline -> withKind("pdec", PairNonceBody.serializer(), PairNonceBody(message.nonce))
            is WireMessage.PairCancel -> withKind("pcancel", PairNonceBody.serializer(), PairNonceBody(message.nonce))
            WireMessage.Ping -> buildJsonObject { put("k", JsonPrimitive("ping")) }
        }
        return obj.toString().encodeToByteArray()
    }

    /** Never throws. */
    fun decode(bytes: ByteArray): Decoded {
        val obj = try {
            json.parseToJsonElement(bytes.decodeToString()).jsonObject
        } catch (e: IllegalArgumentException) {   // SerializationException is one, and so is "not an object"
            return Decoded.Malformed
        }
        val kind = (obj["k"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull ?: return Decoded.Malformed
        val message = try {
            when (kind) {
                "chat" -> json.decodeFromJsonElement(ChatBody.serializer(), obj).let {
                    WireMessage.Chat(it.id, it.sentAt, it.text, it.replyTo)
                }
                "loc" -> json.decodeFromJsonElement(LocBody.serializer(), obj).let { WireMessage.Location(it.lat, it.lon, it.accuracyM, it.fixTime) }
                "att" -> {
                    val body = json.decodeFromJsonElement(AttachmentBody.serializer(), obj)
                    val data = try {
                        Base64.getDecoder().decode(body.data)
                    } catch (e: IllegalArgumentException) {
                        return Decoded.Malformed
                    }
                    WireMessage.Attachment(
                        body.attachmentId, body.messageId, body.name, body.mime, body.size,
                        body.sha, body.index, body.count, data, body.sentAt,
                    )
                }
                "atr" -> json.decodeFromJsonElement(AttachmentReceiptBody.serializer(), obj).let {
                    WireMessage.AttachmentReceipt(it.attachmentId, it.messageId, it.ok, it.err)
                }
                "pair" -> json.decodeFromJsonElement(PairRequestBody.serializer(), obj).let {
                    WireMessage.PairRequest(it.name, it.nonce, it.expiresAt)
                }
                "pacc" -> WireMessage.PairAccept(json.decodeFromJsonElement(PairNonceBody.serializer(), obj).nonce)
                "pdec" -> WireMessage.PairDecline(json.decodeFromJsonElement(PairNonceBody.serializer(), obj).nonce)
                "pcancel" -> WireMessage.PairCancel(json.decodeFromJsonElement(PairNonceBody.serializer(), obj).nonce)
                "ack" -> WireMessage.Ack(json.decodeFromJsonElement(AckBody.serializer(), obj).id)
                "ping" -> WireMessage.Ping
                else -> return Decoded.UnknownKind(kind)
            }
        } catch (e: SerializationException) {
            return Decoded.Malformed
        } catch (e: IllegalArgumentException) {
            return Decoded.Malformed
        }
        return if (isValid(message)) Decoded.Ok(message) else Decoded.Malformed
    }

    private fun <T> withKind(kind: String, serializer: KSerializer<T>, body: T): JsonObject = buildJsonObject {
        put("k", JsonPrimitive(kind))
        json.encodeToJsonElement(serializer, body).jsonObject.forEach { (key, value) -> put(key, value) }
    }

    private fun isValid(message: WireMessage): Boolean = when (message) {
        is WireMessage.Chat ->
            validId(message.id) &&
                message.text.length <= Outgoing.Chat.MAX_CHAT_CHARS &&
                (message.replyTo == null || validId(message.replyTo))
        is WireMessage.Location ->
            message.lat in -90.0..90.0 && message.lon in -180.0..180.0 &&
                message.accuracyM.isFinite() && message.accuracyM >= 0f
        is WireMessage.Attachment ->
            validId(message.attachmentId) && validId(message.messageId) &&
                message.fileName.isNotBlank() && message.fileName.length <= 255 &&
                message.mimeType.isNotBlank() && message.mimeType.length <= 100 &&
                message.byteSize in 1..Outgoing.Attachment.MAX_ATTACHMENT_BYTES &&
                message.count in 1..Outgoing.Attachment.MAX_CHUNKS &&
                message.index in 0 until message.count &&
                message.data.isNotEmpty() && message.data.size <= Outgoing.Attachment.MAX_CHUNK_BYTES &&
                message.sentAt > 0L && message.sha256.length == 64 &&
                message.sha256.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
        is WireMessage.AttachmentReceipt ->
            validId(message.attachmentId) && validId(message.messageId) &&
                (message.reason == null || message.reason.length <= 200)
        is WireMessage.PairRequest ->
            message.displayName.isNotBlank() && message.displayName.length <= 64 &&
                validNonce(message.nonce) && message.expiresAt > 0L
        is WireMessage.PairAccept -> validNonce(message.nonce)
        is WireMessage.PairDecline -> validNonce(message.nonce)
        is WireMessage.PairCancel -> validNonce(message.nonce)
        is WireMessage.Ack -> validId(message.id)
        WireMessage.Ping -> true
    }

    private fun validId(id: String) = id.isNotBlank() && id.length <= MAX_ID_CHARS

    private fun validNonce(nonce: String) =
        nonce.length in 16..64 && nonce.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
}

// ---------------------------------------------------------------- mapping to the public API (used in step 7)

internal fun Outgoing.toWire(): WireMessage = when (this) {
    is Outgoing.Chat -> WireMessage.Chat(messageId, sentAt, text, replyTo)
    is Outgoing.Location -> WireMessage.Location(lat, lon, accuracyM, fixTime)
    is Outgoing.Attachment -> WireMessage.Attachment(
        attachmentId, messageId, fileName, mimeType, byteSize, sha256, index, count, data, sentAt,
    )
    is Outgoing.AttachmentReceipt -> WireMessage.AttachmentReceipt(
        attachmentId, messageId, ok, reason,
    )
}

/** What M2 sees. null for protocol-only messages (ack, ping), which the network layer handles itself. */
internal fun WireMessage.toIncoming(from: PeerId): Incoming? = when (this) {
    is WireMessage.Chat -> Incoming.Chat(from, id, text, sentAt, replyTo)
    is WireMessage.Location -> Incoming.Location(from, lat, lon, accuracyM, fixTime)
    is WireMessage.Attachment -> Incoming.Attachment(
        from, attachmentId, messageId, fileName, mimeType, byteSize, sha256, index, count, data, sentAt,
    )
    is WireMessage.AttachmentReceipt -> Incoming.AttachmentReceipt(
        from, attachmentId, messageId, ok, reason,
    )
    is WireMessage.PairRequest, is WireMessage.PairAccept, is WireMessage.PairDecline, is WireMessage.PairCancel -> null
    is WireMessage.Ack, WireMessage.Ping -> null
}
