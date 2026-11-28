package com.lgtm.syna.ui.screen.map

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.fake.FakeFriend
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.FriendPin
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairline
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaMeshLine
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceBright
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceLow
import com.lgtm.syna.ui.theme.SynaTealDeep
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.RadarMath

@Composable
fun MapTab(
    container: AppContainer,
    onOpenChat: (PeerId) -> Unit,
    onOpenPair: () -> Unit,
    trackRequest: PeerId? = null,
    onTrackRequestConsumed: () -> Unit = {},
) {
    val vm: MapViewModel = viewModel { MapViewModel(container.network, container.location, container.heading) }
    val my by vm.myLocation.collectAsStateWithLifecycle()
    val peers by vm.peers.collectAsStateWithLifecycle()
    val locations by vm.lastLocations.collectAsStateWithLifecycle()
    val heading by vm.headingDeg.collectAsStateWithLifecycle()
    val pingStatus by vm.pingStatus.collectAsStateWithLifecycle()

    var trackedPeer by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedValue by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(trackRequest) {
        if (trackRequest != null) {
            trackedPeer = trackRequest.value
            onTrackRequestConsumed()
        }
    }

    BackHandler(enabled = trackedPeer != null) {
        trackedPeer = null
    }

    val trackedId = trackedPeer
    if (trackedId != null) {
        MapTrackMode(
            peerId = PeerId(trackedId),
            myLocation = my,
            headingDeg = heading,
            friends = vm.friends,
            locations = locations,
            peers = peers,
            pingStatus = pingStatus,
            onPing = { vm.ping() },
            onOpenChat = onOpenChat,
            onExit = { trackedPeer = null },
        )
        return
    }

    val myFix = my
    val maxMeters = vm.friends
        .mapNotNull { friend ->
            val fix = locations[friend.peerId]
            if (myFix != null && fix != null) RadarMath.distanceMeters(myFix, fix) else null
        }
        .maxOrNull()
        ?: 1.0

    val pins = vm.friends.mapIndexed { index, friend ->
        val fix = locations[friend.peerId]
        val distance = if (myFix != null && fix != null) RadarMath.distanceMeters(myFix, fix) else null
        val bearing = if (myFix != null && fix != null) RadarMath.bearingDeg(myFix, fix) else null
        val position = if (bearing != null && distance != null) {
            RadarMath.projectToMap(bearing, distance, maxMeters)
        } else {
            FALLBACK_ANCHORS[index % FALLBACK_ANCHORS.size]
        }
        MapPinData(
            friend = friend,
            state = peers[friend.peerId] ?: PeerState.LOST,
            fix = fix,
            distanceMeters = distance,
            bearingDeg = bearing,
            accuracyM = fix?.accuracyM,
            position = position,
        )
    }

    val selected = pins.firstOrNull { it.friend.peerId.value == selectedValue }
    val liveCount = pins.count {
        it.state == PeerState.SECURED || it.state == PeerState.CONNECTING || it.state == PeerState.DISCOVERED
    }

    Column(Modifier.fillMaxSize().background(SynaBg)) {
        MapHeader(liveCount = liveCount)

        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { selectedValue = null },
        ) {
            MapTacticalCanvas(
                selectedPosition = selected?.position,
                modifier = Modifier.fillMaxSize(),
            )

            val pinWidth = 120.dp
            pins.forEach { pin ->
                val isFocus = pin.friend.peerId == selected?.friend?.peerId
                Box(
                    modifier = Modifier
                        .offset(
                            x = maxWidth * pin.position.x - pinWidth / 2f,
                            y = maxHeight * pin.position.y - if (isFocus) 22.dp else 18.dp,
                        )
                        .width(pinWidth),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    FriendPin(
                        name = pin.friend.displayName,
                        state = pin.state,
                        distanceMeters = pin.distanceMeters,
                        focus = isFocus,
                        onClick = { selectedValue = pin.friend.peerId.value },
                    )
                }
            }

            // "You" always sits at the projection centre (50 %, 58 %).
            Box(
                modifier = Modifier
                    .offset(x = maxWidth * 0.5f - 30.dp, y = maxHeight * 0.58f - 18.dp)
                    .width(60.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                YouPin(headingDeg = heading)
            }

            MapRecenter(
                onRecenter = {
                    selectedValue = pins.firstOrNull { it.state == PeerState.SECURED }
                        ?.friend?.peerId?.value
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = if (selected != null) 116.dp else 20.dp),
            )

            if (pins.isEmpty()) {
                EmptyMapState(
                    onOpenPair = onOpenPair,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            selected?.let { pin ->
                SelectedPeerDrawer(
                    pin = pin,
                    onTrack = {
                        selectedValue = pin.friend.peerId.value
                        trackedPeer = pin.friend.peerId.value
                    },
                    onChat = { onOpenChat(pin.friend.peerId) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Header
// ---------------------------------------------------------------------------

@Composable
private fun MapHeader(liveCount: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(SynaBg)
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Map",
            modifier = Modifier.weight(1f),
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.SemiBold,
            color = SynaTextHi,
        )
        Box(Modifier.size(6.dp).background(SynaTealMuted, CircleShape))
        Text(
            text = "Nearby · $liveCount",
            modifier = Modifier.padding(start = 6.dp),
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = SynaTextLo,
        )
    }
}

// ---------------------------------------------------------------------------
// Map data + canvas
// ---------------------------------------------------------------------------

private data class MapPinData(
    val friend: FakeFriend,
    val state: PeerState,
    val fix: GeoFix?,
    val distanceMeters: Double?,
    val bearingDeg: Float?,
    val accuracyM: Float?,
    val position: Offset,
)

private val FALLBACK_ANCHORS = listOf(
    Offset(0.68f, 0.35f),
    Offset(0.24f, 0.30f),
    Offset(0.82f, 0.68f),
    Offset(0.35f, 0.76f),
)

@Composable
private fun MapTacticalCanvas(
    selectedPosition: Offset?,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        drawTacticalGrid()
        drawContours()

        val centre = Offset(size.width * 0.5f, size.height * 0.58f)

        // Soft heading cone.
        val cone = Path().apply {
            moveTo(centre.x, centre.y)
            lineTo(size.width * 0.75f, size.height * 0.20f)
            lineTo(size.width * 0.52f, size.height * 0.28f)
            close()
        }
        drawPath(
            path = cone,
            brush = Brush.radialGradient(
                colors = listOf(
                    SynaTealMuted.copy(alpha = 0.14f),
                    SynaTealDeep.copy(alpha = 0.03f),
                    SynaTealDeep.copy(alpha = 0.0f),
                ),
                center = centre,
                radius = size.minDimension * 0.72f,
            ),
        )

        // One pair of maritime range rings.
        drawCircle(
            color = SynaTealDeep.copy(alpha = 0.18f),
            radius = 65.dp.toPx(),
            center = centre,
            style = Stroke(width = 1.dp.toPx()),
        )
        drawCircle(
            color = SynaTealDeep.copy(alpha = 0.12f),
            radius = 130.dp.toPx(),
            center = centre,
            style = Stroke(
                width = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx())),
            ),
        )

        // P2P ranging vector to the selected peer.
        if (selectedPosition != null) {
            val target = Offset(size.width * selectedPosition.x, size.height * selectedPosition.y)
            drawLine(
                color = SynaGlow.copy(alpha = 0.45f),
                start = centre,
                end = target,
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
            )
        }
    }
}

private fun DrawScope.drawTacticalGrid() {
    val step = 48.dp.toPx()
    var x = 0f
    while (x <= size.width) {
        drawLine(
            color = SynaSurface,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = 0.8.dp.toPx(),
        )
        x += step
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(
            color = SynaSurface,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 0.8.dp.toPx(),
        )
        y += step
    }
    var gx = step / 2f
    while (gx < size.width) {
        var gy = step / 2f
        while (gy < size.height) {
            drawCircle(SynaSurfaceBright, radius = 0.8.dp.toPx(), center = Offset(gx, gy))
            gy += step
        }
        gx += step
    }
}

private fun DrawScope.drawContours() {
    val sx = size.width / 390f
    val sy = size.height / 520f
    fun p(x: Float, y: Float) = Offset(x * sx, y * sy)

    fun contour(block: Path.() -> Unit): Path = Path().apply(block)

    val paths = listOf(
        contour {
            moveTo(p(-20f, 140f).x, p(-20f, 140f).y)
            cubicTo(p(70f, 100f).x, p(70f, 100f).y, p(120f, 200f).x, p(120f, 200f).y, p(200f, 160f).x, p(200f, 160f).y)
            cubicTo(p(280f, 120f).x, p(280f, 120f).y, p(330f, 170f).x, p(330f, 170f).y, p(410f, 130f).x, p(410f, 130f).y)
        },
        contour {
            moveTo(p(-20f, 300f).x, p(-20f, 300f).y)
            cubicTo(p(70f, 250f).x, p(70f, 250f).y, p(120f, 340f).x, p(120f, 340f).y, p(220f, 290f).x, p(220f, 290f).y)
            cubicTo(p(320f, 240f).x, p(320f, 240f).y, p(360f, 330f).x, p(360f, 330f).y, p(410f, 300f).x, p(410f, 300f).y)
        },
        contour {
            moveTo(p(40f, -20f).x, p(40f, -20f).y)
            cubicTo(p(140f, 80f).x, p(140f, 80f).y, p(80f, 250f).x, p(80f, 250f).y, p(70f, 420f).x, p(70f, 420f).y)
        },
    )

    paths.forEach { path ->
        drawPath(
            path = path,
            color = SynaMeshLine.copy(alpha = 0.45f),
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}

// ---------------------------------------------------------------------------
// Overlays
// ---------------------------------------------------------------------------

@Composable
private fun YouPin(headingDeg: Float) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(30.dp)
                    .background(SynaSurfaceHigh, CircleShape)
                    .border(1.dp, SynaHairline, CircleShape),
            )
            Box(Modifier.rotate(if (headingDeg == 0f) 42f else headingDeg)) {
                SynaGlyph(SynaGlyphKind.Navigation, size = 16.dp, tint = SynaGlowBright)
            }
        }
        Text(
            text = "You",
            modifier = Modifier.padding(top = 2.dp),
            fontSize = 10.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            color = SynaTextLo,
        )
    }
}

@Composable
private fun MapRecenter(onRecenter: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(shape)
            .background(SynaSurfaceHigh)
            .border(1.dp, SynaHairlineSoft, shape)
            .clickable(onClick = onRecenter)
            .semantics { contentDescription = "Recenter map" },
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(SynaGlyphKind.Focus, size = 20.dp, tint = SynaTextHi)
    }
}

