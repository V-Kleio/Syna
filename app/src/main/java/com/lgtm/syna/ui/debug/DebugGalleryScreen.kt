package com.lgtm.syna.ui.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lgtm.core.data.model.DeliveryStatus
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.PeerState
import com.lgtm.syna.ui.components.ChatBubble
import com.lgtm.syna.radio.RadioState
import com.lgtm.syna.ui.components.FloatingNavItem
import com.lgtm.syna.ui.components.FloatingNavPill
import com.lgtm.syna.ui.components.FriendPin
import com.lgtm.syna.ui.components.PresenceDot
import com.lgtm.syna.ui.components.RadioStatusIcon
import com.lgtm.syna.ui.components.RadioStatusRow
import com.lgtm.syna.ui.components.RadiantGlow
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.components.SynaState
import com.lgtm.syna.ui.components.SynaStateKind
import com.lgtm.syna.ui.screen.home.ChatRow
import com.lgtm.syna.ui.screen.home.EmptyFilterState
import com.lgtm.syna.ui.screen.home.HomeStatusBanner
import com.lgtm.syna.ui.screen.home.NoContactsState
import com.lgtm.syna.ui.screen.map.NearbyChip
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.peerStateColor

/**
 * Debug-build-only gallery of the real UI components fed by [DebugFixtures].
 *
 * It is reachable only from Settings and only when the APK is debuggable. The
 * gallery never touches Room, the radio or the identity key; every state is a
 * plain Kotlin value.
 */
@Composable
fun DebugGalleryScreen(
    onBack: () -> Unit,
    onOpenMockChat: () -> Unit = {},
) {
    val clipboard = LocalClipboardManager.current

    Column(
        Modifier
            .fillMaxSize()
            .background(SynaBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        GalleryHeader(
            onBack = onBack,
            onCopy = {
                clipboard.setText(AnnotatedString(galleryStateManifest()))
            },
        )
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        ) {
            item { MockChatEntry(onOpenMockChat) }
            item { RadioStatesSection() }
            item { ChatBubblesSection() }
            item { ChatRowsSection() }
            item { StatusBannerSection() }
            item { MapPinsSection() }
            item { PresenceDotsSection() }
            item { MapChipsSection() }
            item { TrackGlowSection() }
            item { EmptyStatesSection() }
            item { NavigationSection() }
        }
    }
}

// ---------------------------------------------------------------------------
// Sections
// ---------------------------------------------------------------------------

@Composable
private fun MockChatEntry(onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(SynaSurfaceHighest.copy(alpha = 0.55f))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Interactive mock chat",
                modifier = Modifier.weight(1f),
                style = SynaType.HeadlineSm,
                color = SynaTextHi,
            )
            SynaGlyph(SynaGlyphKind.ChevronRight, size = 18.dp, tint = SynaTextLo)
        }
        Text(
            text = "One contact, in-memory messages, no radio or database",
            style = SynaType.Caption,
            color = SynaTextLo,
        )
    }
}

@Composable
private fun RadioStatesSection() {
    val states: List<GalleryVariant<RadioState>> = listOf(
        GalleryVariant("Bluetooth off", RadioState.BluetoothOff, "radio = BluetoothOff"),
        GalleryVariant(
            "Permission missing",
            RadioState.MissingPermissions(listOf("BLUETOOTH_SCAN")),
            "radio = MissingPermissions(BLUETOOTH_SCAN)",
        ),
        GalleryVariant("Bluetooth on", RadioState.Ready, "radio = Ready, no secured peer"),
        GalleryVariant("Unavailable", RadioState.Unavailable, "radio = Unavailable"),
    )
    GallerySection(
        title = "Bluetooth status",
        variants = states,
    ) { state ->
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.padding(start = 8.dp)) {
                RadioStatusIcon(
                    state = state,
                    connected = false,
                    onClick = {},
                )
            }
            if (state !is RadioState.Ready) {
                RadioStatusRow(state = state, onClick = {})
            }
        }
    }
}

@Composable
private fun ChatBubblesSection() {
    GallerySection(
        title = "Chat bubbles",
        variants = bubbleVariants(),
    ) { bubble ->
        ChatBubble(
            text = bubble.text,
            fromMe = bubble.fromMe,
            senderName = bubble.senderName,
            deliveryStatus = bubble.deliveryStatus,
            timeLabel = bubble.timeLabel,
        )
    }
}

