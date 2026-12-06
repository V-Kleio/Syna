package com.lgtm.core.data.repository

import com.lgtm.core.data.model.Attachment
import com.lgtm.core.data.model.AttachmentChunk
import com.lgtm.core.data.model.AttachmentPolicy
import com.lgtm.core.data.model.AttachmentUpload
import com.lgtm.core.data.model.Message
import com.lgtm.core.model.PeerId
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** Attachment metadata, content and chunk progress for the unlocked account. */
interface AttachmentRepository {
    /** Observed attachments for one friend's conversation, keyed by message id. */
    fun observeAttachments(friendId: UUID): Flow<Map<UUID, List<Attachment>>>

    /**
     * Validates, stores and queues one outgoing file. The returned message has no delivery
     * row because the attachment worker owns transport.
     */
    suspend fun enqueueAttachment(friendId: UUID, fileName: String, mimeType: String, bytes: ByteArray): Message =
        enqueueAttachments(friendId, listOf(AttachmentUpload(fileName, mimeType, bytes)))

    /**
     * Stores one message with up to [AttachmentPolicy.MAX_FILES_PER_MESSAGE] files.
     * Each file keeps its own limit; the message total is bounded by
     * [AttachmentPolicy.MAX_TOTAL_BYTES_PER_MESSAGE].
     */
    suspend fun enqueueAttachments(friendId: UUID, uploads: List<AttachmentUpload>): Message

    /** Reassembles the stored chunks; null when the file is incomplete or the account is locked. */
    suspend fun attachmentBytes(attachmentId: UUID): ByteArray?

    /** Outgoing chunks that have not been acknowledged, oldest attachment first. */
    suspend fun pendingAttachmentChunks(friendId: UUID): List<AttachmentChunk>

    /** Applies a peer ACK for one chunk and marks the file SENT when all chunks are done. */
    suspend fun acknowledgeAttachmentChunk(attachmentId: UUID, chunkIndex: Int, receivedAtMs: Long)

    /**
     * Applies the receiver's whole-file receipt after SHA-256 verification. A successful
     * receipt moves SENT to DELIVERED; a failed one records the reason.
     */
    suspend fun acknowledgeAttachmentReceipt(
        attachmentId: UUID,
        ok: Boolean,
        reason: String?,
        receivedAtMs: Long,
    )

    /**
     * Stores one incoming chunk after validating its metadata. The first chunk creates the
     * message and attachment; the last verifies SHA-256 and returns [complete] true.
     */
    suspend fun saveIncomingAttachmentChunk(
        from: PeerId,
        chunk: AttachmentChunk,
        receivedAtMs: Long,
    ): IncomingAttachmentSaved?
}

data class IncomingAttachmentSaved(
    val friendId: UUID,
    val displayName: String,
    val attachmentId: UUID,
    val messageId: UUID,
    val fileName: String,
    val complete: Boolean,
    val ok: Boolean,
    val error: String? = null,
)
