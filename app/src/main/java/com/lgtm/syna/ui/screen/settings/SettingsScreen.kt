package com.lgtm.syna.ui.screen.settings

import android.content.Context
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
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
import com.lgtm.syna.ui.components.QrCard
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaAmber
import com.lgtm.syna.ui.theme.SynaAmberSoft
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaBgDeep
import com.lgtm.syna.ui.theme.SynaBlue
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairline
import com.lgtm.syna.ui.theme.SynaLine
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaMeshLine
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceBright
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format
import kotlinx.coroutines.delay

// ---------------------------------------------------------------------------
// Shared small text styles (all monospace labels use the Stitch label-code scale)
// ---------------------------------------------------------------------------

private val Mono10 = SynaType.LabelCodeSm
private val Mono10Wide = SynaType.LabelCodeSm.copy(letterSpacing = 0.5.sp)
private val Mono10Widest = SynaType.LabelCodeSm.copy(letterSpacing = 1.0.sp)
private val Mono12 = SynaType.LabelCodeMd

private val CardShape = RoundedCornerShape(12.dp)
private val InnerShape = RoundedCornerShape(8.dp)

/**
 * Profile & Node Identity (PLAN.md §2.8).
 *
 * The hero, telemetry and vault values come from the real identity, peer,
 * transcript and location flows. Fields the build cannot observe are shown as
 * `—` or disabled rather than invented.
 */
