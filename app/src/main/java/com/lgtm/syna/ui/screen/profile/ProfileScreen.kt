package com.lgtm.syna.ui.screen.profile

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.InitialsAvatar
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLine
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaSurfaceLow
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format
import kotlinx.coroutines.delay

private val TitleStyle = SynaType.HeadlineMd
private val ScreenTitleStyle = SynaType.HeadlineSm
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
private val StatValueStyle = SynaType.HeadlineLg

/**
 * Login is a full-screen route owned by SynaNav. HomeScreen composes ProfileTab
 * without a login callback, so the route opener is provided once at the NavHost
 * root; the default keeps previews and standalone composition harmless.
 */
val LocalOpenLogin = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * Profile is tab 2 (`You`) of the three-tab shell (PLAN-ADDITIONS §3.2).
 *
 * It answers “who am I on this mesh?” with the identity block, live personal stats,
 * peer ID, callsign editing, and the single link to Settings. Technical node data
 * stays in Settings; there is no RF telemetry, storage, or destructive action here.
 */
@Composable
fun ProfileTab(
    container: AppContainer,
    displayName: String,
    onNameChange: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPair: () -> Unit,
    onCreateIdentity: () -> Unit,
) {
    val vm: ProfileViewModel = viewModel {
        ProfileViewModel(container.identity, container.network, container.location)
    }
    val status by vm.status.collectAsStateWithLifecycle()
    val messageCount by vm.messageCount.collectAsStateWithLifecycle()
    val securedCount by vm.securedCount.collectAsStateWithLifecycle()
    val nearestMeters by vm.nearestMeters.collectAsStateWithLifecycle()

    val hasIdentity = vm.hasIdentity()
    val callsign = displayName.trim().ifBlank { "Local Node" }
    val online = status is NetworkStatus.Running
    val peerIdShort = remember { vm.peerIdShort() }
    val fullPeerId = remember { vm.fullPeerId() }
    val handle = remember { vm.handle() }
    val openLogin = LocalOpenLogin.current

    val clipboard = LocalClipboardManager.current
    var copied by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1_500)
            copied = false
        }
    }

    var editOpen by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }

    Column(Modifier.fillMaxSize().background(SynaBg)) {
        ProfileHeader(name = callsign)

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            if (!hasIdentity) {
                NoIdentityPanel(onCreateIdentity = onCreateIdentity)
            } else {
                IdentityBlock(
                    callsign = callsign,
                    handle = handle ?: "@node",
                    online = online,
                    securedCount = securedCount,
                )

                PeerIdRow(
                    peerIdShort = peerIdShort ?: "—",
                    copied = copied,
                    onCopy = {
                        fullPeerId?.let { clipboard.setText(AnnotatedString(it)) }
                        copied = true
                    },
                )

                StatsRow(
                    messageCount = messageCount,
                    friendCount = vm.friendCount,
                    securedCount = securedCount,
                    nearestMeters = nearestMeters,
                )

                ShowQrButton(onClick = onOpenPair)

                TextAction(
                    label = "Edit callsign",
                    kind = SynaGlyphKind.Badge,
                    onClick = {
                        draft = displayName
                        editOpen = true
                    },
                )
            }

            SettingsRow(onClick = onOpenSettings)

            LocalSignInRow(onClick = openLogin)

            LocalNote()

            Text(
                text = "Syna · local only",
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                style = MonoMetaStyle,
                color = SynaLine,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (editOpen) {
        EditCallsignDialog(
            draft = draft,
            onDraftChange = { draft = it },
            onDismiss = { editOpen = false },
            onSave = {
                val trimmed = draft.trim()
                if (trimmed.isNotEmpty()) {
                    onNameChange(trimmed)
                    editOpen = false
                }
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Header + identity
// ---------------------------------------------------------------------------

@Composable
private fun ProfileHeader(name: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InitialsAvatar(
            name = name,
            size = 28.dp,
            shape = RoundedCornerShape(8.dp),
            background = SynaSurfaceHighest,
            contentColor = SynaTealMuted,
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(text = "You", style = ScreenTitleStyle, color = SynaTextHi)
            Text(text = "Local node", style = MonoMetaStyle, color = SynaTealMuted)
        }
    }
}

@Composable
private fun IdentityBlock(
    callsign: String,
    handle: String,
    online: Boolean,
    securedCount: Int,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        InitialsAvatar(
            name = callsign,
            size = 72.dp,
            shape = RoundedCornerShape(16.dp),
            background = SynaSurfaceHighest,
            contentColor = SynaTextHi,
            ring = SynaTealMuted.copy(alpha = 0.35f),
            ringWidth = 1.dp,
        )
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = callsign,
                style = TitleStyle,
                color = SynaTextHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = handle, style = MonoMetaStyle, color = SynaTealMuted)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier
                        .size(6.dp)
                        .background(if (online) SynaTealMuted else SynaLost, CircleShape),
                )
                Text(
                    text = if (online) "Online · $securedCount secured" else "Offline",
                    style = CaptionStyle,
                    color = SynaTextLo,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Peer ID
// ---------------------------------------------------------------------------

@Composable
private fun PeerIdRow(
    peerIdShort: String,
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
            Text(text = "Peer ID", style = LabelStyle, color = SynaTextLo)
            Text(
                text = peerIdShort,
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
                    .semantics { contentDescription = "Copy peer ID" },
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
// Personal stats
// ---------------------------------------------------------------------------

@Composable
private fun StatsRow(
    messageCount: Int,
    friendCount: Int,
    securedCount: Int,
    nearestMeters: Double?,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        StatCell(
            label = "Messages",
            value = messageCount.toString(),
            caption = "on this device",
            modifier = Modifier.weight(1f),
        )
        StatCell(
            label = "Friends",
            value = friendCount.toString(),
            caption = "$securedCount secured",
            modifier = Modifier.weight(1f),
        )
        StatCell(
            label = "Nearest",
            value = nearestMeters?.let { Format.distance(it) } ?: "—",
            caption = if (nearestMeters != null) "live fix" else "no fix",
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, style = CaptionStyle, color = SynaLost)
        Text(
            text = value,
            style = StatValueStyle,
            color = SynaTextHi,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(text = caption, style = CaptionStyle, color = SynaTextLo)
    }
}

// ---------------------------------------------------------------------------
// Actions
// ---------------------------------------------------------------------------

@Composable
private fun ShowQrButton(onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(SynaGlowBright)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        SynaGlyph(SynaGlyphKind.Qr, size = 18.dp, tint = SynaOnBrightTeal)
        Spacer(Modifier.width(8.dp))
        Text(text = "Show QR", style = LabelStyle, color = SynaOnBrightTeal)
    }
}

@Composable
private fun TextAction(
    label: String,
    kind: SynaGlyphKind,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SynaGlyph(kind, size = 18.dp, tint = SynaGlowBright)
        Text(
            text = label,
            style = LabelStyle,
            color = SynaGlowBright,
        )
    }
}

@Composable
private fun SettingsRow(onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairlineSoft))
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SynaGlyph(SynaGlyphKind.Tune, size = 20.dp, tint = SynaGlowBright)
            Column(Modifier.weight(1f)) {
                Text(text = "Node & settings", style = LabelStyle, color = SynaTextHi)
                Text(
                    text = "Key, radio, storage, danger zone",
                    style = MonoMetaStyle,
                    color = SynaLost,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SynaGlyph(SynaGlyphKind.ChevronRight, size = 18.dp, tint = SynaTextLo)
        }
    }
}

@Composable
private fun LocalSignInRow(onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairlineSoft))
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SynaGlyph(SynaGlyphKind.Lock, size = 20.dp, tint = SynaTextLo)
            Column(Modifier.weight(1f)) {
                Text(text = "Local sign-in", style = LabelStyle, color = SynaTextHi)
                Text(
                    text = "Continue with this key or replace it",
                    style = MonoMetaStyle,
                    color = SynaLost,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SynaGlyph(SynaGlyphKind.ChevronRight, size = 18.dp, tint = SynaTextLo)
        }
    }
}

