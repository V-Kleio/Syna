package com.lgtm.syna.dev

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.NearbyPermissions
import com.lgtm.core.network.SynaNetworks
import com.lgtm.core.network.api.Incoming
import com.lgtm.core.network.api.NetworkSession
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.PublicIdentity
import com.lgtm.core.network.fake.FakeTrustStore
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Debug screen for tests T2 and T3 (plan 10.3) on two real phones: the whole secure stack
 * (Keystore identity, handshake, AES-GCM, ACKs) over Nearby, without M2's Room or M3's camera.
 *
 * Adding a friend: "Share" or "Copy" my code, get it to the other phone (Quick Share, Bluetooth,
 * any messenger), paste it there and press Add. Both phones must add each other (T2); only one
 * adding gives NOT_MUTUAL on that side (T3). Contacts live in memory until the app process dies.
 *
 * The network stays online after leaving this screen ("Syna is online" notification, step 8):
 * press Stop here or in the notification before using the T1 raw-transport screen.
 *
 * Owned by M1. Not a product screen.
 */
@Composable
fun SecureChatTestScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val network = remember { SynaNetworks.network(context) }
    val identities = remember { SynaNetworks.identityManager() }

    var me by remember { mutableStateOf<PublicIdentity?>(null) }
    var myName by rememberSaveable { mutableStateOf(Build.MODEL) }
    var pasted by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<PeerId?>(null) }
    var draft by remember { mutableStateOf("") }
    val status by network.status.collectAsState()
    val peers by network.peers.collectAsState()
    val log = remember { mutableStateListOf<String>() }

    var missing by remember { mutableStateOf(missingPermissions(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { missing = missingPermissions(context) }

    fun addLog(line: String) {
        log.add(0, "${LocalTime.now().format(TIME)}  $line")
        if (log.size > 300) log.removeAt(log.lastIndex)
    }

    fun nameOf(peer: PeerId) = DevContacts.names[peer] ?: peer.hint

    LaunchedEffect(Unit) {
        me = try {
            if (identities.hasIdentity(DEV_ACCOUNT)) identities.identityOf(DEV_ACCOUNT) else identities.createIdentity(DEV_ACCOUNT)
        } catch (e: Exception) {
            addLog("identity key failed: ${e.javaClass.simpleName}")
            null
        }
    }
    // Collect before Start: a chat that arrives while nobody collects is not ACKed.
    LaunchedEffect(network) {
        network.incoming.collect { message ->
            when (message) {
                is Incoming.Chat -> addLog("← ${nameOf(message.from)}: ${message.text}")
                is Incoming.Location -> addLog("← ${nameOf(message.from)}: location ${message.lat}, ${message.lon}")
            }
        }
    }
    LaunchedEffect(network) {
        network.deliveryReports.collect { report ->
            addLog(if (report.delivered) "✓✓ ${nameOf(report.to)} got ${report.messageId.take(8)}" else "✗ no ACK from ${nameOf(report.to)} for ${report.messageId.take(8)}")
        }
    }
    LaunchedEffect(network) { network.status.collect { addLog("status: ${it.label()}") } }

    val payload = me?.let { identities.qrPayload(DEV_ACCOUNT, myName.ifBlank { "Syna tester" }) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("Secure chat test (T2/T3)", style = MaterialTheme.typography.titleLarge)
            Text("This phone: ${me?.peerId?.hint ?: "creating key…"} · ${status.label()}", style = MaterialTheme.typography.bodyMedium)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (missing.isNotEmpty()) {
                    Button(onClick = { permissionLauncher.launch(missing.toTypedArray()) }) { Text("Grant ${missing.size} permission(s)") }
                }
                Button(
                    enabled = me != null && status !is NetworkStatus.Running,
                    onClick = {
                        network.stop()                       // a failed start stays "started": reset first
                        network.start(NetworkSession(DEV_ACCOUNT, DevContacts.trust))
                    },
                ) { Text("Start") }
                OutlinedButton(enabled = status !is NetworkStatus.Stopped, onClick = { network.stop() }) { Text("Stop") }
            }
        }

        item { Section("1 · My code") }
        item {
            OutlinedTextField(myName, { myName = it.take(64) }, label = { Text("My name in the code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (payload != null) {
                SelectionContainer {
                    Text(payload, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { clipboard(context).setPrimaryClip(ClipData.newPlainText("Syna code", payload)) }) { Text("Copy") }
                    OutlinedButton(onClick = {
                        val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, payload)
                        context.startActivity(Intent.createChooser(share, "Share my Syna code"))
                    }) { Text("Share") }
                }
            }
        }

        item { Section("2 · Add a friend") }
        item {
            OutlinedTextField(pasted, { pasted = it }, label = { Text("Their code (syna://v1/…)") }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    pasted = clipboard(context).primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                }) { Text("Paste") }
                Button(enabled = pasted.isNotBlank(), onClick = {
                    identities.parseQr(pasted.trim()).fold(
                        onSuccess = { invite ->
                            DevContacts.add(invite.identity, invite.displayName)
                            addLog("added ${invite.displayName} (${invite.identity.peerId.hint})")
                            pasted = ""
                        },
                        onFailure = { addLog("not a valid Syna code: ${it.message}") },
                    )
                }) { Text("Add") }
            }
        }

        item { Section("3 · Friends (tap one to chat)") }
        if (DevContacts.names.isEmpty()) item { Text("No friends yet.", style = MaterialTheme.typography.bodySmall) }
        items(DevContacts.names.keys.toList(), key = { it.value }) { peer ->
            val identity = DevContacts.identities.getValue(peer)
            val code = remember(peer) { identities.safetyCode(DEV_ACCOUNT, identity) }
            Text(
                "${if (peer == selected) "▶ " else ""}${nameOf(peer)} · ${peers[peer] ?: "not seen"} · safety $code",
                fontWeight = if (peer == selected) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.fillMaxWidth().clickable { selected = peer }.padding(vertical = 4.dp),
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(draft, { draft = it.take(Outgoing.Chat.MAX_CHAT_CHARS) }, label = { Text("Message") }, modifier = Modifier.weight(1f))
                Button(enabled = selected != null && draft.isNotBlank(), onClick = {
                    val to = selected ?: return@Button
                    val text = draft
                    draft = ""
                    scope.launch {
                        val result = network.send(to, Outgoing.Chat(UUID.randomUUID().toString(), text, System.currentTimeMillis()))
                        addLog("→ ${nameOf(to)}: $text  [$result]")
                    }
                }) { Text("Send") }
            }
        }

        item { Section("4 · Location (fixed test point until :core:sensors lands)") }
        item {
            val sharing by network.locationSharing.collectAsState()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = sharing, onCheckedChange = { network.setLocationSharing(it) })
                Text("Share")
                OutlinedButton(enabled = sharing, onClick = {
                    scope.launch {
                        val fix = Outgoing.Location(37.5665, 126.9780, 10f, System.currentTimeMillis())   // Seoul City Hall
                        val results = network.broadcastLocation(fix)
                        addLog("→ test location to ${results.size} friend(s): ${results.values.toSet()}")
                    }
                }) { Text("Send test fix") }
            }
        }

        item { Section("Log") }
        items(log) { line -> Text(line, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
    }
}

