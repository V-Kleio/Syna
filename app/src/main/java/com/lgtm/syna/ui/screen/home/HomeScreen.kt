package com.lgtm.syna.ui.screen.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PeerState
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.StatusChip
import com.lgtm.syna.ui.screen.map.MapTab
import com.lgtm.syna.ui.screen.radar.RadarTab
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.util.peerStateColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    onOpenChat: (PeerId) -> Unit,
    onOpenFinder: (PeerId) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val vm: HomeViewModel = viewModel { HomeViewModel(container.network) }
    LaunchedEffect(Unit) { vm.start() }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Stay close.") },
                actions = { IconButton(onClick = onOpenSettings) { Text("⚙️") } },
            )
        },
        bottomBar = {
            NavigationBar {
                val items = listOf("💬" to "Chats", "🗺" to "Map", "🧭" to "Radar")
                items.forEachIndexed { i, item ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Text(item.first) },
                        label = { Text(item.second) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                0 -> ChatsTab(vm, onOpenChat)
                1 -> MapTab(container, onOpenFinder)
                2 -> RadarTab(container, onOpenFinder)
            }
        }
    }
}

@Composable
private fun ChatsTab(vm: HomeViewModel, onOpenChat: (PeerId) -> Unit) {
    val peers by vm.peers.collectAsStateWithLifecycle()
    val transcript by vm.transcript.collectAsStateWithLifecycle()

    if (vm.friends.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Pair with a friend via QR to start chatting.", color = SynaTextLo)
        }
        return
    }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
        items(vm.friends, key = { it.peerId.value }) { friend ->
            val last = transcript.lastOrNull { it.peer == friend.peerId }
            Row(
                Modifier.fillMaxWidth().clickable { onOpenChat(friend.peerId) }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = peerStateColor(peers[friend.peerId] ?: PeerState.LOST),
                    modifier = Modifier.size(12.dp),
                ) {}
                Column(Modifier.weight(1f)) {
                    Text(friend.displayName, style = MaterialTheme.typography.bodyLarge, color = SynaTextHi)
                    Text(
                        last?.text ?: friend.greeting,
                        style = MaterialTheme.typography.bodySmall,
                        color = SynaTextLo,
                        maxLines = 1,
                    )
                }
                StatusChip(peers[friend.peerId] ?: PeerState.LOST)
            }
        }
    }
}
