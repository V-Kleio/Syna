package com.lgtm.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
internal interface AttachmentDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAttachment(attachment: AttachmentEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertChunks(chunks: List<AttachmentChunkEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertChunk(chunk: AttachmentChunkEntity)

    @Query("SELECT * FROM attachments WHERE attachment_id = :id")
    suspend fun findAttachment(id: String): AttachmentEntity?

    @Query("SELECT COUNT(*) FROM attachments WHERE message_id = :messageId")
    suspend fun countForMessage(messageId: String): Int

    @Query("""
        SELECT a.*,
            COALESCE(SUM(CASE WHEN ch.acked = 1 THEN 1 ELSE 0 END), 0) AS done_chunks,
            COALESCE(SUM(CASE WHEN ch.acked = 1 THEN LENGTH(ch.data) ELSE 0 END), 0) AS done_bytes
        FROM attachments AS a
        JOIN messages AS m ON m.message_id = a.message_id
        JOIN conversations AS c ON c.conversation_id = m.conversation_id
        LEFT JOIN attachment_chunks AS ch ON ch.attachment_id = a.attachment_id
        WHERE c.direct_friend_id = :friendId
        GROUP BY a.attachment_id
    """)
    fun observeForFriend(friendId: String): Flow<List<AttachmentProgressRow>>

    @Query("""
        SELECT a.*, ch.chunk_index, ch.data, m.sent_at_ms
        FROM attachments AS a
        JOIN messages AS m ON m.message_id = a.message_id
        JOIN conversations AS c ON c.conversation_id = m.conversation_id
        JOIN attachment_chunks AS ch ON ch.attachment_id = a.attachment_id
        WHERE c.direct_friend_id = :friendId AND a.status = 'PENDING' AND ch.acked = 0
        ORDER BY a.created_at_ms, a.attachment_id, ch.chunk_index
    """)
    suspend fun pendingChunks(friendId: String): List<PendingAttachmentChunkRow>

    @Query("SELECT * FROM attachment_chunks WHERE attachment_id = :id ORDER BY chunk_index")
    suspend fun chunks(id: String): List<AttachmentChunkEntity>

    @Query("""
        UPDATE attachment_chunks SET acked = 1
        WHERE attachment_id = :id AND chunk_index = :index
    """)
    suspend fun markChunkAcked(id: String, index: Int)

    @Query("SELECT COUNT(*) FROM attachment_chunks WHERE attachment_id = :id AND acked = 1")
    suspend fun doneChunks(id: String): Int

    @Query("SELECT COALESCE(SUM(LENGTH(data)), 0) FROM attachment_chunks WHERE attachment_id = :id AND acked = 1")
    suspend fun doneBytes(id: String): Long

    @Query("SELECT COUNT(*) FROM attachment_chunks WHERE attachment_id = :id")
    suspend fun chunkCount(id: String): Int

    @Query("UPDATE attachments SET status = :status, error = :error WHERE attachment_id = :id")
    suspend fun setStatus(id: String, status: String, error: String? = null)
}
