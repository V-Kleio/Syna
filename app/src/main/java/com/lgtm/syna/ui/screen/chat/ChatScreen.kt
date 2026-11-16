package com.lgtm.syna.ui.screen.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.PeerState
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.ChatBubble
import com.lgtm.syna.ui.components.InitialsAvatar
import com.lgtm.syna.ui.components.PresenceDot
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.components.WaypointCard
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaBgDeep
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairline
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaMeshLine
import com.lgtm.syna.ui.theme.SynaOnGlow
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceLow
import com.lgtm.syna.ui.theme.SynaTealSend
import com.lgtm.syna.ui.theme.SynaTealSendPressed
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.RadarMath
import com.lgtm.syna.ui.util.peerStateColor

@Composable
fun ChatScreen(
    container: AppContainer,
    peer: PeerId,
    onBack: () -> Unit,
    onOpenFinder: () -> Unit,
) {
    val vm: ChatViewModel = viewModel(key = "chat-${peer.value}") {
        ChatViewModel(container.network, container.location, peer)
    }
    val lines by vm.lines.collectAsStateWithLifecycle()
    val peers by vm.peers.collectAsStateWithLifecycle()
    val myLocation by vm.myLocation.collectAsStateWithLifecycle()
    val peerFix by vm.peerFix.collectAsStateWithLifecycle()
    val actionStatus by vm.actionStatus.collectAsStateWithLifecycle()

    val myFix = myLocation
    val targetFix = peerFix
    val state = peers[peer] ?: PeerState.LOST
    val name = vm.nameOf(peer)
    val distance = if (myFix != null && targetFix != null) {
        RadarMath.distanceMeters(myFix, targetFix)
    } else {
        null
    }
    val bearing = if (myFix != null && targetFix != null) {
        RadarMath.bearingDeg(myFix, targetFix)
    } else {
        null
    }
    val waypointVisible = targetFix != null && distance != null && bearing != null

    val listState = rememberLazyListState()
    var showRadarDrawer by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(SynaBg)
            .navigationBarsPadding()
            .imePadding(),
    ) {
        ChatHeader(
            name = name,
            state = state,
            distanceMeters = distance,
            onBack = onBack,
            onOpenFinder = onOpenFinder,
        )

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "encryption-pill") {
                EncryptionPill()
            }

            // TODO(M2): FakeChatLine has no location message type. Once the real
            // transcript can carry one, render this card from that message instead
            // of from the live peer fix.
            if (targetFix != null && distance != null && bearing != null) {
                item(key = "waypoint") {
                    WaypointCard(
                        lat = targetFix.lat,
                        lon = targetFix.lon,
                        bearingDeg = bearing,
                        distanceMeters = distance,
                        accuracyM = targetFix.accuracyM,
                        onLocate = { showRadarDrawer = true },
                    )
                }
            }

            items(lines, key = { it.messageId }) { line ->
                ChatBubble(
                    text = line.text,
                    fromMe = line.fromMe,
                    senderName = if (line.fromMe) null else vm.nameOf(line.peer),
                    delivered = if (line.fromMe) line.delivered else null,
                    timeLabel = Format.clockTime(line.time),
                    showTicks = line.fromMe,
                )
            }

            if (showRadarDrawer && bearing != null && distance != null) {
                item(key = "radar-drawer") {
                    RadarDrawer(
                        name = name,
                        bearingDeg = bearing,
                        distanceMeters = distance,
                        onClose = { showRadarDrawer = false },
                    )
                }
            }
        }

        if (actionStatus != null) {
            Text(
                text = actionStatus ?: "",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = SynaGlowBright,
            )
        }

        ChatComposer(
            onSend = { text -> vm.send(text) },
            onBroadcastLocation = { vm.broadcastLocation() },
            onOpenFinder = onOpenFinder,
        )
    }

    LaunchedEffect(lines.size, showRadarDrawer, waypointVisible) {
        val headerItems = 1 + if (waypointVisible) 1 else 0
        val drawerItems = if (showRadarDrawer && bearing != null && distance != null) 1 else 0
        val total = headerItems + lines.size + drawerItems
        if (lines.isNotEmpty() || drawerItems > 0) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }
}

// ---------------------------------------------------------------------------
// Header
// ---------------------------------------------------------------------------

