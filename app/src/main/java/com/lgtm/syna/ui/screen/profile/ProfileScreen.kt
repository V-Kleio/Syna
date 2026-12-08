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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.syna.AppContainer
import com.lgtm.syna.radio.RadioState
import com.lgtm.syna.ui.components.InitialsAvatar
import com.lgtm.syna.ui.components.RadioStatusIcon
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaOnGlow
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val HeroTitleStyle = SynaType.Title.copy(fontSize = 24.sp, lineHeight = 30.sp)
private val ScreenTitleStyle = SynaType.Title
private val BodyStyle = SynaType.Body
private val LabelStyle = SynaType.Label
private val MonoMetaStyle = SynaType.MonoMeta
private val CaptionStyle = SynaType.Caption

/**
 * Profile is tab 2 (`You`) of the three-tab shell (PLAN-ADDITIONS §3.2).
 *
 * It answers “who am I on this mesh?” with the identity block, peer ID, callsign
 * editing, Settings, lock, and a guarded local reset. Technical node data stays in
 * Settings; there is no RF telemetry or storage instrumentation here.
 */
@Composable
fun ProfileTab(
    container: AppContainer,
    displayName: String,
    onNameChange: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPair: () -> Unit,
    onCreateIdentity: () -> Unit,
    radioState: RadioState,
    onRadioClick: () -> Unit,
) {
    val vm: ProfileViewModel = viewModel {
        ProfileViewModel(
            container.profile,
            container.identity,
            container.accountId,
        )
    }
    val hasIdentity = vm.hasIdentity()
    val callsign = displayName.trim().ifBlank { "Local Node" }
    val peerIdShort = remember { vm.peerIdShort() }
    val fullPeerId = remember { vm.fullPeerId() }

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
    var resetOpen by rememberSaveable { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }
    var resetError by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(SynaBg).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Profile",
                modifier = Modifier.weight(1f),
                style = SynaType.LargeTitle,
                color = SynaTextHi,
            )
            RadioStatusIcon(
                state = radioState,
                connected = false,
                onClick = onRadioClick,
            )
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            if (!hasIdentity) {
                NoIdentityPanel(onCreateIdentity = onCreateIdentity)
            } else {
                IdentityBlock(
                    callsign = callsign,
                    peerIdShort = peerIdShort ?: "—",
                    copied = copied,
                    onCopy = {
                        fullPeerId?.let { clipboard.setText(AnnotatedString(it)) }
                        copied = true
                    },
                    onEditCallsign = {
                        draft = displayName
                        editOpen = true
                    },
                )

                ShowQrButton(onClick = onOpenPair)
            }

            Column {
                Text(
                    text = "Menu",
                    style = CaptionStyle,
                    color = SynaTextLo,
                )
                ProfileMenuRow(
                    title = "Node & settings",
                    onClick = onOpenSettings,
                )
                Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairlineSoft))
                ProfileMenuRow(
                    title = "Lock profile",
                    onClick = vm::lock,
                )
                Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairlineSoft))
                ProfileDangerRow(
                    title = "Reset profile",
                    subtitle = "Deletes this account and its data",
                    onClick = {
                        resetError = null
                        resetOpen = true
                    },
                )
            }

            LocalNote()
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

    if (resetOpen) {
        AlertDialog(
            onDismissRequest = { if (!resetting) resetOpen = false },
            title = { Text("Reset profile?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This removes this local profile, its contacts, and its saved " +
                            "messages from this device. You will return to onboarding to " +
                            "create a new identity.",
                    )
                    val error = resetError
                    if (error != null) {
                        Text(text = error, style = SynaType.Caption, color = SynaDanger)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !resetting,
                    onClick = {
                        resetting = true
                        resetError = null
                        scope.launch {
                            runCatching { vm.resetProfile() }
                                .onSuccess { resetOpen = false }
                                .onFailure {
                                    resetError = it.message?.takeIf(String::isNotBlank)
                                        ?: "Could not reset the local profile. Try again."
                                    resetting = false
                                }
                        }
                    },
                ) {
                    Text("Reset profile", color = SynaDanger)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !resetting,
                    onClick = { resetOpen = false },
                ) {
                    Text("Cancel", color = SynaTextLo)
                }
            },
            containerColor = SynaSurface,
            titleContentColor = SynaTextHi,
            textContentColor = SynaTextLo,
        )
    }
}

