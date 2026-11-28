package com.lgtm.syna.ui.screen.peer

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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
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
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.components.SynaState
import com.lgtm.syna.ui.components.SynaStateKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.IdentityFormat
import com.lgtm.syna.ui.util.RadarMath
import com.lgtm.syna.ui.util.peerStateColor
import kotlinx.coroutines.delay

private val ScreenTitleStyle = SynaType.HeadlineSm
private val TitleStyle = SynaType.HeadlineMd
private val BodyStyle = SynaType.BodyMd
private val LabelStyle = SynaType.BodyMd.copy(
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.SemiBold,
)
private val MonoMetaStyle = SynaType.LabelCodeMd.copy(
    fontSize = 11.sp,
    lineHeight = 15.sp,
    letterSpacing = 0.2.sp,
)
private val CaptionStyle = SynaType.BodyMd.copy(fontSize = 11.sp, lineHeight = 16.sp)
private val CodeStyle = SynaType.LabelCodeLg.copy(
    fontSize = 20.sp,
    lineHeight = 26.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = 1.5.sp,
)

/**
 * Peer details & safety code (PLAN-ADDITIONS §7).
 *
 * The safety code is the real `IdentityManager.safetyCode` output for this
 * contact. An unknown peer and a missing local identity get honest empty states
 * instead of a fabricated code.
 */
@Composable
fun PeerDetailsScreen(
    container: AppContainer,
    peer: PeerId,
    onBack: () -> Unit,
    onOpenChat: () -> Unit,
    onTrack: () -> Unit,
) {
    val vm: PeerDetailsViewModel = viewModel(key = "peer-${peer.value}") {
        PeerDetailsViewModel(container.identity, container.network, container.location, peer)
    }
    val peers by vm.peers.collectAsStateWithLifecycle()
    val locations by vm.lastLocations.collectAsStateWithLifecycle()
    val myLocation by vm.myLocation.collectAsStateWithLifecycle()

    val friend = vm.friend
    val hasIdentity = vm.hasIdentity()
    val state = peers[peer] ?: PeerState.LOST
    val fix = locations[peer]
    val myFix = myLocation
    val distance = if (myFix != null && fix != null) {
        RadarMath.distanceMeters(myFix, fix)
    } else {
        null
    }
    val bearing = if (myFix != null && fix != null) {
        RadarMath.bearingDeg(myFix, fix)
    } else {
        null
    }

    val safetyCode = remember(friend, hasIdentity) { vm.safetyCode() }
    val publicKeyId = remember(friend) { vm.publicKeyId() }

    val clipboard = LocalClipboardManager.current
    var copied by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(copied) {
        if (copied != null) {
            delay(1_500)
            copied = null
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(SynaBg)
            .navigationBarsPadding(),
    ) {
        PeerDetailsHeader(onBack = onBack)

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 16.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            when {
                friend == null -> SynaState(
                    kind = SynaStateKind.Empty,
                    title = "Peer not found",
                    body = "This node is not in the local contact list.",
                    modifier = Modifier.fillMaxWidth(),
                )

                !hasIdentity -> SynaState(
                    kind = SynaStateKind.Offline,
                    title = "No local identity",
                    body = "Create a local identity first to compare a safety code.",
                    modifier = Modifier.fillMaxWidth(),
                )

                else -> {
                    IdentityBlock(
                        name = friend.displayName,
                        state = state,
                        peerIdShort = IdentityFormat.peerIdShort(peer),
                    )

                    LocationLine(
                        distanceMeters = distance,
                        bearingDeg = bearing,
                        accuracyM = fix?.accuracyM,
                        fixTime = fix?.fixTime,
                    )

                    if (safetyCode != null) {
                        SafetyCodeSection(
                            code = safetyCode,
                            name = friend.displayName,
                            copied = copied == SAFETY_CODE,
                            onCopy = {
                                clipboard.setText(AnnotatedString(safetyCode))
                                copied = SAFETY_CODE
                            },
                        )
                    } else {
                        SynaState(
                            kind = SynaStateKind.NoFix,
                            title = "Safety code unavailable",
                            body = "This device could not derive a code for the peer right now.",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (publicKeyId != null) {
                        PublicKeyRow(
                            publicKeyId = publicKeyId,
                            copied = copied == PUBLIC_KEY_ID,
                            onCopy = {
                                clipboard.setText(AnnotatedString(publicKeyId))
                                copied = PUBLIC_KEY_ID
                            },
                        )
                    }

                    ActionRow(onTrack = onTrack, onOpenChat = onOpenChat)

                    Text(
                        text = "The safety code is derived from both public keys. Nothing " +
                            "leaves this device during the comparison.",
                        style = CaptionStyle,
                        color = SynaLost,
                    )
                }
            }
        }
    }
}

private const val SAFETY_CODE = "safety-code"
private const val PUBLIC_KEY_ID = "public-key-id"

// ---------------------------------------------------------------------------
// Header
// ---------------------------------------------------------------------------

@Composable
private fun PeerDetailsHeader(onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(SynaBg)
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack)
                .semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center,
        ) {
            SynaGlyph(SynaGlyphKind.ArrowBack, size = 20.dp, tint = SynaTextHi)
        }
        Spacer(Modifier.width(4.dp))
        Text(text = "Peer details", style = ScreenTitleStyle, color = SynaTextHi)
    }
}

