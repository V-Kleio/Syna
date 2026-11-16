package com.lgtm.syna.ui.screen.radar

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PeerState
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.InitialsAvatar
import com.lgtm.syna.ui.components.RadarBlip
import com.lgtm.syna.ui.components.RadarView
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaBgDeep
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaLine
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaMeshLine
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurfaceContainer
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaSurfaceLow
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.RadarMath
import com.lgtm.syna.ui.util.peerStateColor
import kotlin.math.roundToInt

@Composable
fun RadarTab(
    container: AppContainer,
    onOpenFinder: (PeerId) -> Unit,
    onOpenChat: (PeerId) -> Unit,
) {
    val vm: RadarViewModel = viewModel { RadarViewModel(container.network, container.heading, container.location) }
    val heading by vm.headingDeg.collectAsStateWithLifecycle()
    val my by vm.myLocation.collectAsStateWithLifecycle()
    val peers by vm.peers.collectAsStateWithLifecycle()
    val locations by vm.lastLocations.collectAsStateWithLifecycle()
    val pingStatus by vm.pingStatus.collectAsStateWithLifecycle()

    var selectedValue by rememberSaveable { mutableStateOf<String?>(null) }
    var showTerrain by rememberSaveable { mutableStateOf(true) }
    var muted by rememberSaveable { mutableStateOf(false) }

    val radarPeers = radarPeers(my, vm.friends, locations, peers)
    val selected = radarPeers.firstOrNull { it.friend.peerId.value == selectedValue }
        ?: radarPeers.firstOrNull { it.state == PeerState.SECURED }
        ?: radarPeers.firstOrNull()
    val maxDistance = radarPeers.mapNotNull { it.distanceMeters }.maxOrNull()
    val inRange = radarPeers.count {
        it.state == PeerState.SECURED || it.state == PeerState.CONNECTING || it.state == PeerState.DISCOVERED
    }

    val blips = radarPeers.map { peer ->
        RadarBlip(
            bearingDeg = peer.bearingDeg ?: 0f,
            color = peerStateColor(peer.state),
            name = peer.friend.displayName,
            distanceMeters = peer.distanceMeters,
            peerId = peer.friend.peerId,
            selected = peer.friend.peerId == selected?.friend?.peerId,
        )
    }

    Column(Modifier.fillMaxSize().background(SynaBgDeep)) {
        RadarHeader(
            showTerrain = showTerrain,
            onToggleTerrain = { showTerrain = !showTerrain },
        )

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            NearbyDevicesRow(inRange = inRange)
            PeerPillRow(
                peers = radarPeers,
                selected = selected,
                onSelect = { selectedValue = it.friend.peerId.value },
            )
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                RadarView(
                    friends = blips,
                    headingDeg = heading,
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    showTerrain = showTerrain,
                    maxDistanceMeters = maxDistance,
                    onBlipClick = { blip -> blip.peerId?.let { selectedValue = it.value } },
                )
            }
            RadarTelemetryCard(
                peer = selected,
                onGuide = { selected?.let { onOpenFinder(it.friend.peerId) } },
            )
            if (pingStatus != null) {
                Text(
                    text = pingStatus ?: "",
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = SynaGlowBright,
                )
            }
            RadarActions(
                peer = selected,
                muted = muted,
                onToggleMute = { muted = !muted },
                onPing = { vm.ping() },
                onFind = { selected?.let { onOpenFinder(it.friend.peerId) } },
                onChat = { selected?.let { onOpenChat(it.friend.peerId) } },
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

// ---------------------------------------------------------------------------
// Header
// ---------------------------------------------------------------------------

@Composable
private fun RadarHeader(showTerrain: Boolean, onToggleTerrain: () -> Unit) {
    var tuneOpen by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .shadow(8.dp)
            .background(SynaBgDeep.copy(alpha = 0.90f))
            .statusBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(32.dp).background(SynaMeshLine, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.Compass, size = 18.dp, tint = SynaGlowBright)
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Spatial Radar",
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.40f).sp,
                    color = SynaTextHi,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PulsingDot()
                    Text(
                        text = "UWB ACTIVE · P2P MESH",
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.5.sp,
                        color = SynaTextLo,
                    )
                }
            }
            HeaderCircleButton(
                kind = SynaGlyphKind.Layers,
                onClick = onToggleTerrain,
                tint = if (showTerrain) SynaGlowBright else SynaTextLo,
            )
            Spacer(Modifier.width(4.dp))
            Box {
                HeaderCircleButton(
                    kind = SynaGlyphKind.Tune,
                    onClick = { tuneOpen = !tuneOpen },
                )
                DropdownMenu(
                    expanded = tuneOpen,
                    onDismissRequest = { tuneOpen = false },
                    containerColor = SynaSurfaceHigh,
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Terrain contours",
                                fontSize = 13.sp,
                                color = SynaTextHi,
                            )
                        },
                        onClick = {
                            onToggleTerrain()
                            tuneOpen = false
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Using device heading",
                                fontSize = 12.sp,
                                color = SynaTextLo,
                            )
                        },
                        enabled = false,
                        onClick = {},
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            InitialsAvatar(
                name = "You",
                size = 32.dp,
                background = SynaSurfaceHigh,
                contentColor = SynaTextHi,
                ring = SynaSurfaceHighest,
                ringWidth = 1.dp,
            )
        }
    }
}

