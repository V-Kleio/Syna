package com.lgtm.core.network.api

import com.lgtm.core.model.PeerId

// Types of the public contract (plan section 3). Changing these after the Nov 11 freeze
// needs all three members to agree: add new things, never change old ones.

sealed interface NetworkStatus {
    data object Stopped : NetworkStatus
    data object Running : NetworkStatus
    data class MissingPermissions(val permissions: List<String>) : NetworkStatus
    data object BluetoothOff : NetworkStatus
    data class Failed(val reason: String) : NetworkStatus
}

enum class PeerState {
    /** Seen nearby, not connected yet. */
    DISCOVERED,

    /** Radio link up, handshake in progress. */
    CONNECTING,

    /** Handshake done: messages can flow. M2 flushes the outbox on this. */
    SECURED,

    /** They have not scanned your QR code yet (their side rejected the handshake). */
    NOT_MUTUAL,

    /** Was connected, now out of range. Last-known location stays in Room. */
    LOST,
}

sealed interface Outgoing {
    /** @param messageId UUID made by M2; used for ACKs and de-duplication. */
    data class Chat(
        val messageId: String,
        val text: String,
        val sentAt: Long,
        val replyTo: String? = null,
    ) : Outgoing {
        init {
            require(text.length <= MAX_CHAT_CHARS) { "Chat text is ${text.length} chars; max is $MAX_CHAT_CHARS" }
            require(replyTo == null || replyTo.length <= 64) { "Invalid reply id" }
        }

        companion object {
            const val MAX_CHAT_CHARS = 4_000
        }
    }

    data class Location(
        val lat: Double,
        val lon: Double,
        val accuracyM: Float,
        val fixTime: Long,
    ) : Outgoing

    /**
     * One chunk of one file. [attachmentId] is stable for every chunk; [messageId] is the
     * chat message that owns it. The peer ACKs [chunkId], never the whole file at once.
     */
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
    ) : Outgoing {
        init {
            require(attachmentId.isNotBlank() && attachmentId.length <= 64) { "Invalid attachment id" }
            require(messageId.isNotBlank() && messageId.length <= 64) { "Invalid attachment message id" }
            require(fileName.isNotBlank() && fileName.length <= 255) { "Invalid attachment name" }
            require(mimeType.isNotBlank() && mimeType.length <= 100) { "Invalid attachment MIME type" }
            require(byteSize in 1..MAX_ATTACHMENT_BYTES) { "Invalid attachment size" }
            require(count in 1..MAX_CHUNKS) { "Invalid attachment chunk count" }
            require(index in 0 until count) { "Invalid attachment chunk index" }
            require(data.isNotEmpty() && data.size <= MAX_CHUNK_BYTES) { "Invalid attachment chunk size" }
            require(sentAt > 0L) { "Invalid attachment timestamp" }
            require(sha256.length == 64 && sha256.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
                "Invalid attachment hash"
            }
        }

        val chunkId: String get() = "att:$attachmentId:$index"

        companion object {
            const val MAX_CHUNK_BYTES = 32 * 1024
            const val MAX_ATTACHMENT_BYTES = 25L * 1024 * 1024
            const val MAX_CHUNKS = 800
        }
    }

    /** Receiver's whole-file result after it reassembled and verified the hash. */
    data class AttachmentReceipt(
        val attachmentId: String,
        val messageId: String,
        val ok: Boolean,
        val reason: String? = null,
    ) : Outgoing {
        init {
            require(attachmentId.isNotBlank() && attachmentId.length <= 64) { "Invalid receipt attachment id" }
            require(messageId.isNotBlank() && messageId.length <= 64) { "Invalid receipt message id" }
            require(reason == null || reason.length <= 200) { "Receipt reason is too long" }
        }
    }
}

/** Everything here is already decrypted and authenticated (from W2 on). */
sealed interface Incoming {
    val from: PeerId

    data class Chat(
        override val from: PeerId,
        val messageId: String,
        val text: String,
        val sentAt: Long,
        val replyTo: String? = null,
    ) : Incoming

    data class Location(
        override val from: PeerId,
        val lat: Double,
        val lon: Double,
        val accuracyM: Float,
        val fixTime: Long,
    ) : Incoming

    data class Attachment(
        override val from: PeerId,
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
    ) : Incoming {
        val chunkId: String get() = "att:$attachmentId:$index"
    }

    data class AttachmentReceipt(
        override val from: PeerId,
        val attachmentId: String,
        val messageId: String,
        val ok: Boolean,
        val reason: String? = null,
    ) : Incoming
}

sealed interface SendResult {
    /** Handed to the radio (one tick). Delivered = a DeliveryReport later (two ticks). */
    data object Sent : SendResult

    /** Normal, not an error: M2 keeps the message in its outbox and retries on SECURED. */
    data object NotConnected : SendResult

    data class Error(val cause: Throwable) : SendResult
}

data class DeliveryReport(val to: PeerId, val messageId: String, val delivered: Boolean)

/** Pairing is a small separate state machine from chat and location. */
sealed interface PairingEvent {
    data class Request(
        val from: PeerId,
        val displayName: String,
        val nonce: String,
        val publicKey: ByteArray,
    ) : PairingEvent

    data class Accepted(val from: PeerId, val nonce: String) : PairingEvent
    data class Declined(val from: PeerId, val nonce: String) : PairingEvent
    data class Cancelled(val from: PeerId, val nonce: String) : PairingEvent
}
