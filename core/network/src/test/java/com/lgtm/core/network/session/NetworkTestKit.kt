package com.lgtm.core.network.session

import com.lgtm.core.network.InternalSynaApi
import com.lgtm.core.network.api.DeliveryReport
import com.lgtm.core.network.api.Incoming
import com.lgtm.core.network.api.NetworkSession
import com.lgtm.core.network.api.PairingEvent
import com.lgtm.core.network.api.PublicIdentity
import com.lgtm.core.network.crypto.SoftwareIdentityKeyStore
import com.lgtm.core.network.crypto.peerIdFor
import com.lgtm.core.network.fake.FakeTrustStore
import com.lgtm.core.network.transport.LoopbackAir
import com.lgtm.core.network.transport.TransportEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent

/**
 * One simulated phone for SecureSynaNetwork tests: software identity key, in-memory contacts,
 * a loopback radio, and recordings of what its network emits. Runs in [test]'s virtual time.
 */
@OptIn(InternalSynaApi::class, ExperimentalCoroutinesApi::class)
internal class Phone(
    val name: String,
    air: LoopbackAir,
    private val test: TestScope,
    missingPermissions: () -> List<String> = { emptyList() },
    bluetoothIsOff: () -> Boolean = { false },
) {
    private val keys = SoftwareIdentityKeyStore().also { it.create(name) }
    val identity = keys.publicKey(name)!!.let { PublicIdentity(peerIdFor(it), it) }
    val peerId get() = identity.peerId
    val trust = FakeTrustStore()
    val transport = air.newPhone()
    val net = SecureSynaNetwork(
        transport, keys, test.backgroundScope, missingPermissions, clock = { test.testScheduler.currentTime },
        bluetoothIsOff = bluetoothIsOff,
    )

    val events = mutableListOf<TransportEvent>()
    val received = mutableListOf<Incoming>()
    val reports = mutableListOf<DeliveryReport>()
    val pairing = mutableListOf<PairingEvent>()

    init {
        record { transport.events.toList(events) }
        record { net.deliveryReports.toList(reports) }
        record { net.pairingEvents.toList(pairing) }
    }

    /** M2 collects incoming before start(); tests can skip it to see what happens without. */
    fun collectIncoming() = record { net.incoming.toList(received) }

    fun scans(other: Phone) = trust.add(other.identity)
    fun pairingActive(enabled: Boolean = true) = net.setPairingActive(enabled)
    fun start() = net.start(NetworkSession(name, trust))
    fun stateOf(other: Phone) = net.peers.value[other.peerId]
    fun connections() = events.count { it is TransportEvent.Connected }

    private fun record(block: suspend () -> Unit) {
        test.backgroundScope.launch(UnconfinedTestDispatcher(test.testScheduler)) { block() }
    }
}

/** Two phones that scanned each other's QR codes. */
internal fun TestScope.friends(air: LoopbackAir): Pair<Phone, Phone> {
    val alice = Phone("alice", air, this)
    val bob = Phone("bob", air, this)
    alice.scans(bob)
    bob.scans(alice)
    return alice to bob
}

/** Run everything due within [ms] of virtual time. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.wait(ms: Long) {
    advanceTimeBy(ms)
    runCurrent()
}