@Composable
fun SettingsScreen(
    container: AppContainer,
    displayName: String,
    onBack: () -> Unit,
    onWipeComplete: () -> Unit,
) {
    val vm: SettingsViewModel = viewModel {
        SettingsViewModel(container.identity, container.network, container.location)
    }
    val status by vm.status.collectAsStateWithLifecycle()
    val peers by vm.peers.collectAsStateWithLifecycle()
    val securedCount by vm.securedCount.collectAsStateWithLifecycle()
    val messageCount by vm.messageCount.collectAsStateWithLifecycle()
    val maxRangeMeters by vm.maxRangeMeters.collectAsStateWithLifecycle()

    val online = status is NetworkStatus.Running
    val peerIdHex = remember { vm.peerIdHex() }
    val handle = remember { vm.handle() }
    val qrPayload = remember(displayName) { vm.myQrPayload(displayName) }

    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val batteryPercent = remember(context) { readBatteryPercent(context) }

    var radarVisible by rememberSaveable { mutableStateOf(true) }
    var shareTelemetry by rememberSaveable { mutableStateOf(true) }
    var allowRelay by rememberSaveable { mutableStateOf(true) }
    var stealth by rememberSaveable { mutableStateOf(false) }
    var beaconTx by rememberSaveable { mutableStateOf(false) }
    var qrOpen by rememberSaveable { mutableStateOf(false) }
    var wipeOpen by rememberSaveable { mutableStateOf(false) }
    var keyCopied by rememberSaveable { mutableStateOf(false) }
    var exportCopied by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(keyCopied) {
        if (keyCopied) {
            delay(1_500)
            keyCopied = false
        }
    }
    LaunchedEffect(exportCopied) {
        if (exportCopied) {
            delay(1_500)
            exportCopied = false
        }
    }

    // Local clipboard only: no storage, no permission, no network.
    val copyKey: () -> Unit = {
        clipboard.setText(AnnotatedString(peerIdHex))
        keyCopied = true
    }
    val exportKey: () -> Unit = {
        qrPayload?.let { payload ->
            clipboard.setText(AnnotatedString(payload))
            exportCopied = true
        }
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

            QuickActions(
                beaconTx = beaconTx,
                exportCopied = exportCopied,
                onShareQr = { qrOpen = true },
                onToggleBeacon = { beaconTx = !beaconTx },
                onExportKey = exportKey,
            )

            TelemetrySection(
                online = online,
                maxRangeMeters = maxRangeMeters,
                knownPeers = peers.size,
                batteryPercent = batteryPercent,
            )

            SecuritySection(
                radarVisible = radarVisible,
                shareTelemetry = shareTelemetry,
                allowRelay = allowRelay,
                stealth = stealth,
                onRadarVisible = { radarVisible = it },
                onShareTelemetry = { shareTelemetry = it },
                onAllowRelay = { allowRelay = it },
                onStealth = { stealth = it },
            )

            StorageSection(messageCount = messageCount)

            DangerSection(
                onRotateKeys = { /* Disabled until the Keystore implementation lands. */ },
                onClearCache = { wipeOpen = true },
            )

            Text(
                text = "SYNA P2P ENGINE · OFFLINE MESH",
                modifier = Modifier.fillMaxWidth(),
                style = Mono10Widest,
                color = SynaLine,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (qrOpen) {
        QrDialog(
            displayName = displayName,
            payload = qrPayload,
            onDismiss = { qrOpen = false },
        )
    }

    if (wipeOpen) {
        AlertDialog(
            onDismissRequest = { wipeOpen = false },
            title = { Text("Clear local mesh cache?") },
            text = {
                Text(
                    "This removes the local identity key from this device. The scripted " +
                        "transcript is not persisted, so you will return to onboarding to " +
                        "create a new node identity.",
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
                    Text("Clear cache", color = SynaDanger)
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
            .shadow(8.dp, RectangleShape)
            .background(SynaBg.copy(alpha = 0.95f))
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
                    text = if (online) "SYNA · CONNECTED" else "SYNA · OFFLINE",
                    style = Mono10Wide,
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
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    SynaGlyph(SynaGlyphKind.ArrowBack, size = 24.dp, tint = SynaTextHi)
                }
                Spacer(Modifier.width(4.dp))
                SynaGlyph(SynaGlyphKind.Compass, size = 24.dp, tint = SynaGlowBright)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "NODE IDENTITY",
                    fontSize = 18.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    color = SynaTextHi,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairline))
    }
}

@Composable
private fun StatusDot(online: Boolean, size: Dp = 8.dp) {
    val color = if (online) SynaGlowBright else SynaLost
    Box(
        Modifier
            .size(size)
            .shadow(
                elevation = size,
                shape = CircleShape,
                ambientColor = if (online) SynaGlowBright else Color.Transparent,
                spotColor = if (online) SynaGlowBright else Color.Transparent,
            )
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
            .shadow(6.dp, CardShape)
            .clip(CardShape)
            .background(SynaSurface)
            .border(1.dp, SynaHairline, CardShape),
    ) {
        // Approximates the HTML's blurred radial ambient glow behind the avatar.
        Box(
            Modifier
                .size(192.dp)
                .align(Alignment.TopEnd)
                .offset(x = 48.dp, y = (-48).dp)
                .background(
                    Brush.radialGradient(
                        listOf(SynaGlowBright.copy(alpha = 0.10f), Color.Transparent),
                    ),
                ),
        )

        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Box {
                    InitialsAvatar(
                        name = displayName,
                        size = 80.dp,
                        shape = CardShape,
                        background = SynaSurfaceHigh,
                        contentColor = SynaTextHi,
                        ring = SynaHairline,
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
                                .shadow(
                                    elevation = 10.dp,
                                    shape = CircleShape,
                                    ambientColor = SynaGlowBright,
                                    spotColor = SynaGlowBright,
                                )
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
                            text = "ACTIVE NODE",
                            modifier = Modifier.weight(1f),
                            style = Mono10Widest,
                            color = SynaGlowBright,
                            maxLines = 1,
                        )
                        SynaGlyph(SynaGlyphKind.Satellite, size = 14.dp, tint = SynaGlowBright)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "P2P RADIO",
                            style = Mono10,
                            color = SynaTextLo,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = displayName,
                        style = SynaType.HeadlineSm,
                        color = SynaTextHi,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = handle,
                        style = Mono12,
                        color = SynaBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    StatusPill(online = online, securedCount = securedCount)
                }
            }

            // Cryptographic peer fingerprint chip.
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .clip(InnerShape)
                    .background(SynaSurfaceHigh)
                    .border(1.dp, SynaHairline, InnerShape)
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SynaGlyph(SynaGlyphKind.Fingerprint, size = 18.dp, tint = SynaLost)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "PUBLIC KEY ID",
                        style = Mono10,
                        color = SynaLine,
                        maxLines = 1,
                    )
                    Text(
                        text = peerIdHex,
                        style = Mono12.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp),
                        color = SynaTextHi,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onCopyKey),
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
private fun StatusPill(online: Boolean, securedCount: Int) {
    val content = if (online) "Online · $securedCount secured" else "Offline"
    val dotColor = if (online) SynaGlowBright else SynaLost
    val backgroundColor = if (online) SynaGlowBright.copy(alpha = 0.10f) else SynaSurfaceHigh
    val borderColor = if (online) SynaGlowBright.copy(alpha = 0.25f) else SynaHairline
    Row(
        Modifier
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor)
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).background(dotColor, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(
            text = content,
            style = Mono10.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp),
            color = if (online) SynaGlowBright else SynaLost,
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------------------
// Quick actions
// ---------------------------------------------------------------------------

@Composable
private fun QuickActions(
    beaconTx: Boolean,
    exportCopied: Boolean,
    onShareQr: () -> Unit,
    onToggleBeacon: () -> Unit,
    onExportKey: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QuickActionCard(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            kind = SynaGlyphKind.Qr,
            iconTint = SynaGlowBright,
            title = "Share QR",
            subtitle = "Pair Node",
            onClick = onShareQr,
        )
        QuickActionCard(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            kind = SynaGlyphKind.Sensors,
            iconTint = SynaGlowBright,
            title = "Beacon Ping",
            subtitle = if (beaconTx) "Tx Active" else "Tx Idle",
            subtitleColor = if (beaconTx) SynaGlowBright else SynaLost,
            active = beaconTx,
            onClick = onToggleBeacon,
        )
        QuickActionCard(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            kind = SynaGlyphKind.Key,
            iconTint = SynaBlue,
            title = "Export Key",
            subtitle = if (exportCopied) "Copied" else "Cold Backup",
            subtitleColor = if (exportCopied) SynaGlowBright else SynaLost,
            onClick = onExportKey,
        )
    }
}

@Composable
private fun QuickActionCard(
    kind: SynaGlyphKind,
    iconTint: Color,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    subtitleColor: Color = SynaLost,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val border = if (active) SynaGlowBright.copy(alpha = 0.30f) else SynaHairline
    Column(
        modifier
            .clip(CardShape)
            .background(SynaSurface)
            .border(1.dp, border, CardShape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (active) SynaGlowBright.copy(alpha = 0.20f) else SynaMeshLine),
            contentAlignment = Alignment.Center,
        ) {
            SynaGlyph(kind, size = 20.dp, tint = iconTint)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = SynaTextHi,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = Mono10,
            color = subtitleColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------------------
// RF telemetry & mesh status
// ---------------------------------------------------------------------------

@Composable
private fun TelemetrySection(
    online: Boolean,
    maxRangeMeters: Double?,
    knownPeers: Int,
    batteryPercent: Int?,
) {
    val rangeParts = maxRangeMeters?.let { Format.distanceParts(it) }
    val rangeUnit = rangeParts?.second?.let { "$it max" }

    SectionCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SynaGlyph(SynaGlyphKind.CellTower, size = 18.dp, tint = SynaGlowBright)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "RF TELEMETRY & MESH STATUS",
                modifier = Modifier.weight(1f),
                style = Mono10Wide,
                color = SynaTextLo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TelemetryPill(online = online)
        }

        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                label = "P2P Mesh Range",
                icon = SynaGlyphKind.Radar,
                value = rangeParts?.first ?: "—",
                unit = rangeUnit,
                caption = if (maxRangeMeters != null) "Max live peer fix" else "Awaiting fixes",
            )
            MetricCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                label = "RF Protocol",
                icon = SynaGlyphKind.CellTower,
                iconTint = SynaGlowBright,
                value = "BLE · Nearby",
                valueSize = 16.sp,
                valueColor = SynaBlue,
                caption = "Peer discovery active",
            )
        }

        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                label = "Local Swarm",
                icon = SynaGlyphKind.Hub,
                iconTint = SynaGlowBright,
                value = knownPeers.toString(),
                unit = "Peers",
                caption = "Direct range",
                captionColor = SynaTealMuted,
            )
            MetricCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                label = "Battery & Tx",
                icon = SynaGlyphKind.Battery,
                iconTint = SynaAmberSoft,
                value = batteryPercent?.let { "$it%" } ?: "—",
                caption = "Device battery",
            )
        }
    }
}

