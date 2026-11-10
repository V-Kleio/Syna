package com.lgtm.syna.ui.screen.radar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.model.PeerId
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.RadarView
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo

@Composable
fun RadarTab(container: AppContainer, onOpenFinder: (PeerId) -> Unit) {
    val vm: RadarViewModel = viewModel { RadarViewModel(container.network, container.heading, container.location) }
    val heading by vm.headingDeg.collectAsStateWithLifecycle()
    val my by vm.myLocation.collectAsStateWithLifecycle()
    val peers by vm.peers.collectAsStateWithLifecycle()
    val locations by vm.lastLocations.collectAsStateWithLifecycle()
    val blips = radarBlips(my, locations, peers)

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Find your friends", style = MaterialTheme.typography.titleMedium, color = SynaTextHi)
        Text(
            "Pick a friend to see distance, bearing and freshness.",
            style = MaterialTheme.typography.bodySmall,
            color = SynaTextLo,
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            vm.friends.forEach { friend ->
                Text(
                    friend.displayName,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SynaSurfaceHigh)
                        .clickable { onOpenFinder(friend.peerId) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    color = SynaTextHi,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        RadarView(friends = blips, headingDeg = heading, modifier = Modifier.fillMaxWidth().weight(1f))
    }
}
