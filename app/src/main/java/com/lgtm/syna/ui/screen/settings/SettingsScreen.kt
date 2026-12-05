package com.lgtm.syna.ui.screen.settings

import android.content.Context
import android.os.BatteryManager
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import com.lgtm.syna.ui.theme.SynaBlue
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLine
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format
import kotlinx.coroutines.delay

private val MonoMeta = SynaType.MonoMeta
private val HeroTitleStyle = SynaType.Title.copy(fontSize = 24.sp, lineHeight = 30.sp)
private val InnerShape = RoundedCornerShape(12.dp)

/**
 * Profile & Node Identity (PLAN.md §2.8), kept honest to the core and styled like
 * the Profile tab: everything sits flat on the background, separated by hairlines,
 * with no cards. Values come from the real identity / network / location flows (or
 * the battery API); the only control is the real location-sharing switch.
 */
@Composable
fun SettingsScreen(
    container: AppContainer,
    displayName: String,
    onBack: () -> Unit,
    onOpenPermissions: () -> Unit = {},
    onWipeComplete: () -> Unit,
) {
    val vm: SettingsViewModel = viewModel {
        SettingsViewModel(
            container.identity,
            container.accountId,
            container.profile,
            container.network,
            container.contacts,
            container.chat,
            container.locations,
            container.location,
        )
    }
    val status by vm.status.collectAsStateWithLifecycle()
    val peers by vm.peers.collectAsStateWithLifecycle()
    val securedCount by vm.securedCount.collectAsStateWithLifecycle()
    val messageCount by vm.messageCount.collectAsStateWithLifecycle()
    val maxRangeMeters by vm.maxRangeMeters.collectAsStateWithLifecycle()
    val locationSharing by vm.locationSharing.collectAsStateWithLifecycle()

    val online = status is NetworkStatus.Running
    val peerIdHex = remember { vm.peerIdHex() }
    val handle = remember { vm.handle() }

    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val batteryPercent = remember(context) { readBatteryPercent(context) }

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
        SettingsHeader(online = online, onBack = onBack)

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 40.dp),
        ) {
            IdentityBlock(
                callsign = displayName,
                handle = handle,
                online = online,
                securedCount = securedCount,
            )

            Spacer(Modifier.height(20.dp))

            PeerIdRow(peerIdHex = peerIdHex, copied = keyCopied, onCopy = copyKey)

            MeshRow(
                knownPeers = peers.size,
                maxRangeMeters = maxRangeMeters,
                batteryPercent = batteryPercent,
            )

            MenuDivider()
            ToggleRow(
                glyph = SynaGlyphKind.NearMe,
                title = "Share my location",
                subtitle = "Broadcast your position to secured friends",
                checked = locationSharing,
                onCheckedChange = vm::setLocationSharing,
            )
            MenuDivider()
            LinkRow(
                glyph = SynaGlyphKind.Shield,
                title = "Radio & permissions",
                subtitle = "Nearby devices, location and Wi-Fi",
                onClick = onOpenPermissions,
            )
            MenuDivider()
            InfoRow(
                glyph = SynaGlyphKind.Folder,
                title = "Local transcript",
                subtitle = "Saved on this device",
                value = "$messageCount threads",
            )
            MenuDivider()
            DangerRow(
                title = "Clear local identity",
                subtitle = "Removes the key on this device",
                onClick = { wipeOpen = true },
            )

            Spacer(Modifier.height(32.dp))
            Text(
                text = "Syna P2P engine · offline mesh",
                modifier = Modifier.fillMaxWidth(),
                style = SynaType.Caption,
                color = SynaLine,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (wipeOpen) {
        AlertDialog(
            onDismissRequest = { wipeOpen = false },
            title = { Text("Clear local identity?") },
            text = {
                Text(
                    "This removes the local identity key from this device. Messages are not " +
                        "persisted in this build, so you will return to onboarding to create a new " +
                        "node identity.",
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
private fun SettingsHeader(online: Boolean, onBack: () -> Unit) {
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
                text = "Node identity",
                modifier = Modifier.weight(1f),
                style = SynaType.Title,
                color = SynaTextHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            StatusDot(online = online)
        }
    }
}

@Composable
private fun StatusDot(online: Boolean, size: Dp = 8.dp) {
    val color = if (online) SynaGlowBright else SynaLost
    Box(
        Modifier
            .size(size)
            .background(color, CircleShape),
    )
}

// ---------------------------------------------------------------------------
// Identity (flat, same rhythm as the Profile tab)
// ---------------------------------------------------------------------------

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
            shape = RoundedCornerShape(20.dp),
            background = SynaSurfaceHigh,
            contentColor = SynaTextHi,
            ring = SynaHairlineSoft,
            ringWidth = 1.dp,
        )
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = callsign,
                style = HeroTitleStyle,
                color = SynaTextHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = handle,
                style = SynaType.Caption,
                color = SynaBlue,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier
                        .size(6.dp)
                        .background(if (online) SynaGlowBright else SynaLost, CircleShape),
                )
                Text(
                    text = if (online) "Online · $securedCount secured" else "Offline",
                    style = SynaType.Caption,
                    color = SynaTextLo,
                )
            }
        }
    }
}

