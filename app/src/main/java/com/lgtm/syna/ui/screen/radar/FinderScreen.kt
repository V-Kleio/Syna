package com.lgtm.syna.ui.screen.radar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PeerState
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.FreshnessLabel
import com.lgtm.syna.ui.components.GlowEdge
import com.lgtm.syna.ui.components.RadarBlip
import com.lgtm.syna.ui.components.RadarView
import com.lgtm.syna.ui.components.StatReadout
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.RadarMath
import com.lgtm.syna.ui.util.peerStateColor
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinderScreen(container: AppContainer, peer: PeerId, onBack: () -> Unit) {
    val vm: RadarViewModel = viewModel { RadarViewModel(container.network, container.heading, container.location) }
    val heading by vm.headingDeg.collectAsStateWithLifecycle()
    val my by vm.myLocation.collectAsStateWithLifecycle()
    val peers by vm.peers.collectAsStateWithLifecycle()
    val locations by vm.lastLocations.collectAsStateWithLifecycle()

    val friend = vm.friends.firstOrNull { it.peerId == peer }
    val fix = locations[peer]
    val state = peers[peer]
    val myFix = my
    val bearing = if (myFix != null && fix != null) RadarMath.bearingDeg(myFix, fix) else 0f
    val distance = if (myFix != null && fix != null) RadarMath.distanceMeters(myFix, fix) else null
    val rel = RadarMath.relativeAngle(bearing, heading)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Find ${friend?.displayName ?: peer.hint}") },
                navigationIcon = { IconButton(onClick = onBack) { Text("‹") } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            GlowEdge(relativeAngleDeg = rel, modifier = Modifier.fillMaxSize())
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    if (abs(rel) < 15f) "Turn toward the glow" else "Face ${Format.bearing(bearing)} ↗",
                    style = MaterialTheme.typography.titleMedium,
                    color = SynaTextHi,
                )
                RadarView(
                    friends = listOf(RadarBlip(bearing, peerStateColor(state ?: PeerState.LOST))),
                    headingDeg = heading,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
                val (value, unit) = distance?.let { Format.distanceParts(it) } ?: ("--" to null)
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    StatReadout(label = "Distance", value = value, unit = unit)
                    StatReadout(label = "Bearing", value = String.format(Locale.US, "%03.0f", bearing), unit = "°")
                }
                FreshnessLabel(fixTime = fix?.fixTime ?: 0L)
            }
        }
    }
}
