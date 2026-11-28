package com.lgtm.syna.ui.screen.map

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.fake.FakeFriend
import com.lgtm.syna.ui.components.RadarBlip
import com.lgtm.syna.ui.components.RadarView
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceLow
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.RadarMath
import com.lgtm.syna.ui.util.peerStateColor
import kotlin.math.abs

/**
 * A tracked peer resolved against the live fix/state streams.
 *
 * Distance and bearing are only populated when *both* the local fix and the
 * peer fix exist; the UI must never invent a range.
 */
data class TrackedPeer(
    val friend: FakeFriend,
    val state: PeerState,
    val fix: GeoFix?,
    val distanceMeters: Double?,
    val bearingDeg: Float?,
    val accuracyM: Float?,
) {
    val hasFix: Boolean get() = distanceMeters != null && bearingDeg != null
    val isLost: Boolean
        get() = state == PeerState.LOST || state == PeerState.NOT_MUTUAL
}

/**
 * Resolve [peerId] against the local contact list. Returns null when the peer is
 * not a known friend so the caller can show `Peer not found` without crashing.
 */
fun resolveTrackedPeer(
    peerId: PeerId,
    my: GeoFix?,
    friends: List<FakeFriend>,
    locations: Map<PeerId, GeoFix>,
    peers: Map<PeerId, PeerState>,
): TrackedPeer? {
    val friend = friends.firstOrNull { it.peerId == peerId } ?: return null
    val fix = locations[peerId]
    val distance = if (my != null && fix != null) RadarMath.distanceMeters(my, fix) else null
    val bearing = if (my != null && fix != null) RadarMath.bearingDeg(my, fix) else null
    return TrackedPeer(
        friend = friend,
        state = peers[peerId] ?: PeerState.LOST,
        fix = fix,
        distanceMeters = distance,
        bearingDeg = bearing,
        accuracyM = fix?.accuracyM,
    )
}

/** One-line guidance for the track header; honest about a missing fix. */
fun trackGuidance(peer: TrackedPeer?, headingDeg: Float): String {
    if (peer == null) return "Peer not found"
    val bearing = peer.bearingDeg ?: return "Waiting for a live location fix"
    val relative = RadarMath.relativeAngle(bearing, headingDeg)
    if (abs(relative) < 15f) return "You are facing ${peer.friend.displayName}"
    return "Face ${RadarMath.cardinalLong(bearing)}"
}

/**
 * Single-peer track mode for the Map tab. It is a state of the Map, not a route:
 * the bottom navigation stays visible and the exit control returns to the canvas.
 */
