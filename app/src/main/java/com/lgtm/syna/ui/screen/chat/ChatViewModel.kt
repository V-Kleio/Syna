package com.lgtm.syna.ui.screen.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.fake.FakeChatLine
import com.lgtm.core.network.fake.FakeSynaNetwork
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class ChatViewModel(private val network: FakeSynaNetwork, private val peer: PeerId) : ViewModel() {
    val peers: StateFlow<Map<PeerId, PeerState>> = network.peers
    val lines: StateFlow<List<FakeChatLine>> = network.transcript
        .map { it.filter { line -> line.peer == peer } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun nameOf(peerId: PeerId): String = network.nameOf(peerId)

    fun send(text: String) {
        viewModelScope.launch {
            network.send(peer, Outgoing.Chat(UUID.randomUUID().toString(), text, System.currentTimeMillis()))
        }
    }
}