@Composable
private fun ChatRowsSection() {
    GallerySection(
        title = "Chat rows",
        variants = chatRowVariants(),
    ) { row ->
        ChatRow(
            contact = row.contact,
            state = row.state,
            distanceMeters = row.distanceMeters,
            timeLabel = row.timeLabel,
            snippet = row.snippet,
            onClick = {},
        )
    }
}

@Composable
private fun StatusBannerSection() {
    GallerySection(
        title = "Status banner",
        variants = DebugFixtures.networkFixtures.map {
            GalleryVariant(it.label, it.status, it.caption)
        },
    ) { status ->
        HomeStatusBanner(
            message = bannerMessage(status),
            onReview = {},
            onDismiss = {},
        )
    }
}

@Composable
private fun PresenceDotsSection() {
    GallerySection(
        title = "Status dots",
        variants = PeerState.entries.map {
            GalleryVariant(it.name, it, "PresenceDot · peerState = ${it.name}")
        },
    ) { state ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PresenceDot(state = state, ring = SynaBg)
            Text(text = state.name, style = SynaType.Caption, color = SynaTextLo)
        }
    }
}

@Composable
private fun MapChipsSection() {
    val variants = listOf(
        GalleryVariant("Nearby", "nearby", "NearbyChip · liveCount = 3"),
        GalleryVariant("No nodes", "empty", "NearbyChip · empty + Pair + dismiss"),
        GalleryVariant("Dismissed", "dismissed", "NearbyChip · empty + dismissed (renders nothing)"),
    )
    GallerySection(title = "Map chips", variants = variants) { kind ->
        when (kind) {
            "nearby" -> NearbyChip(
                liveCount = 3,
                empty = false,
                dismissed = false,
                onPair = {},
                onDismiss = {},
            )
            "empty" -> NearbyChip(
                liveCount = 0,
                empty = true,
                dismissed = false,
                onPair = {},
                onDismiss = {},
            )
            else -> {
                NearbyChip(
                    liveCount = 0,
                    empty = true,
                    dismissed = true,
                    onPair = {},
                    onDismiss = {},
                )
                Text(
                    text = "(hidden when dismissed)",
                    style = SynaType.Caption,
                    color = SynaTextLo,
                )
            }
        }
    }
}

@Composable
private fun MapPinsSection() {
    GallerySection(
        title = "Map pins",
        variants = DebugFixtures.pinFixtures.map {
            GalleryVariant(
                label = it.state.name,
                value = it,
                caption = "peerState = ${it.state.name} · focus off / on",
            )
        },
    ) { pin ->
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FriendPin(
                    name = pin.name,
                    state = pin.state,
                    distanceMeters = pin.distanceMeters,
                    focus = false,
                    lostAgo = pin.lostAgo,
                )
                FriendPin(
                    name = pin.name,
                    state = pin.state,
                    distanceMeters = pin.distanceMeters,
                    focus = true,
                    lostAgo = pin.lostAgo,
                )
            }
            Text(
                text = "focus off · focus on",
                style = SynaType.MonoMeta,
                color = SynaTextLo,
            )
        }
    }
}

@Composable
private fun TrackGlowSection() {
    GallerySection(
        title = "Track glow",
        variants = glowVariants(),
    ) { glow ->
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            RadiantGlow(
                bearingRelativeDeg = glow.bearingDeg,
                distanceMeters = glow.distanceMeters,
                maxDistanceMeters = 200f,
                stateColor = peerStateColor(glow.state),
                hasFix = glow.hasFix,
                freshness = glow.freshness,
                modifier = Modifier.size(220.dp),
            )
        }
    }
}

