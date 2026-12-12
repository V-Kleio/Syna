package com.lgtm.core.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DeviceProfileEntity::class, FriendEntity::class, ConversationEntity::class, MessageEntity::class,
        MessageDeliveryEntity::class, FriendLocationEntity::class, AttachmentEntity::class,
        AttachmentChunkEntity::class,
    ],
    version = 10,
    exportSchema = true,
)
internal abstract class SynaDatabase : RoomDatabase() {
    abstract fun deviceProfileDao(): DeviceProfileDao
    abstract fun friendDao(): FriendDao
    abstract fun chatDao(): ChatDao
    abstract fun friendLocationDao(): FriendLocationDao
    abstract fun attachmentDao(): AttachmentDao

    companion object {
        const val FILE_NAME = "syna.db"

        fun open(context: Context, name: String = FILE_NAME): SynaDatabase =
            Room.databaseBuilder(context.applicationContext, SynaDatabase::class.java, name)
                .addCallback(DeviceProfileConstraints)
                .addCallback(ChatConstraints)
                .addCallback(FriendLocationConstraints)
                .addMigrations(
                    AddFriends,
                    AddChat,
                    AddFriendLocations,
                    AddAttachments,
                    AllowMultipleAttachments,
                    AddPairingState,
                    AddOriginalFriendName,
                    AddBiometricUnlock,
                    AddMessageReply,
                )
                .build()
    }
}

private object AddFriends : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE friends (
                friend_id TEXT NOT NULL PRIMARY KEY,
                peer_id TEXT NOT NULL,
                public_key_der BLOB NOT NULL,
                display_name TEXT NOT NULL,
                added_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX index_friends_peer_id ON friends(peer_id)")
    }
}

private object AddAttachments : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS attachments (
                attachment_id TEXT NOT NULL PRIMARY KEY,
                message_id TEXT NOT NULL,
                file_name TEXT NOT NULL,
                mime_type TEXT NOT NULL,
                byte_size INTEGER NOT NULL,
                sha256 TEXT NOT NULL,
                kind TEXT NOT NULL,
                status TEXT NOT NULL,
                chunk_count INTEGER NOT NULL,
                chunk_size INTEGER NOT NULL,
                created_at_ms INTEGER NOT NULL,
                error TEXT,
                FOREIGN KEY(message_id) REFERENCES messages(message_id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_attachments_message_id ON attachments(message_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_attachments_status ON attachments(status)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS attachment_chunks (
                attachment_id TEXT NOT NULL,
                chunk_index INTEGER NOT NULL,
                data BLOB NOT NULL,
                acked INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY(attachment_id, chunk_index),
                FOREIGN KEY(attachment_id) REFERENCES attachments(attachment_id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_attachment_chunks_pending " +
                "ON attachment_chunks(attachment_id, acked)"
        )
    }
}

private object AllowMultipleAttachments : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP INDEX IF EXISTS index_attachments_message_id")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_attachments_message_id ON attachments(message_id)")
    }
}

private object AddPairingState : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE friends ADD COLUMN pairing_state TEXT NOT NULL DEFAULT 'MUTUAL'")
    }
}

private object AddBiometricUnlock : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE device_profile ADD COLUMN biometric_unlock_enabled INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE device_profile ADD COLUMN biometric_prompt_seen INTEGER NOT NULL DEFAULT 0")
    }
}

private object AddMessageReply : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE messages ADD COLUMN reply_to_message_id TEXT")
    }
}

private object AddOriginalFriendName : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE friends ADD COLUMN original_display_name TEXT NOT NULL DEFAULT ''")
        db.execSQL(
            "UPDATE friends SET original_display_name = display_name WHERE original_display_name = ''",
        )
    }
}

// Room's entity annotations do not express these table checks. Enforce them on both write paths.
private object DeviceProfileConstraints : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        for (operation in listOf("INSERT", "UPDATE")) {
            db.execSQL(
                """
                CREATE TRIGGER device_profile_validate_${operation.lowercase()}
                BEFORE $operation ON device_profile
                WHEN NEW.id <> 1 OR NEW.location_sharing_enabled NOT IN (0, 1)
                BEGIN
                    SELECT RAISE(ABORT, 'Invalid singleton device profile');
                END
                """.trimIndent()
            )
        }
    }
}
