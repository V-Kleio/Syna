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
    data class Chat(val messageId: String, val text: String, val sentAt: Long) : Outgoing {
        init {
            require(text.length <= MAX_CHAT_CHARS) { "Chat text is ${text.length} chars; max is $MAX_CHAT_CHARS" }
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
}

/** Everything here is already decrypted and authenticated (from W2 on). */
sealed interface Incoming {
    val from: PeerId

    data class Chat(
        override val from: PeerId,
        val messageId: String,
        val text: String,
        val sentAt: Long,
    ) : Incoming

    data class Location(
        override val from: PeerId,
        val lat: Double,
        val lon: Double,
        val accuracyM: Float,
        val fixTime: Long,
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