@Composable
private fun ChatHeader(
    name: String,
    state: PeerState,
    distanceMeters: Double?,
    onBack: () -> Unit,
    onOpenFinder: () -> Unit,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF181C26).copy(alpha = 0.95f))
            .statusBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(
                kind = SynaGlyphKind.ArrowBack,
                label = "Back",
                onClick = onBack,
            )
            Spacer(Modifier.width(8.dp))
            Box {
                InitialsAvatar(
                    name = name,
                    size = 40.dp,
                    background = SynaSurfaceHigh,
                    contentColor = SynaTextHi,
                    ring = SynaGlowBright.copy(alpha = 0.30f),
                    ringWidth = 1.dp,
                )
                PresenceDot(
                    state = state,
                    modifier = Modifier.align(Alignment.BottomEnd),
                    size = 10.dp,
                    shape = CircleShape,
                    color = peerStateColor(state),
                    ring = SynaBgDeep,
                    ringWidth = 2.dp,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SynaTextHi,
                    maxLines = 1,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(6.dp).background(peerStateColor(state), CircleShape))
                    if (distanceMeters != null) {
                        Text(
                            text = "${Format.distance(distanceMeters).replace(" ", "")} away",
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = SynaGlowBright,
                            maxLines = 1,
                        )
                        Text(text = "·", fontSize = 12.sp, lineHeight = 16.sp, color = SynaTextLo)
                    }
                    Text(
                        text = "Direct link",
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = SynaTextLo,
                        maxLines = 1,
                    )
                }
            }
            Box {
                CircleIconButton(
                    kind = SynaGlyphKind.MoreVert,
                    label = "Thread settings",
                    onClick = { menuOpen = true },
                )
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    modifier = Modifier.width(192.dp),
                    shape = RoundedCornerShape(12.dp),
                    containerColor = SynaSurface,
                    tonalElevation = 0.dp,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, SynaHairline),
                ) {
                    MenuRow(
                        label = "Proximity Radar",
                        kind = SynaGlyphKind.Compass,
                        tint = SynaGlowBright,
                        onClick = {
                            menuOpen = false
                            onOpenFinder()
                        },
                    )
                    MenuRow(
                        label = "Mesh Channel",
                        kind = SynaGlyphKind.Tune,
                        tint = SynaTextLo,
                        enabled = false,
                        onClick = {},
                    )
                    MenuRow(
                        label = "Rotate Node Key",
                        kind = SynaGlyphKind.KeyOff,
                        tint = SynaTextLo,
                        enabled = false,
                        onClick = {},
                    )
                    HorizontalDivider(color = SynaSurfaceHigh, thickness = 1.dp)
                    MenuRow(
                        label = "Mute Beacon",
                        kind = SynaGlyphKind.Close,
                        tint = SynaDanger,
                        textColor = SynaDanger,
                        enabled = false,
                        onClick = {},
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairlineSoft))
    }
}

@Composable
private fun MenuRow(
    label: String,
    kind: SynaGlyphKind,
    tint: Color,
    onClick: () -> Unit,
    enabled: Boolean = true,
    textColor: Color = SynaTextHi,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = if (enabled) textColor else textColor.copy(alpha = 0.45f),
            )
        },
        onClick = onClick,
        enabled = enabled,
        leadingIcon = {
            SynaGlyph(
                kind = kind,
                size = 18.dp,
                tint = if (enabled) tint else tint.copy(alpha = 0.45f),
            )
        },
    )
}

@Composable
private fun CircleIconButton(
    kind: SynaGlyphKind,
    label: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(kind, size = 20.dp, tint = SynaTextHi)
    }
}

// ---------------------------------------------------------------------------
// Stream pieces
// ---------------------------------------------------------------------------

@Composable
private fun EncryptionPill() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(SynaSurfaceLow)
                .border(1.dp, SynaHairline, RoundedCornerShape(4.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SynaGlyph(SynaGlyphKind.Lock, size = 14.dp, tint = SynaGlowBright)
            Text(
                text = "End-to-end encrypted · Peer-to-peer",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                color = SynaTextLo,
            )
        }
    }
}

