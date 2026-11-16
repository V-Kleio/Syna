package com.lgtm.syna.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lgtm.core.network.api.PeerState
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.peerStateColor

/** Pill + dot showing a friend's connection state. */
@Composable
fun StatusChip(state: PeerState, modifier: Modifier = Modifier) {
    val color = peerStateColor(state)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.15f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(shape = CircleShape, color = color, modifier = Modifier.size(8.dp)) {}
            Text(Format.peerState(state), style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}

/**
 * Compact presence indicator for list rows (PLAN.md §2.3).
 *
 * The chat list uses a 10 dp rounded square instead of the [StatusChip] pill. The
 * optional [ring] (usually the card colour) is drawn outside [size], so the state
 * colour itself keeps the exact designed dimensions. [color] defaults to the
 * semantic peer-state colour, but the chat list passes the Stitch list palette.
 */
@Composable
fun PresenceDot(
    state: PeerState,
    modifier: Modifier = Modifier,
    size: Dp = 10.dp,
    shape: Shape = RoundedCornerShape(2.dp),
    ring: Color? = null,
    ringWidth: Dp = 2.dp,
    color: Color = peerStateColor(state),
) {
    val outerSize = if (ring != null) size + ringWidth * 2f else size
    Box(
        modifier = modifier
            .size(outerSize)
            .then(if (ring != null) Modifier.background(ring, shape) else Modifier)
            .padding(if (ring != null) ringWidth else 0.dp),
    ) {
        Box(Modifier.fillMaxSize().background(color, shape))
    }
}

@Preview(showBackground = true)
@Composable
private fun StatusChipPreview() {
    SynaTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusChip(PeerState.SECURED)
            StatusChip(PeerState.DISCOVERED)
            StatusChip(PeerState.LOST)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PresenceDotPreview() {
    SynaTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PresenceDot(PeerState.SECURED, ring = SynaSurface)
            PresenceDot(PeerState.DISCOVERED, ring = SynaSurface)
            PresenceDot(PeerState.LOST, ring = SynaSurface)
        }
    }
}