@Composable
private fun HeaderCircleButton(
    kind: SynaGlyphKind,
    onClick: () -> Unit,
    tint: Color = SynaTextLo,
) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(SynaSurfaceContainer)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(kind, size = 18.dp, tint = tint)
    }
}

@Composable
private fun PulsingDot() {
    val transition = rememberInfiniteTransition(label = "radar-pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_200),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "radar-pulse-alpha",
    )
    Box(Modifier.size(6.dp).alpha(pulse).background(SynaGlowBright, CircleShape))
}

// ---------------------------------------------------------------------------
// Peer pills
// ---------------------------------------------------------------------------

@Composable
private fun NearbyDevicesRow(inRange: Int) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "Nearby Devices",
            modifier = Modifier.weight(1f),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.3.sp,
            color = SynaTextLo,
        )
        Text(
            text = "$inRange in range",
            fontSize = 11.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = SynaGlowBright,
        )
    }
}

@Composable
private fun PeerPillRow(
    peers: List<RadarPeer>,
    selected: RadarPeer?,
    onSelect: (RadarPeer) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        peers.forEach { peer ->
            val isSelected = peer.friend.peerId == selected?.friend?.peerId
            val shape = RoundedCornerShape(8.dp)
            Row(
                modifier = Modifier
                    .clip(shape)
                    .background(if (isSelected) SynaMeshLine else SynaSurfaceLow.copy(alpha = 0.70f))
                    .border(
                        1.dp,
                        if (isSelected) SynaGlowBright.copy(alpha = 0.40f) else SynaLine.copy(alpha = 0.30f),
                        shape,
                    )
                    .clickable { onSelect(peer) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    InitialsAvatar(
                        name = peer.friend.displayName,
                        size = 20.dp,
                        shape = RoundedCornerShape(4.dp),
                        background = SynaSurfaceHigh,
                        contentColor = SynaTextHi,
                        ring = if (isSelected) {
                            SynaGlowBright.copy(alpha = 0.80f)
                        } else {
                            SynaLine.copy(alpha = 0.60f)
                        },
                        ringWidth = 1.dp,
                    )
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .size(6.dp)
                            .background(peerStateColor(peer.state), CircleShape),
                    )
                }
                Text(
                    text = peer.friend.displayName,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isSelected) SynaTextHi else SynaTextLo,
                    maxLines = 1,
                )
                Text(
                    text = peer.distanceMeters?.let { Format.distance(it).replace(" ", "") } ?: "—",
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = if (isSelected) SynaGlowBright else SynaLost,
                    maxLines = 1,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Telemetry
// ---------------------------------------------------------------------------

@Composable
private fun RadarTelemetryCard(peer: RadarPeer?, onGuide: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val parts = peer?.distanceMeters?.let { Format.distanceParts(it) }
    val bearing = peer?.bearingDeg

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SynaSurfaceLow.copy(alpha = 0.70f))
            .border(1.dp, SynaLine.copy(alpha = 0.20f), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                TelemetryLabel(text = "Distance", kind = SynaGlyphKind.NearMe)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = parts?.first ?: "—",
                        fontSize = 32.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5f).sp,
                        color = SynaTextHi,
                    )
                    parts?.second?.let { unit ->
                        Text(
                            text = unit,
                            modifier = Modifier.padding(start = 2.dp, bottom = 2.dp),
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = SynaTextLo,
                        )
                    }
                    peer?.accuracyM?.let { accuracy ->
                        Text(
                            text = " ±${accuracy.roundToInt()}m",
                            modifier = Modifier.padding(start = 6.dp, bottom = 3.dp),
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = SynaLost,
                        )
                    }
                }
            }
            Box(
                Modifier
                    .padding(horizontal = 12.dp)
                    .width(1.dp)
                    .height(36.dp)
                    .background(SynaLine.copy(alpha = 0.30f)),
            )
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                TelemetryLabel(text = "Bearing", kind = SynaGlyphKind.Navigation, iconEnd = true)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = bearing?.let { Format.bearing(it) } ?: "—",
                        fontSize = 32.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5f).sp,
                        color = SynaTextHi,
                    )
                    Text(
                        text = " " + (bearing?.let { RadarMath.cardinal(it) } ?: "—"),
                        modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SynaGlowBright,
                    )
                }
            }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(SynaLine.copy(alpha = 0.20f)),
        )

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            PulsingDot()
            Text(
                text = "Direct precision line locked",
                modifier = Modifier.padding(start = 6.dp).weight(1f),
                fontSize = 11.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                color = SynaTextLo,
                maxLines = 1,
            )
            GuidePill(name = peer?.friend?.displayName, onClick = onGuide)
        }
    }
}

