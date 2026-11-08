package com.lgtm.core.network.transport

import com.lgtm.core.network.InternalSynaApi
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Moves raw bytes between nearby devices. Knows nothing about friends, keys or messages.
 *
 * Two implementations (plan section 2): [NearbyTransport] for real phones, and (W2) a
 * LoopbackTransport so the handshake can be unit-tested on the JVM.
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
    data class Connected(val endpointId: String, val name: String) : TransportEvent
    data class ConnectionFailed(val endpointId: String, val reason: String) : TransportEvent
    data class Disconnected(val endpointId: String) : TransportEvent

    class BytesReceived(val endpointId: String, val bytes: ByteArray) : TransportEvent {
        override fun toString() = "BytesReceived(from=$endpointId, ${bytes.size} bytes)"
    }

    data class Error(val message: String, val cause: Throwable? = null) : TransportEvent
}
