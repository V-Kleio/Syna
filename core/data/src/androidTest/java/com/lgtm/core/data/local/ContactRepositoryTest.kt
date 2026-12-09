package com.lgtm.core.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lgtm.core.data.repository.RoomContactRepository
import com.lgtm.core.data.repository.RoomProfileRepository
import com.lgtm.core.network.fake.FakeIdentityManager
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ContactRepositoryTest {
    @Test
    fun scansRenameAndDeleteUpdateRoomTrust() = runBlocking {
        withDatabaseFile { context, name ->
            val ownIdentity = FakeIdentityManager()
            val remoteIdentity = FakeIdentityManager()
            val remote = remoteIdentity.createIdentity("remote")
            val invite = remoteIdentity.qrPayload("remote", "Bela")
            val database = SynaDatabase.open(context, name)
            val firstId = try {
                val profile = RoomProfileRepository(database, ownIdentity)
                val contacts = RoomContactRepository(database, profile, ownIdentity)
                val password = "test password".toCharArray()
                assertTrue(runCatching { contacts.addFromQr(invite) }.isFailure)
                profile.register("Ada", password)
                val updates = Channel<Set<com.lgtm.core.model.PeerId>>(Channel.UNLIMITED)
                val collector = launch { contacts.friends.collect { updates.send(it) } }
                try {
                    assertEquals(emptySet<com.lgtm.core.model.PeerId>(), withTimeout(5_000) { updates.receive() })
                    assertTrue(runCatching { contacts.addFromQr("invalid") }.isFailure)
                    assertTrue(runCatching { contacts.addFromQr(profile.qrPayload()) }.isFailure)
                    val friend = contacts.addFromQr(invite)
                    assertEquals(setOf(remote.peerId), withTimeout(5_000) { updates.receive() })
                    assertTrue(contacts.isTrusted(remote.peerId, remote.publicKey))
                    assertFalse(contacts.isTrusted(remote.peerId, byteArrayOf(1, 2)))
                    contacts.renameFriend(friend.friendId, "Local name")
                    assertEquals("Local name", contacts.addFromQr(invite).displayName)
                    assertEquals("Bela", contacts.observeContacts().first().single().friend.originalDisplayName)
                    contacts.restoreFriendName(friend.friendId)
                    assertEquals("Bela", contacts.observeContacts().first().single().friend.displayName)
                    contacts.renameFriend(friend.friendId, "Local name")
                    assertEquals(friend.friendId, contacts.observeContacts().first().single().friend.friendId)
                    contacts.deleteFriend(friend.friendId)
                    assertEquals(emptySet<com.lgtm.core.model.PeerId>(), withTimeout(5_000) { updates.receive() })
                    assertFalse(contacts.isTrusted(remote.peerId, remote.publicKey))
                    contacts.addFromQr(invite).friendId.also { assertNotEquals(friend.friendId, it) }
                } finally {
                    collector.cancel()
                    updates.cancel()
                    password.fill('\u0000')
                }
            } finally {
                database.close()
            }

            val reopened = SynaDatabase.open(context, name)
            try {
                val profile = RoomProfileRepository(reopened, ownIdentity)
                val contacts = RoomContactRepository(reopened, profile, ownIdentity)
                assertTrue(contacts.observeContacts().first().isEmpty())
                assertTrue(profile.login("test password".toCharArray()))
                assertEquals(firstId, contacts.observeContacts().first().single().friend.friendId)
                profile.deleteAccount()
                assertTrue(reopened.friendDao().observeAll().first().isEmpty())
            } finally {
                reopened.close()
            }
        }
    }

    @Test
    fun migrationKeepsExistingProfile() = runBlocking {
        withDatabaseFile { context, name ->
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { legacy ->
                legacy.execSQL(
                    "CREATE TABLE device_profile (id INTEGER NOT NULL, password_hash TEXT NOT NULL, " +
                        "display_name TEXT NOT NULL, location_sharing_enabled INTEGER NOT NULL DEFAULT 0, " +
                        "created_at_ms INTEGER NOT NULL, PRIMARY KEY(id))"
                )
                legacy.execSQL("INSERT INTO device_profile VALUES (1, 'hash', 'Ada', 1, 42)")
                legacy.version = 1
            }
            val database = SynaDatabase.open(context, name)
            try {
                assertEquals(
                    DeviceProfileEntity(
                        id = 1,
                        passwordHash = "hash",
                        displayName = "Ada",
                        locationSharingEnabled = true,
                        biometricUnlockEnabled = false,
                        biometricPromptSeen = false,
                        createdAtMs = 42,
                    ),
                    database.deviceProfileDao().find(),
                )
                assertTrue(database.friendDao().observeAll().first().isEmpty())
            } finally {
                database.close()
            }
        }
    }

    private suspend fun withDatabaseFile(block: suspend (Context, String) -> Unit) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "syna-contact-test-${UUID.randomUUID()}.db"
        try {
            block(context, name)
        } finally {
            context.deleteDatabase(name)
        }
    }
}
