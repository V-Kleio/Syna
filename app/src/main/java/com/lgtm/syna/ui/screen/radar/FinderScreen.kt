package com.lgtm.syna.ui.screen.radar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PeerState
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.FreshnessLabel
import com.lgtm.syna.ui.components.RadarBlip
import com.lgtm.syna.ui.components.RadarView
import com.lgtm.syna.ui.components.StatReadout
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaBlue
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairline
import com.lgtm.syna.ui.theme.SynaOnGlow
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.RadarMath
import com.lgtm.syna.ui.util.peerStateColor
import kotlin.math.abs
import kotlin.math.roundToInt

/** Finder-only stray hairline from the Stitch export (PLAN.md §1.1.1). */
private val FinderGrid = Color(0xFF232B3B)

/** Finder-only secondary label colour from the Stitch export. */
private val FinderLabel = Color(0xFF8E9BB0)

@Composable
fun FinderScreen(
    container: AppContainer,
    peer: PeerId,
    onBack: () -> Unit,
    onOpenChat: (PeerId) -> Unit,
) {
    val vm: RadarViewModel = viewModel {
        RadarViewModel(container.network, container.heading, container.location)
    }
    val heading by vm.headingDeg.collectAsStateWithLifecycle()
    val my by vm.myLocation.collectAsStateWithLifecycle()
    val peers by vm.peers.collectAsStateWithLifecycle()
    val locations by vm.lastLocations.collectAsStateWithLifecycle()
    val pingStatus by vm.pingStatus.collectAsStateWithLifecycle()

    val friend = vm.friends.firstOrNull { it.peerId == peer }
    val fix = locations[peer]
    val state = peers[peer] ?: PeerState.LOST
    val myFix = my
    val bearing = if (myFix != null && fix != null) RadarMath.bearingDeg(myFix, fix) else null
    val distance = if (myFix != null && fix != null) RadarMath.distanceMeters(myFix, fix) else null
    val relative = if (bearing != null) RadarMath.relativeAngle(bearing, heading) else 0f
    val name = friend?.displayName ?: peer.hint

    var showContours by rememberSaveable { mutableStateOf(true) }

    Column(Modifier.fillMaxSize().background(SynaBg)) {
        FinderHeader(
            name = name,
            state = state,
            showContours = showContours,
            onToggleContours = { showContours = !showContours },
            onBack = onBack,
            onChat = { onOpenChat(peer) },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GuidanceBanner(
                name = name,
                bearingDeg = bearing,
                relativeDeg = relative,
            )
            RadarStage(
                name = name,
                state = state,
                bearingDeg = bearing,
                distanceMeters = distance,
                headingDeg = heading,
                showContours = showContours,
            )
        }

        FinderFooter(
            fixTime = fix?.fixTime ?: 0L,
            distanceMeters = distance,
            bearingDeg = bearing,
            accuracyM = fix?.accuracyM,
            pingStatus = pingStatus,
            onPing = { vm.ping() },
            onChat = { onOpenChat(peer) },
        )
    }
}

// ---------------------------------------------------------------------------
// Header
// ---------------------------------------------------------------------------

