package com.lgtm.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
internal interface ChatDao {
    @Query("SELECT * FROM conversations WHERE direct_friend_id = :friendId")
    suspend fun findConversation(friendId: String): ConversationEntity?

    @Insert
    suspend fun insertConversation(conversation: ConversationEntity)

    @Insert
    suspend fun insertMessage(message: MessageEntity)

    @Query("SELECT * FROM messages WHERE message_id = :id")
    suspend fun findMessage(id: String): MessageEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM messages WHERE message_id = :id)")
    suspend fun messageExists(id: String): Boolean

    @Insert
    suspend fun insertDelivery(delivery: MessageDeliveryEntity)

    @Query("""
        SELECT m.* FROM messages AS m JOIN conversations AS c USING (conversation_id)
        WHERE c.direct_friend_id = :friendId ORDER BY m.created_at_ms, m.message_id
    """)
    fun observeTimeline(friendId: String): Flow<List<MessageEntity>>

    @Query("""
        SELECT c.direct_friend_id, m.* FROM conversations AS c JOIN messages AS m ON m.message_id = (
            SELECT n.message_id FROM messages AS n WHERE n.conversation_id = c.conversation_id
            ORDER BY n.created_at_ms DESC, n.message_id DESC LIMIT 1
        )
        ORDER BY m.created_at_ms DESC, m.message_id DESC
    """)
    fun observeLatest(): Flow<List<LatestDirectMessage>>

    @Query("SELECT * FROM message_deliveries WHERE recipient_friend_id = :friendId")
    fun observeDeliveries(friendId: String): Flow<List<MessageDeliveryEntity>>

    @Query("""
        SELECT m.*, c.direct_friend_id AS direct_friend_id
        FROM messages AS m JOIN conversations AS c ON c.conversation_id = m.conversation_id
        WHERE m.body_text LIKE :pattern ESCAPE '^'
        ORDER BY m.created_at_ms DESC, m.message_id DESC
        LIMIT :limit OFFSET :offset
    """)
    fun observeSearch(pattern: String, limit: Int, offset: Int): Flow<List<SearchMessageRow>>

    @Query("""
        SELECT COUNT(DISTINCT c.direct_friend_id) AS total_chats,
               COUNT(*) AS total_messages
        FROM messages AS m JOIN conversations AS c ON c.conversation_id = m.conversation_id
        WHERE m.body_text LIKE :pattern ESCAPE '^'
    """)
    fun observeSearchCounts(pattern: String): Flow<SearchCounts>

    @Query("""
        SELECT m.*, d.message_id AS delivery_message_id, d.recipient_friend_id AS delivery_recipient_friend_id,
            d.status AS delivery_status, d.attempt_count AS delivery_attempt_count,
            d.last_attempt_at_ms AS delivery_last_attempt_at_ms, d.delivered_at_ms AS delivery_delivered_at_ms
        FROM message_deliveries AS d JOIN messages AS m USING (message_id)
        WHERE d.recipient_friend_id = :friendId AND d.status IN ('PENDING', 'SENT')
        ORDER BY m.created_at_ms, m.message_id
    """)
    fun observeOutbox(friendId: String): Flow<List<QueuedMessage>>

    @Query("""
        UPDATE message_deliveries SET attempt_count = attempt_count + 1, last_attempt_at_ms = :now
        WHERE message_id = :id AND recipient_friend_id = :friendId AND status IN ('PENDING', 'SENT')
          AND recipient_friend_id = (SELECT friend_id FROM friends WHERE peer_id = :peerId)
    """)
    suspend fun recordAttempt(id: String, friendId: String, peerId: String, now: Long): Int

    @Query("SELECT attempt_count FROM message_deliveries WHERE message_id = :id AND recipient_friend_id = :friendId")
    suspend fun findAttemptCount(id: String, friendId: String): Int?

    @Query("""
        UPDATE message_deliveries SET status = 'SENT'
        WHERE message_id = :id AND recipient_friend_id = :friendId AND attempt_count = :attempt
          AND status IN ('PENDING', 'SENT')
          AND recipient_friend_id = (SELECT friend_id FROM friends WHERE peer_id = :peerId)
    """)
    suspend fun markSent(id: String, friendId: String, peerId: String, attempt: Int)

    @Query("""
        UPDATE message_deliveries SET status = 'DELIVERED', delivered_at_ms = :now
        WHERE message_id = :id AND attempt_count > 0 AND status IN ('PENDING', 'SENT')
          AND recipient_friend_id = (SELECT friend_id FROM friends WHERE peer_id = :peerId)
    """)
    suspend fun acknowledge(id: String, peerId: String, now: Long)
}
