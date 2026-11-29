package com.lgtm.syna.dev

import android.content.ClipboardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.lgtm.core.data.ModuleWiring
import com.lgtm.core.network.NearbyPermissions
import com.lgtm.core.network.SynaNetworks
import com.lgtm.core.network.api.NetworkStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/** Manual check of the Room contacts and secure Nearby session for the local profile. */
@Composable
internal fun ContactTestControls() {
    val context = LocalContext.current
    val contacts = remember(context.applicationContext) { ModuleWiring.contacts(context) }
    val friends = remember(contacts) { contacts.observeContacts() }
    val savedFriends by friends.collectAsState(initial = emptyList())
    val network = remember(context.applicationContext) { SynaNetworks.network(context) }
    val status by network.status.collectAsState()
    val peers by network.peers.collectAsState()
    val scope = rememberCoroutineScope()
    var connectionJob by remember { mutableStateOf<Job?>(null) }
    val ownsNetwork = connectionJob != null
    var invite by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var selectedFriend by remember { mutableStateOf<UUID?>(null) }
    var missing by remember { mutableStateOf(missingPermissions(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { missing = missingPermissions(context) }

    fun submit(failure: String, action: suspend () -> Unit) {
        busy = true
        notice = null
        scope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                notice = failure
            } finally {
                busy = false
            }
        }
    }

    fun stopConnectionTest() {
        submit("Could not stop the connection test.") {
            val active = connectionJob
            if (active != null) active.cancelAndJoin() else network.stop()
            val stopped = withTimeoutOrNull(5_000) { network.status.first { it == NetworkStatus.Stopped } }
            if (stopped == null) notice = "The network has not stopped yet. Restart the app if this continues."
        }
    }

    HorizontalDivider()
    Text("Friends", style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(
        invite, { invite = it }, Modifier.fillMaxWidth(), label = { Text("Friend's invite") },
        enabled = !busy,
    )
    Row {
        TextButton(enabled = !busy, onClick = {
            invite = context.getSystemService(ClipboardManager::class.java)
                ?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        }) { Text("Paste") }
        Button(enabled = !busy && invite.isNotBlank(), onClick = {
            submit("Could not add this invitation. Check the code and use a friend's invite.") {
                val friend = contacts.addFromQr(invite)
                invite = ""
                notice = "Saved: ${friend.displayName}"
            }
        }) { Text("Add friend") }
    }
    if (savedFriends.isEmpty()) Text("No saved friends")
    savedFriends.forEach { contact ->
        val connection = if (ownsNetwork) peers[contact.activePeerId]?.name ?: "Offline" else "Offline"
        TextButton(onClick = { selectedFriend = contact.friend.friendId }) {
            Text("${contact.friend.displayName} · $connection")
        }
    }

    if (ownsNetwork || status != NetworkStatus.Stopped) {
        Text("Network: ${status.secureTestLabel()}")
        TextButton(enabled = !busy, onClick = ::stopConnectionTest) { Text("Stop network") }
    } else {
        if (missing.isNotEmpty()) {
            TextButton(onClick = { permissionLauncher.launch(missing.toTypedArray()) }) {
                Text("Grant permissions")
            }
        }
        Button(enabled = !busy, onClick = {
            val required = missingPermissions(context)
            missing = required
            if (NearbyPermissions.missing(context).isNotEmpty()) {
                permissionLauncher.launch(required.toTypedArray())
            } else {
                notice = null
                val job = scope.launch(start = CoroutineStart.LAZY) {
                    try {
                        ModuleWiring.runChatConnection(context)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        notice = "Could not run the connection test. Check the network status."
                    } finally {
                        connectionJob = null
                    }
                }
                connectionJob = job
                job.start()
            }
        }) { Text("Start connection test") }
    }
    notice?.let { Text(it) }
    savedFriends.firstOrNull { it.friend.friendId == selectedFriend }?.let { contact ->
        key(contact.friend.friendId) { ChatTestControls(contact.friend) }
    }
}
