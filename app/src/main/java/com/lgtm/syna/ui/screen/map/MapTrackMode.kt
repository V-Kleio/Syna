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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.model.FriendDirection
import com.lgtm.core.data.model.FriendFinderState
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
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import kotlin.math.abs

/** One-line guidance for the track header; honest about a missing fix. */
fun trackGuidance(direction: FriendDirection?, name: String): String {
    if (direction == null) return "Waiting for a live location fix"
    val bearing = direction.bearingDeg ?: return "Waiting for a live location fix"
    val rotation = direction.arrowRotationDeg
    if (rotation != null && abs(rotation) < 15f) return "You are facing $name"
    return "Face ${RadarMath.cardinal(bearing)}"
}

/**
 * Single-peer track mode for the Map tab. It is a state of the Map, not a route:
 * the bottom navigation stays visible and the exit control returns to the canvas.
 *
 * The radiant glow is driven by the finder's screen-relative arrow rotation, so
 * the aim already accounts for the phone's current heading.
 */
@Composable
fun MapTrackMode(
    friendId: UUID,
    contact: FriendContact?,
    peerState: PeerState,
    finder: Flow<FriendFinderState>,
    pingStatus: String?,
    onPing: () -> Unit,
    onOpenChat: (UUID) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by finder.collectAsStateWithLifecycle(initialValue = FriendFinderState())
    val direction = state.direction
    val lastFixAt = state.lastLocation?.receivedAtMs
    val accuracyM = state.lastLocation?.fix?.accuracyM
    val name = contact?.friend?.displayName ?: "Tracking"
    val haptics = Haptics.remember()
    val hasFix = direction?.arrowRotationDeg != null
    val isLost = peerState == PeerState.LOST || peerState == PeerState.NOT_MUTUAL

    Column(modifier.fillMaxSize().background(SynaBg)) {
        TrackHeader(
            name = name,
            canChat = contact != null,
            onExit = onExit,
            onChat = { onOpenChat(friendId) },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (contact == null) {
                UnknownPeerState(onExit = onExit)
            } else {
                TrackCompass(
                    direction = direction,
                    peerState = peerState,
                    lastFixAt = lastFixAt,
                )

                Text(
                    text = trackGuidance(direction, name),
                    style = SynaType.Body,
                    color = if (hasFix) SynaTextHi else SynaTextLo,
                    textAlign = TextAlign.Center,
                )

                TrackReadouts(direction = direction, accuracyM = accuracyM)

                if (isLost && lastFixAt != null && lastFixAt > 0L) {
                    Text(
                        text = "Last fix " +
                            Format.shortAgo(lastFixAt, System.currentTimeMillis()),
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
                        onOpenChat(friendId)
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
            Spacer(Modifier.height(96.dp))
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
private fun TrackCompass(
    direction: FriendDirection?,
    peerState: PeerState,
    lastFixAt: Long?,
) {
    // Live fixes arrive every few seconds; tween the arrow and distance so the
    // glow glides instead of jumping. The data source itself is untouched.
    val animatedRotation by animateFloatAsState(
        targetValue = direction?.arrowRotationDeg ?: 0f,
        animationSpec = tween(durationMillis = 600),
        label = "trackRotation",
    )
    val animatedDistance by animateFloatAsState(
        targetValue = (direction?.distanceM ?: 0.0).toFloat(),
        animationSpec = tween(durationMillis = 600),
        label = "trackDistance",
    )
    val distance = direction?.distanceM?.toFloat()
    val hasFix = direction?.arrowRotationDeg != null
    val freshness = remember(lastFixAt) { fixFreshness(lastFixAt) }

    RadiantGlow(
        bearingRelativeDeg = animatedRotation,
        distanceMeters = if (distance != null) animatedDistance else null,
        maxDistanceMeters = maxOf(distance ?: 0f, 75f),
        stateColor = peerStateColor(peerState),
        hasFix = hasFix,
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
private fun TrackReadouts(direction: FriendDirection?, accuracyM: Float?) {
    val animatedDistance by animateFloatAsState(
        targetValue = (direction?.distanceM ?: 0.0).toFloat(),
        animationSpec = tween(durationMillis = 600),
        label = "readoutDistance",
    )
    val animatedBearing by animateFloatAsState(
        targetValue = direction?.bearingDeg ?: 0f,
        animationSpec = tween(durationMillis = 600),
        label = "readoutBearing",
    )
    val distance = if (direction?.distanceM != null) {
        Format.distanceParts(animatedDistance.toDouble())
    } else {
        null
    }
    val bearing = if (direction?.bearingDeg != null) animatedBearing else null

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
            text = accuracyM?.let { "±${it.toInt()} m accuracy" } ?: "No accuracy reported",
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
