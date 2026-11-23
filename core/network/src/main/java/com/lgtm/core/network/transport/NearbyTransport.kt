package com.lgtm.core.network.transport

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import com.google.android.gms.tasks.Task
import com.lgtm.core.network.InternalSynaApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Raw Nearby Connections transport (plan step 2). No crypto yet.
 *
 * - Strategy P2P_CLUSTER: every phone advertises AND discovers, and can hold several connections.
 * - Auto-accepts every connection. From W2 on, trust is decided by our own handshake (plan section 5),
 *   not by Nearby's short authentication code.
 * - With [autoDial] (the T1 debug screen): dials everyone, with the tie-break of plan 7.2 by name.
 *   The side whose name sorts lower dials. If nothing happens within [redialDelayMs], either side
 *   dials. Failed dials retry every [redialDelayMs] while the endpoint stays visible.
 * - Without [autoDial] (the real network): never dials by itself. The layer above decides who is
 *   a friend and calls [connect]; the tie-break lives there, where it can be unit-tested.
 *
 * Threading: Nearby delivers callbacks on the main thread, and all our state changes also run on
 * Main, so the internal maps need no locks. Callers may use any thread: [start] and [connect]
 * switch to Main, and [stop] and [disconnect] run on Main (at once if already there, else posted).
 */
