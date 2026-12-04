package com.lgtm.syna.ui.screen.map

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PeerState
import com.lgtm.syna.ui.components.RadiantGlow
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.components.SynaState
import com.lgtm.syna.ui.components.SynaStateKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.Haptics
import com.lgtm.syna.ui.util.RadarMath
import com.lgtm.syna.ui.util.peerStateColor
import java.util.UUID
import kotlin.math.abs

/**
 * A tracked peer resolved against the live fix/state streams.
 *
 * Distance and bearing are only populated when *both* the local fix and the
 * peer fix exist; the UI must never invent a range.
 */
data class TrackedPeer(
    val contact: FriendContact,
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
    friends: List<FriendContact>,
    locations: Map<PeerId, GeoFix>,
    peers: Map<PeerId, PeerState>,
): TrackedPeer? {
    val contact = friends.firstOrNull { it.activePeerId == peerId } ?: return null
    val fix = locations[peerId]
    val distance = if (my != null && fix != null) RadarMath.distanceMeters(my, fix) else null
    val bearing = if (my != null && fix != null) RadarMath.bearingDeg(my, fix) else null
    return TrackedPeer(
        contact = contact,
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
    if (abs(relative) < 15f) return "You are facing ${peer.contact.friend.displayName}"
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
    friends: List<FriendContact>,
    locations: Map<PeerId, GeoFix>,
    peers: Map<PeerId, PeerState>,
    pingStatus: String?,
    onPing: () -> Unit,
    onOpenChat: (UUID) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val peer = resolveTrackedPeer(peerId, myLocation, friends, locations, peers)
    val friendId = peer?.contact?.friend?.friendId
    val name = peer?.contact?.friend?.displayName ?: peerId.hint
    val haptics = Haptics.remember()

    Column(modifier.fillMaxSize().background(SynaBg)) {
        TrackHeader(
            name = name,
            canChat = friendId != null,
            onExit = onExit,
            onChat = { friendId?.let(onOpenChat) },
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
                    style = SynaType.Body,
                    color = if (peer.hasFix) SynaTextHi else SynaTextLo,
                    textAlign = TextAlign.Center,
                )

                TrackReadouts(peer = peer)

                if (peer.isLost && peer.fix != null && peer.fix.fixTime > 0L) {
                    Text(
                        text = "Last fix " +
                            Format.shortAgo(peer.fix.fixTime, System.currentTimeMillis()),
                        style = SynaType.Caption,
                        color = SynaTextLo,
                    )
                }

                if (pingStatus != null) {
                    Text(
                        text = pingStatus,
                        style = SynaType.Caption,
                        color = SynaGlowBright,
                    )
                }

                TrackActions(
                    onChat = {
                        haptics.tap()
                        friendId?.let(onOpenChat)
                    },
                    onPing = {
                        haptics.confirm()
                        onPing()
                    },
                )

                Box(
                    Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onExit)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Back to map",
                        style = SynaType.Label,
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
                    style = SynaType.Title,
                    color = SynaTextHi,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Tracking · P2P",
                    style = SynaType.Caption,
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
    // Live fixes arrive every few seconds; tween the bearing and distance so the
    // glow glides instead of jumping. The data source itself is untouched.
    val animatedBearing by animateFloatAsState(
        targetValue = peer.bearingDeg ?: 0f,
        animationSpec = tween(durationMillis = 600),
        label = "trackBearing",
    )
    val animatedDistance by animateFloatAsState(
        targetValue = (peer.distanceMeters ?: 0.0).toFloat(),
        animationSpec = tween(durationMillis = 600),
        label = "trackDistance",
    )
    val relative = if (peer.hasFix) {
        RadarMath.relativeAngle(animatedBearing, headingDeg)
    } else {
        0f
    }
    val maxDistance = maxOf(peer.distanceMeters ?: 0.0, 75.0).toFloat()
    val freshness = remember(peer.fix?.fixTime) { fixFreshness(peer.fix?.fixTime) }

    RadiantGlow(
        bearingRelativeDeg = relative,
        distanceMeters = if (peer.hasFix) animatedDistance else null,
        maxDistanceMeters = maxDistance,
        stateColor = peerStateColor(peer.state),
        hasFix = peer.hasFix,
        freshness = freshness,
        modifier = Modifier
            .widthIn(max = 340.dp)
            .fillMaxWidth()
            .aspectRatio(1f),
    )
}

/** 1.0 for a fresh fix, fading to 0.25 once it is more than ~90 s old. */
private fun fixFreshness(fixTime: Long?): Float {
    if (fixTime == null || fixTime <= 0L) return 1f
    val age = (System.currentTimeMillis() - fixTime).coerceAtLeast(0L)
    return when {
        age < 15_000L -> 1f
        age > 90_000L -> 0.25f
        else -> 1f - ((age - 15_000f) / 75_000f) * 0.75f
    }
}

@Composable
private fun TrackReadouts(peer: TrackedPeer) {
    val animatedDistance by animateFloatAsState(
        targetValue = (peer.distanceMeters ?: 0.0).toFloat(),
        animationSpec = tween(durationMillis = 600),
        label = "readoutDistance",
    )
    val animatedBearing by animateFloatAsState(
        targetValue = peer.bearingDeg ?: 0f,
        animationSpec = tween(durationMillis = 600),
        label = "readoutBearing",
    )
    val distance = if (peer.distanceMeters != null) {
        Format.distanceParts(animatedDistance.toDouble())
    } else {
        null
    }
    val bearing = if (peer.bearingDeg != null) animatedBearing else null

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
            style = SynaType.Caption,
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
            style = SynaType.Caption,
            color = SynaTextLo,
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = SynaType.DisplayNumber,
                color = SynaTextHi,
            )
            if (unit != null) {
                Text(
                    text = unit,
                    modifier = Modifier.padding(start = 2.dp, bottom = 4.dp),
                    style = SynaType.MonoMeta,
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
            container = SynaGlowBright,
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
            style = SynaType.Label,
            color = content,
            maxLines = 1,
        )
    }
}

@Composable
private fun UnknownPeerState(onExit: () -> Unit) {
    SynaState(
        kind = SynaStateKind.Empty,
        title = "Peer not found",
        body = "This node is not in your local contact list.",
        actionLabel = "Back to map",
        onAction = onExit,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 48.dp),
    )
}
