package com.lgtm.syna.ui.screen.map

import android.graphics.PointF
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.model.GeoFix
import com.lgtm.core.network.api.PeerState
import com.lgtm.syna.AppContainer
import com.lgtm.syna.radio.RadioState
import com.lgtm.syna.ui.components.FriendPin
import com.lgtm.syna.ui.components.RadioStatusIcon
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.components.SynaMapView
import com.lgtm.syna.ui.components.SynaState
import com.lgtm.syna.ui.components.SynaStateKind
import com.lgtm.syna.ui.theme.SynaAmber
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.Haptics
import com.lgtm.syna.ui.util.RadarMath
import com.lgtm.syna.ui.util.fixIn
import com.lgtm.syna.ui.util.rememberIsOnline
import kotlin.math.roundToInt
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import java.util.UUID

private const val MAP_ZOOM = 15.0
private val PIN_WIDTH = 120.dp

@Composable
fun MapTab(
    container: AppContainer,
    onOpenChat: (UUID) -> Unit,
    onOpenPair: () -> Unit,
    radioState: RadioState,
    onRadioClick: () -> Unit,
    trackRequest: UUID? = null,
    onTrackRequestConsumed: () -> Unit = {},
    resetToMapKey: Int = 0,
    visible: Boolean = true,
) {
    val vm: MapViewModel = viewModel {
        MapViewModel(
            container.network,
            container.location,
            container.heading,
            container.contacts,
            container.chat,
            container.locations,
            observeFinder = container::observeFinder,
        )
    }
    val my by vm.myLocation.collectAsStateWithLifecycle()
    val peers by vm.peers.collectAsStateWithLifecycle()
    val friends by vm.friends.collectAsStateWithLifecycle()
    val locations by vm.locations.collectAsStateWithLifecycle()
    val heading by vm.headingDeg.collectAsStateWithLifecycle()
    val pingStatus by vm.pingStatus.collectAsStateWithLifecycle()
    val online by rememberIsOnline()
    val haptics = Haptics.remember()

    var trackedFriendId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedValue by rememberSaveable { mutableStateOf<String?>(null) }
    var emptyHintDismissed by rememberSaveable { mutableStateOf(false) }
    var showOfflineInfo by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var offlineTipDismissed by remember {
        mutableStateOf(OfflineMapTipStore.isDismissed(context))
    }
    var dontShowOfflineTipAgain by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(visible, online, offlineTipDismissed) {
        if (visible && online == false && !offlineTipDismissed) showOfflineInfo = true
    }
    LaunchedEffect(showOfflineInfo) {
        if (showOfflineInfo) dontShowOfflineTipAgain = false
    }

    LaunchedEffect(trackRequest) {
        if (trackRequest != null) {
            trackedFriendId = trackRequest.toString()
            onTrackRequestConsumed()
        }
    }

    LaunchedEffect(resetToMapKey) {
        if (resetToMapKey > 0) trackedFriendId = null
    }

    BackHandler(enabled = visible && trackedFriendId != null) {
        trackedFriendId = null
    }

    val trackedId = trackedFriendId
    if (trackedId != null) {
        val friendId = remember(trackedId) { UUID.fromString(trackedId) }
        val contact = friends.firstOrNull { it.friend.friendId.toString() == trackedId }
        MapTrackMode(
            friendId = friendId,
            contact = contact,
            peerState = peers[contact?.activePeerId] ?: PeerState.LOST,
            finder = remember(trackedId) { vm.finder(friendId) },
            pingStatus = pingStatus,
            onPing = { vm.ping(friendId) },
            onOpenChat = onOpenChat,
            onExit = { trackedFriendId = null },
        )
        return
    }

    val myFix = my
    val pins = friends.map { contact ->
        val fix = contact.fixIn(locations)
        val distance = if (myFix != null && fix != null) RadarMath.distanceMeters(myFix, fix) else null
        val bearing = if (myFix != null && fix != null) RadarMath.bearingDeg(myFix, fix) else null
        MapPinData(
            contact = contact,
            state = peers[contact.activePeerId] ?: PeerState.LOST,
            fix = fix,
            distanceMeters = distance,
            bearingDeg = bearing,
        )
    }

    val selected = pins.firstOrNull { it.contact.activePeerId.value == selectedValue }
    val liveCount = pins.count {
        it.state == PeerState.SECURED || it.state == PeerState.CONNECTING || it.state == PeerState.DISCOVERED
    }

    Box(Modifier.fillMaxSize().background(SynaBg)) {
        Box(
            Modifier
                .fillMaxSize()
                .clipToBounds(),
        ) {
            var map by remember { mutableStateOf<MapLibreMap?>(null) }
            var cameraTick by remember { mutableIntStateOf(0) }

            SynaMapView(
                myLocation = my,
                modifier = Modifier.fillMaxSize(),
                onMapReady = { map = it },
                onCameraChanged = { cameraTick++ },
                onTapEmpty = { selectedValue = null },
            )

            val currentMap = map

            // Re-project on every camera move so pins stay glued to their coordinates.
            val projectedPins = remember(pins, cameraTick, currentMap) {
                if (currentMap == null) {
                    emptyList()
                } else {
                    pins.mapNotNull { pin ->
                        val fix = pin.fix ?: return@mapNotNull null
                        val point = runCatching {
                            currentMap.projection.toScreenLocation(LatLng(fix.lat, fix.lon))
                        }.getOrNull() ?: return@mapNotNull null
                        pin to point
                    }
                }
            }

            projectedPins.forEach { (pin, point) ->
                MapPinAt(
                    pin = pin,
                    point = point,
                    focus = pin.contact.activePeerId == selected?.contact?.activePeerId,
                    onClick = {
                        haptics.tap()
                        selectedValue = pin.contact.activePeerId.value
                    },
                )
            }

            val mePoint = remember(my, cameraTick, currentMap) {
                val latLng = my?.let { LatLng(it.lat, it.lon) }
                if (latLng == null || currentMap == null) {
                    null
                } else {
                    runCatching { currentMap.projection.toScreenLocation(latLng) }.getOrNull()
                }
            }
            mePoint?.let { point ->
                Box(
                    Modifier
                        .offset {
                            IntOffset(
                                (point.x - 30.dp.toPx()).roundToInt(),
                                (point.y - 18.dp.toPx()).roundToInt(),
                            )
                        }
                        .width(60.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    YouPin(headingDeg = heading)
                }
            }

            MapRecenter(
                onRecenter = {
                    haptics.tap()
                    val target = my?.let { LatLng(it.lat, it.lon) }
                    if (target != null) {
                        currentMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(target, MAP_ZOOM), 600)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = if (selected != null) 220.dp else 92.dp),
            )

            if (pins.isNotEmpty() && projectedPins.isEmpty()) {
                Text(
                    text = "Waiting for location fixes",
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp),
                    style = SynaType.Caption,
                    color = SynaTextLo,
                )
            }

            selected?.let { pin ->
                SelectedPeerDrawer(
                    pin = pin,
                    onTrack = {
                        haptics.confirm()
                        selectedValue = pin.contact.activePeerId.value
                        trackedFriendId = pin.contact.friend.friendId.toString()
                    },
                    onChat = { onOpenChat(pin.contact.friend.friendId) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 16.dp, end = 16.dp, bottom = 104.dp),
                )
            }
        }

        NearbyChip(
            liveCount = liveCount,
            empty = pins.isEmpty(),
            dismissed = emptyHintDismissed,
            onPair = onOpenPair,
            onDismiss = { emptyHintDismissed = true },
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 16.dp, top = 12.dp),
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(end = 20.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            RadioStatusIcon(
                state = radioState,
                connected = liveCount > 0,
                onClick = onRadioClick,
            )
            if (online == false) {
                OfflineMapButton(onClick = { showOfflineInfo = true })
            }
        }
    }

    if (showOfflineInfo) {
        AlertDialog(
            onDismissRequest = {
                showOfflineInfo = false
                dontShowOfflineTipAgain = false
            },
            containerColor = SynaSurfaceHigh,
            title = { Text("Offline map", style = SynaType.Title, color = SynaTextHi) },
            text = {
                Column {
                    Text(
                        "Only areas you have already viewed are cached on this device. " +
                            "Syna does not pre-download map packs, so panning to a new area " +
                            "needs an internet connection.",
                        style = SynaType.Body,
                        color = SynaTextLo,
                    )
                    if (!offlineTipDismissed) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    dontShowOfflineTipAgain = !dontShowOfflineTipAgain
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = dontShowOfflineTipAgain,
                                onCheckedChange = { dontShowOfflineTipAgain = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = SynaGlowBright,
                                    uncheckedColor = SynaTextLo,
                                    checkmarkColor = SynaOnBrightTeal,
                                ),
                            )
                            Text(
                                text = "Never show again",
                                style = SynaType.Body,
                                color = SynaTextHi,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (dontShowOfflineTipAgain) {
                            OfflineMapTipStore.dismiss(context)
                            offlineTipDismissed = true
                        }
                        showOfflineInfo = false
                        dontShowOfflineTipAgain = false
                    },
                ) {
                    Text("Got it", color = SynaGlowBright)
                }
            },
        )
    }
}