@InternalSynaApi
class NearbyTransport(
    context: Context,
    private val serviceId: String = context.packageName,
    private val strategy: Strategy = Strategy.P2P_CLUSTER,
    private val redialDelayMs: Long = 10_000L,
    private val autoDial: Boolean = true,
) : Transport {

    private val client: ConnectionsClient = Nearby.getConnectionsClient(context.applicationContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _events = MutableSharedFlow<TransportEvent>(extraBufferCapacity = 256)
    override val events: SharedFlow<TransportEvent> = _events.asSharedFlow()

    private val _endpoints = MutableStateFlow<Map<String, Endpoint>>(emptyMap())
    override val endpoints: StateFlow<Map<String, Endpoint>> = _endpoints.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    override val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    /** True from the moment start() begins until stop(); gates dialling and redials. */
    private var active = false
    private var localName = ""
    private val redialJobs = mutableMapOf<String, Job>()

    /** Endpoints whose current connection we dialled (from ConnectionInfo.isIncomingConnection). */
    private val dialledByUs = mutableSetOf<String>()

    // ------------------------------------------------------------------ public API

    override suspend fun start(localName: String): Result<Unit> = withContext(Dispatchers.Main.immediate) {
        startOnMain(localName)
    }

    private suspend fun startOnMain(localName: String): Result<Unit> {
        if (active) return Result.success(Unit)
        require(localName.isNotBlank()) { "localName must not be blank" }
        this.localName = localName
        active = true
        return try {
            client.startAdvertising(
                localName, serviceId, lifecycleCallback,
                AdvertisingOptions.Builder().setStrategy(strategy).build(),
            ).awaitAllowing(ConnectionsStatusCodes.STATUS_ALREADY_ADVERTISING)

            client.startDiscovery(
                serviceId, discoveryCallback,
                DiscoveryOptions.Builder().setStrategy(strategy).build(),
            ).awaitAllowing(ConnectionsStatusCodes.STATUS_ALREADY_DISCOVERING)

            _isRunning.value = true
            emit(TransportEvent.Started(localName))
            Result.success(Unit)
        } catch (e: CancellationException) {
            stopOnMain()
            throw e
        } catch (e: Exception) {
            stopOnMain()
            emit(TransportEvent.Error("start failed: ${describe(e)}", e))
            Result.failure(e)
        }
    }

    override fun stop() = onMain { stopOnMain() }

    private fun stopOnMain() {
        active = false
        redialJobs.values.forEach { it.cancel() }
        redialJobs.clear()
        dialledByUs.clear()
        client.stopAdvertising()
        client.stopDiscovery()
        client.stopAllEndpoints()
        _endpoints.value = emptyMap()
        if (_isRunning.value) {
            _isRunning.value = false
            emit(TransportEvent.Stopped)
        }
    }

    /** Stop and release the coroutine scope. Call when the owner (screen, service) goes away. */
    fun close() = onMain {
        stopOnMain()
        scope.cancel()
    }

    override suspend fun connect(endpointId: String): Result<Unit> = withContext(Dispatchers.Main.immediate) {
        connectOnMain(endpointId)
    }

    private suspend fun connectOnMain(endpointId: String): Result<Unit> {
        val endpoint = _endpoints.value[endpointId]
            ?: return Result.failure(IllegalStateException("$endpointId is not discovered"))
        if (!active) return Result.failure(IllegalStateException("transport is not running"))
        if (endpoint.state != EndpointState.DISCOVERED) return Result.success(Unit)   // already on it
        return requestConnection(endpointId)
    }

    override fun disconnect(endpointId: String) = onMain {
        cancelRedial(endpointId)
        client.disconnectFromEndpoint(endpointId)
        // Nearby does not call onDisconnected on the side that hangs up, so report it here.
        dropped(endpointId)
    }

    override suspend fun send(endpointId: String, bytes: ByteArray): Result<Unit> {
        if (bytes.size > MAX_PAYLOAD_BYTES) {
            return Result.failure(
                IllegalArgumentException("payload is ${bytes.size} bytes; Nearby's limit is $MAX_PAYLOAD_BYTES"),
            )
        }
        if (_endpoints.value[endpointId]?.state != EndpointState.CONNECTED) {
            return Result.failure(IllegalStateException("$endpointId is not connected"))
        }
        return try {
            client.sendPayload(endpointId, Payload.fromBytes(bytes)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(TransportEvent.Error("send to ${nameOf(endpointId)} failed: ${describe(e)}", e))
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------ Nearby callbacks

    private val discoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            if (info.serviceId != serviceId) return
            val name = info.endpointName
            updateEndpoint(endpointId) { old ->
                old?.copy(name = name, visible = true) ?: Endpoint(endpointId, name, EndpointState.DISCOVERED)
            }
            emit(TransportEvent.EndpointFound(endpointId, name))

            // Tie-break: lower name dials now; the other side waits, then dials as a fallback.
            if (autoDial) {
                if (localName < name) dial(endpointId) else scheduleRedial(endpointId)
            }
        }

        override fun onEndpointLost(endpointId: String) {
            cancelRedial(endpointId)
            updateEndpoint(endpointId) { old ->
                when {
                    old == null -> null
                    old.state == EndpointState.DISCOVERED -> null      // never connected: forget it
                    else -> old.copy(visible = false)                 // keep until the link drops
                }
            }
            emit(TransportEvent.EndpointLost(endpointId))
        }
    }

    private val lifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            cancelRedial(endpointId)
            if (info.isIncomingConnection) dialledByUs -= endpointId else dialledByUs += endpointId
            updateEndpoint(endpointId) { old ->
                (old ?: Endpoint(endpointId, info.endpointName, EndpointState.CONNECTING))
                    .copy(name = info.endpointName, state = EndpointState.CONNECTING)
            }
            // Accept everything: trust is decided by our own handshake (plan 7.3), not by Nearby.
            client.acceptConnection(endpointId, payloadCallback)
                .addOnFailureListener { e ->
                    emit(TransportEvent.Error("accept failed for ${nameOf(endpointId)}: ${describe(e)}", e))
                }
        }

        override fun onConnectionResult(endpointId: String, resolution: ConnectionResolution) {
            val code = resolution.status.statusCode
            if (code == ConnectionsStatusCodes.STATUS_OK) {
                updateEndpoint(endpointId) { it?.copy(state = EndpointState.CONNECTED) }
                emit(TransportEvent.Connected(endpointId, nameOf(endpointId), outgoing = endpointId in dialledByUs))
            } else {
                emit(TransportEvent.ConnectionFailed(endpointId, statusName(code)))
                backToDiscovered(endpointId)
            }
        }

        override fun onDisconnected(endpointId: String) = dropped(endpointId)
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            if (payload.type != Payload.Type.BYTES) return   // we only ever send BYTES
            val bytes = payload.asBytes() ?: return
            emit(TransportEvent.BytesReceived(endpointId, bytes))
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            // BYTES payloads arrive in one piece; nothing to track. (Delivery ACKs come from our protocol in W2.)
        }
    }

    // ------------------------------------------------------------------ dialling

    private fun dial(endpointId: String) {
        val endpoint = _endpoints.value[endpointId] ?: return
        if (!active || endpoint.state != EndpointState.DISCOVERED) return
        scope.launch { requestConnection(endpointId) }
    }

    private suspend fun requestConnection(endpointId: String): Result<Unit> {
        cancelRedial(endpointId)
        updateEndpoint(endpointId) { it?.copy(state = EndpointState.CONNECTING) }
        return try {
            client.requestConnection(localName, endpointId, lifecycleCallback)
                .awaitAllowing(ConnectionsStatusCodes.STATUS_ALREADY_CONNECTED_TO_ENDPOINT)
            // Success here only means "request sent"; onConnectionInitiated/onConnectionResult follow.
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(TransportEvent.ConnectionFailed(endpointId, describe(e)))
            backToDiscovered(endpointId)
            Result.failure(e)
        }
    }

    /** The link is gone, whoever ended it. Reported once: a second call finds no live link. */
    private fun dropped(endpointId: String) {
        val state = _endpoints.value[endpointId]?.state
        if (state != EndpointState.CONNECTED && state != EndpointState.CONNECTING) return
        dialledByUs -= endpointId
        emit(TransportEvent.Disconnected(endpointId))
        backToDiscovered(endpointId)
    }

    private fun scheduleRedial(endpointId: String) {
        if (!active) return
        redialJobs.remove(endpointId)?.cancel()
        redialJobs[endpointId] = scope.launch {
            delay(redialDelayMs)
            redialJobs.remove(endpointId)
            dial(endpointId)
        }
    }

    private fun cancelRedial(endpointId: String) {
        redialJobs.remove(endpointId)?.cancel()
    }

    /** After a failure or disconnect: forget the endpoint if it is out of range, else retry later. */
    private fun backToDiscovered(endpointId: String) {
        val endpoint = _endpoints.value[endpointId] ?: return
        if (!endpoint.visible) {
            updateEndpoint(endpointId) { null }
            return
        }
        updateEndpoint(endpointId) { it?.copy(state = EndpointState.DISCOVERED) }
        if (autoDial) scheduleRedial(endpointId)
    }

    // ------------------------------------------------------------------ helpers

    /** Run [block] on the main thread: now if we are on it, else posted in order. */
    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else mainHandler.post(block)
    }

    private fun updateEndpoint(id: String, transform: (Endpoint?) -> Endpoint?) {
        _endpoints.update { map ->
            val next = transform(map[id])
            if (next == null) map - id else map + (id to next)
        }
    }

    private fun nameOf(endpointId: String): String = _endpoints.value[endpointId]?.name ?: endpointId

    private fun emit(event: TransportEvent) {
        Log.d(TAG, event.toString())
        _events.tryEmit(event)
    }

    /** Await a Nearby Task, treating the given status codes as success (e.g. "already advertising"). */
    private suspend fun Task<Void>.awaitAllowing(vararg okCodes: Int) {
        try {
            await()
        } catch (e: ApiException) {
            if (e.statusCode !in okCodes) throw e
        }
    }

    private fun describe(e: Throwable): String =
        if (e is ApiException) statusName(e.statusCode) else (e.message ?: e.javaClass.simpleName)

    private fun statusName(code: Int): String = "${ConnectionsStatusCodes.getStatusCodeString(code)} ($code)"

    companion object {
        const val TAG = "SynaTransport"

        /** Nearby's limit for one BYTES payload (1,047,552 bytes per the ConnectionsClient reference). */
        val MAX_PAYLOAD_BYTES: Int = ConnectionsClient.MAX_BYTES_DATA_SIZE
    }
}