@Composable
private fun EmptyStatesSection() {
    GallerySection(
        title = "Empty states",
        variants = emptyStateVariants(),
    ) { variant ->
        when (variant) {
            is EmptyStateFixture.Single -> SynaState(
                kind = variant.kind,
                title = variant.title,
                body = variant.body,
                modifier = Modifier.fillMaxWidth(),
                actionLabel = variant.actionLabel,
                onAction = variant.actionLabel?.let { {} },
            )
            EmptyStateFixture.NoContacts -> Box(
                Modifier.fillMaxWidth().height(340.dp),
            ) {
                NoContactsState(
                    onScanQr = {},
                    onShowQr = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
            EmptyStateFixture.Filtered -> Box(
                Modifier.fillMaxWidth().height(320.dp),
            ) {
                EmptyFilterState(onReset = {})
            }
        }
    }
}

@Composable
private fun NavigationSection() {
    GallerySection(
        title = "Navigation",
        variants = navVariants(),
    ) { index ->
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            FloatingNavPill(
                items = navItems,
                selectedIndex = index,
                onSelect = {},
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Section plumbing
// ---------------------------------------------------------------------------

private data class GalleryVariant<T>(
    val label: String,
    val value: T,
    val caption: String,
)

@Composable
private fun <T> GallerySection(
    title: String,
    variants: List<GalleryVariant<T>>,
    initialIndex: Int = 0,
    content: @Composable (T) -> Unit,
) {
    var selected by rememberSaveable(title) { mutableIntStateOf(initialIndex) }
    val current = variants[selected.coerceIn(0, variants.lastIndex)]

    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(
            text = title,
            style = SynaType.HeadlineSm,
            color = SynaTextHi,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            variants.forEachIndexed { index, variant ->
                GalleryChip(
                    label = variant.label,
                    selected = index == selected,
                    onClick = { selected = index },
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        content(current.value)
        Spacer(Modifier.height(10.dp))
        Text(
            text = current.caption,
            style = SynaType.MonoMeta,
            color = SynaTextLo,
        )
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairlineSoft))
    }
}

@Composable
private fun GalleryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) SynaSurfaceHighest else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = SynaType.Label,
            color = if (selected) SynaTextHi else SynaTextLo,
            maxLines = 1,
        )
    }
}

@Composable
private fun GalleryHeader(onBack: () -> Unit, onCopy: () -> Unit) {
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
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onBack)
                .semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center,
        ) {
            SynaGlyph(SynaGlyphKind.ArrowBack, size = 24.dp, tint = SynaTextHi)
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = "Debug states",
            modifier = Modifier.weight(1f),
            style = SynaType.Title,
            color = SynaTextHi,
            maxLines = 1,
        )
        Box(
            Modifier
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onCopy)
                .semantics { contentDescription = "Copy state" }
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Copy state",
                style = SynaType.Label,
                color = SynaGlowBright,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Fixture-backed variant lists
// ---------------------------------------------------------------------------

private data class BubbleVariant(
    val text: String,
    val fromMe: Boolean,
    val deliveryStatus: DeliveryStatus?,
    val senderName: String?,
    val timeLabel: String,
)

private fun bubbleVariants(): List<GalleryVariant<BubbleVariant>> = listOf(
    GalleryVariant(
        label = "Incoming",
        value = BubbleVariant(
            text = DebugFixtures.incoming.bodyText,
            fromMe = false,
            deliveryStatus = null,
            senderName = DebugFixtures.mina.friend.displayName,
            timeLabel = Format.clockTime(DebugFixtures.incoming.sentAtMs),
        ),
        caption = "bubble = incoming",
    ),
    GalleryVariant(
        label = "PENDING",
        value = BubbleVariant(
            text = DebugFixtures.outgoingPending.bodyText,
            fromMe = true,
            deliveryStatus = DeliveryStatus.PENDING,
            senderName = null,
            timeLabel = Format.clockTime(DebugFixtures.outgoingPending.sentAtMs),
        ),
        caption = "delivery = PENDING",
    ),
    GalleryVariant(
        label = "SENT",
        value = BubbleVariant(
            text = DebugFixtures.outgoingSent.bodyText,
            fromMe = true,
            deliveryStatus = DeliveryStatus.SENT,
            senderName = null,
            timeLabel = Format.clockTime(DebugFixtures.outgoingSent.sentAtMs),
        ),
        caption = "delivery = SENT",
    ),
    GalleryVariant(
        label = "DELIVERED",
        value = BubbleVariant(
            text = DebugFixtures.outgoingShort.bodyText,
            fromMe = true,
            deliveryStatus = DeliveryStatus.DELIVERED,
            senderName = null,
            timeLabel = Format.clockTime(DebugFixtures.outgoingShort.sentAtMs),
        ),
        caption = "delivery = DELIVERED",
    ),
    GalleryVariant(
        label = "Long text",
        value = BubbleVariant(
            text = DebugFixtures.outgoingLong.bodyText,
            fromMe = true,
            deliveryStatus = DeliveryStatus.DELIVERED,
            senderName = null,
            timeLabel = Format.clockTime(DebugFixtures.outgoingLong.sentAtMs),
        ),
        caption = "bubble = long text (delivery = DELIVERED)",
    ),
)

private data class ChatRowVariant(
    val contact: FriendContact,
    val state: PeerState,
    val distanceMeters: Double,
    val timeLabel: String,
    val snippet: String,
)

