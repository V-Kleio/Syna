package com.lgtm.core.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.core.data.repository.LOCAL_ACCOUNT_ID
import com.lgtm.core.data.repository.RoomProfileRepository
import com.lgtm.core.network.fake.FakeIdentityManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ProfileRepositoryTest {
    @Test
    fun profileUnlocksWithPasswordAndKeepsIdentityWhenRenamed() = withDatabase { database, identity ->
        val dao = database.deviceProfileDao()
        val repository = RoomProfileRepository(database, identity)
        assertEquals(AccountSession.Unregistered, repository.session.first())
        val profile = repository.register("  Ada  ", "test secret".toCharArray())
        assertEquals("Ada", profile.displayName)
        assertEquals(AccountSession.Unlocked(profile), repository.session.first())
        assertFalse(checkNotNull(dao.find()).passwordHash.contains("test secret"))
        val peerId = identity.identityOf(LOCAL_ACCOUNT_ID).peerId

        val duplicate = runCatching { repository.register("Other", "another password".toCharArray()) }
        assertTrue(duplicate.exceptionOrNull() is IllegalStateException)
        assertEquals("Ada", dao.find()?.displayName)
        assertEquals(peerId, identity.identityOf(LOCAL_ACCOUNT_ID).peerId)
        repository.logout()
        assertEquals(AccountSession.Locked, repository.session.first())

        val reopened = RoomProfileRepository(database, identity)
        assertEquals(AccountSession.Locked, reopened.session.first())
        assertFalse(reopened.login("wrong password".toCharArray()))
        assertEquals(AccountSession.Locked, reopened.session.first())
        assertTrue(reopened.login("test secret".toCharArray()))
        reopened.renameDisplayName("Ada Two")
        assertEquals("Ada Two", dao.find()?.displayName)
        val invite = identity.parseQr(reopened.qrPayload()).getOrThrow()
        assertEquals("Ada Two", invite.displayName)
        assertEquals(peerId, invite.identity.peerId)
    }

    @Test
    fun lockedProfileCanBeResetForAnotherAccount() = withDatabase { database, identity ->
        val dao = database.deviceProfileDao()
        val repository = RoomProfileRepository(database, identity)
        repository.register("Ada", "test secret".toCharArray())
        repository.logout()
        assertEquals(AccountSession.Locked, repository.session.first())

        repository.deleteAccount()
        assertEquals(AccountSession.Unregistered, repository.session.first())
        assertEquals(null, dao.find())

        repository.register("Bela", "new password".toCharArray())
        assertEquals("Bela", dao.find()?.displayName)
    }

    @Test
    fun orphanKeyIsReplacedAndMissingKeyRequiresReset() = withDatabase { database, identity ->
        val dao = database.deviceProfileDao()
        val orphan = identity.createIdentity(LOCAL_ACCOUNT_ID)
        val repository = RoomProfileRepository(database, identity)
        repository.register("Ada", "test secret".toCharArray())
        assertNotEquals(orphan.peerId, identity.identityOf(LOCAL_ACCOUNT_ID).peerId)
        identity.wipe(LOCAL_ACCOUNT_ID)

        val reopened = RoomProfileRepository(database, identity)
        assertEquals(AccountSession.MissingIdentity, reopened.session.first())
        assertFalse(reopened.login("test secret".toCharArray()))
        assertFalse(identity.hasIdentity(LOCAL_ACCOUNT_ID))
        reopened.deleteAccount()
        assertEquals(AccountSession.Unregistered, reopened.session.first())
        reopened.register("Bela", "new password".toCharArray())
        assertEquals("Bela", dao.find()?.displayName)
    }

    private fun withDatabase(block: suspend (SynaDatabase, FakeIdentityManager) -> Unit) = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "syna-account-test-${UUID.randomUUID()}.db"
        val database = SynaDatabase.open(context, name)
        try {
            block(database, FakeIdentityManager())
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }
}
