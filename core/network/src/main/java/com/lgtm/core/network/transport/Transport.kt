package com.lgtm.core.network.transport

import com.lgtm.core.network.InternalSynaApi
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Moves raw bytes between nearby devices. Knows nothing about friends, keys or messages.
 *
 * Two implementations (plan section 2): [NearbyTransport] for real phones, and LoopbackTransport
 * (JVM tests only) so the code that drives a transport can be unit-tested without phones.
 *
 * Both behave the same way on purpose: [disconnect] emits [TransportEvent.Disconnected] on BOTH
 * sides (Nearby itself does not tell the side that hung up), and connecting to an endpoint that is
 * already connected counts as success.
 */
@InternalSynaApi
interface Transport {
    /** Everything that happens, in order. Hot flow: collect before calling [start]. */
    val events: SharedFlow<TransportEvent>

    /** Current view of nearby endpoints, keyed by transport endpoint ID. */
    val endpoints: StateFlow<Map<String, Endpoint>>

    val isRunning: StateFlow<Boolean>

    /** Advertise as [localName] and discover others at the same time. */
    suspend fun start(localName: String): Result<Unit>

    fun stop()

    /**
     * Ask a discovered endpoint for a connection. Success only means "request sent": the outcome
     * arrives later as [TransportEvent.Connected] or [TransportEvent.ConnectionFailed].
     */
    suspend fun connect(endpointId: String): Result<Unit>

    /** Hang up. Emits [TransportEvent.Disconnected] for it, like a drop from the other side. */
    fun disconnect(endpointId: String)

    /** Send one payload to one connected endpoint. */
    suspend fun send(endpointId: String, bytes: ByteArray): Result<Unit>
}

@InternalSynaApi
enum class EndpointState { DISCOVERED, CONNECTING, CONNECTED }

/**
 * @param visible false when discovery lost the endpoint while we were still connected to it;
 *                it is removed once the connection drops.
 */
@InternalSynaApi
data class Endpoint(
    val id: String,
    val name: String,
    val state: EndpointState,
    val visible: Boolean = true,
)

@InternalSynaApi
sealed interface TransportEvent {
    data class Started(val localName: String) : TransportEvent
    data object Stopped : TransportEvent
    data class EndpointFound(val endpointId: String, val name: String) : TransportEvent
    data class EndpointLost(val endpointId: String) : TransportEvent
    /** @param outgoing true if we dialled, false if they did. */
    data class Connected(val endpointId: String, val name: String, val outgoing: Boolean) : TransportEvent
    data class ConnectionFailed(val endpointId: String, val reason: String) : TransportEvent
    data class Disconnected(val endpointId: String) : TransportEvent

    class BytesReceived(val endpointId: String, val bytes: ByteArray) : TransportEvent {
        override fun toString() = "BytesReceived(from=$endpointId, ${bytes.size} bytes)"
    }

    data class Error(val message: String, val cause: Throwable? = null) : TransportEvent
}
