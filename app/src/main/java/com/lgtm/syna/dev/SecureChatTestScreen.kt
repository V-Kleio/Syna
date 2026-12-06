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
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lgtm.core.data.model.FriendDirections
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.Heading
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.NearbyPermissions
import com.lgtm.core.network.SynaNetworks
import com.lgtm.core.network.api.Incoming
import com.lgtm.core.network.api.LocationThrottle
import com.lgtm.core.network.api.NetworkSession
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.PublicIdentity
import com.lgtm.core.network.api.SendResult
import com.lgtm.core.network.fake.FakeTrustStore
import com.lgtm.core.sensors.FusedLocationSource
import com.lgtm.core.sensors.RotationHeadingSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.roundToInt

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
    val sharing by network.locationSharing.collectAsState()
    val log = remember { mutableStateListOf<String>() }

    // Step 11b: real GPS and compass. Friends' fixes are kept with the time WE received them (NFR-09).
    val location = remember { FusedLocationSource(context) }
    val compass = remember { RotationHeadingSource(context, location) }
    val throttle = remember { LocationThrottle() }
    var myFix by remember { mutableStateOf<GeoFix?>(null) }
    var myHeading by remember { mutableStateOf<Heading?>(null) }
    val friendFixes = remember { mutableStateMapOf<PeerId, Pair<Incoming.Location, Long>>() }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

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
                is Incoming.Location -> {
                    friendFixes[message.from] = message to System.currentTimeMillis()
                    addLog("← ${nameOf(message.from)}: location ± ${message.accuracyM.roundToInt()} m")
                }
                is Incoming.Attachment -> addLog(
                    "← ${nameOf(message.from)}: ${message.fileName} chunk ${message.index + 1}/${message.count}",
                )
                is Incoming.AttachmentReceipt -> addLog(
                    "← ${nameOf(message.from)}: file ${if (message.ok) "verified" else "rejected"}",
                )
            }
        }
    }
    LaunchedEffect(network) {
        network.deliveryReports.collect { report ->
            addLog(if (report.delivered) "✓✓ ${nameOf(report.to)} got ${report.messageId.take(8)}" else "✗ no ACK from ${nameOf(report.to)} for ${report.messageId.take(8)}")
        }
    }
    LaunchedEffect(network) { network.status.collect { addLog("status: ${it.secureTestLabel()}") } }
    LaunchedEffect(sharing) { if (sharing) throttle.reset() }        // first fix after switching on goes at once
    LaunchedEffect(missing) {
        if (!hasLocationPermission(context)) return@LaunchedEffect
        try {
            location.updates(intervalMs = 5_000).collect { fix ->
                myFix = fix
                val out = Outgoing.Location(fix.lat, fix.lon, fix.accuracyM, fix.fixTime)
                if (network.locationSharing.value && throttle.shouldSend(out, System.currentTimeMillis())) {
                    val results = network.broadcastLocation(out)
                    addLog("→ GPS fix ± ${fix.accuracyM.roundToInt()} m to ${results.count { it.value == SendResult.Sent }} friend(s)")
                }
            }
        } catch (e: SecurityException) {
            addLog("GPS: location permission missing")
        }
    }
    LaunchedEffect(Unit) {
        try {
            compass.heading().collect { myHeading = it }
        } catch (e: IllegalStateException) {
            addLog("compass: ${e.message}")
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }

    val payload = me?.let { identities.qrPayload(DEV_ACCOUNT, myName.ifBlank { "Syna tester" }) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("Secure chat test (T2/T3)", style = MaterialTheme.typography.titleLarge)
            Text("This phone: ${me?.peerId?.hint ?: "creating key…"} · ${status.secureTestLabel()}", style = MaterialTheme.typography.bodyMedium)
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
            Column(Modifier.fillMaxWidth().clickable { selected = peer }.padding(vertical = 4.dp)) {
                Text(
                    "${if (peer == selected) "▶ " else ""}${nameOf(peer)} · ${peers[peer] ?: "not seen"} · safety $code",
                    fontWeight = if (peer == selected) FontWeight.Bold else FontWeight.Normal,
                )
                friendFixes[peer]?.let { (theirs, receivedAt) -> FriendDirection(theirs, receivedAt, myFix, myHeading, now) }
            }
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

        item { Section("4 · Location (real GPS while Share is on; test fix for indoors)") }
        item {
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
private fun FriendDirection(theirs: Incoming.Location, receivedAt: Long, mine: GeoFix?, heading: Heading?, now: Long) {
    val age = DevGeo.formatAge((now - receivedAt).coerceAtLeast(0))
    if (mine == null) {
        Text("   their fix ± ${theirs.accuracyM.roundToInt()} m, received $age (no own GPS fix yet)", style = MaterialTheme.typography.bodySmall)
        return
    }
    val target = GeoFix(theirs.lat, theirs.lon, theirs.accuracyM, theirs.fixTime)
    val direction = FriendDirections.calculate(mine, target, heading)
    if (direction.hasCoarseFix) {
        Text("GPS accuracy too low for directions · received $age", style = MaterialTheme.typography.bodySmall)
        return
    }
    val bearing = if (direction.accuracyRadiiOverlap) {
        " · GPS accuracy areas overlap"
    } else {
        direction.bearingDeg?.let { " · bearing ${it.roundToInt() % 360}°" }.orEmpty()
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        direction.arrowRotationDeg?.let { rotation ->
            Text("↑", fontSize = 28.sp, modifier = Modifier.rotate(rotation))
        }
        Text(
            "${DevGeo.formatDistance(direction.distanceM)}$bearing · ${direction.combinedAccuracyM.roundToInt()} m combined GPS accuracy · received $age",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun Section(title: String) {
    HorizontalDivider()
    Text(title, style = MaterialTheme.typography.titleSmall)
}

/** Nearby's permissions, plus notifications so the "Syna is online" notification shows (API 33+). */
internal fun missingPermissions(context: android.content.Context): List<String> = buildList {
    addAll(NearbyPermissions.missing(context))
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
        add(Manifest.permission.POST_NOTIFICATIONS)
    }
}

private fun clipboard(context: android.content.Context): ClipboardManager =
    context.getSystemService(ClipboardManager::class.java)

internal fun NetworkStatus.secureTestLabel(): String = when (this) {
    NetworkStatus.Stopped -> "stopped"
    NetworkStatus.Running -> "running"
    NetworkStatus.BluetoothOff -> "Bluetooth is off. Turn it on and try again."
    is NetworkStatus.MissingPermissions -> "missing ${permissions.size} permission(s)"
    is NetworkStatus.Failed -> "failed: $reason"
}
