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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaOnGlow
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.IdentityFormat
import com.lgtm.syna.ui.util.RadarMath
import com.lgtm.syna.ui.util.peerStateColor
import java.util.UUID

private val HeroTitleStyle = SynaType.Title.copy(fontSize = 24.sp, lineHeight = 30.sp)
private val ScreenTitleStyle = SynaType.Title
private val BodyStyle = SynaType.Body
private val MonoMetaStyle = SynaType.MonoMeta
private val CaptionStyle = SynaType.Caption

/**
 * Peer details (PLAN-ADDITIONS §7).
 *
 * Shows the saved contact, live presence, location and actions. Contacts are
 * verified at QR-pairing time; this screen has no safety code or public-key
 * accessor because [com.lgtm.core.data.model.FriendContact] does not expose one.
 */
@Composable
fun PeerDetailsScreen(
    container: AppContainer,
    peer: PeerId,
    onBack: () -> Unit,
    onOpenChat: (UUID) -> Unit,
    onTrack: (UUID) -> Unit,
) {
    val vm: PeerDetailsViewModel = viewModel(key = "peer-${peer.value}") {
        PeerDetailsViewModel(container.contacts, container.network, container.locations, container.location, peer)
    }
    val peers by vm.peers.collectAsStateWithLifecycle()
    val lastLocation by vm.lastLocation.collectAsStateWithLifecycle()
    val myLocation by vm.myLocation.collectAsStateWithLifecycle()
    val friend by vm.friend.collectAsStateWithLifecycle()

    val contact = friend
    val state = peers[peer] ?: PeerState.LOST
    val fix = lastLocation?.fix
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
            if (contact == null) {
                SynaState(
                    kind = SynaStateKind.Empty,
                    title = "Peer not found",
                    body = "This node is not in the local contact list.",
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                IdentityBlock(
                    name = contact.friend.displayName,
                    state = state,
                    peerIdShort = IdentityFormat.peerIdShort(peer),
                )

                LocationLine(
                    distanceMeters = distance,
                    bearingDeg = bearing,
                    accuracyM = fix?.accuracyM,
                    fixTime = fix?.fixTime,
                )

                ActionRow(
                    onTrack = { onTrack(contact.friend.friendId) },
                    onOpenChat = { onOpenChat(contact.friend.friendId) },
                )

                Text(
                    text = "This contact was verified when you scanned their pairing code. " +
                        "The code is stored locally on this device.",
                    style = BodyStyle,
                    color = SynaLost,
                )
            }
        }
    }
}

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
                style = HeroTitleStyle,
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
            container = SynaGlow,
            content = SynaOnGlow,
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
    val shape = RoundedCornerShape(14.dp)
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
            style = SynaType.Label,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
