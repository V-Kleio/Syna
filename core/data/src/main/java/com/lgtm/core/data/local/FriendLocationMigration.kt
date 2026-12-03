package com.lgtm.core.data.local

import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal object AddFriendLocations : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE friend_last_locations (
                friend_id TEXT NOT NULL PRIMARY KEY REFERENCES friends(friend_id) ON DELETE CASCADE,
                latitude REAL NOT NULL,
                longitude REAL NOT NULL,
                accuracy_m REAL NOT NULL,
                fix_time_ms INTEGER NOT NULL,
                received_at_ms INTEGER NOT NULL
            )
        """.trimIndent())
        FriendLocationConstraints.onCreate(db)
    }
}

internal object FriendLocationConstraints : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        for (operation in listOf("INSERT", "UPDATE")) {
            db.execSQL("""
                CREATE TRIGGER friend_locations_validate_${operation.lowercase()}
                BEFORE $operation ON friend_last_locations
                WHEN NEW.latitude NOT BETWEEN -90 AND 90
                    OR NEW.longitude NOT BETWEEN -180 AND 180
                    OR NEW.accuracy_m NOT BETWEEN 0 AND 3.4028234663852886e38
                BEGIN SELECT RAISE(ABORT, 'Invalid friend location'); END
            """.trimIndent())
        }
    }
}
