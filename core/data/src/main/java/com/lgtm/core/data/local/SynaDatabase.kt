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
        MessageDeliveryEntity::class, FriendLocationEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
internal abstract class SynaDatabase : RoomDatabase() {
    abstract fun deviceProfileDao(): DeviceProfileDao
    abstract fun friendDao(): FriendDao
    abstract fun chatDao(): ChatDao
    abstract fun friendLocationDao(): FriendLocationDao

    companion object {
        const val FILE_NAME = "syna.db"

        fun open(context: Context, name: String = FILE_NAME): SynaDatabase =
            Room.databaseBuilder(context.applicationContext, SynaDatabase::class.java, name)
                .addCallback(DeviceProfileConstraints)
                .addCallback(ChatConstraints)
                .addCallback(FriendLocationConstraints)
                .addMigrations(AddFriends, AddChat, AddFriendLocations)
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