@Composable
internal fun OfflineMapButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(shape)
            .background(SynaSurfaceHigh.copy(alpha = 0.92f))
            .border(1.dp, SynaHairlineSoft, shape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Offline map, cached areas only" },
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(SynaGlyphKind.Info, size = 20.dp, tint = SynaTextHi)
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp, end = 8.dp)
                .size(6.dp)
                .background(SynaAmber, CircleShape),
        )
    }
}

// ---------------------------------------------------------------------------
// Header
// ---------------------------------------------------------------------------

@Composable
internal fun NearbyChip(
    liveCount: Int,
    empty: Boolean,
    dismissed: Boolean,
    onPair: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (empty && dismissed) return
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(SynaSurfaceHigh.copy(alpha = 0.92f))
            .border(1.dp, SynaHairlineSoft, shape)
            .heightIn(min = 36.dp)
            .then(if (empty) Modifier.clickable(onClick = onPair) else Modifier)
            .padding(
                start = 12.dp,
                end = if (empty) 2.dp else 10.dp,
                top = 6.dp,
                bottom = 6.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .size(6.dp)
                .background(if (empty) SynaLost else SynaTealMuted, CircleShape),
        )
        Text(
            text = if (empty) "No nearby nodes" else "$liveCount nearby",
            style = SynaType.Caption,
            color = SynaTextLo,
            maxLines = 1,
        )
        if (empty) {
            Text(
                text = "Pair",
                style = SynaType.Label,
                color = SynaGlowBright,
                maxLines = 1,
            )
            Box(
                Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onDismiss)
                    .semantics { contentDescription = "Dismiss map hint" },
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.Close, size = 14.dp, tint = SynaTextLo)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Map data + projected pins
// ---------------------------------------------------------------------------

private data class MapPinData(
    val contact: FriendContact,
    val state: PeerState,
    val fix: GeoFix?,
    val distanceMeters: Double?,
    val bearingDeg: Float?,
)

@Composable
private fun MapPinAt(
    pin: MapPinData,
    point: PointF,
    focus: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .offset {
                IntOffset(
                    (point.x - PIN_WIDTH.toPx() / 2f).roundToInt(),
                    (point.y - (if (focus) 22.dp.toPx() else 18.dp.toPx())).roundToInt(),
                )
            }
            .width(PIN_WIDTH),
        contentAlignment = Alignment.TopCenter,
    ) {
        FriendPin(
            name = pin.contact.friend.displayName,
            state = pin.state,
            distanceMeters = pin.distanceMeters,
            focus = focus,
            onClick = onClick,
        )
    }
}

