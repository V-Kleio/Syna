package com.lgtm.syna.ui.screen.settings

import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.InitialsAvatar
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.isDebuggable
import kotlinx.coroutines.delay

private val InnerShape = RoundedCornerShape(12.dp)

/**
 * Minimal Settings: who this device is, location sharing, radio permissions and
 * the single destructive action. Everything sits flat on the background with no
 * cards and no telemetry.
 */
@Composable
fun SettingsScreen(
    container: AppContainer,
    displayName: String,
    onBack: () -> Unit,
    onOpenPermissions: () -> Unit = {},
    onOpenDebug: () -> Unit = {},
    onWipeComplete: () -> Unit,
) {
    val vm: SettingsViewModel = viewModel {
        SettingsViewModel(
            container.identity,
            container.accountId,
            container.profile,
        )
    }
    val locationSharing by vm.locationSharing.collectAsStateWithLifecycle()

    val peerIdHex = remember { vm.peerIdHex() }

    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    var wipeOpen by rememberSaveable { mutableStateOf(false) }
    var keyCopied by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(keyCopied) {
        if (keyCopied) {
            delay(1_500)
            keyCopied = false
        }
    }

    val copyKey: () -> Unit = {
        clipboard.setText(AnnotatedString(peerIdHex))
        keyCopied = true
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(SynaBg)
            .navigationBarsPadding(),
    ) {
        SettingsHeader(onBack = onBack)

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 40.dp),
        ) {
            IdentityRow(
                callsign = displayName,
                peerIdHex = peerIdHex,
                copied = keyCopied,
                onCopy = copyKey,
            )

            Spacer(Modifier.height(20.dp))

            SectionLabel("Network")
            ToggleRow(
                glyph = SynaGlyphKind.NearMe,
                title = "Share my location",
                subtitle = "Broadcasts to secured friends",
                checked = locationSharing,
                onCheckedChange = vm::setLocationSharing,
            )
            MenuDivider()
            LinkRow(
                glyph = SynaGlyphKind.Shield,
                title = "Radio & permissions",
                onClick = onOpenPermissions,
            )

            if (context.isDebuggable()) {
                Spacer(Modifier.height(20.dp))
                SectionLabel("Developer")
                LinkRow(
                    glyph = SynaGlyphKind.Tune,
                    title = "Debug states",
                    onClick = onOpenDebug,
                )
            }

            Spacer(Modifier.height(20.dp))

            SectionLabel("Data")
            DangerRow(
                title = "Clear local identity",
                subtitle = "Removes the key on this device",
                onClick = { wipeOpen = true },
            )
        }
    }

    if (wipeOpen) {
        AlertDialog(
            onDismissRequest = { wipeOpen = false },
            title = { Text("Clear local identity?") },
            text = {
                Text(
                    "This removes the local identity key and the data saved on this device. " +
                        "You will return to onboarding to create a new node identity.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        wipeOpen = false
                        vm.wipe()
                        onWipeComplete()
                    },
                ) {
                    Text("Clear identity", color = SynaDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { wipeOpen = false }) { Text("Cancel") }
            },
            containerColor = SynaSurface,
            titleContentColor = SynaTextHi,
            textContentColor = SynaTextLo,
        )
    }
}

// ---------------------------------------------------------------------------
// Header
// ---------------------------------------------------------------------------

@Composable
private fun SettingsHeader(onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(SynaBg)
            .statusBarsPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(InnerShape)
                    .clickable(onClick = onBack)
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.ArrowBack, size = 24.dp, tint = SynaTextHi)
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Settings",
                modifier = Modifier.weight(1f),
                style = SynaType.Title,
                color = SynaTextHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Identity
// ---------------------------------------------------------------------------

@Composable
private fun IdentityRow(
    callsign: String,
    peerIdHex: String,
    copied: Boolean,
    onCopy: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        InitialsAvatar(
            name = callsign,
            size = 56.dp,
            shape = RoundedCornerShape(16.dp),
            background = SynaSurfaceHigh,
            contentColor = SynaTextHi,
            ring = SynaHairlineSoft,
            ringWidth = 1.dp,
        )
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = callsign,
                style = SynaType.HeadlineSm,
                color = SynaTextHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(text = "peer", style = SynaType.Caption, color = SynaTextLo)
                Text(
                    text = peerIdHex,
                    modifier = Modifier.weight(1f),
                    style = SynaType.MonoMeta,
                    color = SynaTextHi,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(InnerShape)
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
}

// ---------------------------------------------------------------------------
// Flat menu rows
// ---------------------------------------------------------------------------

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
        style = SynaType.Caption,
        color = SynaTextLo,
    )
}

@Composable
private fun MenuDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 52.dp)
            .height(1.dp)
            .background(SynaHairlineSoft),
    )
}

@Composable
private fun ToggleRow(
    glyph: SynaGlyphKind,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SynaGlyph(glyph, size = 20.dp, tint = SynaTextLo)
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = SynaType.Body.copy(fontWeight = FontWeight.SemiBold),
                color = SynaTextHi,
            )
            Text(
                text = subtitle,
                style = SynaType.Caption,
                color = SynaLost,
                maxLines = 2,
            )
        }
        SynaSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun LinkRow(
    glyph: SynaGlyphKind,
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
        SynaGlyph(glyph, size = 20.dp, tint = SynaTextLo)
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
private fun DangerRow(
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
        SynaGlyph(SynaGlyphKind.DeleteSweep, size = 20.dp, tint = SynaDanger)
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = SynaType.Body.copy(fontWeight = FontWeight.Medium),
                color = SynaDanger,
            )
            Text(text = subtitle, style = SynaType.Caption, color = SynaLost, maxLines = 1)
        }
        SynaGlyph(SynaGlyphKind.ChevronRight, size = 18.dp, tint = SynaLost)
    }
}

@Composable
private fun SynaSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Box(
        Modifier
            .size(width = 48.dp, height = 24.dp)
            .clip(CircleShape)
            .background(if (checked) SynaGlowBright else SynaSurfaceHigh)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(2.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .size(20.dp)
                .background(if (checked) SynaOnBrightTeal else SynaLost, CircleShape),
        )
    }
}
