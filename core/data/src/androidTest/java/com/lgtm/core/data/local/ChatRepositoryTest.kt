package com.lgtm.core.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lgtm.core.data.integration.ChatConnection
import com.lgtm.core.data.integration.FriendFinder
import com.lgtm.core.data.model.AttachmentPolicy
import com.lgtm.core.data.model.AttachmentStatus
import com.lgtm.core.data.model.AttachmentChunk
import com.lgtm.core.data.model.AttachmentUpload
import com.lgtm.core.data.model.DeliveryKey
import com.lgtm.core.data.model.DeliveryStatus
import com.lgtm.core.data.model.Friend
import com.lgtm.core.data.model.PairingState
import com.lgtm.core.data.repository.LOCAL_ACCOUNT_ID
import com.lgtm.core.data.repository.RoomChatRepository
import com.lgtm.core.data.repository.RoomContactRepository
import com.lgtm.core.data.repository.RoomLastKnownLocationRepository
import com.lgtm.core.data.repository.RoomProfileRepository
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.Heading
import com.lgtm.core.model.HeadingAccuracy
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
import com.lgtm.core.sensors.HeadingSource
import com.lgtm.core.sensors.LocationSource
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotNull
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
        val connection = ChatConnection(network, profile, contacts, chat, chat, fixture.locations, TestLocation(), retryDelayMs = 500)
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
    fun notifiesOnlyAfterANewIncomingMessageWasInserted() = withChat { fixture ->
        val (profile, contacts, chat, friend, peer, locations) = fixture
        val network = TestChatNetwork()
        val notifications = Channel<String>(Channel.UNLIMITED)
        val connection = ChatConnection(
            network, profile, contacts, chat, chat, locations, TestLocation(),
            onNewMessage = { id, name, text, _ -> notifications.send("$id|$name|$text") },
        )
        kotlinx.coroutines.coroutineScope {
            val job = launch { connection.run(NetworkSession(LOCAL_ACCOUNT_ID, contacts)) }
            withTimeout(5_000) { network.status.first { it == NetworkStatus.Running } }
            val incoming = Incoming.Chat(peer, UUID.randomUUID().toString(), "Hello", 100L)
            network.incoming.emit(incoming)
            assertEquals("${friend.friendId}|${friend.displayName}|Hello", withTimeout(5_000) { notifications.receive() })
            network.incoming.emit(incoming.copy(text = "Retry"))
            assertNull(withTimeoutOrNull(250) { notifications.receive() })
            assertEquals(listOf("Hello"), chat.observeDirectMessages(friend.friendId).first().map { it.bodyText })
            network.stop()
            withTimeout(5_000) { job.join() }
        }
    }

    @Test
    fun sharesOnlyWhenEnabledAndKeepsLatestFriendFixOffline() = withChat { fixture ->
        val (profile, contacts, chat, friend, peer, savedLocations) = fixture
        val network = TestChatNetwork()
        val local = TestLocation()
        val connection = ChatConnection(network, profile, contacts, chat, chat, savedLocations, local)
        val target = Incoming.Location(peer, 0.0, 0.0004, 5f, 200L)
        kotlinx.coroutines.coroutineScope {
            val job = launch { connection.run(NetworkSession(LOCAL_ACCOUNT_ID, contacts)) }
            withTimeout(5_000) { network.status.first { it == NetworkStatus.Running } }
            network.peers.value = mapOf(peer to PeerState.SECURED)
            local.fixes.emit(GeoFix(0.0, 0.0, 3f, 150L))
            assertNull(withTimeoutOrNull(250) { network.sentLocations.receive() })

            profile.setLocationSharingEnabled(true)
            val sent = withTimeout(5_000) { network.sentLocations.receive() }
            assertEquals(Outgoing.Location(0.0, 0.0, 3f, 150L), sent)
            local.fixes.emit(GeoFix(0.0002, 0.0, 3f, 155L))
            val movedFix = withTimeout(5_000) { network.sentLocations.receive() }
            assertEquals(Outgoing.Location(0.0002, 0.0, 3f, 155L), movedFix)
            profile.setLocationSharingEnabled(false)
            withTimeout(5_000) { network.locationSharing.first { !it } }
            local.fixes.emit(GeoFix(1.0, 0.0, 3f, 160L))
            assertNull(withTimeoutOrNull(250) { network.sentLocations.receive() })

            network.incoming.emit(target)
            val saved = withTimeout(5_000) {
                savedLocations.observeLastKnownLocation(friend.friendId).first { it != null }
            }
            assertEquals(200L, saved?.fix?.fixTime)
            savedLocations.saveIncoming(target.copy(lon = 2.0, fixTime = 199L), 1_000L)
            savedLocations.saveIncoming(target.copy(lat = Double.NaN, fixTime = 201L), 2_000L)
            savedLocations.saveIncoming(target.copy(from = PeerId("00".repeat(16)), fixTime = 202L), 3_000L)
            assertEquals(saved, savedLocations.observeLastKnownLocation(friend.friendId).first())

            local.fixes.emit(GeoFix(0.0, 0.0, 3f, 210L))
            val north = object : HeadingSource {
                override fun heading() = flowOf(Heading(0f, HeadingAccuracy.HIGH))
            }
            val finder = FriendFinder(profile, savedLocations, local, north)
            val bearings = Channel<Float>(Channel.CONFLATED)
            val observer = launch {
                finder.observe(friend.friendId).mapNotNull { it.direction?.bearingDeg }
                    .distinctUntilChanged().collect { bearings.send(it) }
            }
            assertEquals(90f, withTimeout(5_000) { bearings.receive() }, 0.001f)
            network.incoming.emit(target.copy(lat = 0.0004, lon = 0.0, fixTime = 220L))
            assertEquals(0f, withTimeout(5_000) { bearings.receive() }, 0.001f)
            observer.cancel()
            val latest = savedLocations.observeLastKnownLocation(friend.friendId).first()
            assertEquals(220L, latest?.fix?.fixTime)

            network.stop()
            withTimeout(5_000) { job.join() }
            val context = ApplicationProvider.getApplicationContext<Context>()
            val reopened = SynaDatabase.open(context, fixture.databaseName)
            try {
                val restored = reopened.friendLocationDao().observe(friend.friendId.toString()).first()
                assertEquals(latest?.fix?.fixTime, restored?.fixTimeMs)
                assertEquals(latest?.receivedAtMs, restored?.receivedAtMs)
            } finally {
                reopened.close()
            }
            val direction = withTimeout(5_000) { finder.observe(friend.friendId).first { it.direction?.arrowRotationDeg != null } }
            assertEquals(latest, direction.lastLocation)
            assertEquals(GeoFix(0.0, 0.0, 3f, 210L), direction.deviceFix)
            assertEquals(Heading(0f, HeadingAccuracy.HIGH), direction.heading)
            assertEquals(0f, checkNotNull(direction.direction?.arrowRotationDeg), 0.001f)
            assertNull(finder.observe(UUID.randomUUID()).first().lastLocation)

            profile.logout()
            assertNull(savedLocations.observeLastKnownLocation(friend.friendId).first())
            assertTrue(profile.login("test password".toCharArray()))
            assertEquals(latest, savedLocations.observeLastKnownLocation(friend.friendId).first())
            contacts.deleteFriend(friend.friendId)
            assertTrue(savedLocations.observeLastKnownLocations().first().isEmpty())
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
                assertNull(database.friendLocationDao().observe("friend").first())
            } finally {
                database.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
        Unit
    }

    @Test
    fun searchesOlderMessagesAndEscapesLikeWildcards() = withChat { fixture ->
        val (profile, _, chat, friend, _, _) = fixture
        chat.enqueueDirectMessage(friend.friendId, "north one")
        chat.enqueueDirectMessage(friend.friendId, "south")
        chat.enqueueDirectMessage(friend.friendId, "north two")
        chat.enqueueDirectMessage(friend.friendId, "100% done")

        val first = chat.searchMessages("north", offset = 0, pageSize = 1).first()
        assertEquals(1, first.totalChats)
        assertEquals(2, first.totalMessages)
        assertEquals(1, first.hits.size)
        assertTrue(first.hasMore)

        val second = chat.searchMessages("north", offset = 1, pageSize = 1).first()
        assertEquals(1, second.hits.size)
        assertTrue(second.hits.none { it.message.messageId in first.hits.map { hit -> hit.message.messageId } })
        assertEquals(
            listOf("north one", "north two"),
            (first.hits + second.hits).map { it.message.bodyText }.sorted(),
        )

        val literalPercent = chat.searchMessages("%", offset = 0, pageSize = 10).first()
        assertEquals(listOf("100% done"), literalPercent.hits.map { it.message.bodyText })
        assertEquals(1, literalPercent.totalMessages)

        assertTrue(chat.searchMessages("", offset = 0, pageSize = 10).first().hits.isEmpty())

        profile.logout()
        assertTrue(chat.searchMessages("north", offset = 0, pageSize = 10).first().hits.isEmpty())
    }

    @Test
    fun storesAttachmentChunksAndReassemblesTheFile() = withChat { fixture ->
        val (_, _, chat, friend, _, _) = fixture
        val bytes = jpegBytes(70_000)
        val message = chat.enqueueAttachment(friend.friendId, "photo.jpg", "image/jpeg", bytes)
        val attachment = checkNotNull(message.attachment)
        assertEquals(AttachmentStatus.PENDING, attachment.status)
        assertEquals(3, attachment.chunkCount)

        val pending = chat.pendingAttachmentChunks(friend.friendId)
        assertEquals(listOf(0, 1, 2), pending.map { it.index })
        assertArrayEquals(bytes, chat.attachmentBytes(attachment.id))

        pending.forEach { chat.acknowledgeAttachmentChunk(attachment.id, it.index, 1_000L) }
        val stored = chat.observeAttachments(friend.friendId).first().getValue(message.messageId).single()
        assertEquals(AttachmentStatus.SENT, stored.status)
        assertEquals(bytes.size.toLong(), stored.transferredBytes)

        chat.acknowledgeAttachmentReceipt(attachment.id, ok = true, reason = null, receivedAtMs = 1_100L)
        val delivered = chat.observeAttachments(friend.friendId).first().getValue(message.messageId).single()
        assertEquals(AttachmentStatus.DELIVERED, delivered.status)
    }

    @Test
    fun storesMultipleAttachmentsOnOneMessage() = withChat { fixture ->
        val (_, _, chat, friend, _, _) = fixture
        val first = jpegBytes(1_000)
        val second = jpegBytes(2_000)
        val message = chat.enqueueAttachments(
            friend.friendId,
            listOf(
                AttachmentUpload("first.jpg", "image/jpeg", first),
                AttachmentUpload("second.jpg", "image/jpeg", second),
            ),
        )
        assertEquals(2, message.attachments.size)
        assertEquals(listOf("first.jpg", "second.jpg"), message.attachments.map { it.fileName })

        val stored = chat.observeDirectMessages(friend.friendId).first().last()
        assertEquals(2, stored.attachments.size)
        assertEquals(2, chat.pendingAttachmentChunks(friend.friendId).map { it.attachmentId }.distinct().size)
        assertArrayEquals(first, chat.attachmentBytes(stored.attachments[0].id))
        assertArrayEquals(second, chat.attachmentBytes(stored.attachments[1].id))
    }

    @Test
    fun storesIncomingAttachmentChunksAndVerifiesTheHash() = withChat { fixture ->
        val (_, _, chat, friend, peer, _) = fixture
        val bytes = jpegBytes(70_000)
        val attachmentId = UUID.randomUUID()
        val messageId = UUID.randomUUID()
        val hash = AttachmentPolicy.sha256(bytes)
        val count = AttachmentPolicy.chunkCount(bytes.size.toLong())
        val chunks = (0 until count).map { index ->
            val start = index * AttachmentPolicy.CHUNK_BYTES
            val end = minOf(start + AttachmentPolicy.CHUNK_BYTES, bytes.size)
            AttachmentChunk(
                attachmentId, messageId, "photo.jpg", "image/jpeg", bytes.size.toLong(), hash,
                index, count, bytes.copyOfRange(start, end), 7_000L,
            )
        }

        val first = chat.saveIncomingAttachmentChunk(peer, chunks.first(), 8_000L)
        assertNotNull(first)
        assertTrue(first?.complete == false)
        val middle = chat.saveIncomingAttachmentChunk(peer, chunks[1], 8_000L)
        assertTrue(middle?.complete == false)
        val last = chat.saveIncomingAttachmentChunk(peer, chunks.last(), 8_000L)
        assertTrue(last?.complete == true)

        val stored = chat.observeDirectMessages(friend.friendId).first().last()
        assertEquals(messageId, stored.messageId)
        assertEquals(AttachmentStatus.RECEIVED, stored.attachment?.status)
        assertArrayEquals(bytes, chat.attachmentBytes(attachmentId))
    }

    @Test
    fun connectionSendsAttachmentChunksAndMarksTheFileSent() = withChat { fixture ->
        val (profile, contacts, chat, friend, peer, locations) = fixture
        val bytes = jpegBytes(70_000)
        val message = chat.enqueueAttachment(friend.friendId, "photo.jpg", "image/jpeg", bytes)
        val attachment = checkNotNull(message.attachment)
        val network = TestChatNetwork()
        val connection = ChatConnection(
            network, profile, contacts, chat, chat, locations, TestLocation(), retryDelayMs = 500,
        )
        kotlinx.coroutines.coroutineScope {
            val job = launch { connection.run(NetworkSession(LOCAL_ACCOUNT_ID, contacts)) }
            withTimeout(5_000) { network.status.first { it == NetworkStatus.Running } }
            network.peers.value = mapOf(peer to PeerState.SECURED)
            val seen = mutableSetOf<Int>()
            withTimeout(8_000) {
                while (seen.size < attachment.chunkCount) {
                    val chunk = network.sentAttachments.receive()
                    seen += chunk.index
                    network.deliveryReports.emit(DeliveryReport(peer, chunk.chunkId, delivered = true))
                }
            }
            assertEquals(setOf(0, 1, 2), seen)
            val stored = withTimeout(5_000) {
                chat.observeAttachments(friend.friendId).first { attachments ->
                    attachments[message.messageId]?.any { it.status == AttachmentStatus.SENT } == true
                }
            }.getValue(message.messageId).single()
            assertEquals(bytes.size.toLong(), stored.transferredBytes)

            network.incoming.emit(
                Incoming.AttachmentReceipt(
                    peer,
                    attachment.id.toString(),
                    message.messageId.toString(),
                    ok = true,
                ),
            )
            val delivered = withTimeout(5_000) {
                chat.observeAttachments(friend.friendId).first { attachments ->
                    attachments[message.messageId]?.any { it.status == AttachmentStatus.DELIVERED } == true
                }
            }.getValue(message.messageId).single()
            assertEquals(AttachmentStatus.DELIVERED, delivered.status)

            network.stop()
            withTimeout(5_000) { job.join() }
        }
    }

    @Test
    fun receivingAnAttachmentSendsAVerificationReceipt() = withChat { fixture ->
        val (profile, contacts, chat, friend, peer, locations) = fixture
        val bytes = jpegBytes(100)
        val attachmentId = UUID.randomUUID()
        val messageId = UUID.randomUUID()
        val hash = AttachmentPolicy.sha256(bytes)
        val network = TestChatNetwork()
        val connection = ChatConnection(
            network, profile, contacts, chat, chat, locations, TestLocation(), retryDelayMs = 500,
        )
        kotlinx.coroutines.coroutineScope {
            val job = launch { connection.run(NetworkSession(LOCAL_ACCOUNT_ID, contacts)) }
            withTimeout(5_000) { network.status.first { it == NetworkStatus.Running } }
            network.peers.value = mapOf(peer to PeerState.SECURED)
            network.incoming.emit(
                Incoming.Attachment(
                    peer, attachmentId.toString(), messageId.toString(), "photo.jpg", "image/jpeg",
                    bytes.size.toLong(), hash, 0, 1, bytes, 7_000L,
                ),
            )
            val receipt = withTimeout(5_000) { network.sentReceipts.receive() }
            assertEquals(attachmentId.toString(), receipt.attachmentId)
            assertEquals(messageId.toString(), receipt.messageId)
            assertTrue(receipt.ok)
            network.stop()
            withTimeout(5_000) { job.join() }
        }
    }

    @Test
    fun storesReplyReferencesAndRejectsUnknownTargets() = withChat { fixture ->
        val (profile, contacts, chat, friend, peer) = fixture
        val root = chat.enqueueDirectMessage(friend.friendId, "Root")
        val reply = chat.enqueueDirectMessage(friend.friendId, "Reply", root.messageId)
        assertEquals(root.messageId, reply.replyToMessageId)
        assertEquals(root.messageId, chat.observeDirectMessages(friend.friendId).first().last().replyToMessageId)

        val incomingId = UUID.randomUUID()
        chat.saveIncoming(
            Incoming.Chat(peer, incomingId.toString(), "Incoming reply", 15, root.messageId.toString()),
            16,
        )
        assertEquals(
            root.messageId,
            chat.observeDirectMessages(friend.friendId).first().first { it.messageId == incomingId }.replyToMessageId,
        )

        val unknownId = UUID.randomUUID()
        chat.saveIncoming(
            Incoming.Chat(peer, unknownId.toString(), "Unknown target", 17, UUID.randomUUID().toString()),
            18,
        )
        assertNull(
            chat.observeDirectMessages(friend.friendId).first().first { it.messageId == unknownId }.replyToMessageId,
        )

        profile.logout()
        assertTrue(profile.login("test password".toCharArray()))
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
            val scanned = contacts.addFromQr(remote.qrPayload("remote", "Bela"))
            contacts.setPairingState(remoteIdentity.peerId, PairingState.MUTUAL)
            val friend = scanned.copy(pairingState = PairingState.MUTUAL)
            block(ChatFixture(
                profile, contacts, RoomChatRepository(database, profile), friend, remoteIdentity.peerId,
                RoomLastKnownLocationRepository(database, profile), name,
            ))
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    private fun jpegBytes(size: Int): ByteArray = ByteArray(size) { index ->
        when (index) {
            0 -> 0xFF.toByte()
            1 -> 0xD8.toByte()
            2 -> 0xFF.toByte()
            else -> 0
        }
    }

    private data class ChatFixture(
        val profile: RoomProfileRepository,
        val contacts: RoomContactRepository,
        val chat: RoomChatRepository,
        val friend: Friend,
        val peer: PeerId,
        val locations: RoomLastKnownLocationRepository,
        val databaseName: String,
    )

    private class TestLocation : LocationSource {
        val fixes = MutableSharedFlow<GeoFix>(replay = 1)
        override fun updates(intervalMs: Long) = fixes
        override suspend fun lastKnown(): GeoFix? = fixes.replayCache.lastOrNull()
    }

    private class TestChatNetwork : SynaNetwork {
        override val status = MutableStateFlow<NetworkStatus>(NetworkStatus.Stopped)
        override val peers = MutableStateFlow<Map<PeerId, PeerState>>(emptyMap())
        override val incoming = MutableSharedFlow<Incoming>()
        override val deliveryReports = MutableSharedFlow<DeliveryReport>()
        override val pairingEvents = MutableSharedFlow<com.lgtm.core.network.api.PairingEvent>()
        override val locationSharing = MutableStateFlow(false)
        val sent = Channel<Outgoing.Chat>(Channel.UNLIMITED)
        val sentAttachments = Channel<Outgoing.Attachment>(Channel.UNLIMITED)
        val sentReceipts = Channel<Outgoing.AttachmentReceipt>(Channel.UNLIMITED)
        val sentLocations = Channel<Outgoing.Location>(Channel.UNLIMITED)

        override fun start(session: NetworkSession) { status.value = NetworkStatus.Running }
        override fun stop() { status.value = NetworkStatus.Stopped }

        override suspend fun send(to: PeerId, message: Outgoing): SendResult {
            if (peers.value[to] != PeerState.SECURED) return SendResult.NotConnected
            when (message) {
                is Outgoing.Chat -> sent.send(message)
                is Outgoing.Attachment -> sentAttachments.send(message)
                is Outgoing.AttachmentReceipt -> sentReceipts.send(message)
                is Outgoing.Location -> return SendResult.Error(IllegalStateException("Use broadcastLocation"))
            }
            return SendResult.Sent
        }

        override suspend fun broadcastLocation(location: Outgoing.Location): Map<PeerId, SendResult> {
            check(locationSharing.value)
            sentLocations.send(location)
            return emptyMap()
        }

        override fun setPairingActive(enabled: Boolean) = Unit

        override suspend fun requestPairing(to: PeerId, displayName: String): SendResult = SendResult.NotConnected
        override suspend fun acceptPairing(to: PeerId, nonce: String): SendResult = SendResult.NotConnected
        override suspend fun declinePairing(to: PeerId, nonce: String): SendResult = SendResult.NotConnected
        override suspend fun cancelPairing(to: PeerId): SendResult = SendResult.NotConnected

        override fun setLocationSharing(enabled: Boolean) { locationSharing.value = enabled }
    }
}
