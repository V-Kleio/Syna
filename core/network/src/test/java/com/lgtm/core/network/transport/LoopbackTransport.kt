package com.lgtm.core.network.transport

import com.lgtm.core.network.InternalSynaApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The "air" between fake phones in one JVM (plan 10.1). Each [newPhone] is a [Transport] that
 * behaves like [NearbyTransport] without auto-dial: started phones in range discover each other,
 * [Transport.connect] links two phones at once, bytes arrive in order.
 *
 * Tests control the world: [setInRange] walks phones apart, [onTheAir] can tamper with or drop
 * any payload in flight (return null to drop it), [bothThinkTheyDialled] simulates glare.
 *
 * Everything happens synchronously under one lock; events are buffered without limit, so a test
 * collecting [Transport.events] never misses one.
 */
@OptIn(InternalSynaApi::class)
internal class LoopbackAir {

    internal val lock = Any()
    private val phones = mutableListOf<LoopbackTransport>()
    private val apart = mutableSetOf<Set<String>>()
    private val links = mutableSetOf<Set<String>>()

    /** Decides whether a connection request gets through; false fails it like Nearby does. */
    @Volatile
    var allowConnect: (from: String, to: String) -> Boolean = { _, _ -> true }

    /** Simulate "glare": both phones dialled at the same moment, so both think they are the caller. */
    @Volatile
    var bothThinkTheyDialled = false

    @Volatile
    var onTheAir: (from: String, to: String, bytes: ByteArray) -> ByteArray? = { _, _, bytes -> bytes }

    fun newPhone(): LoopbackTransport = synchronized(lock) {
        LoopbackTransport(this, "ep${phones.size + 1}").also { phones += it }
    }

    fun setInRange(a: LoopbackTransport, b: LoopbackTransport, inRange: Boolean) = synchronized(lock) {
        val pair = setOf(a.id, b.id)
        if (inRange) {
            if (!apart.remove(pair)) return
            if (a.running && b.running) {
                a.found(b)
                b.found(a)
            }
        } else {
            if (!apart.add(pair)) return
            unlink(a, b)
            a.lost(b.id)
            b.lost(a.id)
        }
    }

    // ------------------------------------------------------------------ used by LoopbackTransport

    internal fun inRange(a: LoopbackTransport, b: LoopbackTransport) = setOf(a.id, b.id) !in apart

    internal fun others(me: LoopbackTransport) = phones.filter { it !== me }

    internal fun phone(id: String) = phones.firstOrNull { it.id == id }

    internal fun linked(a: LoopbackTransport, b: LoopbackTransport) = setOf(a.id, b.id) in links

    internal fun link(caller: LoopbackTransport, target: LoopbackTransport) {
        links += setOf(caller.id, target.id)
        caller.connected(target, outgoing = true)
        target.connected(caller, outgoing = bothThinkTheyDialled)
    }

    internal fun unlink(a: LoopbackTransport, b: LoopbackTransport) {
        if (!links.remove(setOf(a.id, b.id))) return
        a.disconnected(b.id)
        b.disconnected(a.id)
    }
}

@OptIn(InternalSynaApi::class)
internal class LoopbackTransport(private val air: LoopbackAir, val id: String) : Transport {

    private val _events = MutableSharedFlow<TransportEvent>(extraBufferCapacity = Int.MAX_VALUE)
    override val events: SharedFlow<TransportEvent> = _events.asSharedFlow()

    private val _endpoints = MutableStateFlow<Map<String, Endpoint>>(emptyMap())
    override val endpoints: StateFlow<Map<String, Endpoint>> = _endpoints.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    override val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    internal val running get() = _isRunning.value
    internal var localName = ""
        private set

    override suspend fun start(localName: String): Result<Unit> = synchronized(air.lock) {
        if (running) return Result.success(Unit)
        this.localName = localName
        _isRunning.value = true
        _events.tryEmit(TransportEvent.Started(localName))
        for (other in air.others(this)) {
            if (other.running && air.inRange(this, other)) {
                found(other)
                other.found(this)
            }
        }
        Result.success(Unit)
    }

    override fun stop() = synchronized(air.lock) {
        if (!running) return
        for (other in air.others(this)) {
            air.unlink(this, other)
            other.lost(id)
        }
        _endpoints.value = emptyMap()
        _isRunning.value = false
        _events.tryEmit(TransportEvent.Stopped)
        Unit
    }

    override suspend fun connect(endpointId: String): Result<Unit> = synchronized(air.lock) {
        val target = air.phone(endpointId)
        when {
            !running -> Result.failure(IllegalStateException("transport is not running"))
            target == null || endpointId !in _endpoints.value -> {
                Result.failure(IllegalStateException("$endpointId is not discovered"))
            }
            air.linked(this, target) -> Result.success(Unit)   // like STATUS_ALREADY_CONNECTED_TO_ENDPOINT
            !air.allowConnect(id, endpointId) -> {
                // NearbyTransport reports a refused request both ways: an event and the result.
                _events.tryEmit(TransportEvent.ConnectionFailed(endpointId, "refused"))
                Result.failure(IllegalStateException("$endpointId refused the connection"))
            }
            else -> {
                air.link(this, target)
                Result.success(Unit)
            }
        }
    }

    override fun disconnect(endpointId: String) = synchronized(air.lock) {
        air.phone(endpointId)?.let { air.unlink(this, it) }
        Unit
    }

    override suspend fun send(endpointId: String, bytes: ByteArray): Result<Unit> = synchronized(air.lock) {
        val target = air.phone(endpointId)
        if (target == null || !air.linked(this, target)) {
            return Result.failure(IllegalStateException("$endpointId is not connected"))
        }
        air.onTheAir(id, endpointId, bytes.copyOf())?.let { target.received(id, it) }
        Result.success(Unit)
    }

    // ------------------------------------------------------------------ called by LoopbackAir

    internal fun found(other: LoopbackTransport) {
        _endpoints.update { it + (other.id to Endpoint(other.id, other.localName, EndpointState.DISCOVERED)) }
        _events.tryEmit(TransportEvent.EndpointFound(other.id, other.localName))
    }

    internal fun lost(otherId: String) {
        if (otherId !in _endpoints.value) return
        _endpoints.update { it - otherId }
        _events.tryEmit(TransportEvent.EndpointLost(otherId))
    }

    internal fun connected(other: LoopbackTransport, outgoing: Boolean) {
        _endpoints.update { it + (other.id to Endpoint(other.id, other.localName, EndpointState.CONNECTED)) }
        _events.tryEmit(TransportEvent.Connected(other.id, other.localName, outgoing))
    }

    internal fun disconnected(otherId: String) {
        _endpoints.update { map -> map[otherId]?.let { map + (otherId to it.copy(state = EndpointState.DISCOVERED)) } ?: map }
        _events.tryEmit(TransportEvent.Disconnected(otherId))
    }

    internal fun received(fromId: String, bytes: ByteArray) {
        _events.tryEmit(TransportEvent.BytesReceived(fromId, bytes))
    }
}
