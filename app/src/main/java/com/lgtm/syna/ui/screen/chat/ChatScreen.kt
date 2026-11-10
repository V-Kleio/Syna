package com.lgtm.syna.ui.screen.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.lgtm.syna.ui.components.ChatBubble
import com.lgtm.syna.ui.components.StatusChip
import com.lgtm.syna.ui.theme.SynaTextHi

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    container: AppContainer,
    peer: PeerId,
    onBack: () -> Unit,
    onOpenFinder: () -> Unit,
) {
    val vm: ChatViewModel = viewModel(key = "chat-${peer.value}") { ChatViewModel(container.network, peer) }
    val lines by vm.lines.collectAsStateWithLifecycle()
    val peers by vm.peers.collectAsStateWithLifecycle()
    var draft by rememberSaveable { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(vm.nameOf(peer), style = MaterialTheme.typography.titleMedium, color = SynaTextHi)
                        StatusChip(peers[peer] ?: PeerState.LOST)
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Text("‹") } },
                actions = { TextButton(onClick = onOpenFinder) { Text("Finder ↗") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                state = rememberLazyListState(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(lines, key = { it.messageId }) { line ->
                    ChatBubble(
                        text = line.text,
                        fromMe = line.fromMe,
                        senderName = if (line.fromMe) null else vm.nameOf(line.peer),
                        delivered = if (line.fromMe) line.delivered else null,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Message") },
                    singleLine = true,
                )
                Button(
                    enabled = draft.isNotBlank(),
                    onClick = { vm.send(draft.trim()); draft = "" },
                ) { Text("Send") }
            }
        }
    }
}
