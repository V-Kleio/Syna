package com.lgtm.core.data.integration

import android.os.SystemClock
import android.util.Log
import com.lgtm.core.data.model.isValidLocation
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.core.data.repository.ProfileRepository
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.LocationThrottle
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.api.SynaNetwork
import com.lgtm.core.sensors.LocationSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class LocationSharing(
    private val network: SynaNetwork,
    private val profile: ProfileRepository,
    private val location: LocationSource,
) {
    suspend fun run() {
        combine(profile.session, network.status) { session, status ->
            status == NetworkStatus.Running && (session as? AccountSession.Unlocked)?.profile?.locationSharingEnabled == true
        }.distinctUntilChanged().collectLatest { enabled ->
            if (enabled) share()
        }
    }

    private suspend fun share() {
        val throttle = LocationThrottle()
        var previousPeers = emptySet<PeerId>()
        val securedPeers = network.peers
            .map { peers -> peers.filterValues { it == PeerState.SECURED }.keys }
            .distinctUntilChanged()
        network.setLocationSharing(true)
        try {
            combine(location.updates(), securedPeers) { fix, peers -> fix to peers }.collect { (fix, peers) ->
                if (peers.any { it !in previousPeers }) throttle.reset()
                previousPeers = peers
                if (peers.isEmpty() || !fix.isValidLocation()) return@collect

                val outgoing = Outgoing.Location(fix.lat, fix.lon, fix.accuracyM, fix.fixTime)
                if (throttle.shouldSend(outgoing, SystemClock.elapsedRealtime())) network.broadcastLocation(outgoing)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w("SynaLocationSharing", "Location source unavailable: ${error.javaClass.simpleName}")
        } finally {
            network.setLocationSharing(false)
        }
    }
}
