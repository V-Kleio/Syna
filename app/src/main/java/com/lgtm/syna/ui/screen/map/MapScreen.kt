package com.lgtm.syna.ui.screen.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import com.lgtm.syna.ui.components.InitialsAvatar
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaAmber
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaBlue
import com.lgtm.syna.ui.theme.SynaBlueContainer
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaHairline
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaMeshLine
import com.lgtm.syna.ui.theme.SynaOnBlueDeep
import com.lgtm.syna.ui.theme.SynaOnGlow
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceBright
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceInset
import com.lgtm.syna.ui.theme.SynaTealDeep
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.RadarMath
import java.util.Locale

@Composable
fun MapTab(
    container: AppContainer,
    onOpenFinder: (PeerId) -> Unit,
    onOpenChat: (PeerId) -> Unit,
) {
    val vm: MapViewModel = viewModel { MapViewModel(container.network, container.location, container.heading) }
    val my by vm.myLocation.collectAsStateWithLifecycle()
    val peers by vm.peers.collectAsStateWithLifecycle()
    val locations by vm.lastLocations.collectAsStateWithLifecycle()
    val heading by vm.headingDeg.collectAsStateWithLifecycle()

    var showContours by rememberSaveable { mutableStateOf(true) }
    var selectedValue by rememberSaveable { mutableStateOf<String?>(null) }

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
        ?: pins.firstOrNull { it.state == PeerState.SECURED }
        ?: pins.firstOrNull()

    Column(Modifier.fillMaxSize().background(SynaBg)) {
        MapHeader(myName = "You")

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .height(520.dp)
                    .clipToBounds(),
            ) {
                MapTacticalCanvas(
                    showContours = showContours,
                    selectedPosition = selected?.position ?: Offset(0.5f, 0.58f),
                    modifier = Modifier.fillMaxSize(),
                )

                // Elevation labels printed into the terrain.
                MapElevationLabel("1820m", maxWidth * 0.10f, maxHeight * 0.32f)
                MapElevationLabel("1860m", maxWidth * 0.52f, maxHeight * 0.52f)
                MapElevationLabel("1900m (Peak Ridge)", maxWidth * 0.66f, maxHeight * 0.35f)

                MapChipRow(
                    pins = pins,
                    selected = selected,
                    onSelect = { selectedValue = it.friend.peerId.value },
                    modifier = Modifier.align(Alignment.TopStart),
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
                            lostAgo = if (pin.state == PeerState.LOST || pin.state == PeerState.NOT_MUTUAL) {
                                pin.fix?.let { Format.shortAgo(it.fixTime, System.currentTimeMillis()) }
                            } else {
                                null
                            },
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

                MapControls(
                    showContours = showContours,
                    onRecenter = {
                        selectedValue = pins.firstOrNull { it.state == PeerState.SECURED }?.friend?.peerId?.value
                    },
                    onToggleContours = { showContours = !showContours },
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
            }

            SelectedPeerDrawer(
                pin = selected,
                onFind = { selected?.let { onOpenFinder(it.friend.peerId) } },
                onChat = { selected?.let { onOpenChat(it.friend.peerId) } },
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .offset(y = (-12).dp),
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

// ---------------------------------------------------------------------------
// Header
// ---------------------------------------------------------------------------

@Composable
private fun MapHeader(myName: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(SynaBg.copy(alpha = 0.92f))
            .statusBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(32.dp).background(SynaMeshLine, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.Radar, size = 20.dp, tint = SynaTealMuted)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "MAP VIEW",
                modifier = Modifier.weight(1f),
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.5f).sp,
                color = SynaTextHi,
            )
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                SynaGlyph(SynaGlyphKind.Sensors, size = 20.dp, tint = SynaTextLo)
            }
            InitialsAvatar(
                name = myName,
                size = 32.dp,
                background = SynaSurfaceHigh,
                contentColor = SynaTextHi,
                ring = SynaTealMuted.copy(alpha = 0.4f),
                ringWidth = 1.dp,
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairline))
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
    showContours: Boolean,
    selectedPosition: Offset,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        drawTacticalGrid()
        if (showContours) drawContours()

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
                    SynaTealMuted.copy(alpha = 0.18f),
                    SynaTealDeep.copy(alpha = 0.03f),
                    SynaTealDeep.copy(alpha = 0.0f),
                ),
                center = centre,
                radius = size.minDimension * 0.72f,
            ),
        )

        // Maritime range rings.
        drawCircle(
            color = SynaTealDeep.copy(alpha = 0.20f),
            radius = 65.dp.toPx(),
            center = centre,
            style = Stroke(width = 1.dp.toPx()),
        )
        drawCircle(
            color = SynaTealDeep.copy(alpha = 0.15f),
            radius = 130.dp.toPx(),
            center = centre,
            style = Stroke(
                width = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx())),
            ),
        )

        // P2P ranging vector to the selected peer.
        val target = Offset(size.width * selectedPosition.x, size.height * selectedPosition.y)
        drawLine(
            color = SynaBlue.copy(alpha = 0.55f),
            start = centre,
            end = target,
            strokeWidth = 1.4.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
        )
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
            moveTo(p(-20f, 220f).x, p(-20f, 220f).y)
            cubicTo(p(80f, 180f).x, p(80f, 180f).y, p(120f, 270f).x, p(120f, 270f).y, p(200f, 230f).x, p(200f, 230f).y)
            cubicTo(p(280f, 190f).x, p(280f, 190f).y, p(330f, 250f).x, p(330f, 250f).y, p(410f, 215f).x, p(410f, 215f).y)
        },
        contour {
            moveTo(p(-20f, 300f).x, p(-20f, 300f).y)
            cubicTo(p(70f, 250f).x, p(70f, 250f).y, p(120f, 340f).x, p(120f, 340f).y, p(220f, 290f).x, p(220f, 290f).y)
            cubicTo(p(320f, 240f).x, p(320f, 240f).y, p(360f, 330f).x, p(360f, 330f).y, p(410f, 300f).x, p(410f, 300f).y)
        },
        contour {
            moveTo(p(-20f, 390f).x, p(-20f, 390f).y)
            cubicTo(p(90f, 330f).x, p(90f, 330f).y, p(130f, 430f).x, p(130f, 430f).y, p(220f, 390f).x, p(220f, 390f).y)
            cubicTo(p(300f, 350f).x, p(300f, 350f).y, p(360f, 420f).x, p(360f, 420f).y, p(410f, 380f).x, p(410f, 380f).y)
        },
        contour {
            moveTo(p(40f, -20f).x, p(40f, -20f).y)
            cubicTo(p(140f, 80f).x, p(140f, 80f).y, p(80f, 250f).x, p(80f, 250f).y, p(70f, 420f).x, p(70f, 420f).y)
        },
    )

    paths.forEachIndexed { index, path ->
        drawPath(
            path = path,
            color = if (index == 4) SynaSurface else SynaMeshLine.copy(alpha = 0.6f),
            style = Stroke(
                width = if (index == 1) 1.6.dp.toPx() else 1.2.dp.toPx(),
                pathEffect = if (index == 4) {
                    PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
                } else {
                    null
                },
            ),
        )
    }
}