@Composable
private fun TelemetryPill(online: Boolean) {
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (online) SynaGlowBright.copy(alpha = 0.10f) else SynaSurfaceHigh)
            .border(
                1.dp,
                if (online) SynaGlowBright.copy(alpha = 0.30f) else SynaHairline,
                RoundedCornerShape(6.dp),
            )
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            text = if (online) "Optimum" else "Offline",
            style = Mono10,
            color = if (online) SynaGlowBright else SynaLost,
            maxLines = 1,
        )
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
            .border(1.dp, SynaHairline, InnerShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                text = label.uppercase(),
                modifier = Modifier.weight(1f),
                style = Mono10,
                color = SynaLost,
                maxLines = 2,
            )
            SynaGlyph(icon, size = 16.dp, tint = iconTint)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                modifier = Modifier.weight(1f, fill = false),
                fontSize = valueSize,
                lineHeight = valueSize * 1.2f,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (unit != null) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = unit,
                    style = Mono10,
                    color = SynaLost,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = caption,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            color = captionColor,
            maxLines = 2,
        )
    }
}

// ---------------------------------------------------------------------------
// Discovery & mesh security (local UI state only)
// ---------------------------------------------------------------------------

@Composable
private fun SecuritySection(
    radarVisible: Boolean,
    shareTelemetry: Boolean,
    allowRelay: Boolean,
    stealth: Boolean,
    onRadarVisible: (Boolean) -> Unit,
    onShareTelemetry: (Boolean) -> Unit,
    onAllowRelay: (Boolean) -> Unit,
    onStealth: (Boolean) -> Unit,
) {
    SectionCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SynaGlyph(SynaGlyphKind.Shield, size = 18.dp, tint = SynaBlue)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "DISCOVERY & MESH SECURITY",
                style = Mono10Wide,
                color = SynaTextLo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        ToggleRow(
            title = "Radar Visibility",
            subtitle = "Let peers in range see your bearing and distance",
            checked = radarVisible,
            onCheckedChange = onRadarVisible,
        )
        ToggleRow(
            title = "Share Elevation & Telemetry",
            subtitle = "Include accuracy in location broadcasts",
            checked = shareTelemetry,
            onCheckedChange = onShareTelemetry,
        )
        ToggleRow(
            title = "Allow Mesh Relay",
            subtitle = "Forward encrypted packets for other nodes",
            checked = allowRelay,
            onCheckedChange = onAllowRelay,
        )
        ToggleRow(
            title = "Stealth / Passive Mode",
            subtitle = "Mute beacons and listen without announcing presence",
            badge = "RX ONLY",
            checked = stealth,
            onCheckedChange = onStealth,
        )

        Text(
            text = "Local preferences only · not yet wired to the radio",
            style = Mono10,
            color = SynaLost,
            maxLines = 2,
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    badge: String? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(InnerShape)
            .background(SynaSurfaceHigh)
            .border(1.dp, SynaHairline, InnerShape)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SynaTextHi,
                )
                if (badge != null) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(SynaSurfaceBright)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(text = badge, style = Mono10, color = SynaLost, maxLines = 1)
                    }
                }
            }
            Text(
                text = subtitle,
                style = Mono10,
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
            .background(if (checked) SynaGlowBright else SynaSurfaceBright)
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

// ---------------------------------------------------------------------------
// Offline storage & vault
// ---------------------------------------------------------------------------

@Composable
private fun StorageSection(messageCount: Int) {
    SectionCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SynaGlyph(SynaGlyphKind.Folder, size = 18.dp, tint = SynaGlowBright)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "OFFLINE STORAGE & VAULT",
                modifier = Modifier.weight(1f),
                style = Mono10Wide,
                color = SynaTextLo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // There is no map-cache / Room storage API in this build, so the
            // honest total is zero bytes.
            Text(
                text = "0 B TOTAL",
                style = Mono10,
                color = SynaBlue,
                maxLines = 1,
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .clip(InnerShape)
                .background(SynaSurfaceHigh)
                .border(1.dp, SynaHairline, InnerShape)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ContourThumbnail()
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Map Region Cache",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SynaTextHi,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Not cached in this build",
                    style = Mono10,
                    color = SynaLost,
                    maxLines = 1,
                )
            }
            Box(
                Modifier.size(32.dp).alpha(0.5f),
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.Refresh, size = 20.dp, tint = SynaTextLo)
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .clip(InnerShape)
                .background(SynaSurfaceHigh)
                .border(1.dp, SynaHairline, InnerShape)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(InnerShape)
                    .background(SynaMeshLine),
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.Lock, size = 20.dp, tint = SynaGlowBright)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Mesh Message Vault",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SynaTextHi,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Local transcript · this device",
                    style = Mono10,
                    color = SynaLost,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(SynaSurfaceBright)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "$messageCount MSGS",
                    style = Mono10,
                    color = SynaTextLo,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 48 dp procedural contour teaser; replaces the design's remote map bitmap. */