@Composable
private fun PeerIdRow(peerIdHex: String, copied: Boolean, onCopy: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MenuDivider()
        Row(
            Modifier.fillMaxWidth().height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SynaGlyph(SynaGlyphKind.Fingerprint, size = 16.dp, tint = SynaLost)
            Text(text = "Peer ID", style = SynaType.Label, color = SynaTextLo)
            Text(
                text = peerIdHex,
                modifier = Modifier.weight(1f),
                style = MonoMeta.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp),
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

@Composable
private fun MeshRow(
    knownPeers: Int,
    maxRangeMeters: Double?,
    batteryPercent: Int?,
) {
    val rangeParts = maxRangeMeters?.let { Format.distanceParts(it) }
    val range = rangeParts?.let { "${it.first} ${it.second}" } ?: "—"
    val battery = batteryPercent?.let { "$it%" } ?: "—"
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SynaGlyph(SynaGlyphKind.Hub, size = 20.dp, tint = SynaTextLo)
        Column(Modifier.weight(1f)) {
            Text(
                text = "Mesh status",
                style = SynaType.Body.copy(fontWeight = FontWeight.SemiBold),
                color = SynaTextHi,
            )
            Text(
                text = "$knownPeers peers · $range · $battery battery",
                style = SynaType.Caption,
                color = SynaLost,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Flat menu rows
// ---------------------------------------------------------------------------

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
        SynaGlyph(glyph, size = 20.dp, tint = SynaTextLo)
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = SynaType.Body.copy(fontWeight = FontWeight.SemiBold),
                color = SynaTextHi,
            )
            Text(
                text = subtitle,
                style = SynaType.Caption,
                color = SynaLost,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SynaGlyph(SynaGlyphKind.ChevronRight, size = 18.dp, tint = SynaTextLo)
    }
}

@Composable
private fun InfoRow(
    glyph: SynaGlyphKind,
    title: String,
    subtitle: String,
    value: String,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SynaGlyph(glyph, size = 20.dp, tint = SynaTextLo)
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = SynaType.Body.copy(fontWeight = FontWeight.SemiBold),
                color = SynaTextHi,
            )
            Text(text = subtitle, style = SynaType.Caption, color = SynaLost, maxLines = 1)
        }
        Text(
            text = value,
            style = MonoMeta,
            color = SynaTextHi,
            maxLines = 1,
        )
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

/** Battery capacity in percent, or null when the platform cannot report it. */
private fun readBatteryPercent(context: Context): Int? = runCatching {
    val manager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }
}.getOrNull()