private fun chatRowVariants(): List<GalleryVariant<ChatRowVariant>> = listOf(
    GalleryVariant(
        label = "SECURED",
        value = ChatRowVariant(
            contact = DebugFixtures.mina,
            state = PeerState.SECURED,
            distanceMeters = 42.0,
            timeLabel = "Just now",
            snippet = DebugFixtures.outgoingShort.bodyText,
        ),
        caption = "peerState = SECURED · distance = 42 m · time = Just now",
    ),
    GalleryVariant(
        label = "DISCOVERED",
        value = ChatRowVariant(
            contact = DebugFixtures.joon,
            state = PeerState.DISCOVERED,
            distanceMeters = 120.0,
            timeLabel = "3m ago",
            snippet = DebugFixtures.outgoingSent.bodyText,
        ),
        caption = "peerState = DISCOVERED · distance = 120 m · time = 3m ago",
    ),
    GalleryVariant(
        label = "LOST",
        value = ChatRowVariant(
            contact = DebugFixtures.ravi,
            state = PeerState.LOST,
            distanceMeters = 680.0,
            timeLabel = "2h ago",
            snippet = DebugFixtures.outgoingPending.bodyText,
        ),
        caption = "peerState = LOST · distance = 680 m · time = 2h ago",
    ),
)

private fun bannerMessage(status: NetworkStatus): String = when (status) {
    NetworkStatus.Running -> "The radio is running normally."
    NetworkStatus.Stopped -> "The radio is stopped."
    NetworkStatus.BluetoothOff -> "Bluetooth is off. Turn it on to reach nearby nodes."
    is NetworkStatus.MissingPermissions ->
        "Nearby permissions are missing. Enable them to reach nearby nodes."
    is NetworkStatus.Failed -> "The radio failed to start. ${status.reason}"
}

private data class GlowVariant(
    val bearingDeg: Float,
    val distanceMeters: Float?,
    val state: PeerState,
    val hasFix: Boolean,
    val freshness: Float,
)

private fun glowVariants(): List<GalleryVariant<GlowVariant>> {
    fun glow(
        label: String,
        bearingDeg: Float,
        distanceMeters: Float?,
        state: PeerState = PeerState.SECURED,
        hasFix: Boolean = true,
        freshness: Float = 1f,
        caption: String,
    ) = GalleryVariant(
        label = label,
        value = GlowVariant(bearingDeg, distanceMeters, state, hasFix, freshness),
        caption = caption,
    )

    return listOf(
        glow("0°", 0f, 42f, caption = "bearing = 0° · teal · near · fresh"),
        glow("90°", 90f, 42f, caption = "bearing = 90° · teal · near · fresh"),
        glow("180°", 180f, 42f, caption = "bearing = 180° · teal · near · fresh"),
        glow("270°", 270f, 42f, caption = "bearing = 270° · teal · near · fresh"),
        glow("Near", 45f, 12f, caption = "distance = near (12 m)"),
        glow("Far", 45f, 180f, caption = "distance = far (180 m)"),
        glow("Fresh", 45f, 42f, freshness = 1f, caption = "freshness = fresh (1.0)"),
        glow("Stale", 45f, 42f, freshness = 0.25f, caption = "freshness = stale (0.25)"),
        glow("Teal", 45f, 42f, caption = "stateColor = teal (SECURED)"),
        glow(
            "Amber",
            45f,
            42f,
            state = PeerState.DISCOVERED,
            caption = "stateColor = amber (DISCOVERED)",
        ),
        glow(
            "Lost",
            45f,
            42f,
            state = PeerState.LOST,
            caption = "stateColor = lost (LOST)",
        ),
        glow(
            "No fix",
            0f,
            null,
            hasFix = false,
            caption = "hasFix = false",
        ),
    )
}

private sealed interface EmptyStateFixture {
    data class Single(
        val kind: SynaStateKind,
        val title: String,
        val body: String,
        val actionLabel: String?,
    ) : EmptyStateFixture

    data object NoContacts : EmptyStateFixture
    data object Filtered : EmptyStateFixture
}