private const val DEV_ACCOUNT = "dev_t2"
private val TIME = DateTimeFormatter.ofPattern("HH:mm:ss")

/** Contacts for this screen only, kept for the app process. Room is M2's part of T2. */
private object DevContacts {
    val trust = FakeTrustStore()
    val names = mutableStateMapOf<PeerId, String>()
    val identities = mutableStateMapOf<PeerId, PublicIdentity>()

    fun add(identity: PublicIdentity, name: String) {
        trust.add(identity)
        identities[identity.peerId] = identity
        names[identity.peerId] = name
    }
}

@Composable
private fun Section(title: String) {
    HorizontalDivider()
    Text(title, style = MaterialTheme.typography.titleSmall)
}

/** Nearby's permissions, plus notifications so the "Syna is online" notification shows (API 33+). */
private fun missingPermissions(context: android.content.Context): List<String> = buildList {
    addAll(NearbyPermissions.missing(context))
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
        add(Manifest.permission.POST_NOTIFICATIONS)
    }
}

private fun clipboard(context: android.content.Context): ClipboardManager =
    context.getSystemService(ClipboardManager::class.java)

private fun NetworkStatus.label(): String = when (this) {
    NetworkStatus.Stopped -> "stopped"
    NetworkStatus.Running -> "running"
    NetworkStatus.BluetoothOff -> "Bluetooth is off"
    is NetworkStatus.MissingPermissions -> "missing ${permissions.size} permission(s)"
    is NetworkStatus.Failed -> "failed: $reason"
}
