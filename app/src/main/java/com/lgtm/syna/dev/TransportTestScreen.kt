package com.lgtm.syna.dev

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.lgtm.core.network.InternalSynaApi
import com.lgtm.core.network.NearbyPermissions
import com.lgtm.core.network.transport.Endpoint
import com.lgtm.core.network.transport.EndpointState
import com.lgtm.core.network.transport.NearbyTransport
import com.lgtm.core.network.transport.TransportEvent
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.random.Random

/**
 * Debug screen for acceptance test T1 (plan section 10.3): two phones in airplane mode
 * exchange plain "hello" BYTES payloads over Nearby. No crypto, no friends, no API layer.
 *
 * Owned by M1. Not a product screen; M3 can delete it once W2 is done.
 */
@OptIn(InternalSynaApi::class)
@Composable
fun TransportTestScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val transport = remember { NearbyTransport(context.applicationContext) }
    val localName = rememberSaveable { defaultLocalName() }

    val running by transport.isRunning.collectAsState()
    val endpoints by transport.endpoints.collectAsState()
    val connected = endpoints.values.filter { it.state == EndpointState.CONNECTED }

    val log = remember { mutableStateListOf<String>() }
    var helloCount by remember { mutableIntStateOf(0) }
    var missing by remember { mutableStateOf(NearbyPermissions.missing(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { missing = NearbyPermissions.missing(context) }

    fun addLog(line: String) {
        log.add(0, "${LocalTime.now().format(TIME)}  $line")
        if (log.size > 300) log.removeAt(log.lastIndex)
    }

    LaunchedEffect(transport) {
        transport.events.collect { event -> addLog(describe(event, transport.endpoints.value)) }
    }
    DisposableEffect(transport) {
        onDispose { transport.close() }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Raw transport test (T1)", style = MaterialTheme.typography.titleLarge)
        Text("This phone: $localName", style = MaterialTheme.typography.bodyMedium)
        Text(
            "Airplane mode on, then turn Bluetooth back on. Keep Location on. Press Start on both phones.",
            style = MaterialTheme.typography.bodySmall,
        )

        if (missing.isNotEmpty()) {
            Button(onClick = { permissionLauncher.launch(missing.toTypedArray()) }) {
                Text("Grant ${missing.size} permission(s)")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = !running && missing.isEmpty(),
                onClick = { scope.launch { transport.start(localName) } },
            ) { Text("Start") }

            OutlinedButton(enabled = running, onClick = { transport.stop() }) { Text("Stop") }

            Button(
                enabled = connected.isNotEmpty(),
                onClick = {
                    helloCount += 1
                    val text = "hello #$helloCount from $localName"
                    scope.launch {
                        connected.forEach { endpoint ->
                            transport.send(endpoint.id, text.encodeToByteArray())
                                .onSuccess { addLog("TX -> ${endpoint.name}: $text") }
                        }
                    }
                },
            ) { Text("Send hello") }
        }

        Text("Endpoints", style = MaterialTheme.typography.titleSmall)
        if (endpoints.isEmpty()) {
            Text(if (running) "Searching..." else "Not running", style = MaterialTheme.typography.bodySmall)
        }
        endpoints.values.sortedBy { it.name }.forEach { endpoint ->
            val range = if (endpoint.visible) "" else " (connected, not seen by discovery)"
            Text("- ${endpoint.name}: ${endpoint.state}$range", style = MaterialTheme.typography.bodyMedium)
        }

        HorizontalDivider()
        Text("Log (newest first)", style = MaterialTheme.typography.titleSmall)
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(log) { line ->
                Text(line, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

/** Readable, distinct per phone, e.g. "Syna-Pixel8-417". The tie-break compares these names. */
private fun defaultLocalName(): String {
    val model = Build.MODEL.filter { it.isLetterOrDigit() }.take(8).ifEmpty { "Phone" }
    return "Syna-$model-${Random.nextInt(100, 1000)}"
}

@OptIn(InternalSynaApi::class)
private fun describe(event: TransportEvent, endpoints: Map<String, Endpoint>): String {
    fun name(id: String) = endpoints[id]?.name ?: id
    return when (event) {
        is TransportEvent.Started -> "started as ${event.localName}"
        TransportEvent.Stopped -> "stopped"
        is TransportEvent.EndpointFound -> "found ${event.name}"
        is TransportEvent.EndpointLost -> "lost ${name(event.endpointId)}"
        is TransportEvent.Connected -> "CONNECTED to ${event.name}"
        is TransportEvent.ConnectionFailed -> "connect to ${name(event.endpointId)} failed: ${event.reason}"
        is TransportEvent.Disconnected -> "disconnected from ${name(event.endpointId)}"
        is TransportEvent.BytesReceived -> "RX <- ${name(event.endpointId)}: ${event.bytes.decodeToString()}"
        is TransportEvent.Error -> "ERROR ${event.message}"
    }
}