@Composable
fun MapTrackMode(
    peerId: PeerId,
    myLocation: GeoFix?,
    headingDeg: Float,
    friends: List<FakeFriend>,
    locations: Map<PeerId, GeoFix>,
    peers: Map<PeerId, PeerState>,
    pingStatus: String?,
    onPing: () -> Unit,
    onOpenChat: (PeerId) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val peer = resolveTrackedPeer(peerId, myLocation, friends, locations, peers)
    val name = peer?.friend?.displayName ?: peerId.hint

    Column(modifier.fillMaxSize().background(SynaBg)) {
        TrackHeader(
            name = name,
            canChat = peer != null,
            onExit = onExit,
            onChat = { onOpenChat(peerId) },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (peer == null) {
                UnknownPeerState(onExit = onExit)
            } else {
                TrackCompass(peer = peer, headingDeg = headingDeg)

                Text(
                    text = trackGuidance(peer, headingDeg),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = if (peer.hasFix) SynaTextHi else SynaTextLo,
                    textAlign = TextAlign.Center,
                )

                TrackReadouts(peer = peer)

                if (peer.isLost && peer.fix != null && peer.fix.fixTime > 0L) {
                    Text(
                        text = "Last fix " +
                            Format.shortAgo(peer.fix.fixTime, System.currentTimeMillis()),
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = SynaTextLo,
                    )
                }

                if (pingStatus != null) {
                    Text(
                        text = pingStatus,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = SynaGlowBright,
                    )
                }

                TrackActions(
                    onChat = { onOpenChat(peerId) },
                    onPing = onPing,
                )

                Box(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onExit)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "Back to map",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = SynaGlowBright,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

// ---------------------------------------------------------------------------
// Header
// ---------------------------------------------------------------------------

@Composable
private fun TrackHeader(
    name: String,
    canChat: Boolean,
    onExit: () -> Unit,
    onChat: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(SynaBg).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onExit)
                    .semantics { contentDescription = "Exit tracking" },
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.ArrowBack, size = 20.dp, tint = SynaTextHi)
            }
            Spacer(Modifier.size(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    fontSize = 20.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SynaTextHi,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Tracking · P2P",
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = SynaTealMuted,
                )
            }
            if (canChat) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onChat)
                        .semantics { contentDescription = "Open chat" },
                    contentAlignment = Alignment.Center,
                ) {
                    SynaGlyph(SynaGlyphKind.Chat, size = 20.dp, tint = SynaGlowBright)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Compass + readouts
// ---------------------------------------------------------------------------

@Composable
private fun TrackCompass(peer: TrackedPeer, headingDeg: Float) {
    val blips = if (peer.hasFix) {
        listOf(
            RadarBlip(
                bearingDeg = peer.bearingDeg ?: 0f,
                color = peerStateColor(peer.state),
                name = peer.friend.displayName,
                distanceMeters = peer.distanceMeters,
                peerId = peer.friend.peerId,
                selected = true,
            ),
        )
    } else {
        emptyList()
    }
    val maxDistance = maxOf(peer.distanceMeters ?: 0.0, 75.0)

    RadarView(
        friends = blips,
        headingDeg = headingDeg,
        modifier = Modifier
            .widthIn(max = 340.dp)
            .fillMaxWidth()
            .aspectRatio(1f),
        showTerrain = false,
        rings = listOf(0.907f, 0.667f, 0.413f),
        maxDistanceMeters = maxDistance,
        showSweep = true,
    )
}

@Composable
private fun TrackReadouts(peer: TrackedPeer) {
    val distance = peer.distanceMeters?.let { Format.distanceParts(it) }
    val bearing = peer.bearingDeg

    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Readout(
                label = "Distance",
                value = distance?.first ?: "—",
                unit = distance?.second,
                modifier = Modifier.weight(1f),
            )
            Readout(
                label = "Bearing",
                value = bearing?.let { Format.bearing(it).replace("°", "") } ?: "—",
                unit = bearing?.let { RadarMath.cardinal(it) },
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = peer.accuracyM?.let { "±${it.toInt()} m accuracy" } ?: "No accuracy reported",
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = SynaTextLo,
        )
    }
}

@Composable
private fun Readout(
    label: String,
    value: String,
    unit: String?,
    modifier: Modifier = Modifier,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = SynaTextLo,
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                fontSize = 32.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Bold,
                color = SynaTextHi,
            )
            if (unit != null) {
                Text(
                    text = unit,
                    modifier = Modifier.padding(start = 2.dp, bottom = 4.dp),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = SynaTextLo,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Actions + fallbacks
// ---------------------------------------------------------------------------

@Composable
private fun TrackActions(onChat: () -> Unit, onPing: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackButton(
            label = "Chat",
            container = SynaGlow,
            content = SynaOnBrightTeal,
            modifier = Modifier.weight(1f),
            onClick = onChat,
        )
        TrackButton(
            label = "Ping",
            container = SynaSurface,
            content = SynaTextHi,
            modifier = Modifier.weight(1f),
            border = true,
            onClick = onPing,
        )
    }
}

@Composable
private fun TrackButton(
    label: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    border: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(container)
            .then(if (border) Modifier.border(1.dp, SynaHairlineSoft, shape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = content,
            maxLines = 1,
        )
    }
}

@Composable
private fun UnknownPeerState(onExit: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SynaSurfaceLow)
            .border(1.dp, SynaHairlineSoft, RoundedCornerShape(12.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(48.dp).background(SynaSurfaceHigh, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            SynaGlyph(SynaGlyphKind.PersonOff, size = 24.dp, tint = SynaTextLo)
        }
        Text(
            text = "Peer not found",
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.SemiBold,
            color = SynaTextHi,
        )
        Text(
            text = "This node is not in your local contact list.",
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = SynaTextLo,
            textAlign = TextAlign.Center,
        )
        Box(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onExit)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(
                text = "Back to map",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                color = SynaGlowBright,
            )
        }
    }
}