@Composable
private fun FinderHeader(
    name: String,
    state: PeerState,
    showContours: Boolean,
    onToggleContours: () -> Unit,
    onBack: () -> Unit,
    onChat: () -> Unit,
) {
    var calibrateOpen by rememberSaveable { mutableStateOf(false) }
    var moreOpen by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .background(SynaBg.copy(alpha = 0.95f))
            .statusBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FinderIconButton(
                kind = SynaGlyphKind.ArrowBack,
                label = "Back",
                onClick = onBack,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = name,
                        fontSize = 17.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.425f).sp,
                        color = Color.White,
                        maxLines = 1,
                    )
                    Box(Modifier.size(8.dp).background(peerStateColor(state), CircleShape))
                }
                Text(
                    text = "DIRECT BEARING · UWB RTLS",
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp,
                    color = SynaGlowBright,
                    maxLines = 1,
                )
            }
            Box {
                FinderIconButton(
                    kind = SynaGlyphKind.Compass,
                    label = "Calibrate sensor",
                    onClick = { calibrateOpen = true },
                )
                DropdownMenu(
                    expanded = calibrateOpen,
                    onDismissRequest = { calibrateOpen = false },
                    shape = RoundedCornerShape(12.dp),
                    containerColor = SynaSurface,
                    tonalElevation = 0.dp,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, SynaHairline),
                ) {
                    DropdownMenuItem(
                        text = { Text("Using device heading", fontSize = 13.sp, color = SynaTextLo) },
                        enabled = false,
                        onClick = {},
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            FinderIconButton(
                kind = SynaGlyphKind.Layers,
                label = if (showContours) "Hide terrain contours" else "Show terrain contours",
                onClick = onToggleContours,
                tint = if (showContours) SynaGlowBright else FinderLabel,
            )
            Spacer(Modifier.width(6.dp))
            Box {
                FinderIconButton(
                    kind = SynaGlyphKind.MoreVert,
                    label = "Options",
                    onClick = { moreOpen = true },
                )
                DropdownMenu(
                    expanded = moreOpen,
                    onDismissRequest = { moreOpen = false },
                    shape = RoundedCornerShape(12.dp),
                    containerColor = SynaSurface,
                    tonalElevation = 0.dp,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, SynaHairline),
                ) {
                    DropdownMenuItem(
                        text = { Text("Open Chat", fontSize = 13.sp, color = SynaTextHi) },
                        leadingIcon = {
                            SynaGlyph(SynaGlyphKind.Chat, size = 18.dp, tint = SynaGlowBright)
                        },
                        onClick = {
                            moreOpen = false
                            onChat()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Back", fontSize = 13.sp, color = SynaTextHi) },
                        leadingIcon = {
                            SynaGlyph(SynaGlyphKind.ArrowBack, size = 18.dp, tint = SynaTextLo)
                        },
                        onClick = {
                            moreOpen = false
                            onBack()
                        },
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairline))
    }
}

@Composable
private fun FinderIconButton(
    kind: SynaGlyphKind,
    label: String,
    onClick: () -> Unit,
    tint: Color = FinderLabel,
) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(SynaSurface.copy(alpha = 0.60f))
            .border(1.dp, SynaHairline, CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(kind, size = 19.dp, tint = tint)
    }
}

// ---------------------------------------------------------------------------
// Guidance banner
// ---------------------------------------------------------------------------

@Composable
private fun GuidanceBanner(
    name: String,
    bearingDeg: Float?,
    relativeDeg: Float,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .widthIn(max = 384.dp)
            .fillMaxWidth()
            .shadow(12.dp, shape)
            .clip(shape)
            .background(SynaSurface.copy(alpha = 0.90f))
            .border(1.dp, SynaHairline, shape)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SynaTealMuted.copy(alpha = 0.15f))
                .border(1.dp, SynaTealMuted.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.rotate(45f)) {
                SynaGlyph(SynaGlyphKind.NearMe, size = 26.dp, tint = SynaTealMuted)
            }
        }
        Column(Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (bearingDeg != null) {
                        "Face ${RadarMath.cardinalLong(bearingDeg)}"
                    } else {
                        "Locating $name"
                    },
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4f).sp,
                    color = Color.White,
                    maxLines = 1,
                )
                Text(
                    text = bearingDeg?.let { Format.bearing(it) } ?: "—",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = SynaTealMuted,
                )
            }
            Text(
                text = guidanceText(name, relativeDeg, bearingDeg != null),
                modifier = Modifier.padding(top = 2.dp),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = SynaTextLo,
            )
        }
    }
}

private fun guidanceText(name: String, relativeDeg: Float, hasFix: Boolean): AnnotatedString {
    if (!hasFix) {
        return AnnotatedString("Waiting for a live location fix · Direct P2P link")
    }
    if (abs(relativeDeg) < 15f) {
        return AnnotatedString("You are facing $name")
    }
    return buildAnnotatedString {
        append("Turn ")
        withStyle(SpanStyle(color = SynaTealMuted, fontWeight = FontWeight.SemiBold)) {
            append(
                "${abs(relativeDeg).roundToInt()}° ${if (relativeDeg < 0f) "left" else "right"}",
            )
        }
        append(" to align directly with $name")
    }
}

// ---------------------------------------------------------------------------
// Hero radar
// ---------------------------------------------------------------------------