// ---------------------------------------------------------------------------
// Header + identity
// ---------------------------------------------------------------------------

@Composable
private fun IdentityBlock(
    callsign: String,
    peerIdShort: String,
    copied: Boolean,
    onCopy: () -> Unit,
    onEditCallsign: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        InitialsAvatar(
            name = callsign,
            size = 72.dp,
            shape = RoundedCornerShape(20.dp),
            background = SynaSurfaceHighest,
            contentColor = SynaTextHi,
            ring = SynaTealMuted.copy(alpha = 0.35f),
            ringWidth = 1.dp,
        )
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = callsign,
                    modifier = Modifier.weight(1f),
                    style = HeroTitleStyle,
                    color = SynaTextHi,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onEditCallsign)
                        .semantics { contentDescription = "Edit callsign" },
                    contentAlignment = Alignment.Center,
                ) {
                    SynaGlyph(SynaGlyphKind.Edit, size = 17.dp, tint = SynaTextLo)
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = peerIdShort,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MonoMetaStyle,
                    color = SynaTextLo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onCopy)
                        .semantics { contentDescription = "Copy peer ID" },
                    contentAlignment = Alignment.Center,
                ) {
                    SynaGlyph(
                        kind = if (copied) SynaGlyphKind.CheckCircle else SynaGlyphKind.Copy,
                        size = 16.dp,
                        tint = if (copied) SynaGlowBright else SynaTextLo,
                    )
                }
            }
        }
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
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SynaGlow)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        SynaGlyph(SynaGlyphKind.Qr, size = 18.dp, tint = SynaOnGlow)
        Spacer(Modifier.width(8.dp))
        Text(text = "Show QR", style = LabelStyle, color = SynaOnGlow)
    }
}

@Composable
private fun ProfileMenuRow(
    title: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = SynaType.Body.copy(fontWeight = FontWeight.SemiBold),
            color = SynaTextHi,
        )
        SynaGlyph(SynaGlyphKind.ChevronRight, size = 18.dp, tint = SynaTextLo)
    }
}

@Composable
private fun ProfileDangerRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = SynaType.Body.copy(fontWeight = FontWeight.Medium),
                color = SynaDanger,
            )
            Text(
                text = subtitle,
                style = CaptionStyle,
                color = SynaLost,
                maxLines = 1,
            )
        }
        SynaGlyph(SynaGlyphKind.ChevronRight, size = 18.dp, tint = SynaLost)
    }
}

@Composable
private fun LocalNote() {
    Text(
        text = "Profile data stays on this device. Syna has no account server.",
        style = CaptionStyle,
        color = SynaLost,
    )
}

// ---------------------------------------------------------------------------
// Empty state
// ---------------------------------------------------------------------------

@Composable
private fun NoIdentityPanel(onCreateIdentity: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SynaSurfaceHigh)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = "No local node yet", style = ScreenTitleStyle, color = SynaTextHi)
        Text(
            text = "Create a local identity to use the mesh.",
            style = BodyStyle,
            color = SynaTextLo,
        )
        Row(
            Modifier
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SynaGlow)
                .clickable(onClick = onCreateIdentity)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Create identity",
                style = LabelStyle,
                color = SynaOnGlow,
            )
            SynaGlyph(SynaGlyphKind.ArrowForward, size = 16.dp, tint = SynaOnGlow)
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
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(SynaSurfaceHigh)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = "Edit callsign", style = SynaType.HeadlineSm, color = SynaTextHi)
            CallsignField(value = draft, onValueChange = onDraftChange)
            Text(
                text = "Changes your label and QR name. Your peer ID and key do not change.",
                style = CaptionStyle,
                color = SynaTextLo,
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel", color = SynaTextLo) }
                TextButton(onClick = onSave, enabled = draft.isNotBlank()) {
                    Text("Save", color = if (draft.isNotBlank()) SynaGlowBright else SynaLost)
                }
            }
        }
    }
}

@Composable
private fun CallsignField(value: String, onValueChange: (String) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(SynaSurface)
            .border(1.dp, SynaHairlineSoft, shape)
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
