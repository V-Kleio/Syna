package com.lgtm.syna.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lgtm.core.network.api.PeerState
import com.lgtm.syna.ui.theme.SynaAmber
import com.lgtm.syna.ui.theme.SynaLine
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaMeshLine
import com.lgtm.syna.ui.theme.SynaOnAmber
import com.lgtm.syna.ui.theme.SynaOnGlow
import com.lgtm.syna.ui.theme.SynaSurfaceInset
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.util.Format

/**
 * A map pin for one friend (PLAN.md §2.4 / §3).
 *
 * Connected peers get an initials avatar with a teal state badge; nearby peers
 * use the amber proximity badge; lost peers are ghosted with a history label.
 * The viewport places this pin; it only owns its visual shell and label.
 */
@Composable
fun FriendPin(
    name: String,
    state: PeerState?,
    distanceMeters: Double?,
    modifier: Modifier = Modifier,
    avatarSize: Dp = 32.dp,
    focus: Boolean = false,
    lostAgo: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val lost = state == PeerState.LOST || state == PeerState.NOT_MUTUAL
    val distance = distanceMeters?.let { Format.distance(it).replace(" ", "") } ?: "—"
    val interactive = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    if (lost) {
        Column(
            modifier = modifier.then(interactive).alpha(0.7f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(28.dp).background(SynaMeshLine, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.PersonOff, size = 16.dp, tint = SynaLost)
            }
            Row(
                modifier = Modifier.padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                SynaGlyph(SynaGlyphKind.History, size = 11.dp, tint = SynaLost)
                Text(
                    text = "$name $distance",
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = SynaLost,
                    maxLines = 1,
                )
            }
            if (lostAgo != null) {
                Text(
                    text = lostAgo,
                    fontSize = 9.sp,
                    lineHeight = 12.sp,
                    color = SynaLost.copy(alpha = 0.8f),
                    maxLines = 1,
                )
            }
        }
        return
    }

    val accent: Color = if (state == PeerState.DISCOVERED) SynaAmber else SynaTealMuted
    val badgeTint: Color = if (state == PeerState.DISCOVERED) SynaOnAmber else SynaOnGlow
    val shellSize = if (focus) avatarSize + 4.dp else avatarSize

    Column(
        modifier = modifier.then(interactive),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            InitialsAvatar(
                name = name,
                size = shellSize,
                shape = CircleShape,
                background = SynaSurfaceInset,
                contentColor = SynaTextHi,
                ring = if (focus) accent.copy(alpha = 0.75f) else SynaLine.copy(alpha = 0.5f),
                ringWidth = if (focus) 2.dp else 1.dp,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(14.dp)
                    .background(accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(
                    kind = if (state == PeerState.DISCOVERED) SynaGlyphKind.Sensors else SynaGlyphKind.NearMe,
                    size = 10.dp,
                    tint = badgeTint,
                )
            }
        }
        Row(
            modifier = Modifier.padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(Modifier.size(6.dp).background(accent, CircleShape))
            Text(
                text = name,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
            )
            Text(
                text = distance,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = SynaTextLo,
                maxLines = 1,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF151922)
@Composable
private fun FriendPinPreview() {
    SynaTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            FriendPin(name = "Mina", state = PeerState.SECURED, distanceMeters = 84.0, focus = true)
            FriendPin(name = "Joon", state = PeerState.DISCOVERED, distanceMeters = 120.0)
            FriendPin(name = "Soren", state = PeerState.LOST, distanceMeters = 420.0, lostAgo = "34m ago")
        }
    }
}
