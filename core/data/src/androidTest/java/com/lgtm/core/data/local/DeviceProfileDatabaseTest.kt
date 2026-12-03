package com.lgtm.core.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class DeviceProfileDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun profileSurvivesReopening() = withDatabaseFile { name ->
        val profile = DeviceProfileEntity(id = 1, passwordHash = "test-hash", displayName = "Ada", createdAtMs = 42)
        withOpenDatabase(name) { database ->
            assertNull(database.deviceProfileDao().find())
            database.deviceProfileDao().insert(profile)
        }
        withOpenDatabase(name) { database ->
            assertEquals(profile, database.deviceProfileDao().find())
        }
    }

    @Test
    fun profileConstraintsRejectInvalidWrites() = withDatabaseFile { name ->
        withOpenDatabase(name) { database ->
            val dao = database.deviceProfileDao()
            val profile = DeviceProfileEntity(id = 1, passwordHash = "test-hash", displayName = "Ada", createdAtMs = 42)
            expectConstraintViolation { dao.insert(profile.copy(id = 2)) }
            dao.insert(profile)
            expectConstraintViolation { dao.insert(profile.copy(displayName = "Duplicate")) }
            expectConstraintViolation {
                database.withTransaction {
                    database.openHelper.writableDatabase.execSQL(
                        "UPDATE device_profile SET location_sharing_enabled = 2 WHERE id = 1"
                    )
                }
            }
            assertEquals(profile, dao.find())
        }
    }

    private fun withDatabaseFile(block: suspend (String) -> Unit) = runBlocking {
        val name = "syna-profile-test-${UUID.randomUUID()}.db"
        try {
            block(name)
        } finally {
            context.deleteDatabase(name)
        }
    }

    private suspend fun withOpenDatabase(name: String, block: suspend (SynaDatabase) -> Unit) {
        val database = SynaDatabase.open(context, name)
        try {
            block(database)
        } finally {
            database.close()
        }
    }

    private suspend fun expectConstraintViolation(block: suspend () -> Unit) {
        try {
            block()
        } catch (_: SQLiteConstraintException) {
            return
        }
        throw AssertionError("SQLite accepted an invalid profile write")
    }
}