@Composable
private fun TelemetryLabel(
    text: String,
    kind: SynaGlyphKind,
    iconEnd: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (!iconEnd) {
            SynaGlyph(kind, size = 14.dp, tint = SynaGlowBright)
        }
        Text(
            text = text.uppercase(),
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            color = SynaLost,
        )
        if (iconEnd) {
            SynaGlyph(kind, size = 14.dp, tint = SynaGlowBright)
        }
    }
}

@Composable
private fun GuidePill(name: String?, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(SynaGlowBright.copy(alpha = 0.10f))
            .border(1.dp, SynaGlowBright.copy(alpha = 0.30f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = "Guide to ${name ?: "peer"}",
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = SynaGlowBright,
            maxLines = 1,
        )
        SynaGlyph(SynaGlyphKind.ChevronRight, size = 12.dp, tint = SynaGlowBright)
    }
}

// ---------------------------------------------------------------------------
// Actions
// ---------------------------------------------------------------------------

@Composable
private fun RadarActions(
    peer: RadarPeer?,
    muted: Boolean,
    onToggleMute: () -> Unit,
    onPing: () -> Unit,
    onFind: () -> Unit,
    onChat: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(48.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActionIconButton(
            kind = SynaGlyphKind.Volume,
            tint = if (muted) SynaLost else SynaTextLo,
            onClick = onToggleMute,
        )
        ActionTextButton(
            label = "Ping",
            kind = SynaGlyphKind.CellTower,
            weight = 1f,
            container = SynaMeshLine,
            content = SynaTextHi,
            iconTint = SynaGlowBright,
            onClick = onPing,
        )
        ActionTextButton(
            label = "Find ${peer?.friend?.displayName ?: "peer"}",
            kind = SynaGlyphKind.Compass,
            weight = 1.4f,
            container = SynaGlowBright,
            content = SynaOnBrightTeal,
            iconTint = SynaOnBrightTeal,
            bold = true,
            onClick = onFind,
        )
        ActionIconButton(
            kind = SynaGlyphKind.Chat,
            tint = SynaGlowBright,
            onClick = onChat,
        )
    }
}

@Composable
private fun ActionIconButton(kind: SynaGlyphKind, tint: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .background(SynaSurfaceContainer)
            .border(1.dp, SynaLine.copy(alpha = 0.30f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(kind, size = 20.dp, tint = tint)
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ActionTextButton(
    label: String,
    kind: SynaGlyphKind,
    weight: Float,
    container: Color,
    content: Color,
    iconTint: Color,
    onClick: () -> Unit,
    bold: Boolean = false,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight()
            .clip(shape)
            .background(container)
            .then(
                if (container == SynaGlowBright) {
                    Modifier
                } else {
                    Modifier.border(1.dp, SynaLine.copy(alpha = 0.30f), shape)
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SynaGlyph(kind, size = 18.dp, tint = iconTint)
        Text(
            text = label,
            modifier = Modifier.padding(start = 6.dp),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