@Composable
private fun LocalNote() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SynaGlyph(SynaGlyphKind.Lock, size = 14.dp, tint = SynaLost)
        Text(
            text = "Profile data stays on this device. Syna has no account server.",
            style = CaptionStyle,
            color = SynaLost,
        )
    }
}

// ---------------------------------------------------------------------------
// Empty state
// ---------------------------------------------------------------------------

@Composable
private fun NoIdentityPanel(onCreateIdentity: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SynaSurfaceLow)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = "No local node yet", style = TitleStyle, color = SynaTextHi)
        Text(
            text = "Create a local identity to use the mesh.",
            style = BodyStyle,
            color = SynaTextLo,
        )
        Row(
            Modifier
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SynaGlowBright)
                .clickable(onClick = onCreateIdentity)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Create identity",
                style = LabelStyle,
                color = SynaOnBrightTeal,
            )
            SynaGlyph(SynaGlyphKind.ArrowForward, size = 16.dp, tint = SynaOnBrightTeal)
        }
    }
}

// ---------------------------------------------------------------------------
// Edit-callsign dialog
// ---------------------------------------------------------------------------

@Composable
private fun EditCallsignDialog(
    draft: String,
    onDraftChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SynaSurface,
        titleContentColor = SynaTextHi,
        textContentColor = SynaTextLo,
        title = { Text("Edit callsign") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CallsignField(value = draft, onValueChange = onDraftChange)
                Text(
                    text = "Changes your label and QR name. Your peer ID and key do not change.",
                    style = CaptionStyle,
                    color = SynaTextLo,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = draft.isNotBlank()) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun CallsignField(value: String, onValueChange: (String) -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(SynaSurfaceHighest.copy(alpha = 0.6f))
            .border(1.dp, SynaLine.copy(alpha = 0.6f), shape)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = "e.g. Raven-1",
                style = BodyStyle,
                color = SynaTextLo.copy(alpha = 0.5f),
            )
        }
        BasicTextField(
            value = value,
            onValueChange = { if (it.length <= 24) onValueChange(it) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            textStyle = BodyStyle.copy(color = SynaTextHi, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(SynaGlowBright),
        )
    }
}