@Composable
private fun RadarStage(
    name: String,
    state: PeerState,
    bearingDeg: Float?,
    distanceMeters: Double?,
    headingDeg: Float,
    showContours: Boolean,
) {
    val blips = if (bearingDeg != null) {
        listOf(
            RadarBlip(
                bearingDeg = bearingDeg,
                color = peerStateColor(state),
                name = name,
                distanceMeters = distanceMeters,
                selected = true,
            ),
        )
    } else {
        emptyList()
    }

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .widthIn(max = 304.dp)
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(SynaBg),
            ) {
                RadarView(
                    friends = blips,
                    headingDeg = headingDeg,
                    modifier = Modifier.fillMaxSize(),
                    showTerrain = showContours,
                    rings = listOf(0.921f, 0.691f, 0.461f, 0.230f),
                    maxDistanceMeters = maxOf(distanceMeters ?: 0.0, 75.0),
                )
                RingLabel("75m", topDp = 42f)
                RingLabel("50m", topDp = 77f)
                RingLabel("25m", topDp = 112f)
                Text(
                    text = "YOU",
                    modifier = Modifier.align(Alignment.Center).offset(y = 24.dp),
                    fontSize = 9.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = SynaTextLo,
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .border(1.dp, SynaHairline, CircleShape),
                )
            }
        }
    }
}

@Composable
private fun BoxScope.RingLabel(text: String, topDp: Float) {
    Text(
        text = text,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .offset(y = topDp.dp),
        style = SynaType.LabelCodeSm.copy(fontSize = 8.sp, lineHeight = 10.sp),
        color = SynaTextLo.copy(alpha = 0.70f),
    )
}

// ---------------------------------------------------------------------------
// Docked footer
// ---------------------------------------------------------------------------

@Composable
private fun FinderFooter(
    fixTime: Long,
    distanceMeters: Double?,
    bearingDeg: Float?,
    accuracyM: Float?,
    pingStatus: String?,
    onPing: () -> Unit,
    onChat: () -> Unit,
) {
    val parts = distanceMeters?.let { Format.distanceParts(it) }
    val shape = RoundedCornerShape(12.dp)

    Column(
        Modifier
            .fillMaxWidth()
            .shadow(24.dp)
            .background(SynaBg.copy(alpha = 0.95f))
            .navigationBarsPadding(),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairline))
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FreshnessLabel(
                fixTime = fixTime,
                compact = true,
                suffix = "Direct P2P link",
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(SynaSurface)
                    .border(1.dp, FinderGrid, shape)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                StatReadout(
                    label = "Distance",
                    value = parts?.first ?: "—",
                    unit = parts?.second,
                    modifier = Modifier.weight(1f),
                    labelIcon = SynaGlyphKind.Straighten,
                    labelColor = FinderLabel,
                    labelSize = 10.sp,
                    valueColor = Color.White,
                    valueSize = 34.sp,
                    unitSize = 18.sp,
                    caption = accuracyM?.let { "±${it.toInt()}m" },
                    captionColor = SynaGlowBright.copy(alpha = 0.90f),
                )
                Box(Modifier.width(1.dp).height(44.dp).background(SynaHairline))
                StatReadout(
                    label = "Bearing",
                    value = bearingDeg?.let { Format.bearing(it) } ?: "—",
                    unit = bearingDeg?.let { RadarMath.cardinal(it) },
                    modifier = Modifier.weight(1f),
                    labelIcon = SynaGlyphKind.Compass,
                    labelIconTint = SynaBlue,
                    labelColor = FinderLabel,
                    labelSize = 10.sp,
                    valueColor = SynaTealMuted,
                    valueSize = 34.sp,
                    valueFontFamily = FontFamily.Monospace,
                    unitColor = SynaBlue,
                    unitSize = 18.sp,
                    unitFontFamily = FontFamily.Monospace,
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

            Row(
                Modifier.fillMaxWidth().height(48.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(SynaGlow)
                        .clickable(onClick = onPing)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SynaGlyph(SynaGlyphKind.Campaign, size = 20.dp, tint = SynaOnGlow)
                    Text(
                        text = "Ping & Chirp Beacon",
                        modifier = Modifier.padding(start = 10.dp),
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = SynaOnGlow,
                        maxLines = 1,
                    )
                }
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(SynaSurfaceHigh)
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                        .clickable(onClick = onChat)
                        .semantics { contentDescription = "Open chat" },
                    contentAlignment = Alignment.Center,
                ) {
                    SynaGlyph(SynaGlyphKind.Chat, size = 20.dp, tint = SynaTextLo)
                }
            }
        }
    }
}
