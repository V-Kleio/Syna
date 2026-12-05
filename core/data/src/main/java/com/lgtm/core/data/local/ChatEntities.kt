package com.lgtm.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "conversations",
    foreignKeys = [ForeignKey(entity = FriendEntity::class, parentColumns = ["friend_id"], childColumns = ["direct_friend_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["direct_friend_id"], unique = true)],
)
internal data class ConversationEntity(
    @PrimaryKey @ColumnInfo(name = "conversation_id") val conversationId: String,
    @ColumnInfo(name = "direct_friend_id") val directFriendId: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(entity = ConversationEntity::class, parentColumns = ["conversation_id"], childColumns = ["conversation_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = FriendEntity::class, parentColumns = ["friend_id"], childColumns = ["sender_friend_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [
        Index(value = ["conversation_id", "created_at_ms", "message_id"], name = "idx_messages_timeline"),
        Index(value = ["sender_friend_id"], name = "idx_messages_sender"),
    ],
)
internal data class MessageEntity(
    @PrimaryKey @ColumnInfo(name = "message_id") val messageId: String,
    @ColumnInfo(name = "conversation_id") val conversationId: String,
    @ColumnInfo(name = "sender_friend_id") val senderFriendId: String?,
    val direction: String,
    @ColumnInfo(name = "body_text") val bodyText: String,
    @ColumnInfo(name = "sent_at_ms") val sentAtMs: Long,
    @ColumnInfo(name = "received_at_ms") val receivedAtMs: Long?,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
)

@Entity(
    tableName = "message_deliveries",
    primaryKeys = ["message_id", "recipient_friend_id"],
    foreignKeys = [
        ForeignKey(entity = MessageEntity::class, parentColumns = ["message_id"], childColumns = ["message_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = FriendEntity::class, parentColumns = ["friend_id"], childColumns = ["recipient_friend_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index(value = ["recipient_friend_id", "status"], name = "idx_delivery_outbox")],
)
internal data class MessageDeliveryEntity(
    @ColumnInfo(name = "message_id") val messageId: String,
    @ColumnInfo(name = "recipient_friend_id") val recipientFriendId: String,
    @ColumnInfo(defaultValue = "'PENDING'") val status: String = "PENDING",
    @ColumnInfo(name = "attempt_count", defaultValue = "0") val attemptCount: Int = 0,
    @ColumnInfo(name = "last_attempt_at_ms") val lastAttemptAtMs: Long? = null,
    @ColumnInfo(name = "delivered_at_ms") val deliveredAtMs: Long? = null,
)

internal data class LatestDirectMessage(
    @ColumnInfo(name = "direct_friend_id") val friendId: String,
    @Embedded val message: MessageEntity,
)

internal data class SearchMessageRow(
    @ColumnInfo(name = "direct_friend_id") val friendId: String,
    @Embedded val message: MessageEntity,
)

internal data class SearchCounts(
    @ColumnInfo(name = "total_chats") val totalChats: Int,
    @ColumnInfo(name = "total_messages") val totalMessages: Int,
)

internal data class QueuedMessage(
    @Embedded val message: MessageEntity,
    @Embedded(prefix = "delivery_") val delivery: MessageDeliveryEntity,
)