private fun emptyStateVariants(): List<GalleryVariant<EmptyStateFixture>> = listOf(
    GalleryVariant(
        label = "Empty",
        value = EmptyStateFixture.Single(
            kind = SynaStateKind.Empty,
            title = "No contacts yet",
            body = "Pair with someone nearby to start a private chat.",
            actionLabel = "Scan their QR",
        ),
        caption = "SynaState = Empty",
    ),
    GalleryVariant(
        label = "NoFix",
        value = EmptyStateFixture.Single(
            kind = SynaStateKind.NoFix,
            title = "Location unavailable",
            body = "Allow location access to see your position and distances to nearby nodes.",
            actionLabel = "Open settings",
        ),
        caption = "SynaState = NoFix",
    ),
    GalleryVariant(
        label = "Error",
        value = EmptyStateFixture.Single(
            kind = SynaStateKind.Error,
            title = "Radio failed to start",
            body = "The nearby radio could not start. Try again in a moment.",
            actionLabel = "Retry",
        ),
        caption = "SynaState = Error",
    ),
    GalleryVariant(
        label = "Offline",
        value = EmptyStateFixture.Single(
            kind = SynaStateKind.Offline,
            title = "You're offline",
            body = "Nearby nodes will appear when the radio comes back.",
            actionLabel = null,
        ),
        caption = "SynaState = Offline",
    ),
    GalleryVariant(
        label = "No contacts",
        value = EmptyStateFixture.NoContacts,
        caption = "NoContactsState (first run)",
    ),
    GalleryVariant(
        label = "Filtered",
        value = EmptyStateFixture.Filtered,
        caption = "EmptyFilterState (no matching nodes)",
    ),
)

private val navItems = listOf(
    FloatingNavItem("Chats", SynaGlyphKind.Chat),
    FloatingNavItem("Map", SynaGlyphKind.Map),
    FloatingNavItem("You", SynaGlyphKind.User),
)

private fun navVariants(): List<GalleryVariant<Int>> = navItems.mapIndexed { index, item ->
    GalleryVariant(
        label = item.label,
        value = index,
        caption = "selected = ${item.label}",
    )
}

private fun galleryStateManifest(): String = buildString {
    appendLine("Syna debug states")
    appendLine("chat bubbles: " + bubbleVariants().joinToString { it.label })
    appendLine("chat rows: " + chatRowVariants().joinToString { it.label })
    appendLine("status banner: " + DebugFixtures.networkFixtures.joinToString { it.label })
    appendLine("map pins: " + DebugFixtures.pinFixtures.joinToString { it.state.name })
    appendLine("track glow: " + glowVariants().joinToString { it.label })
    appendLine("empty states: " + emptyStateVariants().joinToString { it.label })
    appendLine("navigation: " + navItems.joinToString { it.label })
}

// ---------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------

@Preview(name = "Chat bubbles", showBackground = true, backgroundColor = 0xFF0B0E14)
@Composable
private fun ChatBubblesPreview() {
    SynaTheme {
        Column(Modifier.background(SynaBg).padding(20.dp)) {
            ChatBubblesSection()
        }
    }
}

@Preview(name = "Chat rows", showBackground = true, backgroundColor = 0xFF0B0E14)
@Composable
private fun ChatRowsPreview() {
    SynaTheme {
        Column(Modifier.background(SynaBg).padding(20.dp)) {
            ChatRowsSection()
        }
    }
}

@Preview(name = "Status banner", showBackground = true, backgroundColor = 0xFF0B0E14)
@Composable
private fun StatusBannerPreview() {
    SynaTheme {
        Column(Modifier.background(SynaBg).padding(20.dp)) {
            StatusBannerSection()
        }
    }
}

@Preview(name = "Map pins", showBackground = true, backgroundColor = 0xFF0B0E14)
@Composable
private fun MapPinsPreview() {
    SynaTheme {
        Column(Modifier.background(SynaBg).padding(20.dp)) {
            MapPinsSection()
        }
    }
}

@Preview(name = "Track glow", showBackground = true, backgroundColor = 0xFF0B0E14)
@Composable
private fun TrackGlowPreview() {
    SynaTheme {
        Column(Modifier.background(SynaBg).padding(20.dp)) {
            TrackGlowSection()
        }
    }
}

@Preview(name = "Empty states", showBackground = true, backgroundColor = 0xFF0B0E14)
@Composable
private fun EmptyStatesPreview() {
    SynaTheme {
        Column(Modifier.background(SynaBg).padding(20.dp)) {
            EmptyStatesSection()
        }
    }
}

@Preview(name = "Navigation", showBackground = true, backgroundColor = 0xFF0B0E14)
@Composable
private fun NavigationPreview() {
    SynaTheme {
        Column(Modifier.background(SynaBg).padding(20.dp)) {
            NavigationSection()
        }
    }
}
