package com.lgtm.syna.ui.debug

import com.lgtm.core.data.model.DeliveryKey
import com.lgtm.core.data.model.DeliveryStatus
import com.lgtm.core.data.model.Friend
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.model.FriendDirection
import com.lgtm.core.data.model.FriendFinderState
import com.lgtm.core.data.model.FriendLastLocation
import com.lgtm.core.data.model.Message
import com.lgtm.core.data.model.MessageDelivery
import com.lgtm.core.data.model.MessageDirection
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.Heading
import com.lgtm.core.model.HeadingAccuracy
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.PeerState
import java.util.UUID

/**
 * Synthetic, debug-only UI fixtures.
 *
 * These are pure data: no database, no radio and no clock reads at object init.
 * Every timestamp is derived from [BASE_NOW_MS] so previews and screenshots are
 * stable. Callers that need relative ages pass their own `nowMs` to [finderFixtures].
 */
object DebugFixtures {

    /** Fixed reference clock for all fixture timestamps (2026-06-21T14:40:00Z). */
    const val BASE_NOW_MS = 1_782_000_000_000L

    private val MinaId = UUID.fromString("11111111-1111-4111-8111-111111111101")
    private val JoonId = UUID.fromString("11111111-1111-4111-8111-111111111102")
    private val RaviId = UUID.fromString("11111111-1111-4111-8111-111111111103")

    val minaPeerId = PeerId("8f2a11c0d4e5f60718293a4b5c6d7e8f")
    val joonPeerId = PeerId("4b7e90d1a2b3c4d5e6f708192a3b4c5d")
    val raviPeerId = PeerId("a1c355ef00112233445566778899aabb")
    val tessPeerId = PeerId("c0de77aa00112233445566778899aabb")
    val ariPeerId = PeerId("cafe41b200112233445566778899aabb")

    private fun contact(name: String, id: UUID, peerId: PeerId): FriendContact =
        FriendContact(
            friend = Friend(friendId = id, displayName = name, addedAtMs = 0L),
            activePeerId = peerId,
        )

    val contacts = listOf(
        contact("Mina", MinaId, minaPeerId),
        contact("Joon", JoonId, joonPeerId),
        contact("Ravi", RaviId, raviPeerId),
    )

    val mina: FriendContact get() = contacts[0]
    val joon: FriendContact get() = contacts[1]
    val ravi: FriendContact get() = contacts[2]

    private fun fixtureId(n: Int): UUID =
        UUID.fromString("00000000-0000-4000-8000-${n.toString().padStart(12, '0')}")

    private fun incoming(id: UUID, text: String, sentAtMs: Long): Message = Message(
        messageId = id,
        conversationId = MinaId,
        direction = MessageDirection.IN,
        bodyText = text,
        sentAtMs = sentAtMs,
        createdAtMs = sentAtMs,
        senderFriendId = MinaId,
        receivedAtMs = sentAtMs + 400L,
    )

    private fun outgoing(id: UUID, text: String, sentAtMs: Long): Message = Message(
        messageId = id,
        conversationId = MinaId,
        direction = MessageDirection.OUT,
        bodyText = text,
        sentAtMs = sentAtMs,
        createdAtMs = sentAtMs,
    )

    val incoming: Message = incoming(
        id = fixtureId(1),
        text = "Are you near the north gate?",
        sentAtMs = BASE_NOW_MS - 240_000L,
    )

    /** Short outgoing row, delivered in the fixture delivery map. */
    val outgoingShort: Message = outgoing(
        id = fixtureId(2),
        text = "Two minutes away.",
        sentAtMs = BASE_NOW_MS - 180_000L,
    )

    val outgoingPending: Message = outgoing(
        id = fixtureId(3),
        text = "Queued until the next hop comes back.",
        sentAtMs = BASE_NOW_MS - 60_000L,
    )