@Composable
private fun EmptyMapState(onOpenPair: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp)
            .clip(shape)
            .background(SynaSurfaceLow)
            .border(1.dp, SynaHairlineSoft, shape)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "No nearby nodes",
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.SemiBold,
            color = SynaTextHi,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Pair a friend with their QR code to see them on the map.",
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = SynaTextLo,
            textAlign = TextAlign.Center,
        )
        Box(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(SynaGlow)
                .clickable(onClick = onOpenPair)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(
                text = "Pair with QR",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = SynaOnBrightTeal,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Selected-peer drawer
// ---------------------------------------------------------------------------

@Composable
private fun SelectedPeerDrawer(
    pin: MapPinData,
    onTrack: () -> Unit,
    onChat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SynaSurfaceHigh)
            .border(1.dp, SynaHairlineSoft, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(6.dp).background(stateColor(pin.state), CircleShape))
            Text(
                text = pin.friend.displayName,
                modifier = Modifier.weight(1f),
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.SemiBold,
                color = SynaTextHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = peerMeta(pin),
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = SynaTextLo,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DrawerAction(
                label = "Track",
                container = SynaGlow,
                content = SynaOnBrightTeal,
                weight = 1f,
                onClick = onTrack,
            )
            DrawerAction(
                label = "Chat",
                container = SynaSurface,
                content = SynaTextHi,
                weight = 1f,
                onClick = onChat,
                border = true,
            )
        }
    }
}

private fun stateColor(state: PeerState): Color = when (state) {
    PeerState.SECURED, PeerState.CONNECTING -> SynaTealMuted
    PeerState.DISCOVERED -> SynaGlowBright
    PeerState.LOST, PeerState.NOT_MUTUAL -> SynaLost
}

private fun peerMeta(pin: MapPinData): String {
    val distance = pin.distanceMeters
    val bearing = pin.bearingDeg
    if (distance == null || bearing == null) return "Awaiting location fix"
    val accuracy = pin.accuracyM?.let { " · ±${it.toInt()}m" } ?: ""
    return "${Format.distance(distance)} · ${RadarMath.cardinalLong(bearing)} · " +
        "${Format.bearing(bearing)}$accuracy"
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.DrawerAction(
    label: String,
    container: Color,
    content: Color,
    weight: Float,
    onClick: () -> Unit,
    border: Boolean = false,
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .weight(weight)
            .height(44.dp)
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
            overflow = TextOverflow.Ellipsis,
        )
    }
}
