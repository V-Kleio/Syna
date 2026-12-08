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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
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
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLost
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
import kotlin.math.roundToInt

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
) {
    val vm: PeerDetailsViewModel = viewModel(key = "peer-${peer.value}") {
        PeerDetailsViewModel(container.contacts, container.network, container.locations, container.location, peer)
    }
    val peers by vm.peers.collectAsStateWithLifecycle()
    val lastLocation by vm.lastLocation.collectAsStateWithLifecycle()
    val myLocation by vm.myLocation.collectAsStateWithLifecycle()
    val friend by vm.friend.collectAsStateWithLifecycle()
    val operationError by vm.operationError.collectAsStateWithLifecycle()

    var editOpen by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var removeOpen by rememberSaveable { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }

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
                    originalName = contact.friend.originalDisplayName,
                    state = state,
                    peerIdShort = IdentityFormat.peerIdShort(peer),
                    onEdit = {
                        draft = contact.friend.displayName
                        editOpen = true
                    },
                    onRestore = vm::restoreOriginalName,
                )

                LocationLine(
                    distanceMeters = distance,
                    bearingDeg = bearing,
                    fixTime = fix?.fixTime,
                    accuracyM = fix?.accuracyM,
                    myAccuracyM = myFix?.accuracyM,
                )

                Text(
                    text = "Verified via QR. Stored locally on this device.",
                    style = CaptionStyle,
                    color = SynaTextLo,
                )

                Text(
                    text = "Remove contact",
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            vm.clearOperationError()
                            removeOpen = true
                        }
                        .padding(vertical = 12.dp),
                    style = CaptionStyle,
                    color = SynaDanger,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    if (removeOpen && contact != null) {
        AlertDialog(
            onDismissRequest = { if (!removing) removeOpen = false },
            modifier = Modifier.width(340.dp),
            containerColor = SynaSurfaceHigh,
            title = { Text("Remove ${contact.friend.displayName}?", style = ScreenTitleStyle, color = SynaTextHi) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This removes ${contact.friend.displayName} from this device. They won't be notified. " +
                            "They can still send messages, but you won't receive them. " +
                            "Your local chat history with them will be deleted.",
                        style = CaptionStyle,
                        color = SynaTextLo,
                    )
                    operationError?.let { message ->
                        Text(message, style = CaptionStyle, color = SynaDanger)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !removing,
                    onClick = {
                        removing = true
                        vm.removeFriend {
                            removing = false
                            onBack()
                        }
                    },
                ) {
                    Text(if (removing) "Removing…" else "Remove", color = SynaDanger)
                }
            },
            dismissButton = {
                TextButton(enabled = !removing, onClick = { removeOpen = false }) {
                    Text("Cancel", color = SynaTextLo)
                }
            },
        )
    }

    if (editOpen && contact != null) {
        EditContactNameDialog(
            draft = draft,
            onDraftChange = { draft = it },
            error = operationError,
            saving = saving,
            onDismiss = { if (!saving) editOpen = false },
            onSave = {
                val trimmed = draft.trim()
                if (trimmed.isNotEmpty() && trimmed.length <= 64) {
                    saving = true
                    vm.renameFriend(trimmed) { ok ->
                        saving = false
                        if (ok) editOpen = false
                    }
                }
            },
        )
    }
}

@Composable
private fun EditContactNameDialog(
    draft: String,
    onDraftChange: (String) -> Unit,
    error: String?,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SynaSurfaceHigh,
        title = { Text("Contact name", style = ScreenTitleStyle, color = SynaTextHi) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "This name is saved on this device only.",
                    style = CaptionStyle,
                    color = SynaTextLo,
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SynaSurfaceHighest)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (draft.isEmpty()) {
                        Text("Contact name", style = BodyStyle, color = SynaTextLo.copy(alpha = 0.55f))
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { onDraftChange(it.take(64)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = BodyStyle.copy(color = SynaTextHi),
                        cursorBrush = SolidColor(SynaGlowBright),
                    )
                }
                if (error != null) {
                    Text(error, style = CaptionStyle, color = SynaDanger)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && draft.trim().isNotEmpty(),
                onClick = onSave,
            ) {
                Text(if (saving) "Saving…" else "Save", color = SynaGlowBright)
            }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) {
                Text("Cancel", color = SynaTextLo)
            }
        },
    )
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
    originalName: String,
    state: PeerState,
    peerIdShort: String,
    onEdit: () -> Unit,
    onRestore: () -> Unit,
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    modifier = Modifier.weight(1f),
                    style = HeroTitleStyle,
                    color = SynaTextHi,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onEdit)
                        .semantics { contentDescription = "Edit contact name" },
                    contentAlignment = Alignment.Center,
                ) {
                    SynaGlyph(SynaGlyphKind.Edit, size = 16.dp, tint = SynaTextLo)
                }
            }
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
            if (originalName.isNotBlank() && originalName != name) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Original: $originalName",
                        modifier = Modifier.weight(1f),
                        style = CaptionStyle,
                        color = SynaTextLo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Restore",
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onRestore)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        style = CaptionStyle,
                        color = SynaGlowBright,
                    )
                }
            }
        }
    }
}

@Composable
private fun LocationLine(
    distanceMeters: Double?,
    bearingDeg: Float?,
    fixTime: Long?,
    accuracyM: Float?,
    myAccuracyM: Float?,
) {
    val meta = when {
        distanceMeters != null && bearingDeg != null ->
            "${Format.distance(distanceMeters)} · ${RadarMath.cardinalLong(bearingDeg)}"
        distanceMeters != null -> Format.distance(distanceMeters)
        else -> "Awaiting location fix"
    }
    val age = fixTime
        ?.takeIf { it > 0L }
        ?.let { "Last fix " + Format.shortAgo(it, System.currentTimeMillis()) }
    val accuracy = listOfNotNull(
        myAccuracyM?.roundToInt()?.let { "You ±$it m" },
        accuracyM?.roundToInt()?.let { "They ±$it m" },
    ).joinToString(" · ")
    val detail = listOfNotNull(age, accuracy.takeIf { it.isNotBlank() }).joinToString(" · ")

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
                style = SynaType.Label.copy(fontSize = 14.sp),
                color = if (distanceMeters != null) SynaTextHi else SynaTextLo,
            )
            if (detail.isNotBlank()) {
                Text(text = detail, style = CaptionStyle, color = SynaLost)
            }
        }
    }
}
