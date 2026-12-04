package com.lgtm.syna.ui.screen.chat

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.data.model.MessageDirection
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.Outgoing
import com.lgtm.core.network.api.PeerState
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.ChatBubble
import com.lgtm.syna.ui.components.InitialsAvatar
import com.lgtm.syna.ui.components.PresenceDot
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.components.SynaState
import com.lgtm.syna.ui.components.SynaStateKind
import com.lgtm.syna.ui.components.WaypointCard
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaOnGlow
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTealSend
import com.lgtm.syna.ui.theme.SynaTealSendPressed
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.Haptics
import com.lgtm.syna.ui.util.RadarMath
import com.lgtm.syna.ui.util.peerStateColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun ChatScreen(
    container: AppContainer,
    friendId: UUID,
    onBack: () -> Unit,
    onTrack: (PeerId) -> Unit,
    onOpenPeerDetails: (PeerId) -> Unit = {},
) {
    val vm: ChatViewModel = viewModel(key = "chat-$friendId") {
        ChatViewModel(
            container.contacts,
            container.chat,
            container.deliveries,
            container.network,
            container.location,
            container.locations,
            friendId,
        )
    }
    val messages by vm.messages.collectAsStateWithLifecycle()
    val deliveries by vm.deliveries.collectAsStateWithLifecycle()
    val friend by vm.friend.collectAsStateWithLifecycle()
    val peers by vm.peers.collectAsStateWithLifecycle()
    val myLocation by vm.myLocation.collectAsStateWithLifecycle()
    val peerFix by vm.peerFix.collectAsStateWithLifecycle()
    val actionStatus by vm.actionStatus.collectAsStateWithLifecycle()
    val sendError by vm.sendError.collectAsStateWithLifecycle()

    val contact = friend
    val peer = contact?.activePeerId
    val myFix = myLocation
    val targetFix = peerFix
    val state = peer?.let { peers[it] } ?: PeerState.LOST
    val name = contact?.friend?.displayName ?: vm.nameOf()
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
    val haptics = Haptics.remember()
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var copiedAt by remember { mutableLongStateOf(0L) }
    val animatedDistance by animateFloatAsState(
        targetValue = (distance ?: 0.0).toFloat(),
        animationSpec = tween(durationMillis = 600),
        label = "chatDistance",
    )

    LaunchedEffect(copiedAt) {
        if (copiedAt != 0L) {
            delay(1600)
            copiedAt = 0L
        }
    }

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
            distanceMeters = if (distance != null) animatedDistance.toDouble() else null,
            onBack = onBack,
            onTrack = { peer?.let(onTrack) },
            onOpenPeerDetails = { peer?.let(onOpenPeerDetails) },
        )

        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "encryption-pill") {
                    EncryptionPill()
                }

                if (messages.isEmpty()) {
                    item(key = "empty-timeline") {
                        SynaState(
                            kind = SynaStateKind.Empty,
                            title = "No messages yet",
                            body = "Messages you exchange with this node stay on this device.",
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                }

                // TODO(M2): messages do not carry a location type yet. Once they do,
                // render this card from that message instead of from the live peer fix.
                if (targetFix != null && distance != null && bearing != null) {
                    item(key = "waypoint") {
                        WaypointCard(
                            lat = targetFix.lat,
                            lon = targetFix.lon,
                            bearingDeg = bearing,
                            distanceMeters = distance,
                            accuracyM = targetFix.accuracyM,
                            onTrack = { peer?.let(onTrack) },
                        )
                    }
                }

                items(messages, key = { it.messageId }) { message ->
                    val fromMe = message.direction == MessageDirection.OUT
                    val timeMs = message.sentAtMs.takeIf { it > 0L } ?: message.createdAtMs
                    ChatBubble(
                        text = message.bodyText,
                        fromMe = fromMe,
                        senderName = if (fromMe) null else vm.nameOf(),
                        deliveryStatus = deliveryStatusFor(message, deliveries),
                        timeLabel = Format.clockTime(timeMs),
                        onLongPress = {
                            clipboard.setText(AnnotatedString(message.bodyText))
                            copiedAt = System.currentTimeMillis()
                            haptics.tap()
                        },
                    )
                }
            }

            val showJump by remember(listState) {
                derivedStateOf {
                    val info = listState.layoutInfo
                    val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                    info.totalItemsCount > 0 && lastVisible < info.totalItemsCount - 1
                }
            }
            if (showJump) {
                ScrollToBottomButton(
                    onClick = {
                        scope.launch {
                            val last = listState.layoutInfo.totalItemsCount - 1
                            if (last >= 0) {
                                listState.animateScrollToItem(last)
                            }
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 12.dp),
                )
            }
            if (copiedAt != 0L) {
                CopiedChip(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                )
            }
        }

        if (sendError != null) {
            Text(
                text = sendError ?: "",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                style = SynaType.Caption,
                color = SynaDanger,
            )
        } else if (actionStatus != null) {
            Text(
                text = actionStatus ?: "",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                style = SynaType.Caption,
                color = SynaGlowBright,
            )
        }

        ChatComposer(
            onSend = { text ->
                haptics.tap()
                vm.send(text)
            },
            onBroadcastLocation = { vm.broadcastLocation() },
        )
    }

    LaunchedEffect(messages.size, waypointVisible) {
        val headerItems = 1 + if (waypointVisible) 1 else 0
        val total = headerItems + messages.size
        if (messages.isNotEmpty()) {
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
    onTrack: () -> Unit,
    onOpenPeerDetails: () -> Unit,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .background(SynaBg)
            .statusBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(
                kind = SynaGlyphKind.ArrowBack,
                label = "Back",
                onClick = onBack,
            )
            Spacer(Modifier.width(4.dp))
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
                    ring = SynaBg,
                    ringWidth = 2.dp,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = SynaType.Title.copy(fontSize = 16.sp, lineHeight = 20.sp),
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
                            style = SynaType.MonoMeta,
                            color = SynaGlowBright,
                            maxLines = 1,
                        )
                    }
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
                ) {
                    MenuRow(
                        label = "Track on map",
                        kind = SynaGlyphKind.Compass,
                        tint = SynaGlowBright,
                        onClick = {
                            menuOpen = false
                            onTrack()
                        },
                    )
                    MenuRow(
                        label = "Peer details",
                        kind = SynaGlyphKind.User,
                        tint = SynaTextHi,
                        onClick = {
                            menuOpen = false
                            onOpenPeerDetails()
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
                style = SynaType.Body,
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
            .size(44.dp)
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
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SynaGlyph(SynaGlyphKind.Lock, size = 12.dp, tint = SynaGlowBright)
        Spacer(Modifier.width(6.dp))
        Text(
            text = "End-to-end encrypted · Peer-to-peer",
            style = SynaType.Caption,
            color = SynaTextLo,
        )
    }
}

@Composable
private fun ScrollToBottomButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(SynaSurfaceHigh)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Scroll to latest message" },
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(
            kind = SynaGlyphKind.ChevronRight,
            size = 20.dp,
            tint = SynaTextHi,
            modifier = Modifier.rotate(90f),
        )
    }
}

@Composable
private fun CopiedChip(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(SynaSurfaceHigh)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SynaGlyph(SynaGlyphKind.CheckCircle, size = 14.dp, tint = SynaGlowBright)
        Text(
            text = "Copied",
            style = SynaType.Caption,
            color = SynaTextHi,
        )
    }
}

// ---------------------------------------------------------------------------
// Composer
// ---------------------------------------------------------------------------

@Composable
private fun ChatComposer(
    onSend: (String) -> Unit,
    onBroadcastLocation: () -> Unit,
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
                    .clip(RoundedCornerShape(8.dp))
                    .background(SynaSurface)
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    Box(
                        Modifier
                            .size(44.dp)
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
                    }
                }

                Box(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    if (text.isEmpty()) {
                        Text(
                            text = "Message",
                            style = SynaType.Body,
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
                        textStyle = SynaType.Body.copy(color = SynaTextHi),
                        cursorBrush = SolidColor(SynaGlowBright),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submit() }),
                    )
                }

                Box(
                    Modifier
                        .size(44.dp)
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
            .size(44.dp)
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