    val outgoingSent: Message = outgoing(
        id = fixtureId(4),
        text = "At the ridge line, signal is thin.",
        sentAtMs = BASE_NOW_MS - 120_000L,
    )

    /** Long outgoing body to exercise wrapping and the 82 % bubble width. */
    val outgoingLong: Message = outgoing(
        id = fixtureId(5),
        text = "Long message: the trail forks after the creek, so take the left " +
            "path where the old fence starts. I will wait by the north gate until " +
            "the radio picks you up again. If the mesh drops, keep walking toward " +
            "the water tower and ping me when the next node comes online.",
        sentAtMs = BASE_NOW_MS - 30_000L,
    )

    val messages: List<Message> = listOf(incoming, outgoingShort, outgoingLong)

    fun threadEmpty(): List<Message> = emptyList()

    fun threadShort(): List<Message> = listOf(incoming, outgoingShort)

    fun threadMixed(): List<Message> =
        listOf(incoming, outgoingPending, outgoingSent, outgoingShort, incoming, outgoingLong)

    fun threadLong(): List<Message> = (10 until 20).map(::threadMessage)

    private fun threadMessage(index: Int): Message {
        val inbound = index % 3 == 0
        val sentAtMs = BASE_NOW_MS - (30 - index) * 60_000L
        return if (inbound) {
            incoming(
                id = fixtureId(index),
                text = "Incoming fixture message $index.",
                sentAtMs = sentAtMs,
            )
        } else {
            outgoing(
                id = fixtureId(index),
                text = "Outgoing fixture message $index.",
                sentAtMs = sentAtMs,
            )
        }
    }

    /** Delivery states keyed by message id, matching how ChatScreen looks them up. */
    val deliveries: Map<UUID, MessageDelivery> = mapOf(
        outgoingPending.messageId to MessageDelivery(
            key = DeliveryKey(outgoingPending.messageId, MinaId),
            status = DeliveryStatus.PENDING,
        ),
        outgoingSent.messageId to MessageDelivery(
            key = DeliveryKey(outgoingSent.messageId, MinaId),
            status = DeliveryStatus.SENT,
            attemptCount = 1,
            lastAttemptAtMs = BASE_NOW_MS - 115_000L,
        ),
        outgoingShort.messageId to MessageDelivery(
            key = DeliveryKey(outgoingShort.messageId, MinaId),
            status = DeliveryStatus.DELIVERED,
            attemptCount = 1,
            lastAttemptAtMs = BASE_NOW_MS - 175_000L,
            deliveredAtMs = BASE_NOW_MS - 170_000L,
        ),
        outgoingLong.messageId to MessageDelivery(
            key = DeliveryKey(outgoingLong.messageId, MinaId),
            status = DeliveryStatus.DELIVERED,
            attemptCount = 1,
            lastAttemptAtMs = BASE_NOW_MS - 25_000L,
            deliveredAtMs = BASE_NOW_MS - 20_000L,
        ),
    )

    data class FinderFixture(
        val label: String,
        val state: FriendFinderState,
        val caption: String,
    )

