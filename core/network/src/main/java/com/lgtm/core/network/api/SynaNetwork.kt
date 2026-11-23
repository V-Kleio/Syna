package com.lgtm.core.network.api

import com.lgtm.core.model.PeerId
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The network layer as M2 and M3 see it (plan section 3).
 *
 * Rules of use:
 * - Address friends by [PeerId], never by transport IDs.
 * - [send] returning [SendResult.NotConnected] is normal: keep the message in the outbox and
 *   resend when [peers] shows that friend as [PeerState.SECURED].
 * - Flows emit on a background dispatcher; collectors switch to Main themselves.
 *
 * Until the real implementation lands (W2), use FakeSynaNetwork.
 */
interface SynaNetwork {
    val status: StateFlow<NetworkStatus>
    val peers: StateFlow<Map<PeerId, PeerState>>
    val incoming: SharedFlow<Incoming>
    val deliveryReports: SharedFlow<DeliveryReport>

    /**
     * After login: advertise and discover as [session]'s account (from W3: starts the foreground
     * service). Only one account is on the network at a time. To switch account call [stop] first;
     * starting with another account while running throws IllegalStateException.
     */
    fun start(session: NetworkSession)

    /** On logout: closes every session and wipes session keys. */
    fun stop()

    suspend fun send(to: PeerId, message: Outgoing): SendResult

    /** Send one location fix to every SECURED friend. M2 calls this only while sharing is on (NFR-08). */
    suspend fun broadcastLocation(location: Outgoing.Location): Map<PeerId, SendResult>
}
