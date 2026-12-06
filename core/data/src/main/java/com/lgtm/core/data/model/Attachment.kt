package com.lgtm.core.data.model

import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

/** The three product groups Syna accepts. Everything else is rejected before storage. */
enum class AttachmentKind { PHOTO, AUDIO, DOCUMENT }

enum class AttachmentStatus {
    /** Outgoing: stored locally, no chunk has been acknowledged yet. */
    PENDING,

    /** Outgoing: every chunk was acknowledged by the peer. */
    SENT,

    /** Outgoing: the receiver verified the whole file and returned a receipt. */
    DELIVERED,

    /** Incoming: some chunks are stored, the file is not complete yet. */
    RECEIVING,

    /** Incoming: every chunk arrived and the SHA-256 matched. */
    RECEIVED,

    /** Either direction: validation or integrity failed. */
    FAILED,
}

/**
 * One file attached to one direct message.
 *
 * [transferredBytes] is honest progress: acknowledged bytes for outgoing files and
 * stored bytes for incoming files. It is not a fake animation driven by a timer.
 */
data class Attachment(
    val id: UUID,
    val messageId: UUID,
    val fileName: String,
    val mimeType: String,
    val byteSize: Long,
    val sha256: String,
    val kind: AttachmentKind,
    val status: AttachmentStatus,
    val chunkCount: Int,
    val chunkSize: Int,
    val transferredBytes: Long,
    val error: String? = null,
) {
    val progress: Float
        get() = if (byteSize <= 0L) 0f else (transferredBytes.toFloat() / byteSize).coerceIn(0f, 1f)
}

/** One picked file before it is split into chunks. */
data class AttachmentUpload(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray,
)

/** One transport chunk. The data is already validated by the repository. */
data class AttachmentChunk(
    val attachmentId: UUID,
    val messageId: UUID,
    val fileName: String,
    val mimeType: String,
    val byteSize: Long,
    val sha256: String,
    val index: Int,
    val count: Int,
    val data: ByteArray,
    val sentAtMs: Long,
) {
    val ackId: String get() = ackId(attachmentId, index)

    companion object {
        fun ackId(attachmentId: UUID, index: Int): String = "att:$attachmentId:$index"
    }
}

/**
 * Product limits and content checks live in core so the picker, repository and transport
 * cannot drift. The picker is a convenience; this is the gate.
 */
object AttachmentPolicy {
    const val CHUNK_BYTES = 32 * 1024
    const val MAX_FILES_PER_MESSAGE = 5
    const val MAX_TOTAL_BYTES_PER_MESSAGE = 25L * 1024 * 1024

    const val PHOTO_LIMIT = 10L * 1024 * 1024
    const val AUDIO_LIMIT = 20L * 1024 * 1024
    const val DOCUMENT_LIMIT = 25L * 1024 * 1024

    private val limits = linkedMapOf(
        "image/jpeg" to (AttachmentKind.PHOTO to PHOTO_LIMIT),
        "image/png" to (AttachmentKind.PHOTO to PHOTO_LIMIT),
        "image/webp" to (AttachmentKind.PHOTO to PHOTO_LIMIT),
        "audio/mpeg" to (AttachmentKind.AUDIO to AUDIO_LIMIT),
        "audio/mp4" to (AttachmentKind.AUDIO to AUDIO_LIMIT),
        "audio/x-m4a" to (AttachmentKind.AUDIO to AUDIO_LIMIT),
        "audio/ogg" to (AttachmentKind.AUDIO to AUDIO_LIMIT),
        "application/pdf" to (AttachmentKind.DOCUMENT to DOCUMENT_LIMIT),
        "text/plain" to (AttachmentKind.DOCUMENT to DOCUMENT_LIMIT),
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" to
            (AttachmentKind.DOCUMENT to DOCUMENT_LIMIT),
    )

    val acceptedMimeTypes: List<String> get() = limits.keys.toList()

    fun kindFor(mimeType: String): AttachmentKind? = limits[normalizeMime(mimeType)]?.first

    fun limitFor(mimeType: String): Long? = limits[normalizeMime(mimeType)]?.second

    fun chunkCount(byteSize: Long): Int =
        if (byteSize <= 0L) 0 else ((byteSize + CHUNK_BYTES - 1) / CHUNK_BYTES).toInt()

    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    /**
     * Validates name, MIME, size and the leading bytes. Throws [IllegalArgumentException]
     * with a message safe to display; never trust only the picker's MIME type.
     */
    fun requireValid(fileName: String, mimeType: String, bytes: ByteArray) {
        val mime = normalizeMime(mimeType)
        val limit = limitFor(mime)
            ?: throw IllegalArgumentException("Unsupported file type")
        require(fileName.isNotBlank() && fileName.length <= 255) { "File name is too long" }
        require(bytes.isNotEmpty()) { "File is empty" }
        require(bytes.size.toLong() <= limit) {
            "File is too large. The limit for this type is ${limit / (1024 * 1024)} MB."
        }
        require(matchesMagic(mime, fileName, bytes)) { "File content does not match its type" }
    }

    fun normalizeMime(mimeType: String): String = mimeType.trim().lowercase(Locale.ROOT)

    private fun matchesMagic(mime: String, fileName: String, bytes: ByteArray): Boolean = when (mime) {
        "image/jpeg" -> bytes.startsWith(0xFF, 0xD8, 0xFF)
        "image/png" -> bytes.startsWith(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        "image/webp" -> bytes.startsWithAscii("RIFF") && bytes.asciiAt(8, 4) == "WEBP"
        "application/pdf" -> bytes.startsWithAscii("%PDF-")
        "audio/mpeg" -> bytes.startsWithAscii("ID3") || (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && (bytes[1].toInt() and 0xE0) == 0xE0)
        "audio/mp4", "audio/x-m4a" -> bytes.asciiAt(4, 4) == "ftyp"
        "audio/ogg" -> bytes.startsWithAscii("OggS")
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ->
            bytes.startsWith(0x50, 0x4B, 0x03, 0x04) && fileName.lowercase(Locale.ROOT).endsWith(".docx")
        "text/plain" -> !bytes.take(4096).contains(0.toByte())
        else -> false
    }

    private fun ByteArray.startsWith(vararg values: Int): Boolean {
        if (size < values.size) return false
        return values.indices.all { this[it] == values[it].toByte() }
    }

    private fun ByteArray.startsWithAscii(text: String): Boolean {
        val prefix = text.encodeToByteArray()
        if (size < prefix.size) return false
        return prefix.indices.all { this[it] == prefix[it] }
    }

    private fun ByteArray.asciiAt(offset: Int, length: Int): String {
        if (size < offset + length) return ""
        return copyOfRange(offset, offset + length).decodeToString()
    }
}
