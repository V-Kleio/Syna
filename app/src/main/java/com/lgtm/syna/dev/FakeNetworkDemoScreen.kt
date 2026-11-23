package com.lgtm.syna.dev

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.NetworkSession
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.SendResult
import com.lgtm.core.network.api.TrustStore
import com.lgtm.core.network.fake.FakeChatLine
import com.lgtm.core.network.fake.FakeSynaNetwork
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

/**
 * Shows FakeSynaNetwork in action: friends appearing, their state and location, and a chat.
 * Acceptance check for plan step 3 ("M3 can show a fake friend appearing and chatting").
 *
 * M3: this is a demo, not the real chat screen. The real one reads history from M2's repository;
 * only `transcript` and `lastLocations` here are fake-only shortcuts.
 */
@Composable
fun FakeNetworkDemoScreen(
    network: FakeSynaNetwork,
    modifier: Modifier = Modifier,
    autoStart: Boolean = true,
) {
    val status by network.status.collectAsState()
    val peers by network.peers.collectAsState()
    val locations by network.lastLocations.collectAsState()
    val transcript by network.transcript.collectAsState()
    val scope = rememberCoroutineScope()

    var target by remember { mutableStateOf(network.friends.first().peerId) }
    var draft by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(network, autoStart) {
        if (autoStart) network.start(DemoSession)
    }

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Fake network demo", style = MaterialTheme.typography.titleLarge)
        Text("Status: ${status.label()}", style = MaterialTheme.typography.bodyMedium)

        Text("Friends", style = MaterialTheme.typography.titleSmall)
        network.friends.forEach { friend ->
            val state = peers[friend.peerId]
            val fix = locations[friend.peerId]
            Row(
                modifier = Modifier.fillMaxWidth().clickable { target = friend.peerId },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = target == friend.peerId, onClick = { target = friend.peerId })
                Column {
                    Text("${friend.displayName}: ${state?.name ?: "not nearby"}")
                    if (fix != null) {
                        Text(
                            String.format(Locale.US, "%.5f, %.5f  ±%.0f m", fix.lat, fix.lon, fix.accuracyM),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        HorizontalDivider()
        Text("Chat with ${network.nameOf(target)}", style = MaterialTheme.typography.titleSmall)
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(transcript.filter { it.peer == target }, key = { it.messageId }) { line ->
                ChatBubble(line, friendName = network.nameOf(line.peer))
            }
        }

        notice?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Message") },
                singleLine = true,
            )
            Button(
                enabled = draft.isNotBlank(),
                onClick = {
                    val text = draft.trim()
                    val to = target
                    draft = ""
                    scope.launch {
                        val result = network.send(to, Outgoing.Chat(UUID.randomUUID().toString(), text, System.currentTimeMillis()))
                        notice = if (result is SendResult.NotConnected) {
                            "${network.nameOf(to)} is not connected. (M2 would keep this in the outbox.)"
                        } else {
                            null
                        }
                    }
                },
            ) { Text("Send") }
        }
    }
}

@Composable
private fun ChatBubble(line: FakeChatLine, friendName: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (line.fromMe) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (line.fromMe) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!line.fromMe) Text(friendName, style = MaterialTheme.typography.labelSmall)
                Text(line.text, style = MaterialTheme.typography.bodyMedium)
                if (line.fromMe) {
                    Text(if (line.delivered) "✓✓ delivered" else "✓ sent", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

/** Stand-in for the session M2 builds at login; the fake network ignores the TrustStore. */
private val DemoSession = NetworkSession(
    accountId = "demo",
    trustStore = object : TrustStore {
        override suspend fun isTrusted(peerId: PeerId, publicKey: ByteArray): Boolean = true
    },
)

private fun NetworkStatus.label(): String = when (this) {
    NetworkStatus.Stopped -> "stopped"
    NetworkStatus.Running -> "running"
    NetworkStatus.BluetoothOff -> "Bluetooth is off"
    is NetworkStatus.MissingPermissions -> "missing ${permissions.size} permission(s)"
    is NetworkStatus.Failed -> "failed: $reason"
}

// ---------------------------------------------------------------- previews

/** Static preview: a seeded conversation, visible immediately in the Split/Design pane. */
@Preview(showBackground = true, name = "Fake network · seeded")
@Composable
private fun FakeNetworkSeededPreview() {
    val scope = rememberCoroutineScope()
    val network = remember { FakeSynaNetwork(scope).apply { seedDemo() } }
    SynaTheme { FakeNetworkDemoScreen(network, autoStart = false) }
}

/** Live preview: click "Start Interactive Mode" on this preview to watch friends appear and chat. */
@Preview(showBackground = true, name = "Fake network · live (interactive)")
@Composable
private fun FakeNetworkLivePreview() {
    val scope = rememberCoroutineScope()
    val network = remember { FakeSynaNetwork(scope, speed = 2.0) }
    SynaTheme { FakeNetworkDemoScreen(network, autoStart = true) }
}