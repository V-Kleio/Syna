package com.lgtm.syna.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lgtm.core.network.api.PeerState
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.peerStateColor

/** A friend row: state dot, name, and a distance badge. */
@Composable
fun FriendPin(
    name: String,
    state: PeerState?,
    distanceMeters: Double?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = state?.let(::peerStateColor) ?: SynaTextLo,
            modifier = Modifier.size(12.dp),
        ) {}
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, color = SynaTextHi)
            if (state != null) {
                Text(Format.peerState(state), style = MaterialTheme.typography.labelSmall, color = SynaTextLo)
            }
        }
        if (distanceMeters != null) {
            Surface(shape = RoundedCornerShape(50), color = SynaSurface) {
                Text(
                    Format.distance(distanceMeters),
                    style = MaterialTheme.typography.labelMedium,
                    color = SynaTextHi,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FriendPinPreview() {
    SynaTheme {
        Column {
            FriendPin(name = "Rafael", state = PeerState.SECURED, distanceMeters = 84.0)
            FriendPin(name = "Ahsan", state = PeerState.DISCOVERED, distanceMeters = 120.0)
            FriendPin(name = "Mina", state = PeerState.LOST, distanceMeters = null)
        }
    }
}
