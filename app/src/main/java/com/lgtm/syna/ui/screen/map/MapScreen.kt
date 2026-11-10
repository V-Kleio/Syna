package com.lgtm.syna.ui.screen.map

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.model.PeerId
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.CompassRing
import com.lgtm.syna.ui.components.FriendPin
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.util.RadarMath

@Composable
fun MapTab(container: AppContainer, onOpenFinder: (PeerId) -> Unit) {
    val vm: MapViewModel = viewModel { MapViewModel(container.network, container.location, container.heading) }
    val my by vm.myLocation.collectAsStateWithLifecycle()
    val peers by vm.peers.collectAsStateWithLifecycle()
    val locations by vm.lastLocations.collectAsStateWithLifecycle()
    val heading by vm.headingDeg.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CompassRing(headingDeg = heading, modifier = Modifier.size(64.dp))
            Column {
                Text("Offline map", style = MaterialTheme.typography.titleMedium, color = SynaTextHi)
                Text(
                    "${locations.size} friend${if (locations.size == 1) "" else "s"} nearby",
                    style = MaterialTheme.typography.bodySmall,
                    color = SynaTextLo,
                )
            }
        }
        Text(
            "MapLibre tiles land in W3 — showing last-known locations.",
            style = MaterialTheme.typography.bodySmall,
            color = SynaTextLo,
        )
        LazyColumn(Modifier.weight(1f)) {
            items(vm.friends, key = { it.peerId.value }) { friend ->
                val fix = locations[friend.peerId]
                val myFix = my
                val distance = if (myFix != null && fix != null) RadarMath.distanceMeters(myFix, fix) else null
                FriendPin(
                    name = friend.displayName,
                    state = peers[friend.peerId],
                    distanceMeters = distance,
                    modifier = Modifier.clickable { onOpenFinder(friend.peerId) },
                )
            }
        }
    }
}
