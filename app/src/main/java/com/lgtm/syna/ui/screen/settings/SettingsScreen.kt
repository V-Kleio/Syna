package com.lgtm.syna.ui.screen.settings

import android.content.Context
import android.os.BatteryManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.TextUnit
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
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format
import kotlinx.coroutines.delay

private val MonoMeta = SynaType.MonoMeta

private val CardShape = RoundedCornerShape(12.dp)
private val InnerShape = RoundedCornerShape(8.dp)

/**
 * Profile & Node Identity (PLAN.md §2.8), reduced to what the core can actually back.
 *
 * Everything shown here is either read from the real identity / network / location
 * flows or is a platform reading (battery). Controls with no core support were
 * removed rather than left as inert switches; the one genuine radio preference
 * (location sharing) is wired to [com.lgtm.core.network.api.SynaNetwork].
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
        SettingsViewModel(container.identity, container.accountId, container.network, container.location)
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

    // Local clipboard only: no storage, no permission, no network.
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
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IdentityHeroCard(
                displayName = displayName,
                peerIdHex = peerIdHex,
                handle = handle,
                online = online,
                securedCount = securedCount,
                keyCopied = keyCopied,
                onCopyKey = copyKey,
            )

            MeshStatusCard(
                maxRangeMeters = maxRangeMeters,
                knownPeers = peers.size,
                batteryPercent = batteryPercent,
            )

            SectionCard {
                SectionTitle(glyph = SynaGlyphKind.Shield, label = "Sharing")
                ToggleRow(
                    title = "Share my location",
                    subtitle = "Broadcast your position to secured friends",
                    checked = locationSharing,
                    onCheckedChange = vm::setLocationSharing,
                )
            }

            PermissionsSection(onClick = onOpenPermissions)

            LocalDataRow(messageCount = messageCount)

            DangerSection(onClearIdentity = { wipeOpen = true })

            Text(
                text = "Syna P2P engine · offline mesh",
                modifier = Modifier.fillMaxWidth(),
                style = MonoMeta,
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
        Column(
            Modifier
                .fillMaxWidth()
                .height(80.dp)
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                Modifier.fillMaxWidth().height(28.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusDot(online = online)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (online) "Syna · connected" else "Syna · offline",
                    style = MonoMeta,
                    color = if (online) SynaGlowBright else SynaLost,
                    maxLines = 1,
                )
            }
            Row(
                Modifier.fillMaxWidth().height(44.dp),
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
                SynaGlyph(SynaGlyphKind.Compass, size = 22.dp, tint = SynaGlowBright)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Node identity",
                    style = SynaType.Title,
                    color = SynaTextHi,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairlineSoft))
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
// Identity hero
// ---------------------------------------------------------------------------

@Composable
private fun IdentityHeroCard(
    displayName: String,
    peerIdHex: String,
    handle: String,
    online: Boolean,
    securedCount: Int,
    keyCopied: Boolean,
    onCopyKey: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(SynaSurface),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Box {
                    InitialsAvatar(
                        name = displayName,
                        size = 80.dp,
                        shape = CardShape,
                        background = SynaSurfaceHigh,
                        contentColor = SynaTextHi,
                        ring = SynaHairlineSoft,
                        ringWidth = 1.dp,
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 4.dp, y = 4.dp)
                            .size(24.dp)
                            .background(SynaSurface, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(14.dp)
                                .background(SynaGlowBright, CircleShape),
                        )
                    }
                }

                Spacer(Modifier.width(16.dp))

                Column(Modifier.weight(1f)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Active node",
                            modifier = Modifier.weight(1f),
                            style = MonoMeta,
                            color = SynaGlowBright,
                            maxLines = 1,
                        )
                        SynaGlyph(SynaGlyphKind.Satellite, size = 14.dp, tint = SynaGlowBright)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "P2P radio",
                            style = MonoMeta,
                            color = SynaTextLo,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = displayName,
                        style = SynaType.Title,
                        color = SynaTextHi,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = handle,
                        style = MonoMeta,
                        color = SynaBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    StatusLine(online = online, securedCount = securedCount)
                }
            }

            // Cryptographic peer fingerprint row.
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .clip(InnerShape)
                    .background(SynaSurfaceHigh)
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SynaGlyph(SynaGlyphKind.Fingerprint, size = 18.dp, tint = SynaLost)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Public key ID",
                        style = MonoMeta,
                        color = SynaLine,
                        maxLines = 1,
                    )
                    Text(
                        text = peerIdHex,
                        style = MonoMeta.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp),
                        color = SynaTextHi,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onCopyKey)
                        .semantics { contentDescription = "Copy public key ID" },
                    contentAlignment = Alignment.Center,
                ) {
                    SynaGlyph(
                        kind = if (keyCopied) SynaGlyphKind.CheckCircle else SynaGlyphKind.Copy,
                        size = 18.dp,
                        tint = if (keyCopied) SynaGlowBright else SynaTextLo,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusLine(online: Boolean, securedCount: Int) {
    val content = if (online) "Online · $securedCount secured" else "Offline"
    val dotColor = if (online) SynaGlowBright else SynaLost
    Row(
        Modifier.padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(6.dp).background(dotColor, CircleShape))
        Text(
            text = content,
            style = SynaType.Caption,
            color = if (online) SynaTextLo else SynaLost,
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------------------
// Mesh status (real values only)
// ---------------------------------------------------------------------------

@Composable
private fun MeshStatusCard(
    maxRangeMeters: Double?,
    knownPeers: Int,
    batteryPercent: Int?,
) {
    val rangeParts = maxRangeMeters?.let { Format.distanceParts(it) }
    val rangeUnit = rangeParts?.second?.let { "$it max" }

    SectionCard {
        SectionTitle(glyph = SynaGlyphKind.CellTower, label = "Mesh status")

        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                label = "Peers in range",
                icon = SynaGlyphKind.Hub,
                iconTint = SynaGlowBright,
                value = knownPeers.toString(),
                unit = "peers",
                caption = "Direct range",
                captionColor = SynaTealMuted,
            )
            MetricCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                label = "Mesh range",
                icon = SynaGlyphKind.Radar,
                value = rangeParts?.first ?: "—",
                unit = rangeUnit,
                caption = if (maxRangeMeters != null) "Max live peer fix" else "Awaiting fixes",
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .clip(InnerShape)
                .background(SynaSurfaceHigh)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SynaGlyph(SynaGlyphKind.Battery, size = 16.dp, tint = SynaTextLo)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Device battery",
                modifier = Modifier.weight(1f),
                style = SynaType.Caption,
                color = SynaTextLo,
            )
            Text(
                text = batteryPercent?.let { "$it%" } ?: "—",
                style = MonoMeta,
                color = SynaTextHi,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MetricCard(
    label: String,
    icon: SynaGlyphKind,
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    valueColor: Color = SynaTextHi,
    valueSize: TextUnit = 20.sp,
    captionColor: Color = SynaTextLo,
    iconTint: Color = SynaLost,
) {
    Column(
        modifier
            .clip(InnerShape)
            .background(SynaSurfaceHigh)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MonoMeta,
                color = SynaLost,
                maxLines = 2,
            )
            SynaGlyph(icon, size = 16.dp, tint = iconTint)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                modifier = Modifier.weight(1f, fill = false),
                style = SynaType.DisplayNumber.copy(fontSize = valueSize, lineHeight = valueSize * 1.2f),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (unit != null) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = unit,
                    style = MonoMeta,
                    color = SynaLost,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = caption,
            style = SynaType.Caption,
            color = captionColor,
            maxLines = 2,
        )
    }
}

// ---------------------------------------------------------------------------
// Radio & permissions
// ---------------------------------------------------------------------------

@Composable
private fun PermissionsSection(onClick: () -> Unit) {
    SectionCard {
        Row(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SynaGlyph(SynaGlyphKind.Shield, size = 20.dp, tint = SynaGlowBright)
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Radio & permissions",
                    style = SynaType.Body.copy(fontWeight = FontWeight.SemiBold),
                    color = SynaTextHi,
                )
                Text(
                    text = "Nearby devices, location and Wi-Fi",
                    style = MonoMeta,
                    color = SynaLost,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SynaGlyph(SynaGlyphKind.ChevronRight, size = 18.dp, tint = SynaTextLo)
        }
    }
}

// ---------------------------------------------------------------------------
// Local data (honest placeholder: nothing is persisted yet)
// ---------------------------------------------------------------------------

@Composable
private fun LocalDataRow(messageCount: Int) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SynaGlyph(SynaGlyphKind.Folder, size = 18.dp, tint = SynaGlowBright)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Local transcript",
                    style = SynaType.Body.copy(fontWeight = FontWeight.SemiBold),
                    color = SynaTextHi,
                )
                Text(
                    text = "$messageCount messages · not persisted yet",
                    style = MonoMeta,
                    color = SynaLost,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Danger zone — the one supported destructive action
// ---------------------------------------------------------------------------

@Composable
private fun DangerSection(onClearIdentity: () -> Unit) {
    SectionCard {
        SectionTitle(glyph = SynaGlyphKind.Warning, label = "Node identity", tint = SynaDanger)

        DangerRow(
            title = "Clear local identity",
            subtitle = "Removes the key on this device; re-onboarding required",
            icon = SynaGlyphKind.DeleteSweep,
            iconTint = SynaDanger,
            titleColor = SynaDanger,
            enabled = true,
            onClick = onClearIdentity,
        )
    }
}

@Composable
private fun DangerRow(
    title: String,
    subtitle: String,
    icon: SynaGlyphKind,
    iconTint: Color,
    titleColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(InnerShape)
            .background(SynaSurfaceHigh)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier.alpha(0.5f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SynaGlyph(icon, size = 20.dp, tint = iconTint)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = SynaType.Body.copy(fontWeight = FontWeight.Medium),
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MonoMeta,
                color = SynaLost,
                maxLines = 2,
            )
        }
        SynaGlyph(SynaGlyphKind.ChevronRight, size = 18.dp, tint = SynaLost)
    }
}

// ---------------------------------------------------------------------------
// Shared pieces
// ---------------------------------------------------------------------------

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(InnerShape)
            .background(SynaSurfaceHigh)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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

@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(SynaSurface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun SectionTitle(
    glyph: SynaGlyphKind,
    label: String,
    tint: Color = SynaGlowBright,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SynaGlyph(glyph, size = 18.dp, tint = tint)
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = SynaType.Label,
            color = SynaTextLo,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Battery capacity in percent, or null when the platform cannot report it. */
private fun readBatteryPercent(context: Context): Int? = runCatching {
    val manager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }
}.getOrNull()