@Composable
private fun ContourThumbnail() {
    Box(
        Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                Brush.linearGradient(
                    listOf(SynaTealMuted.copy(alpha = 0.35f), SynaBgDeep),
                ),
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val step = size.height / 4f
            for (index in 1..3) {
                val y = step * index
                drawLine(
                    color = SynaGlow.copy(alpha = 0.22f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y - step * 0.35f),
                    strokeWidth = 1f,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Danger zone
// ---------------------------------------------------------------------------

@Composable
private fun DangerSection(onRotateKeys: () -> Unit, onClearCache: () -> Unit) {
    SectionCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SynaGlyph(SynaGlyphKind.Warning, size = 18.dp, tint = SynaDanger)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "NODE IDENTITY MANAGEMENT",
                style = Mono10Wide,
                color = SynaDanger,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        DangerRow(
            title = "Rotate P2P Encryption Keys",
            subtitle = "Arrives with the Keystore implementation",
            icon = SynaGlyphKind.KeyOff,
            iconTint = SynaAmber,
            titleColor = SynaTextHi,
            enabled = false,
            onClick = onRotateKeys,
        )
        DangerRow(
            title = "Clear Local Mesh Cache",
            subtitle = "Purge messages and identity; re-onboarding required",
            icon = SynaGlyphKind.DeleteSweep,
            iconTint = SynaDanger,
            titleColor = SynaDanger,
            enabled = true,
            onClick = onClearCache,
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
            .border(1.dp, SynaHairline, InnerShape)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier.alpha(0.5f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SynaGlyph(icon, size = 20.dp, tint = iconTint)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = Mono10,
                color = SynaLost,
                maxLines = 2,
            )
        }
        SynaGlyph(SynaGlyphKind.ChevronRight, size = 18.dp, tint = SynaLost)
    }
}

// ---------------------------------------------------------------------------
// QR dialog + helpers
// ---------------------------------------------------------------------------

@Composable
private fun QrDialog(displayName: String, payload: String?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pair Node") },
        text = {
            if (payload != null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Let a nearby node scan this to pair with $displayName.",
                        color = SynaTextLo,
                    )
                    QrCard(payload = payload, modifier = Modifier.fillMaxWidth())
                }
            } else {
                Text(
                    "No identity yet. Create one during onboarding to share a QR code.",
                    color = SynaTextLo,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
        containerColor = SynaSurface,
        titleContentColor = SynaTextHi,
        textContentColor = SynaTextLo,
    )
}

@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(SynaSurface)
            .border(1.dp, SynaHairline, CardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** Battery capacity in percent, or null when the platform cannot report it. */
private fun readBatteryPercent(context: Context): Int? = runCatching {
    val manager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }
}.getOrNull()
