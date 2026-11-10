package com.lgtm.syna.ui.screen.home

import androidx.lifecycle.ViewModel
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.fake.FakeChatLine
import com.lgtm.core.network.fake.FakeFriend
import com.lgtm.core.network.fake.FakeSynaNetwork
import kotlinx.coroutines.flow.StateFlow

class HomeViewModel(private val network: FakeSynaNetwork) : ViewModel() {
    val status: StateFlow<NetworkStatus> = network.status
    val peers: StateFlow<Map<PeerId, PeerState>> = network.peers
    val lastLocations: StateFlow<Map<PeerId, GeoFix>> = network.lastLocations
    val transcript: StateFlow<List<FakeChatLine>> = network.transcript
    val friends: List<FakeFriend> = network.friends

    fun start() = network.start()
    fun nameOf(peer: PeerId): String = network.nameOf(peer)
}