    /** Finder states; [nowMs] keeps "fresh" and "stale" deterministic per call. */
    fun finderFixtures(nowMs: Long = BASE_NOW_MS): List<FinderFixture> {
        val ownFix = GeoFix(lat = 37.7749, lon = -122.4194, accuracyM = 5f, fixTime = nowMs - 4_000L)
        val friendFix = GeoFix(lat = 37.7753, lon = -122.4189, accuracyM = 6f, fixTime = nowMs - 4_000L)
        val coarseFix = GeoFix(lat = 37.7753, lon = -122.4189, accuracyM = 120f, fixTime = nowMs - 8_000L)
        val heading = Heading(azimuthDeg = 340f, accuracy = HeadingAccuracy.HIGH)
        val direction = FriendDirection(
            distanceM = 42.0,
            bearingDeg = 35f,
            arrowRotationDeg = 55f,
            combinedAccuracyM = 11.0,
        )

        return listOf(
            FinderFixture(
                label = "No fix",
                state = FriendFinderState(),
                caption = "finder = no fix",
            ),
            FinderFixture(
                label = "Coarse",
                state = FriendFinderState(
                    lastLocation = FriendLastLocation(
                        friendId = MinaId,
                        fix = coarseFix,
                        receivedAtMs = nowMs - 8_000L,
                    ),
                    direction = FriendDirection(
                        distanceM = 42.0,
                        bearingDeg = null,
                        arrowRotationDeg = null,
                        combinedAccuracyM = 126.0,
                        hasCoarseFix = true,
                    ),
                    deviceFix = coarseFix,
                    heading = heading,
                ),
                caption = "finder = coarse fix (hasCoarseFix = true)",
            ),
            FinderFixture(
                label = "Fresh",
                state = FriendFinderState(
                    lastLocation = FriendLastLocation(
                        friendId = MinaId,
                        fix = friendFix,
                        receivedAtMs = nowMs - 5_000L,
                    ),
                    direction = direction,
                    deviceFix = ownFix,
                    heading = heading,
                ),
                caption = "finder = fresh (5 s old)",
            ),
            FinderFixture(
                label = "Stale",
                state = FriendFinderState(
                    lastLocation = FriendLastLocation(
                        friendId = MinaId,
                        fix = friendFix,
                        receivedAtMs = nowMs - 120_000L,
                    ),
                    direction = direction,
                    deviceFix = ownFix,
                    heading = heading,
                ),
                caption = "finder = stale (2 min old)",
            ),
            FinderFixture(
                label = "Lost",
                state = FriendFinderState(
                    lastLocation = FriendLastLocation(
                        friendId = MinaId,
                        fix = friendFix,
                        receivedAtMs = nowMs - 900_000L,
                    ),
                    direction = null,
                    deviceFix = null,
                    heading = null,
                ),
                caption = "finder = lost (saved fix, 15 min old)",
            ),
        )
    }

    data class NetworkFixture(
        val label: String,
        val status: NetworkStatus,
        val caption: String,
    )

    val networkFixtures: List<NetworkFixture> = listOf(
        NetworkFixture("Running", NetworkStatus.Running, "network = Running"),
        NetworkFixture("Stopped", NetworkStatus.Stopped, "network = Stopped"),
        NetworkFixture("BluetoothOff", NetworkStatus.BluetoothOff, "network = BluetoothOff"),
        NetworkFixture(
            label = "MissingPermissions",
            status = NetworkStatus.MissingPermissions(listOf("BLUETOOTH_SCAN")),
            caption = "network = MissingPermissions(BLUETOOTH_SCAN)",
        ),
        NetworkFixture(
            label = "Failed",
            status = NetworkStatus.Failed("radio busy"),
            caption = "network = Failed(radio busy)",
        ),
    )

    /** Peer routing states used by the chat rows and map pins. */
    val peerStates: Map<PeerId, PeerState> = mapOf(
        minaPeerId to PeerState.SECURED,
        joonPeerId to PeerState.DISCOVERED,
        raviPeerId to PeerState.LOST,
        tessPeerId to PeerState.NOT_MUTUAL,
        ariPeerId to PeerState.CONNECTING,
    )

    data class PinFixture(
        val name: String,
        val state: PeerState,
        val distanceMeters: Double,
        val lostAgo: String? = null,
    )

    val pinFixtures: List<PinFixture> = listOf(
        PinFixture("Mina", PeerState.SECURED, 42.0),
        PinFixture("Joon", PeerState.DISCOVERED, 120.0),
        PinFixture("Ravi", PeerState.LOST, 680.0, lostAgo = "2h ago"),
        PinFixture("Tess", PeerState.NOT_MUTUAL, 540.0, lostAgo = "1d ago"),
        PinFixture("Ari", PeerState.CONNECTING, 88.0),
    )
}