// ---------------------------------------------------------------------------
// Identity and live location
// ---------------------------------------------------------------------------

@Composable
private fun IdentityBlock(
    name: String,
    state: PeerState,
    peerIdShort: String,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box {
            InitialsAvatar(
                name = name,
                size = 72.dp,
                shape = RoundedCornerShape(16.dp),
                background = SynaSurfaceHighest,
                contentColor = SynaTextHi,
                ring = peerStateColor(state).copy(alpha = 0.45f),
                ringWidth = 1.dp,
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(14.dp)
                    .background(peerStateColor(state), CircleShape),
            )
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = name,
                style = TitleStyle,
                color = SynaTextHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = peerIdShort,
                style = MonoMetaStyle,
                color = SynaTextLo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.size(6.dp).background(peerStateColor(state), CircleShape))
                Text(text = Format.peerState(state), style = CaptionStyle, color = SynaTextLo)
            }
        }
    }
}

@Composable
private fun LocationLine(
    distanceMeters: Double?,
    bearingDeg: Float?,
    accuracyM: Float?,
    fixTime: Long?,
) {
    val meta = if (distanceMeters != null && bearingDeg != null) {
        buildString {
            append(Format.distance(distanceMeters))
            append(" · ")
            append(RadarMath.cardinalLong(bearingDeg))
            append(" · ")
            append(Format.bearing(bearingDeg))
            if (accuracyM != null) {
                append(" · ±")
                append(accuracyM.toInt())
                append(" m")
            }
        }
    } else {
        "Awaiting location fix"
    }
    val age = fixTime
        ?.takeIf { it > 0L }
        ?.let { "Last fix " + Format.shortAgo(it, System.currentTimeMillis()) }

    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SynaGlyph(
            kind = if (distanceMeters != null) SynaGlyphKind.NearMe else SynaGlyphKind.Location,
            size = 16.dp,
            tint = if (distanceMeters != null) SynaTealMuted else SynaLost,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = meta,
                style = MonoMetaStyle,
                color = if (distanceMeters != null) SynaTextHi else SynaTextLo,
            )
            if (age != null) {
                Text(text = age, style = CaptionStyle, color = SynaLost)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Trust data
// ---------------------------------------------------------------------------

@Composable
private fun SafetyCodeSection(
    code: String,
    name: String,
    copied: Boolean,
    onCopy: () -> Unit,
) {
    val groups = remember(code) {
        code.filter { it.isDigit() }.chunked(4).take(3)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairlineSoft))
        Text(text = "Safety code", style = LabelStyle, color = SynaTextLo)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            groups.forEach { group ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SynaSurfaceHigh)
                        .border(1.dp, SynaHairlineSoft, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = group,
                        style = CodeStyle,
                        color = SynaTextHi,
                        maxLines = 1,
                    )
                }
            }
        }
        Text(
            text = "Twelve digits in three groups",
            style = CaptionStyle,
            color = SynaLost,
        )
        Row(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onCopy)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SynaGlyph(
                kind = if (copied) SynaGlyphKind.CheckCircle else SynaGlyphKind.Copy,
                size = 18.dp,
                tint = if (copied) SynaGlowBright else SynaTextLo,
            )
            Text(
                text = if (copied) "Copied" else "Copy code",
                style = LabelStyle,
                color = if (copied) SynaGlowBright else SynaTextHi,
            )
        }
        Text(
            text = "Compare this code in person with $name. It must match exactly " +
                "on both devices.",
            style = BodyStyle,
            color = SynaTextLo,
        )
    }
}

@Composable
private fun PublicKeyRow(
    publicKeyId: String,
    copied: Boolean,
    onCopy: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairlineSoft))
        Row(
            Modifier.fillMaxWidth().height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SynaGlyph(SynaGlyphKind.Fingerprint, size = 16.dp, tint = SynaLost)
            Text(text = "Public key ID", style = LabelStyle, color = SynaTextLo)
            Text(
                text = publicKeyId,
                modifier = Modifier.weight(1f),
                style = MonoMetaStyle.copy(fontWeight = FontWeight.SemiBold),
                color = SynaTextHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCopy)
                    .semantics { contentDescription = "Copy public key ID" },
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(
                    kind = if (copied) SynaGlyphKind.CheckCircle else SynaGlyphKind.Copy,
                    size = 18.dp,
                    tint = if (copied) SynaGlowBright else SynaTextLo,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Actions
// ---------------------------------------------------------------------------

@Composable
private fun ActionRow(onTrack: () -> Unit, onOpenChat: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActionButton(
            label = "Track on map",
            kind = SynaGlyphKind.Navigation,
            container = SynaGlowBright,
            content = SynaOnBrightTeal,
            modifier = Modifier.weight(1f),
            onClick = onTrack,
        )
        ActionButton(
            label = "Chat",
            kind = SynaGlyphKind.Chat,
            container = SynaSurface,
            content = SynaTextHi,
            modifier = Modifier.weight(1f),
            border = true,
            onClick = onOpenChat,
        )
    }
}

@Composable
private fun ActionButton(
    label: String,
    kind: SynaGlyphKind,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    border: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(container)
            .then(if (border) Modifier.border(1.dp, SynaHairlineSoft, shape) else Modifier)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        SynaGlyph(kind, size = 18.dp, tint = content)
        Spacer(Modifier.width(8.dp))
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