@Composable
private fun RadarDrawer(
    name: String,
    bearingDeg: Float,
    distanceMeters: Double,
    onClose: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val (distanceValue, distanceUnit) = Format.distanceParts(distanceMeters)
    Column(
        modifier = Modifier
            .fillMaxWidth(0.88f)
            .clip(shape)
            .background(SynaSurface)
            .border(1.dp, SynaHairline, shape)
            .padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "PROXIMITY RADAR MATRIX",
                modifier = Modifier.weight(1f),
                fontSize = 10.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = Color(0xFFA2C9FF),
            )
            Box(
                Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.Close, size = 18.dp, tint = SynaTextLo)
            }
        }
        Box(
            Modifier
                .padding(top = 8.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(SynaMeshLine),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "BEARING",
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 0.8.sp,
                    color = SynaTextLo,
                )
                Text(
                    text = Format.bearing(bearingDeg),
                    fontSize = 32.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = SynaGlowBright,
                )
                Text(
                    text = RadarMath.cardinalLong(bearingDeg).uppercase(),
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = Color(0xFFA2C9FF),
                )
            }
            Box(Modifier.width(1.dp).height(40.dp).background(SynaMeshLine))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "DISTANCE",
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 0.8.sp,
                    color = SynaTextLo,
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = distanceValue,
                        fontSize = 32.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = SynaTextHi,
                    )
                    if (distanceUnit != null) {
                        Text(
                            text = distanceUnit,
                            modifier = Modifier.padding(start = 2.dp, bottom = 2.dp),
                            fontSize = 16.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = SynaGlowBright,
                        )
                    }
                }
                Text(
                    text = "LINE OF SIGHT · $name",
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = SynaGlowBright,
                    maxLines = 1,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Composer
// ---------------------------------------------------------------------------

@Composable
private fun ChatComposer(
    onSend: (String) -> Unit,
    onBroadcastLocation: () -> Unit,
    onOpenFinder: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val canSend = text.isNotBlank()

    fun submit() {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        onSend(trimmed)
        text = ""
    }

    Column(
        Modifier
            .fillMaxWidth()
            .background(SynaBg.copy(alpha = 0.95f)),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairlineSoft))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SynaSurface)
                    .border(1.dp, SynaHairline, RoundedCornerShape(12.dp))
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable { menuOpen = true }
                            .semantics { contentDescription = "Message options" },
                        contentAlignment = Alignment.Center,
                    ) {
                        SynaGlyph(SynaGlyphKind.MoreVert, size = 20.dp, tint = SynaTextLo)
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        modifier = Modifier.width(208.dp),
                        shape = RoundedCornerShape(12.dp),
                        containerColor = SynaSurfaceHigh,
                        tonalElevation = 0.dp,
                        shadowElevation = 8.dp,
                        border = BorderStroke(1.dp, SynaHairline),
                    ) {
                        MenuRow(
                            label = "Broadcast Location",
                            kind = SynaGlyphKind.Location,
                            tint = SynaGlowBright,
                            onClick = {
                                menuOpen = false
                                onBroadcastLocation()
                            },
                        )
                        MenuRow(
                            label = "Send Radar Ping",
                            kind = SynaGlyphKind.Radar,
                            tint = Color(0xFFA2C9FF),
                            onClick = {
                                menuOpen = false
                                onOpenFinder()
                            },
                        )
                    }
                }

                Box(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    if (text.isEmpty()) {
                        Text(
                            text = "Message",
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = SynaTextLo.copy(alpha = 0.6f),
                        )
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = {
                            text = it.take(Outgoing.Chat.MAX_CHAT_CHARS)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = SynaType.BodyMd.copy(fontSize = 14.sp, color = SynaTextHi),
                        cursorBrush = SolidColor(SynaGlowBright),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submit() }),
                    )
                }

                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .semantics { contentDescription = "Attachments unavailable" },
                    contentAlignment = Alignment.Center,
                ) {
                    SynaGlyph(SynaGlyphKind.Attach, size = 20.dp, tint = SynaTextLo.copy(alpha = 0.5f))
                }

                SendButton(canSend = canSend, onClick = { submit() })
            }
        }
    }
}

@Composable
private fun SendButton(canSend: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (pressed && canSend) SynaTealSendPressed else SynaTealSend)
            .then(
                if (canSend) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = LocalIndication.current,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .semantics {
                contentDescription = if (canSend) "Send message" else "Voice message unavailable"
            },
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(
            kind = if (canSend) SynaGlyphKind.SendUp else SynaGlyphKind.Mic,
            size = 18.dp,
            tint = SynaOnGlow,
        )
    }
}
