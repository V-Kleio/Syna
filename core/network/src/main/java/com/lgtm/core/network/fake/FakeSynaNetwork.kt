package com.lgtm.core.network.fake

import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.DeliveryReport
import com.lgtm.core.network.api.Incoming
import com.lgtm.core.network.api.NetworkSession
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.PairingEvent
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.api.SendResult
import com.lgtm.core.network.api.SynaNetwork
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin

/**
 * A scripted SynaNetwork for M2's repository work and M3's screens and previews (plan step 3).
 *
 * After [start] (with any session; the fake ignores its TrustStore):
 * - each friend appears DISCOVERED -> CONNECTING -> SECURED, 1.5 s apart,
 * - says its greeting,
 * - then shares a location every 5 s, walking a small circle around its home point.
 *
 * [send] to a SECURED friend reports delivery after ~0.4 s and gets a canned reply after ~1.6 s.
 *
 * @param scope   where the script runs; cancel it (or call [stop]) to end everything.
 *                In Compose use rememberCoroutineScope(); in tests use TestScope.backgroundScope.
 * @param speed   2.0 = everything happens twice as fast.
 */
class FakeSynaNetwork(
    private val scope: CoroutineScope,
    val friends: List<FakeFriend> = FakeFriend.defaults(),
    private val speed: Double = 1.0,
    private val clock: () -> Long = { System.currentTimeMillis() },
) : SynaNetwork {

    init {
        require(friends.isNotEmpty()) { "FakeSynaNetwork needs at least one friend" }
        require(speed > 0.0) { "speed must be > 0" }
    }

    // ------------------------------------------------------------------ SynaNetwork

    private val _status = MutableStateFlow<NetworkStatus>(NetworkStatus.Stopped)
    override val status: StateFlow<NetworkStatus> = _status.asStateFlow()

    private val _peers = MutableStateFlow<Map<PeerId, PeerState>>(emptyMap())
    override val peers: StateFlow<Map<PeerId, PeerState>> = _peers.asStateFlow()

    private val _incoming = MutableSharedFlow<Incoming>(extraBufferCapacity = 64)
    override val incoming: SharedFlow<Incoming> = _incoming.asSharedFlow()

    private val _deliveryReports = MutableSharedFlow<DeliveryReport>(extraBufferCapacity = 64)
    override val deliveryReports: SharedFlow<DeliveryReport> = _deliveryReports.asSharedFlow()

    private val _pairingEvents = MutableSharedFlow<PairingEvent>(extraBufferCapacity = 16)
    override val pairingEvents: SharedFlow<PairingEvent> = _pairingEvents.asSharedFlow()

    // ------------------------------------------------------------------ fake-only state for previews

    private val _transcript = MutableStateFlow<List<FakeChatLine>>(emptyList())
    /** Every chat line in and out. Fake-only: real chat history comes from M2's repository. */
    val transcript: StateFlow<List<FakeChatLine>> = _transcript.asStateFlow()

    private val _lastLocations = MutableStateFlow<Map<PeerId, GeoFix>>(emptyMap())
    /** Newest shared location per friend. Fake-only: the real app keeps these in Room. */
    val lastLocations: StateFlow<Map<PeerId, GeoFix>> = _lastLocations.asStateFlow()

    private var script: Job? = null
    private var session: NetworkSession? = null
    private var replyIndex = 0

    fun nameOf(peer: PeerId): String = friendOf(peer)?.displayName ?: peer.hint

    override fun start(session: NetworkSession) {
        val current = this.session
        if (current != null) {
            check(current.accountId == session.accountId) {
                "Already running as account ${current.accountId}. Call stop() first."
            }
            return
        }
        this.session = session
        _status.value = NetworkStatus.Running
        script = scope.launch {
            friends.forEachIndexed { index, friend ->
                launch { runFriend(friend, firstSeenAfterMs = 1_500L * (index + 1)) }
            }
        }
    }

    override fun stop() {
        script?.cancel()
        script = null
        session = null
        _locationSharing.value = false
        _peers.value = emptyMap()
        _status.value = NetworkStatus.Stopped
    }

    override suspend fun send(to: PeerId, message: Outgoing): SendResult {
        if (_status.value != NetworkStatus.Running || _peers.value[to] != PeerState.SECURED) {
            return SendResult.NotConnected
        }
        when (message) {
            is Outgoing.Chat -> {
                appendLine(FakeChatLine(to, fromMe = true, message.messageId, message.text, message.sentAt, delivered = false))
                scope.launch {
                    pause(400)
                    markDelivered(message.messageId)
                    _deliveryReports.emit(DeliveryReport(to, message.messageId, delivered = true))
                    pause(1_200)
                    friendOf(to)?.let { receiveChat(it, nextReply()) }
                }
            }

            is Outgoing.Attachment -> {
                scope.launch {
                    pause(300)
                    _deliveryReports.emit(DeliveryReport(to, message.chunkId, delivered = true))
                }
            }

            is Outgoing.Location, is Outgoing.AttachmentReceipt -> Unit
        }
        return SendResult.Sent
    }

    override fun setPairingActive(enabled: Boolean) = Unit

    /** Last display name carried by an outgoing pairing request, for tests. */
    var lastRequestedName: String? = null
        private set

    override suspend fun requestPairing(to: PeerId, displayName: String): SendResult {
        lastRequestedName = displayName
        if (_status.value != NetworkStatus.Running) return SendResult.NotConnected
        return SendResult.Sent.also {
            scope.launch {
                pause(600)
                _pairingEvents.emit(PairingEvent.Accepted(to, "fake-pairing-nonce"))
            }
        }
    }

    override suspend fun acceptPairing(to: PeerId, nonce: String): SendResult = SendResult.Sent

    override suspend fun declinePairing(to: PeerId, nonce: String): SendResult = SendResult.Sent

    override suspend fun cancelPairing(to: PeerId): SendResult = SendResult.Sent

    override suspend fun broadcastLocation(location: Outgoing.Location): Map<PeerId, SendResult> =
        _peers.value.filterValues { it == PeerState.SECURED }.mapValues {
            if (_locationSharing.value) SendResult.Sent else SendResult.Error(IllegalStateException("Location sharing is off"))
        }

    private val _locationSharing = MutableStateFlow(false)
    override val locationSharing: StateFlow<Boolean> = _locationSharing.asStateFlow()

    override fun setLocationSharing(enabled: Boolean) {
        _locationSharing.value = enabled
    }

    // ------------------------------------------------------------------ helpers for previews and tests

    /**
     * Jump straight to an interesting state, synchronously: running, first friend SECURED with a
     * short conversation and a location, second friend LOST. Use in static @Preview functions.
     */
    fun seedDemo() {
        script?.cancel()
        script = null
        _status.value = NetworkStatus.Running
        val now = clock()
        val first = friends[0]
        val second = friends.getOrNull(1)

        _peers.value = buildMap {
            put(first.peerId, PeerState.SECURED)
            if (second != null) put(second.peerId, PeerState.LOST)
        }
        _transcript.value = listOf(
            FakeChatLine(first.peerId, false, newId(), first.greeting, now - 120_000, delivered = true),
            FakeChatLine(first.peerId, true, newId(), "Still on the ridge, 10 min behind you", now - 90_000, delivered = true),
            FakeChatLine(first.peerId, false, newId(), "OK, waiting at the junction", now - 60_000, delivered = true),
        )
        _lastLocations.value = buildMap {
            put(first.peerId, first.home.copy(fixTime = now - 20_000))
            if (second != null) put(second.peerId, second.home.copy(fixTime = now - 600_000))
        }
    }

    /** Force a friend into a state, or remove it with null. */
    fun simulatePeerState(peer: PeerId, state: PeerState?) {
        _peers.update { if (state == null) it - peer else it + (peer to state) }
    }

    /** Make a friend send you a message right now. */
    fun simulateIncomingChat(from: PeerId, text: String) {
        friendOf(from)?.let { receiveChat(it, text) }
    }

    // ------------------------------------------------------------------ script

    private suspend fun runFriend(friend: FakeFriend, firstSeenAfterMs: Long) {
        pause(firstSeenAfterMs)
        setPeer(friend, PeerState.DISCOVERED)
        pause(800)
        setPeer(friend, PeerState.CONNECTING)
        pause(700)
        setPeer(friend, PeerState.SECURED)
        pause(1_000)
        receiveChat(friend, friend.greeting)

        var step = 0
        while (true) {                       // ends when the script job is cancelled
            shareLocation(friend, step++)
            pause(5_000)
        }
    }

    private fun shareLocation(friend: FakeFriend, step: Int) {
        val angle = step / 4.0
        val fix = GeoFix(
            lat = friend.home.lat + 0.0004 * sin(angle),
            lon = friend.home.lon + 0.0004 * cos(angle),
            accuracyM = 6f + step % 5,
            fixTime = clock(),
        )
        _lastLocations.update { it + (friend.peerId to fix) }
        _incoming.tryEmit(Incoming.Location(friend.peerId, fix.lat, fix.lon, fix.accuracyM, fix.fixTime))
    }

    private fun receiveChat(friend: FakeFriend, text: String) {
        val message = Incoming.Chat(friend.peerId, newId(), text, clock())
        appendLine(FakeChatLine(friend.peerId, fromMe = false, message.messageId, text, message.sentAt, delivered = true))
        _incoming.tryEmit(message)
    }

    private fun setPeer(friend: FakeFriend, state: PeerState) {
        _peers.update { it + (friend.peerId to state) }
    }

    private fun appendLine(line: FakeChatLine) {
        _transcript.update { it + line }
    }

    private fun markDelivered(messageId: String) {
        _transcript.update { lines -> lines.map { if (it.messageId == messageId) it.copy(delivered = true) else it } }
    }

    private fun friendOf(peer: PeerId): FakeFriend? = friends.firstOrNull { it.peerId == peer }

    private fun nextReply(): String = REPLIES[replyIndex++ % REPLIES.size]

    private suspend fun pause(ms: Long) = delay((ms / speed).toLong())

    private fun newId(): String = UUID.randomUUID().toString()

    private companion object {
        val REPLIES = listOf(
            "On my way!",
            "I can see the signpost from here.",
            "Wait for me at the junction.",
            "Battery at 40%, saving power.",
            "Got it.",
        )
    }
}
