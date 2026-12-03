package com.lgtm.core.data.local

import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal object AddChat : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE conversations (
                conversation_id TEXT NOT NULL PRIMARY KEY,
                direct_friend_id TEXT NOT NULL REFERENCES friends(friend_id) ON DELETE CASCADE,
                created_at_ms INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE UNIQUE INDEX index_conversations_direct_friend_id ON conversations(direct_friend_id)")
        db.execSQL("""
            CREATE TABLE messages (
                message_id TEXT NOT NULL PRIMARY KEY,
                conversation_id TEXT NOT NULL REFERENCES conversations(conversation_id) ON DELETE CASCADE,
                sender_friend_id TEXT REFERENCES friends(friend_id) ON DELETE CASCADE,
                direction TEXT NOT NULL,
                body_text TEXT NOT NULL,
                sent_at_ms INTEGER NOT NULL,
                received_at_ms INTEGER,
                created_at_ms INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX idx_messages_timeline ON messages(conversation_id, created_at_ms, message_id)")
        db.execSQL("CREATE INDEX idx_messages_sender ON messages(sender_friend_id)")
        db.execSQL("""
            CREATE TABLE message_deliveries (
                message_id TEXT NOT NULL REFERENCES messages(message_id) ON DELETE CASCADE,
                recipient_friend_id TEXT NOT NULL REFERENCES friends(friend_id) ON DELETE CASCADE,
                status TEXT NOT NULL DEFAULT 'PENDING',
                attempt_count INTEGER NOT NULL DEFAULT 0,
                last_attempt_at_ms INTEGER,
                delivered_at_ms INTEGER,
                PRIMARY KEY(message_id, recipient_friend_id)
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX idx_delivery_outbox ON message_deliveries(recipient_friend_id, status)")
        ChatConstraints.onCreate(db)
    }
}

internal object ChatConstraints : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        for (operation in listOf("INSERT", "UPDATE")) {
            val suffix = operation.lowercase()
            db.execSQL("""
                CREATE TRIGGER messages_validate_$suffix BEFORE $operation ON messages
                WHEN NOT (
                    (NEW.direction = 'IN' AND NEW.sender_friend_id IS NOT NULL AND NEW.received_at_ms IS NOT NULL)
                    OR (NEW.direction = 'OUT' AND NEW.sender_friend_id IS NULL AND NEW.received_at_ms IS NULL)
                )
                BEGIN SELECT RAISE(ABORT, 'Invalid message direction'); END
            """.trimIndent())
            db.execSQL("""
                CREATE TRIGGER message_deliveries_validate_$suffix BEFORE $operation ON message_deliveries
                WHEN NEW.status NOT IN ('PENDING', 'SENT', 'DELIVERED') OR NEW.attempt_count < 0
                  OR (NEW.attempt_count = 0) != (NEW.last_attempt_at_ms IS NULL)
                  OR (NEW.status = 'DELIVERED') != (NEW.delivered_at_ms IS NOT NULL)
                BEGIN SELECT RAISE(ABORT, 'Invalid message delivery'); END
            """.trimIndent())
        }
    }
}