@Composable
private fun MapElevationLabel(text: String, x: Dp, y: Dp) {
    Text(
        text = text,
        modifier = Modifier.offset(x = x, y = y),
        fontSize = 9.sp,
        lineHeight = 12.sp,
        color = SynaLost,
    )
}

// ---------------------------------------------------------------------------
// Overlays
// ---------------------------------------------------------------------------

@Composable
private fun MapChipRow(
    pins: List<MapPinData>,
    selected: MapPinData?,
    onSelect: (MapPinData) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        pins.forEach { pin ->
            val active = pin.friend.peerId == selected?.friend?.peerId
            val lost = pin.state == PeerState.LOST || pin.state == PeerState.NOT_MUTUAL
            val shape = RoundedCornerShape(8.dp)
            Row(
                modifier = Modifier
                    .alpha(if (lost) 0.75f else 1f)
                    .clip(shape)
                    .background(if (active) SynaGlow.copy(alpha = 0.15f) else SynaSurfaceHigh)
                    .then(if (active) Modifier else Modifier.border(1.dp, SynaHairline, shape))
                    .clickable { onSelect(pin) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(chipDotColor(pin.state), CircleShape),
                )
                Text(
                    text = pin.friend.displayName,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SynaTextHi,
                    maxLines = 1,
                )
                Text(
                    text = pin.distanceMeters?.let { Format.distance(it).replace(" ", "") } ?: "—",
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = SynaTextLo,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun chipDotColor(state: PeerState) = when (state) {
    PeerState.SECURED, PeerState.CONNECTING -> SynaTealMuted
    PeerState.DISCOVERED -> SynaAmber
    PeerState.LOST, PeerState.NOT_MUTUAL -> SynaLost
}

@Composable
private fun YouPin(headingDeg: Float) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(SynaBlueContainer.copy(alpha = 0.20f), CircleShape),
            )
            Box(
                Modifier.size(32.dp).background(SynaBlue, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.rotate(if (headingDeg == 0f) 42f else headingDeg)) {
                    SynaGlyph(SynaGlyphKind.Navigation, size = 18.dp, tint = SynaOnBlueDeep)
                }
            }
        }
        Text(
            text = "YOU",
            modifier = Modifier
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(SynaSurfaceInset.copy(alpha = 0.8f))
                .padding(horizontal = 6.dp, vertical = 1.dp),
            fontSize = 9.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.9.sp,
            color = SynaBlue,
        )
    }
}