// ---------------------------------------------------------------------------
// Overlays
// ---------------------------------------------------------------------------

@Composable
private fun YouPin(headingDeg: Float?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(30.dp)
                .background(SynaSurfaceHigh, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (headingDeg != null) {
                Box(Modifier.rotate(headingDeg)) {
                    SynaGlyph(SynaGlyphKind.Navigation, size = 16.dp, tint = SynaGlowBright)
                }
            } else {
                Box(
                    Modifier
                        .size(10.dp)
                        .background(SynaGlowBright, CircleShape),
                )
            }
        }
        Text(
            text = "You",
            modifier = Modifier.padding(top = 2.dp),
            style = SynaType.Caption,
            color = SynaTextLo,
        )
    }
}

@Composable
private fun MapRecenter(onRecenter: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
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
    val shape = RoundedCornerShape(20.dp)
    val accent = stateColor(pin.state)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SynaSurfaceHigh)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(6.dp).background(accent, CircleShape))
            Text(
                text = pin.contact.friend.displayName,
                modifier = Modifier.weight(1f),
                style = SynaType.Title,
                color = SynaTextHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stateLabel(pin.state),
                style = SynaType.Label,
                color = accent,
                maxLines = 1,
            )
        }

        if (pin.distanceMeters != null && pin.bearingDeg != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DrawerStat(
                    label = "Distance",
                    value = Format.distance(pin.distanceMeters),
                    modifier = Modifier.weight(1f),
                )
                DrawerStat(
                    label = "Direction",
                    value = RadarMath.cardinal(pin.bearingDeg),
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Text(
                text = "Awaiting location fix",
                style = SynaType.Caption,
                color = SynaTextLo,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DrawerAction(
                label = "Track",
                container = SynaGlowBright,
                content = SynaOnBrightTeal,
                weight = 1f,
                onClick = onTrack,
            )
            DrawerIconAction(
                kind = SynaGlyphKind.Chat,
                label = "Chat",
                onClick = onChat,
            )
        }
    }
}

@Composable
private fun DrawerStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, style = SynaType.Caption, color = SynaTextLo, maxLines = 1)
        Text(
            text = value,
            style = SynaType.Label.copy(fontSize = 14.sp),
            color = SynaTextHi,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun stateColor(state: PeerState): Color = when (state) {
    PeerState.SECURED, PeerState.CONNECTING -> SynaTealMuted
    PeerState.DISCOVERED -> SynaAmber
    PeerState.LOST, PeerState.NOT_MUTUAL -> SynaLost
}

private fun stateLabel(state: PeerState): String = when (state) {
    PeerState.SECURED -> "Secured"
    PeerState.CONNECTING -> "Connecting"
    PeerState.DISCOVERED -> "Connecting"
    PeerState.LOST -> "Lost"
    PeerState.NOT_MUTUAL -> "Not mutual"
}

@Composable
private fun DrawerIconAction(
    kind: SynaGlyphKind,
    label: String,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .background(SynaSurface)
            .border(1.dp, SynaHairlineSoft, shape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(kind, size = 20.dp, tint = SynaTextHi)
    }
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
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .weight(weight)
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
            overflow = TextOverflow.Ellipsis,
        )
    }
}
