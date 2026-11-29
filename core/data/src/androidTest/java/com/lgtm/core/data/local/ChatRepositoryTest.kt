package com.lgtm.core.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lgtm.core.data.integration.ChatConnection
import com.lgtm.core.data.model.DeliveryKey
import com.lgtm.core.data.model.DeliveryStatus
import com.lgtm.core.data.model.Friend
import com.lgtm.core.data.repository.LOCAL_ACCOUNT_ID
import com.lgtm.core.data.repository.RoomChatRepository
import com.lgtm.core.data.repository.RoomContactRepository
import com.lgtm.core.data.repository.RoomProfileRepository
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.DeliveryReport
import com.lgtm.core.network.api.Incoming
import com.lgtm.core.network.api.NetworkSession
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.api.SendResult
import com.lgtm.core.network.api.SynaNetwork
import com.lgtm.core.network.fake.FakeIdentityManager
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ChatRepositoryTest {
    @Test
    fun storesOutgoingAndIncomingAndValidatesAckBeforeMarkSent() = withChat { fixture ->
        val (profile, contacts, chat, friend, peer) = fixture
        val draft = chat.enqueueDirectMessage(friend.friendId, "Outgoing")
        val key = DeliveryKey(draft.messageId, friend.friendId)
        assertEquals(DeliveryStatus.PENDING, chat.observeDirectDeliveries(friend.friendId).first().getValue(draft.messageId).status)
        assertEquals(draft, chat.observeUnacknowledged(friend.friendId).first().single().message)

        chat.acknowledge(draft.messageId, peer, 100)
        assertEquals(DeliveryStatus.PENDING, chat.observeDirectDeliveries(friend.friendId).first().getValue(draft.messageId).status)
        val attempt = checkNotNull(chat.beginAttempt(key, peer, 200))
        assertEquals(1, attempt)
        chat.acknowledge(draft.messageId, PeerId("00".repeat(16)), 250)
        assertEquals(DeliveryStatus.PENDING, chat.observeDirectDeliveries(friend.friendId).first().getValue(draft.messageId).status)
        chat.acknowledge(draft.messageId, peer, 300)
        chat.markSent(key, peer, attempt)
        chat.acknowledge(draft.messageId, peer, 400)
        val delivered = chat.observeDirectDeliveries(friend.friendId).first().getValue(draft.messageId)
        assertEquals(DeliveryStatus.DELIVERED, delivered.status)
        assertEquals(300L, delivered.deliveredAtMs)
        assertTrue(chat.observeUnacknowledged(friend.friendId).first().isEmpty())

        val incoming = Incoming.Chat(peer, UUID.randomUUID().toString(), "Incoming", 15)
        val receivedAt = draft.createdAtMs + 1
        chat.saveIncoming(incoming, receivedAt)
        chat.saveIncoming(incoming.copy(text = "Duplicate"), receivedAt + 1)
        chat.saveIncoming(incoming.copy(from = PeerId("00".repeat(16)), messageId = UUID.randomUUID().toString()), receivedAt)
        assertEquals(listOf("Outgoing", "Incoming"), chat.observeDirectMessages(friend.friendId).first().map { it.bodyText })
        assertEquals("Incoming", chat.observeLatestDirectMessages().first().getValue(friend.friendId).bodyText)
        profile.logout()
        assertTrue(chat.observeDirectMessages(friend.friendId).first().isEmpty())
        assertTrue(profile.login("test password".toCharArray()))
        assertEquals(2, chat.observeDirectMessages(friend.friendId).first().size)
        contacts.deleteFriend(friend.friendId)
        assertTrue(chat.observeDirectMessages(friend.friendId).first().isEmpty())
        assertTrue(chat.observeDirectDeliveries(friend.friendId).first().isEmpty())
        assertNull(chat.beginAttempt(key, peer, 500))
    }

    @Test
    fun queuedChatRetriesWithSameIdAndStopsOnLogout() = withChat { fixture ->
        val (profile, contacts, chat, friend, peer) = fixture
        val queued = chat.enqueueDirectMessage(friend.friendId, "Queued offline")
        val network = TestChatNetwork()
        val connection = ChatConnection(network, profile, contacts, chat, retryDelayMs = 500)
        kotlinx.coroutines.coroutineScope {
            val job = launch { connection.run(NetworkSession(LOCAL_ACCOUNT_ID, contacts)) }
            withTimeout(5_000) { network.status.first { it == NetworkStatus.Running } }
            assertNull(network.sent.tryReceive().getOrNull())
            network.peers.value = mapOf(peer to PeerState.SECURED)
            val first = withTimeout(5_000) { network.sent.receive() }
            assertEquals(Outgoing.Chat(queued.messageId.toString(), queued.bodyText, queued.sentAtMs), first)
            network.deliveryReports.emit(DeliveryReport(peer, first.messageId, delivered = false))
            withTimeout(5_000) {
                chat.observeDirectDeliveries(friend.friendId).first { it[queued.messageId]?.status == DeliveryStatus.SENT }
            }
            val retry = withTimeout(5_000) { network.sent.receive() }
            assertEquals(first, retry)
            network.deliveryReports.emit(DeliveryReport(peer, retry.messageId, delivered = true))
            val delivery = withTimeout(5_000) {
                chat.observeDirectDeliveries(friend.friendId).first { it[queued.messageId]?.status == DeliveryStatus.DELIVERED }
            }.getValue(queued.messageId)
            assertEquals(2, delivery.attemptCount)

            val online = chat.enqueueDirectMessage(friend.friendId, "Queued while connected")
            val sentOnline = withTimeout(5_000) { network.sent.receive() }
            assertEquals(online.messageId.toString(), sentOnline.messageId)
            network.deliveryReports.emit(DeliveryReport(peer, sentOnline.messageId, delivered = true))
            withTimeout(5_000) {
                chat.observeDirectDeliveries(friend.friendId).first { it[online.messageId]?.status == DeliveryStatus.DELIVERED }
            }
            profile.logout()
            withTimeout(5_000) { job.join() }
            assertEquals(NetworkStatus.Stopped, network.status.value)
        }
    }

    @Test
    fun migrationAddsChatAndPreservesExistingFriends() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "syna-chat-migration-${UUID.randomUUID()}.db"
        try {
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { legacy ->
                legacy.execSQL("""
                    CREATE TABLE device_profile (id INTEGER NOT NULL PRIMARY KEY, password_hash TEXT NOT NULL,
                        display_name TEXT NOT NULL, location_sharing_enabled INTEGER NOT NULL DEFAULT 0, created_at_ms INTEGER NOT NULL)
                """.trimIndent())
                legacy.execSQL("""
                    CREATE TABLE friends (friend_id TEXT NOT NULL PRIMARY KEY, peer_id TEXT NOT NULL,
                        public_key_der BLOB NOT NULL, display_name TEXT NOT NULL, added_at_ms INTEGER NOT NULL)
                """.trimIndent())
                legacy.execSQL("CREATE UNIQUE INDEX index_friends_peer_id ON friends(peer_id)")
                legacy.execSQL("INSERT INTO device_profile VALUES (1, 'hash', 'Ada', 0, 42)")
                legacy.execSQL("INSERT INTO friends VALUES ('friend', 'peer', X'01', 'Bela', 43)")
                legacy.version = 2
            }
            val database = SynaDatabase.open(context, name)
            try {
                assertEquals("Ada", database.deviceProfileDao().find()?.displayName)
                assertEquals("Bela", database.friendDao().findByPeerId("peer")?.displayName)
                assertTrue(database.chatDao().observeTimeline("friend").first().isEmpty())
            } finally {
                database.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
        Unit
    }

    private fun withChat(block: suspend (ChatFixture) -> Unit) = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "syna-chat-test-${UUID.randomUUID()}.db"
        val database = SynaDatabase.open(context, name)
        try {
            val local = FakeIdentityManager()
            val profile = RoomProfileRepository(database, local)
            profile.register("Ada", "test password".toCharArray())
            val contacts = RoomContactRepository(database, profile, local)
            val remote = FakeIdentityManager()
            val remoteIdentity = remote.createIdentity("remote")
            val friend = contacts.addFromQr(remote.qrPayload("remote", "Bela"))
            block(ChatFixture(profile, contacts, RoomChatRepository(database, profile), friend, remoteIdentity.peerId))
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    private data class ChatFixture(
        val profile: RoomProfileRepository,
        val contacts: RoomContactRepository,
        val chat: RoomChatRepository,
        val friend: Friend,
        val peer: PeerId,
    )

    private class TestChatNetwork : SynaNetwork {
        override val status = MutableStateFlow<NetworkStatus>(NetworkStatus.Stopped)
        override val peers = MutableStateFlow<Map<PeerId, PeerState>>(emptyMap())
        override val incoming = MutableSharedFlow<Incoming>()
        override val deliveryReports = MutableSharedFlow<DeliveryReport>()
        override val locationSharing = MutableStateFlow(false)
        val sent = Channel<Outgoing.Chat>(Channel.UNLIMITED)

        override fun start(session: NetworkSession) { status.value = NetworkStatus.Running }
        override fun stop() { status.value = NetworkStatus.Stopped }

        override suspend fun send(to: PeerId, message: Outgoing): SendResult {
            if (peers.value[to] != PeerState.SECURED) return SendResult.NotConnected
            sent.send(message as Outgoing.Chat)
            return SendResult.Sent
        }

        override suspend fun broadcastLocation(location: Outgoing.Location): Map<PeerId, SendResult> = emptyMap()
        override fun setLocationSharing(enabled: Boolean) { locationSharing.value = enabled }
    }
}
