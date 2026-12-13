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

    /** Requests, accepts and declines for the mutual-pairing handshake. */
    val pairingEvents: SharedFlow<PairingEvent>

    /**
     * After login: advertise and discover as [session]'s account (from W3: starts the foreground
     * service). Only one account is on the network at a time. To switch account call [stop] first;
     * starting with another account while running throws IllegalStateException.
     */
    fun start(session: NetworkSession)

    /** On logout: closes every session and wipes session keys. */
    fun stop()

    suspend fun send(to: PeerId, message: Outgoing): SendResult

    /** Enables the temporary unknown-endpoint path while the pairing screen is open. */
    fun setPairingActive(enabled: Boolean)

    /** Re-evaluates the trusted friend set after a contact pairing state changes. */
    suspend fun refreshTrust() {}

    /** Sends a signed pairing request after the QR was scanned. */
    suspend fun requestPairing(to: PeerId, displayName: String): SendResult

    /** Accepts a request received on [pairingEvents]. */
    suspend fun acceptPairing(to: PeerId, nonce: String): SendResult

    /** Declines a request received on [pairingEvents]. */
    suspend fun declinePairing(to: PeerId, nonce: String): SendResult

    /** Cancels our pending request and tells the other phone to dismiss it. */
    suspend fun cancelPairing(to: PeerId): SendResult

    /**
     * Send one location fix to every SECURED friend (plan 9.2). Sends nothing while
     * [locationSharing] is off: each SECURED friend then gets [SendResult.Error]. Use
     * [LocationThrottle] to decide which fixes to send (moved 10 m, or 30 s passed).
     */
    suspend fun broadcastLocation(location: Outgoing.Location): Map<PeerId, SendResult>

    /** True while the user shares their location (NFR-08). The notification says so. */
    val locationSharing: StateFlow<Boolean>

    /**
     * M2 calls this when the user switches sharing on or off (added Nov 23). Call it from the UI,
     * while the app is visible: only then does Android let the service add the `location` type,
     * which keeps GPS working with the screen off. [stop] switches it off.
     */
    fun setLocationSharing(enabled: Boolean)
}
