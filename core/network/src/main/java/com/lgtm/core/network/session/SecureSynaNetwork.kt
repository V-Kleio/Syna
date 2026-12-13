package com.lgtm.core.network.session

import com.lgtm.core.model.PeerId
import com.lgtm.core.network.InternalSynaApi
import com.lgtm.core.network.api.DeliveryReport
import com.lgtm.core.network.api.Incoming
import com.lgtm.core.network.api.NetworkSession
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.PairingEvent
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.api.SendResult
import com.lgtm.core.network.api.SynaNetwork
import com.lgtm.core.network.crypto.IdentityKeyStore
import com.lgtm.core.network.crypto.IdentitySigner
import com.lgtm.core.network.crypto.StoreSigner
import com.lgtm.core.network.crypto.peerIdFor
import com.lgtm.core.network.protocol.Frame
import com.lgtm.core.network.protocol.FrameType
import com.lgtm.core.network.protocol.HandshakeFailure
import com.lgtm.core.network.protocol.HandshakeStep
import com.lgtm.core.network.protocol.InitiatorHandshake
import com.lgtm.core.network.protocol.ResponderHandshake
import com.lgtm.core.network.protocol.SecureChannel.Opened
import com.lgtm.core.network.protocol.SecureSession
import com.lgtm.core.network.protocol.WireCodec
import com.lgtm.core.network.protocol.WireMessage
import com.lgtm.core.network.protocol.toIncoming
import com.lgtm.core.network.protocol.toWire
import com.lgtm.core.network.transport.Transport
import com.lgtm.core.network.transport.TransportEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.security.SecureRandom

/**
 * The real [SynaNetwork] (plan step 7): the protocol from `protocol/` driven over any [Transport].
 * Pure Kotlin, so it is tested over LoopbackTransport; on phones it runs over NearbyTransport.
 *
 * Connection lifecycle (plan 7):
 * - Advertise as my friend hint (first 8 hex chars of my PeerId). Dial only endpoints whose name
 *   matches a friend's hint ([com.lgtm.core.network.api.TrustStore.friends]).
 * - Tie-break: the lower hint dials at once; the higher one waits [FALLBACK_DIAL_MS], then dials too.
 * - The side that dialled sends HS1. If both did ("glare"), the lower hint stays initiator.
 * - Handshake timeout [HANDSHAKE_TIMEOUT_MS]; at most 3 failed handshakes per endpoint per minute.
 * - They rejected us as not trusted: NOT_MUTUAL, no redial until my friend list changes
 *   (or they dial me once they have scanned my QR). A deleted friend's session is closed (T9).
 *
 * Staying alive (plan 7.4): every SECURED link sends a ping each [PING_INTERVAL_MS]. A link that
 * delivered no authenticated frame for [SILENCE_TIMEOUT_MS] is closed (LOST): Nearby can take a long
 * time to notice a phone that walked away. Only frames that pass the GCM check count, so nobody
 * can keep a dead session looking alive. Reconnects back off per friend ([Backoff]).
 *
 * Messages (plan 9): chats and locations travel as sealed DATA frames. A received chat is emitted
 * on [incoming] and ACKed, even if M2 has seen its messageId before, so the sender stops retrying.
 * An ACK gives a [DeliveryReport] with delivered = true; none within [ACK_TIMEOUT_MS] gives false.
 * Collect [incoming] before [start]: a chat that arrives while nobody collects is not ACKed, so
 * the sender keeps it in its outbox instead of believing it was delivered.
 *
 * Threading: every state change runs one at a time in a single command loop (an "actor"), so the
 * maps below need no locks. Callbacks and timers only post commands to it.
 */
