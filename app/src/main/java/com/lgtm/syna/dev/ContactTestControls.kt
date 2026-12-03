package com.lgtm.syna.dev

import android.content.ClipboardManager
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.Alignment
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
internal fun ContactTestControls(sharingEnabled: Boolean, profileControls: @Composable () -> Unit) {
    val context = LocalContext.current
    val contacts = remember(context.applicationContext) { ModuleWiring.contacts(context) }
    val friends = remember(contacts) { contacts.observeContacts() }
    val savedFriends by friends.collectAsState(initial = emptyList())
    val network = remember(context.applicationContext) { SynaNetworks.network(context) }
    val status by network.status.collectAsState()
    val peers by network.peers.collectAsState()
    val broadcasting by network.locationSharing.collectAsState()
    val scope = rememberCoroutineScope()
    var connectionJob by remember { mutableStateOf<Job?>(null) }
    val ownsNetwork = connectionJob != null
    var invite by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var selectedFriend by remember { mutableStateOf<UUID?>(null) }
    var finderFriend by remember { mutableStateOf<UUID?>(null) }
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

    fun startConnectionTest() {
        val required = missingPermissions(context)
        missing = required
        if (required.isNotEmpty()) {
            permissionLauncher.launch(required.toTypedArray())
            notice = "Grant the requested permissions, then tap Start connection test again."
            return
        }

        notice = null
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                ModuleWiring.runChatConnection(context) { friendId, senderName, text, _ ->
                    if (selectedFriend != friendId) {
                        ChatMessageNotifications.show(context, friendId, senderName, text)
                    } else {
                        Log.d("SynaChatNotification", "Suppressed notification because the sender chat is selected")
                    }
                }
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

    fun stopConnectionTest(restart: Boolean = false) {
        submit("Could not stop the connection test.") {
            val active = connectionJob
            if (active != null) active.cancelAndJoin() else network.stop()
            val stopped = withTimeoutOrNull(5_000) { network.status.first { it == NetworkStatus.Stopped } }
            if (stopped == null) {
                notice = "The network has not stopped yet. Restart the app if this continues."
            } else if (restart) {
                startConnectionTest()
            }
        }
    }

    val finderTarget = savedFriends.firstOrNull { it.friend.friendId == finderFriend }
    if (finderTarget != null) {
        BackHandler { finderFriend = null }
        key(finderTarget.friend.friendId) {
            FinderTestControls(finderTarget.friend, peers[finderTarget.activePeerId]) { finderFriend = null }
        }
        return
    }

    profileControls()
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
        Row {
            TextButton(modifier = Modifier.weight(1f), onClick = { selectedFriend = contact.friend.friendId }) {
                Text("${contact.friend.displayName} · $connection")
            }
            TextButton(onClick = { finderFriend = contact.friend.friendId }) { Text("Find") }
        }
    }

    if (ownsNetwork || status != NetworkStatus.Stopped) {
        Text("Network: ${status.secureTestLabel()}")
        if (status == NetworkStatus.BluetoothOff) {
            Button(enabled = !busy, onClick = { stopConnectionTest(restart = true) }) { Text("Retry connection") }
        }
        TextButton(enabled = !busy, onClick = { stopConnectionTest() }) { Text("Stop network") }
    } else {
        if (missing.isNotEmpty()) {
            TextButton(onClick = { permissionLauncher.launch(missing.toTypedArray()) }) {
                Text("Grant permissions")
            }
        }
        Button(enabled = !busy, onClick = ::startConnectionTest) { Text("Start connection test") }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Share my location", modifier = Modifier.weight(1f))
        Switch(checked = sharingEnabled, enabled = !busy, onCheckedChange = { enabled ->
            val required = missingPermissions(context)
            if (enabled && !hasLocationPermission(context)) {
                permissionLauncher.launch(required.toTypedArray())
                notice = "Tap Share my location again after granting permission."
            } else {
                submit("Could not update location sharing.") {
                    ModuleWiring.repository(context).setLocationSharingEnabled(enabled)
                }
            }
        })
    }
    if (sharingEnabled) {
        val sharingStatus = when {
            !ownsNetwork || status != NetworkStatus.Running -> "Location sharing waits for the network"
            broadcasting -> "Location sharing active"
            else -> "Location sharing unavailable. Check location access."
        }
        Text(sharingStatus)
    }
    notice?.let { Text(it) }
    savedFriends.firstOrNull { it.friend.friendId == selectedFriend }?.let { contact ->
        key(contact.friend.friendId) { ChatTestControls(contact.friend) }
    }
}