@Composable
private fun MapControls(
    showContours: Boolean,
    onRecenter: () -> Unit,
    onToggleContours: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(end = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MapControlButton(SynaGlyphKind.Focus, "Recenter", onRecenter)
        MapControlButton(
            kind = SynaGlyphKind.Layers,
            label = if (showContours) "Hide contours" else "Show contours",
            onClick = onToggleContours,
            tint = if (showContours) SynaTextHi else SynaTextLo,
        )
    }
}

@Composable
private fun MapControlButton(
    kind: SynaGlyphKind,
    label: String,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = SynaTextHi,
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .size(32.dp)
            .shadow(4.dp, shape)
            .clip(shape)
            .background(SynaSurfaceHigh)
            .border(1.dp, SynaHairline, shape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(kind, size = 18.dp, tint = tint)
    }
}

// ---------------------------------------------------------------------------
// Selected-peer drawer
// ---------------------------------------------------------------------------

@Composable
private fun SelectedPeerDrawer(
    pin: MapPinData?,
    onFind: () -> Unit,
    onChat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(12.dp, shape)
            .clip(shape)
            .background(SynaSurface)
            .border(1.dp, SynaHairline, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (pin == null) {
            Text(
                text = "No peers discovered yet",
                fontSize = 14.sp,
                color = SynaTextLo,
            )
            return@Column
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box {
                InitialsAvatar(
                    name = pin.friend.displayName,
                    size = 44.dp,
                    shape = RoundedCornerShape(8.dp),
                    background = SynaSurfaceHigh,
                    contentColor = SynaTextHi,
                )
                Box(
                    Modifier
                        .offset(x = (-2).dp, y = (-2).dp)
                        .size(10.dp)
                        .background(
                            if (pin.state == PeerState.LOST || pin.state == PeerState.NOT_MUTUAL) {
                                SynaLost
                            } else {
                                SynaTealMuted
                            },
                            CircleShape,
                        ),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = pin.friend.displayName,
                    fontSize = 20.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SynaTextHi,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = peerMeta(pin),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = SynaTextLo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DrawerAction(
                label = "Find ${pin.friend.displayName}",
                container = SynaGlow,
                content = SynaOnGlow,
                weight = 1f,
                onClick = onFind,
            )
            DrawerAction(
                label = "Open Chat",
                container = SynaSurfaceHigh,
                content = SynaTextHi,
                weight = 1f,
                onClick = onChat,
                border = true,
            )
        }
    }
}

private fun peerMeta(pin: MapPinData): String {
    val distance = pin.distanceMeters
    val bearing = pin.bearingDeg
    if (distance == null || bearing == null) return "Awaiting location fix"
    val accuracy = pin.accuracyM?.let { " · ±${it.toInt()}m" } ?: ""
    return "${Format.distance(distance)} ${RadarMath.cardinalLong(bearing)} " +
        "(${Format.bearing(bearing)})${accuracy}"
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.DrawerAction(
    label: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    weight: Float,
    onClick: () -> Unit,
    border: Boolean = false,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .weight(weight)
            .height(40.dp)
            .clip(shape)
            .background(container)
            .then(if (border) Modifier.border(1.dp, SynaHairline, shape) else Modifier)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label.uppercase(Locale.US),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = if (container == SynaGlow) FontWeight.Bold else FontWeight.SemiBold,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