@OptIn(InternalSynaApi::class)
internal class SecureSynaNetwork(
    private val transport: Transport,
    private val keys: IdentityKeyStore,
    private val scope: CoroutineScope,
    /** Runtime permissions still missing; checked on every start (plan 8.3). */
    private val missingPermissions: () -> List<String> = { emptyList() },
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
    private val wallClock: () -> Long = { System.currentTimeMillis() },
    private val log: (String) -> Unit = {},
    private val random: SecureRandom = SecureRandom(),
    private val bluetoothIsOff: () -> Boolean = { false },
) : SynaNetwork {

    private val _status = MutableStateFlow<NetworkStatus>(NetworkStatus.Stopped)
    override val status: StateFlow<NetworkStatus> = _status.asStateFlow()

    private val _peers = MutableStateFlow<Map<PeerId, PeerState>>(emptyMap())
    override val peers: StateFlow<Map<PeerId, PeerState>> = _peers.asStateFlow()

    private val _incoming = MutableSharedFlow<Incoming>(extraBufferCapacity = 256)
    override val incoming: SharedFlow<Incoming> = _incoming.asSharedFlow()

    private val _deliveryReports = MutableSharedFlow<DeliveryReport>(extraBufferCapacity = 256)
    override val deliveryReports: SharedFlow<DeliveryReport> = _deliveryReports.asSharedFlow()

    private val _pairingEvents = MutableSharedFlow<PairingEvent>(extraBufferCapacity = 64)
    override val pairingEvents: SharedFlow<PairingEvent> = _pairingEvents.asSharedFlow()

    private val _locationSharing = MutableStateFlow(false)
    override val locationSharing: StateFlow<Boolean> = _locationSharing.asStateFlow()

    // ------------------------------------------------------------------ command loop

    /**
     * [run] null: always runs. Otherwise dropped unless that run is still the current one, and then
     * [onDrop] tells a waiting caller.
     */
    private class Command(val run: Run?, val onDrop: () -> Unit, val block: suspend () -> Unit)

    private val commands = Channel<Command>(Channel.UNLIMITED)

    private val lock = Any()

    @Volatile
    private var current: Run? = null

    init {
        scope.launch {
            for (command in commands) {
                val run = command.run
                if (run != null && run !== current) {
                    command.onDrop()
                    continue
                }
                try {
                    command.block()
                    if (run != null && run === current) run.publishPeers()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    log("internal error: ${e.javaClass.simpleName}")   // never the message: it may hold data
                    command.onDrop()
                }
            }
        }
    }

    private fun post(run: Run?, onDrop: () -> Unit = {}, block: suspend () -> Unit) {
        commands.trySend(Command(run, onDrop, block))
    }

    /** Run [block] in the loop and wait for its answer; [whenStopped] if the session ends first. */
    private suspend fun <T> ask(whenStopped: T, block: suspend Run.() -> T): T {
        val run = current ?: return whenStopped
        val answer = CompletableDeferred<T>()
        post(run, onDrop = { answer.complete(whenStopped) }) { answer.complete(run.block()) }
        return answer.await()
    }

    // ------------------------------------------------------------------ public API

    @Volatile
    private var pairingActive = false

    override fun setPairingActive(enabled: Boolean) {
        pairingActive = enabled
    }

    override fun start(session: NetworkSession) {
        val run = synchronized(lock) {
            current?.let {
                if (it.session.accountId == session.accountId) return
                throw IllegalStateException("Already running as account ${it.session.accountId}. Call stop() first.")
            }
            Run(session).also { current = it }
        }
        post(run) { run.begin() }
    }

    override fun stop() {
        _locationSharing.value = false
        val run = synchronized(lock) { current.also { current = null } } ?: return
        post(null) { run.end() }
    }

    override fun setLocationSharing(enabled: Boolean) {
        _locationSharing.value = enabled
    }

    override suspend fun send(to: PeerId, message: Outgoing): SendResult =
        ask(SendResult.NotConnected) { send(to, message) }

    override suspend fun broadcastLocation(location: Outgoing.Location): Map<PeerId, SendResult> =
        ask(emptyMap()) { broadcast(location) }

    override suspend fun refreshTrust() {
        val run = current ?: return
        post(run) { run.refreshTrust() }
    }

    override suspend fun requestPairing(to: PeerId, displayName: String): SendResult =
        ask(SendResult.NotConnected) { beginPairing(to, displayName) }

    override suspend fun acceptPairing(to: PeerId, nonce: String): SendResult =
        ask(SendResult.NotConnected) { answerPairing(to, nonce, accept = true) }

    override suspend fun declinePairing(to: PeerId, nonce: String): SendResult =
        ask(SendResult.NotConnected) { answerPairing(to, nonce, accept = false) }

    override suspend fun cancelPairing(to: PeerId): SendResult =
        ask(SendResult.NotConnected) { cancelPairingRequest(to) }

    // ------------------------------------------------------------------ one logged-in session

    /** One outstanding request/accept nonce, with the wall-clock expiry. */
    private data class PairingPending(
        val nonce: String,
        val expiresAt: Long,
        val displayName: String? = null,
    )

    /** One radio link to one endpoint, and the handshake or session on it. */
    private class Link(val endpointId: String, var hint: String, var visible: Boolean) {
        var connected = false
        var dialling = false
        var initiator: InitiatorHandshake? = null
        var responder: ResponderHandshake? = null
        var session: SecureSession? = null

        /** True while this link is an unknown endpoint admitted only for a pairing request. */
        var pairing = false

        /** The fallback-dial timer, or the handshake timeout once connected. */
        var timer: Job? = null

        /** Once secured: pings and the silence check. */
        var keepAlive: Job? = null

        /** Clock time of the last authenticated frame from them. */
        var lastHeard = 0L

        /** Newest location fixTime received on this session; older fixes are dropped (plan 9.2). */
        var newestFix = Long.MIN_VALUE

        val handshaking get() = initiator != null || responder != null
        val securedPeer get() = session?.peer?.peerId

        fun close() {
            timer?.cancel()
            timer = null
            keepAlive?.cancel()
            keepAlive = null
            initiator = null
            responder = null
            session?.channel?.close()
            session = null
        }
    }

    /** Everything that belongs to one start()..stop(). A new start() gets a fresh Run. */
    private inner class Run(val session: NetworkSession) {
        private val job = SupervisorJob(scope.coroutineContext[Job])
        private lateinit var me: IdentitySigner
        private lateinit var myHint: String

        private val links = mutableMapOf<String, Link>()
        private var friends: Set<PeerId> = emptySet()
        private val notMutual = mutableSetOf<PeerId>()
        private val lost = mutableSetOf<PeerId>()
        private val failures = FailureWindow(clock)
        private val backoff = Backoff()
        private val incomingPairing = mutableMapOf<PeerId, PairingPending>()
        private val outgoingPairing = mutableMapOf<PeerId, PairingPending>()
        private val pendingPairing = mutableMapOf<PeerId, PairingPending>()
        private val pairingAttempts = mutableMapOf<PeerId, MutableList<Long>>()

        /** Chats sent and not ACKed yet, keyed by (friend, messageId), with their timeout. */
        private val awaitingAck = mutableMapOf<Pair<PeerId, String>, Job>()

        suspend fun begin() {
            val missing = missingPermissions()
            if (missing.isNotEmpty()) {
                _status.value = NetworkStatus.MissingPermissions(missing)   // M3 asks; then stop() + start()
                return
            }
            if (bluetoothIsOff()) {
                _status.value = NetworkStatus.BluetoothOff
                return
            }
            val publicKey = keys.publicKey(session.accountId)
            if (publicKey == null) {
                _status.value = NetworkStatus.Failed("No identity key for this account")
                return
            }
            me = StoreSigner(keys, session.accountId)
            myHint = peerIdFor(publicKey).hint

            // Subscribe before the transport starts, so no event is missed.
            scope.launch(job, start = CoroutineStart.UNDISPATCHED) {
                transport.events.collect { event -> post(this@Run) { onTransport(event) } }
            }
            scope.launch(job, start = CoroutineStart.UNDISPATCHED) {
                session.trustStore.friends
                    .catch { log("friend list failed: ${it.javaClass.simpleName}") }
                    .collect { ids -> post(this@Run) { onFriends(ids) } }
            }
            val started = transport.start(myHint)
            _status.value = when {
                started.isSuccess -> NetworkStatus.Running
                bluetoothIsOff() -> NetworkStatus.BluetoothOff
                else -> NetworkStatus.Failed(started.exceptionOrNull()?.message ?: "transport did not start")
            }
        }

        fun end() {
            job.cancel()
            links.values.forEach { it.close() }   // zeroes every session key (plan 6.5)
            links.clear()
            transport.stop()
            _peers.value = emptyMap()
            _status.value = NetworkStatus.Stopped
        }

        // -------------------------------------------------------------- events

        private suspend fun onTransport(event: TransportEvent) {
            when (event) {
                is TransportEvent.EndpointFound -> {
                    val link = links.getOrPut(event.endpointId) { Link(event.endpointId, event.name, visible = true) }
                    link.hint = event.name
                    link.visible = true
                    considerDialling(link)
                }
                is TransportEvent.EndpointLost -> {
                    val link = links[event.endpointId] ?: return
                    link.visible = false
                    if (!link.connected) forget(link)          // still connected: alive until Disconnected
                }
                is TransportEvent.Connected -> onConnected(event)
                is TransportEvent.ConnectionFailed -> {
                    val link = links[event.endpointId] ?: return
                    // Nearby reports a refused request twice (connect() result and this event); dial() handled it.
                    if (!link.dialling) return
                    link.dialling = false
                    backoff.failed(link.hint)
                    considerDialling(link)
                }
                is TransportEvent.Disconnected -> links[event.endpointId]?.let { onDisconnected(it) }
                is TransportEvent.BytesReceived -> links[event.endpointId]?.let { onBytes(it, event.bytes) }
                is TransportEvent.Started, TransportEvent.Stopped, is TransportEvent.Error -> Unit
            }
        }

        suspend fun refreshTrust() {
            onFriends(session.trustStore.friends.first())
        }

        private suspend fun onFriends(ids: Set<PeerId>) {
            friends = ids
            notMutual.clear()                                   // plan 7.3: retry after the list changes
            lost.retainAll(ids)
            for (link in links.values.toList()) {
                val peer = link.securedPeer
                if (peer != null && peer !in ids) {
                    log("closing session with deleted friend ${peer.hint}")
                    transport.disconnect(link.endpointId)       // T9
                } else {
                    if (peer != null && peer in ids) link.pairing = false
                    considerDialling(link)
                }
            }
        }

        private suspend fun onConnected(event: TransportEvent.Connected) {
            // An incoming call can come from an endpoint discovery has not reported (yet).
            val link = links.getOrPut(event.endpointId) { Link(event.endpointId, event.name, visible = false) }
            link.hint = event.name
            link.connected = true
            link.dialling = false
            link.timer?.cancel()

            if (failures.waitMs(link.endpointId) > 0) {
                log("${link.hint}: too many failed handshakes, hanging up")
                transport.disconnect(link.endpointId)
                return
            }
            link.timer = scope.launch(job) {
                delay(HANDSHAKE_TIMEOUT_MS)
                post(this@Run) {
                    if (links[link.endpointId] === link && link.connected && link.session == null) fail(link, "TIMEOUT")
                }
            }
            if (event.outgoing) {
                val handshake = InitiatorHandshake(me, session.trustStore, random = random)
                link.initiator = handshake
                send(link, handshake.start())
            } else {
                link.responder = ResponderHandshake(me, session.trustStore, random, allowUnknown = pairingActive)
            }
        }

        private suspend fun onDisconnected(link: Link) {
            if (!link.connected) return
            val peer = link.securedPeer
            if (link.handshaking) failures.record(link.endpointId)   // ended before it was secured
            backoff.failed(link.hint)                               // a drop or a failure: wait before redialling
            link.close()
            link.connected = false
            link.dialling = false
            // LOST only for a current friend: a deleted friend's hang-up must not bring them back.
            if (peer != null && peer in friends && links.values.none { it !== link && it.securedPeer == peer }) lost += peer
            if (link.visible) considerDialling(link) else forget(link)
        }

        private suspend fun onBytes(link: Link, bytes: ByteArray) {
            if (!link.connected) return
            link.session?.let {
                onSecureFrame(link, it, bytes)
                return
            }

            if (link.initiator != null && frameType(bytes) == FrameType.HS1) {
                // Glare: both sides dialled and both sent HS1. The lower hint stays initiator.
                if (myHint < link.hint) return
                link.initiator = null
                link.responder = ResponderHandshake(me, session.trustStore, random)
            }
            val step = link.initiator?.onFrame(bytes) ?: link.responder?.onFrame(bytes) ?: return
            when (step) {
                is HandshakeStep.Send -> send(link, step.bytes)
                is HandshakeStep.Secured -> {
                    step.bytes?.let { send(link, it) }
                    secured(link, step.session)
                }
                is HandshakeStep.Failed -> {
                    if (step.reason == HandshakeFailure.REJECTED_NOT_TRUSTED) notMutual += friendsMatching(link)
                    val reject = step.bytes
                    if (reject == null) {
                        fail(link, step.reason.name)
                    } else {
                        // Tell them why, then let them hang up, so the REJECT is not cut off.
                        send(link, reject)
                        rejected(link, step.reason.name)
                    }
                }
                HandshakeStep.Ignored -> Unit
            }
        }

        // -------------------------------------------------------------- messages

        suspend fun send(to: PeerId, message: Outgoing): SendResult {
            val link = links.values.firstOrNull { it.securedPeer == to && !it.pairing }
                ?: return SendResult.NotConnected
            val result = sendSecure(link, message.toWire())
            if (result == SendResult.Sent) {
                when (message) {
                    is Outgoing.Chat -> expectAck(to, message.messageId)
                    is Outgoing.Attachment -> expectAck(to, message.chunkId)
                    is Outgoing.Location, is Outgoing.AttachmentReceipt -> Unit
                }
            }
            return result
        }

        suspend fun broadcast(location: Outgoing.Location): Map<PeerId, SendResult> {
            val wire = location.toWire()
            val sharing = _locationSharing.value              // consent, checked a second time (NFR-08)
            val results = mutableMapOf<PeerId, SendResult>()
            for (link in links.values.toList()) {
                val peer = link.securedPeer ?: continue
                if (link.pairing) continue
                results[peer] = if (sharing) sendSecure(link, wire) else SendResult.Error(SHARING_OFF)
            }
            return results
        }

        suspend fun beginPairing(to: PeerId, displayName: String): SendResult {
            val existing = pendingPairing[to]
            val pending = existing ?: PairingPending(
                nonce = newNonce(),
                expiresAt = wallClock() + PAIRING_TTL_MS,
                displayName = displayName.take(64),
            ).also { pendingPairing[to] = it }
            val link = links.values.firstOrNull { it.securedPeer == to && it.session != null }
                ?: return SendResult.NotConnected.also {
                    log("pairing request for ${to.hint} queued until the link is secured")
                }
            return sendPairRequest(link, to, pending)
        }

        private suspend fun sendPairRequest(link: Link, to: PeerId, pending: PairingPending): SendResult {
            if (pending.expiresAt < wallClock()) {
                pendingPairing.remove(to)
                return SendResult.Error(IllegalStateException("Pairing request expired"))
            }
            val result = sendSecure(
                link,
                WireMessage.PairRequest(pending.displayName ?: "Syna", pending.nonce, pending.expiresAt),
            )
            if (result is SendResult.Sent) {
                log("pairing request sent to ${to.hint}")
                outgoingPairing[to] = pending
            }
            return result
        }

        suspend fun cancelPairingRequest(to: PeerId): SendResult {
            val pending = pendingPairing.remove(to) ?: outgoingPairing[to] ?: return SendResult.NotConnected
            outgoingPairing.remove(to)
            log("pairing request to ${to.hint} cancelled")
            val link = links.values.firstOrNull { it.securedPeer == to && it.session != null }
                ?: return SendResult.Sent
            return sendSecure(link, WireMessage.PairCancel(pending.nonce))
        }

        suspend fun answerPairing(to: PeerId, nonce: String, accept: Boolean): SendResult {
            val pending = incomingPairing[to]
                ?: return SendResult.Error(IllegalStateException("No pairing request from ${to.hint}"))
            if (pending.nonce != nonce) {
                return SendResult.Error(IllegalStateException("Pairing nonce does not match"))
            }
            val link = links.values.firstOrNull { it.securedPeer == to } ?: return SendResult.NotConnected
            val result = sendSecure(
                link,
                if (accept) WireMessage.PairAccept(nonce) else WireMessage.PairDecline(nonce),
            )
            if (result == SendResult.Sent) incomingPairing.remove(to)
            return result
        }

        private fun newNonce(): String =
            ByteArray(16).also(random::nextBytes)
                .joinToString("") { it.toInt().and(0xff).toString(16).padStart(2, '0') }

        /** Unknown endpoints may try only a few requests per minute. */
        private fun allowPairingAttempt(peer: PeerId): Boolean {
            val now = clock()
            val recent = pairingAttempts.getOrPut(peer) { mutableListOf() }
            recent.removeAll { now - it > PAIRING_RATE_WINDOW_MS }
            if (recent.size >= PAIRING_RATE_MAX) return false
            recent += now
            return true
        }

        private suspend fun sendSecure(link: Link, message: WireMessage): SendResult {
            val channel = link.session?.channel ?: return SendResult.NotConnected
            val frame = try {
                channel.seal(WireCodec.encode(message))
            } catch (e: IllegalArgumentException) {
                return SendResult.Error(e)                     // breaks the wire rules, e.g. a blank id
            } catch (e: IllegalStateException) {
                return SendResult.Error(e)                     // channel closed or worn out
            }
            return transport.send(link.endpointId, frame).fold({ SendResult.Sent }, { SendResult.Error(it) })
        }

        private fun expectAck(to: PeerId, messageId: String) {
            val key = to to messageId
            awaitingAck.remove(key)?.cancel()                  // a resend restarts the clock
            awaitingAck[key] = scope.launch(job) {
                delay(ACK_TIMEOUT_MS)
                post(this@Run) {
                    if (awaitingAck.remove(key) != null) _deliveryReports.emit(DeliveryReport(to, messageId, delivered = false))
                }
            }
        }

        private suspend fun onSecureFrame(link: Link, secure: SecureSession, bytes: ByteArray) {
            when (val opened = secure.channel.open(bytes)) {
                is Opened.Ok -> {
                    link.lastHeard = clock()
                    onMessage(link, secure, opened.plaintext)
                }
                is Opened.Dropped -> log("dropped a frame from ${link.hint}: ${opened.reason}")
                Opened.Closed -> {
                    log("too many bad frames from ${link.hint}, closing the session")
                    transport.disconnect(link.endpointId)
                }
            }
        }

        private suspend fun onMessage(link: Link, secure: SecureSession, plaintext: ByteArray) {
            val from = secure.peer.peerId
            val decoded = WireCodec.decode(plaintext)
            if (decoded !is WireCodec.Decoded.Ok) {
                if (decoded is WireCodec.Decoded.Malformed) log("malformed message from ${link.hint}")
                return                                         // UnknownKind: a newer app; ignore (plan 6.4)
            }
            when (val message = decoded.message) {
                is WireMessage.PairRequest -> {
                    // An existing friend may re-pair after one side removed the local contact.
                    if (!allowPairingAttempt(from)) {
                        log("rate-limited pairing request from ${link.hint}")
                        transport.disconnect(link.endpointId)
                        return
                    }
                    if (message.expiresAt < wallClock()) return
                    link.pairing = true
                    val pending = PairingPending(message.nonce, message.expiresAt, message.displayName)
                    incomingPairing[from] = pending
                    log("pairing request received from ${link.hint}")
                    _pairingEvents.emit(
                        PairingEvent.Request(
                            from = from,
                            displayName = message.displayName,
                            nonce = message.nonce,
                            publicKey = secure.peer.publicKey,
                        ),
                    )
                }
                is WireMessage.PairAccept -> {
                    val pending = outgoingPairing.remove(from) ?: return
                    if (pending.nonce != message.nonce) return
                    pendingPairing.remove(from)
                    log("pairing accepted by ${link.hint}")
                    _pairingEvents.emit(PairingEvent.Accepted(from, message.nonce))
                }
                is WireMessage.PairDecline -> {
                    val pending = outgoingPairing.remove(from) ?: return
                    if (pending.nonce != message.nonce) return
                    pendingPairing.remove(from)
                    log("pairing declined by ${link.hint}")
                    _pairingEvents.emit(PairingEvent.Declined(from, message.nonce))
                }
                is WireMessage.PairCancel -> {
                    val pending = incomingPairing.remove(from) ?: return
                    if (pending.nonce != message.nonce) return
                    log("pairing cancelled by ${link.hint}")
                    _pairingEvents.emit(PairingEvent.Cancelled(from, message.nonce))
                }
                is WireMessage.Chat -> {
                    if (link.pairing || from !in friends) return
                    if (_incoming.subscriptionCount.value == 0) {
                        log("nobody collects incoming; chat from ${link.hint} not ACKed")
                        return
                    }
                    message.toIncoming(from)?.let { _incoming.emit(it) }
                    sendSecure(link, WireMessage.Ack(message.id))
                }
                is WireMessage.Location -> {
                    if (link.pairing || from !in friends) return
                    // Keep the newest fix only. Per session, so a sender whose clock jumped back
                    // is believed again after a reconnect.
                    if (message.fixTime <= link.newestFix) return
                    link.newestFix = message.fixTime
                    message.toIncoming(from)?.let { _incoming.emit(it) }
                }
                is WireMessage.Attachment -> {
                    if (link.pairing || from !in friends) return
                    if (_incoming.subscriptionCount.value == 0) {
                        log("nobody collects incoming; attachment from ${link.hint} not ACKed")
                        return
                    }
                    message.toIncoming(from)?.let { _incoming.emit(it) }
                    sendSecure(link, WireMessage.Ack(message.chunkId))
                }
                is WireMessage.AttachmentReceipt -> {
                    if (link.pairing || from !in friends) return
                    message.toIncoming(from)?.let { _incoming.emit(it) }
                }
                is WireMessage.Ack -> awaitingAck.remove(from to message.id)?.let {
                    it.cancel()
                    _deliveryReports.emit(DeliveryReport(from, message.id, delivered = true))
                }
                WireMessage.Ping -> Unit                       // already counted in lastHeard
            }
        }

        // -------------------------------------------------------------- decisions

        private suspend fun considerDialling(link: Link, fallbackElapsed: Boolean = false) {
            if (link.connected || link.dialling || !link.visible) return
            if (friendsMatching(link).none { it !in notMutual }) return
            val wait = failures.waitMs(link.endpointId)
            val pause = backoff.delayMs(link.hint)
            when {
                wait > 0 -> later(link, wait)
                fallbackElapsed -> dial(link)
                myHint < link.hint -> if (pause == 0L) dial(link) else later(link, pause)
                else -> later(link, maxOf(FALLBACK_DIAL_MS, pause))
            }
        }

        private suspend fun dial(link: Link) {
            link.timer?.cancel()
            link.dialling = true
            if (transport.connect(link.endpointId).isFailure) {
                link.dialling = false
                backoff.failed(link.hint)
                later(link, backoff.delayMs(link.hint))
            }
        }

        /** Look at this link again after [ms], with the tie-break wait over. Keeps an existing timer. */
        private fun later(link: Link, ms: Long) {
            if (link.timer?.isActive == true) return
            link.timer = scope.launch(job) {
                delay(ms)
                post(this@Run) {
                    if (links[link.endpointId] !== link) return@post
                    link.timer = null
                    considerDialling(link, fallbackElapsed = true)
                }
            }
        }

        private suspend fun secured(link: Link, secure: SecureSession) {
            link.timer?.cancel()
            link.initiator = null
            link.responder = null
            link.session = secure
            val peer = secure.peer.peerId
            notMutual -= peer
            lost -= peer
            backoff.succeeded(link.hint)
            link.pairing = !session.trustStore.isMutual(peer)
            link.lastHeard = clock()
            pendingPairing[peer]?.let { pending -> sendPairRequest(link, peer, pending) }
            link.keepAlive = scope.launch(job) {
                while (true) {
                    delay(PING_INTERVAL_MS)
                    post(this@Run) { checkAlive(link) }
                }
            }
            log("secured with ${peer.hint}")
            // One session per friend: a newer link replaces an older one (they restarted, new endpoint ID).
            links.values.filter { it !== link && it.securedPeer == peer }.forEach { transport.disconnect(it.endpointId) }
        }

        /** Every [PING_INTERVAL_MS] on a secured link: close it if silent too long, else ping. */
        private suspend fun checkAlive(link: Link) {
            if (links[link.endpointId] !== link || link.session == null) return
            if (clock() - link.lastHeard >= SILENCE_TIMEOUT_MS) {
                log("nothing from ${link.hint} for ${SILENCE_TIMEOUT_MS / 1000} s, closing")
                transport.disconnect(link.endpointId)
                return
            }
            sendSecure(link, WireMessage.Ping)
        }

        private fun fail(link: Link, reason: String) {
            log("handshake with ${link.hint} failed: $reason")
            failures.record(link.endpointId)
            link.initiator = null
            link.responder = null
            transport.disconnect(link.endpointId)
        }

        /** We sent a REJECT: stop the handshake now, hang up ourselves only if they do not. */
        private fun rejected(link: Link, reason: String) {
            log("rejected ${link.hint}: $reason")
            failures.record(link.endpointId)
            link.initiator = null
            link.responder = null
            link.timer?.cancel()
            link.timer = scope.launch(job) {
                delay(REJECT_LINGER_MS)
                post(this@Run) { if (links[link.endpointId] === link && link.connected) transport.disconnect(link.endpointId) }
            }
        }

        private fun forget(link: Link) {
            link.close()
            links.remove(link.endpointId)
        }

        private suspend fun send(link: Link, bytes: ByteArray) {
            if (transport.send(link.endpointId, bytes).isFailure) log("send to ${link.hint} failed")
        }

        private fun friendsMatching(link: Link): List<PeerId> = friends.filter { it.hint == link.hint }

        // -------------------------------------------------------------- what M2 and M3 see

        fun publishPeers() {
            val states = mutableMapOf<PeerId, PeerState>()
            fun put(peer: PeerId, state: PeerState) {
                val old = states[peer]
                if (old == null || RANK.getValue(state) > RANK.getValue(old)) states[peer] = state
            }
            for (peer in lost) put(peer, PeerState.LOST)
            for (link in links.values) {
                val secured = link.securedPeer
                if (secured != null && !link.pairing) {
                    put(secured, PeerState.SECURED)
                    continue
                }
                for (friend in friendsMatching(link)) {
                    put(friend, when {
                        link.connected || link.dialling -> PeerState.CONNECTING
                        friend in notMutual -> PeerState.NOT_MUTUAL
                        else -> PeerState.DISCOVERED
                    })
                }
            }
            _peers.value = states
        }
    }

    private fun frameType(bytes: ByteArray): FrameType? = (Frame.decode(bytes) as? Frame.Decoded.Ok)?.frame?.type

    companion object {
        const val FALLBACK_DIAL_MS = 10_000L
        const val HANDSHAKE_TIMEOUT_MS = 10_000L
        const val REJECT_LINGER_MS = 2_000L
        const val ACK_TIMEOUT_MS = 10_000L
        const val PING_INTERVAL_MS = 15_000L
        const val SILENCE_TIMEOUT_MS = 45_000L               // 3 missed pings
        const val PAIRING_TTL_MS = 120_000L
        const val PAIRING_RATE_WINDOW_MS = 60_000L
        const val PAIRING_RATE_MAX = 3

        private val SHARING_OFF = IllegalStateException("Location sharing is off: call setLocationSharing(true) first")

        /** When one friend shows up on several links, the most advanced state wins. */
        private val RANK = mapOf(
            PeerState.LOST to 0,
            PeerState.DISCOVERED to 1,
            PeerState.NOT_MUTUAL to 2,
            PeerState.CONNECTING to 3,
            PeerState.SECURED to 4,
        )
    }
}
