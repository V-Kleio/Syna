package com.lgtm.syna.ui.screen.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.PeerState
import com.lgtm.core.network.fake.FakeFriend
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.InitialsAvatar
import com.lgtm.syna.ui.components.PresenceDot
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.screen.map.MapTab
import com.lgtm.syna.ui.screen.profile.ProfileTab
import com.lgtm.syna.ui.theme.SynaAmber
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaBlueContainer
import com.lgtm.syna.ui.theme.SynaDangerContainer
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairline
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLine
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaMeshLine
import com.lgtm.syna.ui.theme.SynaOnBlue
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaOnDanger
import com.lgtm.syna.ui.theme.SynaOnGlow
import com.lgtm.syna.ui.theme.SynaOnTealPill
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceContainer
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaSurfaceLow
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.RadarMath
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    container: AppContainer,
    displayName: String,
    onNameChange: (String) -> Unit,
    onOpenChat: (PeerId) -> Unit,
    onOpenPair: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: (String) -> Unit,
    onOpenPermissions: () -> Unit,
    onCreateIdentity: () -> Unit,
    trackRequest: PeerId? = null,
    onTrackRequestConsumed: () -> Unit = {},
) {
    val vm: HomeViewModel = viewModel {
        HomeViewModel(container.network, container.location, container.identity)
    }
    LaunchedEffect(Unit) { vm.start() }
    var tabIndex by rememberSaveable { mutableIntStateOf(HomeTab.CHATS.ordinal) }
    val tab = HomeTab.entries[tabIndex]

    val status by vm.status.collectAsStateWithLifecycle()
    val bannerIssue = statusIssue(status)
    var dismissedIssue by rememberSaveable { mutableStateOf<String?>(null) }

    // A cross-screen "Track on map" request always lands on the Map tab; MapTab
    // then owns the peer and consumes the request.
    LaunchedEffect(trackRequest) {
        if (trackRequest != null) tabIndex = HomeTab.MAP.ordinal
    }

    BackHandler(enabled = tab == HomeTab.PROFILE) {
        tabIndex = HomeTab.CHATS.ordinal
    }

    Scaffold(
        containerColor = SynaBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = { SynaBottomNav(selectedTab = tab, onSelect = { tabIndex = it.ordinal }) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(Modifier.fillMaxSize().weight(1f)) {
                when (tab) {
                    HomeTab.CHATS -> ChatsTab(
                        vm = vm,
                        onOpenChat = onOpenChat,
                        onOpenPair = onOpenPair,
                        onOpenSearch = onOpenSearch,
                    )
                    HomeTab.MAP -> MapTab(
                        container = container,
                        onOpenChat = onOpenChat,
                        onOpenPair = { onOpenPair("show") },
                        trackRequest = trackRequest,
                        onTrackRequestConsumed = onTrackRequestConsumed,
                    )
                    HomeTab.PROFILE -> ProfileTab(
                        container = container,
                        displayName = displayName,
                        onNameChange = onNameChange,
                        onOpenSettings = onOpenSettings,
                        onOpenPair = { onOpenPair("show") },
                        onCreateIdentity = onCreateIdentity,
                    )
                }
            }

            if (bannerIssue != null && dismissedIssue != bannerIssue) {
                HomeStatusBanner(
                    message = bannerIssue,
                    onReview = onOpenPermissions,
                    onDismiss = { dismissedIssue = bannerIssue },
                )
            }
        }
    }
}

/** Only real radio problems earn a banner; Running/Stopped stays quiet. */
private fun statusIssue(status: NetworkStatus): String? = when (status) {
    is NetworkStatus.MissingPermissions ->
        "Nearby permissions are missing. Enable them to reach nearby nodes."
    NetworkStatus.BluetoothOff ->
        "Bluetooth is off. Turn it on to reach nearby nodes."
    is NetworkStatus.Failed ->
        "The radio failed to start. ${status.reason}"
    NetworkStatus.Running, NetworkStatus.Stopped -> null
}

@Composable
private fun HomeStatusBanner(
    message: String,
    onReview: () -> Unit,
    onDismiss: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(shape)
            .background(SynaSurfaceHigh)
            .border(1.dp, SynaHairlineSoft, shape)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SynaGlyph(SynaGlyphKind.Warning, size = 18.dp, tint = SynaAmber)
        Text(
            text = message,
            modifier = Modifier.weight(1f),
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = SynaTextHi,
        )
        Text(
            text = "Review",
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onReview)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = SynaGlowBright,
        )
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onDismiss)
                .semantics { contentDescription = "Dismiss" },
            contentAlignment = Alignment.Center,
        ) {
            SynaGlyph(SynaGlyphKind.Close, size = 16.dp, tint = SynaTextLo)
        }
    }
}

private enum class HomeTab(val label: String, val glyph: SynaGlyphKind) {
    CHATS("Chats", SynaGlyphKind.Chat),
    MAP("Map", SynaGlyphKind.Map),
    PROFILE("You", SynaGlyphKind.User),
}

// ---------------------------------------------------------------------------
// Chats tab
// ---------------------------------------------------------------------------

private enum class ChatFilter(val label: String, val dotColor: Color?) {
    ALL("All", null),
    CONNECTED("Connected", SynaTealMuted),
    NEARBY("Nearby", SynaAmber),
    OUT_OF_RANGE("Out of range", SynaLost),
}

private fun ChatFilter.matches(state: PeerState?): Boolean = when (this) {
    ChatFilter.ALL -> true
    ChatFilter.CONNECTED -> state == PeerState.SECURED || state == PeerState.CONNECTING
    ChatFilter.NEARBY -> state == PeerState.DISCOVERED
    ChatFilter.OUT_OF_RANGE -> state == PeerState.LOST || state == PeerState.NOT_MUTUAL
}

private data class PresenceStyle(
    val avatarBackground: Color,
    val avatarContent: Color,
    val dot: Color,
)

private fun presenceStyle(state: PeerState): PresenceStyle = when (state) {
    PeerState.SECURED, PeerState.CONNECTING ->
        PresenceStyle(SynaSurfaceHigh, SynaTextHi, SynaTealMuted)
    PeerState.DISCOVERED ->
        PresenceStyle(SynaBlueContainer, SynaOnBlue, SynaAmber)
    PeerState.LOST, PeerState.NOT_MUTUAL ->
        PresenceStyle(SynaSurfaceHighest, SynaTextLo, SynaLost)
}

@Composable
private fun ChatsTab(
    vm: HomeViewModel,
    onOpenChat: (PeerId) -> Unit,
    onOpenPair: (String) -> Unit,
    onOpenSearch: (String) -> Unit,
) {
    val peers by vm.peers.collectAsStateWithLifecycle()
    val transcript by vm.transcript.collectAsStateWithLifecycle()
    val locations by vm.lastLocations.collectAsStateWithLifecycle()
    val myLocation by vm.myLocation.collectAsStateWithLifecycle()
    val checkInMessage by vm.checkInMessage.collectAsStateWithLifecycle()

    var filterIndex by rememberSaveable { mutableIntStateOf(0) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var fabOpen by rememberSaveable { mutableStateOf(false) }
    var sosOpen by rememberSaveable { mutableStateOf(false) }

    // Relative times stay fresh without re-reading the clock on every recomposition.
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            nowMs = System.currentTimeMillis()
        }
    }

    val filter = ChatFilter.entries[filterIndex]
    val counts = ChatFilter.entries.associateWith { candidate ->
        vm.friends.count { candidate.matches(peers[it.peerId]) }
    }
    val visible = vm.friends.filter { friend ->
        val last = transcript.lastOrNull { it.peer == friend.peerId }
        val snippet = last?.text ?: friend.greeting
        filter.matches(peers[friend.peerId]) &&
            (query.isBlank() ||
                friend.displayName.contains(query, ignoreCase = true) ||
                snippet.contains(query, ignoreCase = true))
    }

    Column(Modifier.fillMaxSize()) {
        ChatsHeader(
            searchOpen = searchOpen,
            onSearchToggle = {
                searchOpen = !searchOpen
                if (!searchOpen) query = ""
            },
        )
        if (searchOpen) {
            ChatSearchField(
                query = query,
                onQueryChange = { query = it },
                onSeeAll = { onOpenSearch(query) },
            )
        }
        FilterBar(
            selected = filter,
            counts = counts,
            onSelect = { filterIndex = it.ordinal },
        )
        Box(Modifier.fillMaxSize().weight(1f)) {
            if (visible.isEmpty()) {
                EmptyFilterState(onReset = { filterIndex = 0; query = "" })
            } else {
                val myFix = myLocation
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(visible, key = { it.peerId.value }) { friend ->
                        val state = peers[friend.peerId] ?: PeerState.LOST
                        val fix = locations[friend.peerId]
                        val distance = if (myFix != null && fix != null) {
                            RadarMath.distanceMeters(myFix, fix)
                        } else {
                            null
                        }
                        val last = transcript.lastOrNull { it.peer == friend.peerId }
                        val timeLabel = when {
                            last != null -> Format.shortAgo(last.time, nowMs)
                            fix != null -> Format.shortAgo(fix.fixTime, nowMs)
                            else -> "—"
                        }
                        ChatRow(
                            friend = friend,
                            state = state,
                            distanceMeters = distance,
                            timeLabel = timeLabel,
                            snippet = last?.text ?: friend.greeting,
                            onClick = { onOpenChat(friend.peerId) },
                        )
                    }
                }
            }

            QuickActionRibbon(
                checkInMessage = checkInMessage,
                onCheckIn = { vm.checkIn() },
                onSos = { sosOpen = true },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
            PairingFab(
                expanded = fabOpen,
                onToggle = { fabOpen = !fabOpen },
                onScanQr = {
                    fabOpen = false
                    onOpenPair("scan")
                },
                onShowMyQr = {
                    fabOpen = false
                    onOpenPair("show")
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 80.dp),
            )
        }
    }

    if (sosOpen) {
        AlertDialog(
            onDismissRequest = { sosOpen = false },
            title = { Text("Emergency SOS") },
            text = {
                Text(
                    "No emergency transport is wired in this build. Syna can share your " +
                        "location with nearby nodes, but it cannot contact emergency services.",
                )
            },
            confirmButton = {
                TextButton(onClick = { sosOpen = false }) { Text("Understood") }
            },
            containerColor = SynaSurface,
            titleContentColor = SynaTextHi,
            textContentColor = SynaTextLo,
        )
    }
}

@Composable
private fun ChatsHeader(searchOpen: Boolean, onSearchToggle: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(elevation = 8.dp, shape = RectangleShape)
            .background(SynaBg.copy(alpha = 0.95f))
            .statusBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SynaSurfaceContainer)
                    .border(1.dp, SynaLine.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.Beacon, size = 18.dp, tint = SynaGlowBright)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Syna",
                    fontSize = 18.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.45f).sp,
                    color = SynaTextHi,
                )
                Text(
                    text = "Nearby Chats",
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = SynaTextLo.copy(alpha = 0.8f),
                )
            }
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(SynaSurfaceContainer)
                    .border(1.dp, SynaHairline, RoundedCornerShape(6.dp))
                    .clickable(onClick = onSearchToggle),
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(
                    kind = if (searchOpen) SynaGlyphKind.Close else SynaGlyphKind.Search,
                    size = 18.dp,
                    tint = SynaTextLo,
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairline))
    }
}

@Composable
private fun ChatSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSeeAll: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)
                .height(40.dp)
                .clip(shape)
                .background(SynaSurfaceContainer)
                .border(1.dp, SynaHairline, shape)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SynaGlyph(SynaGlyphKind.Search, size = 16.dp, tint = SynaTextLo)
            Box(Modifier.weight(1f).padding(start = 8.dp)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search chats",
                        style = SynaType.BodyMd,
                        color = SynaTextLo.copy(alpha = 0.6f),
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = SynaType.BodyMd.copy(color = SynaTextHi),
                    cursorBrush = SolidColor(SynaGlowBright),
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    Modifier.size(24.dp).clickable { onQueryChange("") },
                    contentAlignment = Alignment.Center,
                ) {
                    SynaGlyph(SynaGlyphKind.Close, size = 16.dp, tint = SynaTextLo)
                }
            }
        }
        if (query.isNotBlank()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .clickable(onClick = onSeeAll)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SynaGlyph(SynaGlyphKind.Search, size = 14.dp, tint = SynaGlowBright)
                Text(
                    text = "See all results",
                    modifier = Modifier.weight(1f),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SynaGlowBright,
                )
                Text(
                    text = "Message history",
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = SynaTextLo,
                )
                SynaGlyph(SynaGlyphKind.ArrowForward, size = 14.dp, tint = SynaTextLo)
            }
        }
    }
}

@Composable
private fun FilterBar(
    selected: ChatFilter,
    counts: Map<ChatFilter, Int>,
    onSelect: (ChatFilter) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChatFilter.entries.forEach { filter ->
            ChatFilterChip(
                label = filter.label,
                count = counts[filter] ?: 0,
                selected = filter == selected,
                dotColor = filter.dotColor,
                onClick = { onSelect(filter) },
            )
        }
    }
}

@Composable
private fun ChatFilterChip(
    label: String,
    count: Int,
    selected: Boolean,
    dotColor: Color?,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(6.dp)
    Row(
        Modifier
            .clip(shape)
            .background(if (selected) SynaGlow else SynaSurfaceContainer)
            .then(if (selected) Modifier else Modifier.border(1.dp, SynaHairline, shape))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dotColor != null) {
            Box(Modifier.size(6.dp).background(dotColor, RoundedCornerShape(2.dp)))
        }
        Text(
            text = label,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
            color = if (selected) SynaOnTealPill else SynaTextLo,
        )
        if (selected) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(SynaOnBrightTeal.copy(alpha = 0.2f))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            ) {
                Text(
                    text = count.toString(),
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SynaOnTealPill,
                )
            }
        } else {
            Text(
                text = count.toString(),
                fontSize = 10.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                color = SynaTextLo.copy(alpha = 0.75f),
            )
        }
    }
}

@Composable
private fun ChatRow(
    friend: FakeFriend,
    state: PeerState,
    distanceMeters: Double?,
    timeLabel: String,
    snippet: String,
    onClick: () -> Unit,
) {
    val lost = state == PeerState.LOST || state == PeerState.NOT_MUTUAL
    val style = presenceStyle(state)
    val contentAlpha = if (lost) 0.75f else 1f
    val shape = RoundedCornerShape(12.dp)

    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (lost) SynaSurface.copy(alpha = 0.6f) else SynaSurface)
            .border(1.dp, if (lost) SynaHairlineSoft else SynaHairline, shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box {
            InitialsAvatar(
                name = friend.displayName,
                size = 36.dp,
                background = style.avatarBackground,
                contentColor = style.avatarContent.copy(alpha = contentAlpha),
                ring = SynaLine.copy(alpha = 0.2f),
                ringWidth = 2.dp,
            )
            PresenceDot(
                state = state,
                color = style.dot,
                ring = SynaSurface,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }

        Column(Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = friend.displayName,
                    modifier = Modifier.weight(1f),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = if (lost) FontWeight.Medium else FontWeight.SemiBold,
                    color = SynaTextHi.copy(alpha = contentAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = distanceMeters?.let { Format.distance(it) } ?: "—",
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = SynaTextLo.copy(alpha = 0.7f * contentAlpha),
                    maxLines = 1,
                )
                Text(
                    text = "•",
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = SynaLine.copy(alpha = contentAlpha),
                )
                Text(
                    text = timeLabel,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = SynaTextLo.copy(alpha = (if (lost) 0.6f else 0.8f) * contentAlpha),
                    maxLines = 1,
                )
            }
            Text(
                text = snippet,
                modifier = Modifier.padding(top = 2.dp),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = SynaTextLo.copy(alpha = 0.9f * contentAlpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EmptyFilterState(onReset: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        val shape = RoundedCornerShape(16.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(SynaSurfaceLow)
                .border(1.dp, SynaHairline, shape)
                .padding(horizontal = 16.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(56.dp).background(SynaMeshLine, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.Satellite, size = 28.dp, tint = SynaGlowBright)
            }
            Text(
                text = "No Nodes Matching",
                modifier = Modifier.padding(top = 12.dp),
                style = SynaType.HeadlineSm,
                color = SynaTextHi,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "No active radios found in this filter range. Try another filter or " +
                    "check your mesh relay.",
                modifier = Modifier.padding(top = 4.dp).widthIn(max = 320.dp),
                style = SynaType.BodyMd,
                color = SynaTextLo,
                textAlign = TextAlign.Center,
            )
            Box(
                Modifier
                    .padding(top = 16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SynaMeshLine)
                    .clickable(onClick = onReset)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "Reset Filters",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SynaGlowBright,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Bottom overlay: check-in ribbon, SOS, pairing FAB
// ---------------------------------------------------------------------------

@Composable
private fun QuickActionRibbon(
    checkInMessage: String?,
    onCheckIn: () -> Unit,
    onSos: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (checkInMessage != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(SynaSurfaceHigh.copy(alpha = 0.95f))
                    .border(1.dp, SynaHairline, shape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = checkInMessage,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = SynaGlowBright,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .shadow(12.dp, shape)
                .clip(shape)
                .background(SynaSurfaceHigh.copy(alpha = 0.95f))
                .border(1.dp, SynaHairline, shape)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(SynaSurface)
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                    .clickable(onClick = onCheckIn)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SynaGlyph(SynaGlyphKind.CellTower, size = 18.dp, tint = SynaGlowBright)
                Text(
                    text = "Check in with all nearby...",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = SynaTextLo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(SynaDangerContainer.copy(alpha = 0.8f))
                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                    .clickable(onClick = onSos),
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.Sos, size = 20.dp, tint = SynaOnDanger)
            }
        }
    }
}

@Composable
private fun PairingFab(
    expanded: Boolean,
    onToggle: () -> Unit,
    onScanQr: () -> Unit,
    onShowMyQr: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (expanded) {
            FabAction(
                title = "Scan a friend's QR",
                subtitle = "Camera unavailable · paste a code",
                kind = SynaGlyphKind.Scan,
                onClick = onScanQr,
            )
            FabAction(
                title = "Show my QR",
                subtitle = "Your code, ready to copy",
                kind = SynaGlyphKind.Qr,
                onClick = onShowMyQr,
            )
        }
        Box(
            Modifier
                .size(48.dp)
                .shadow(12.dp, RoundedCornerShape(8.dp))
                .clip(RoundedCornerShape(8.dp))
                .background(SynaGlow)
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            SynaGlyph(
                kind = if (expanded) SynaGlyphKind.Close else SynaGlyphKind.Badge,
                size = 24.dp,
                tint = SynaOnGlow,
            )
        }
    }
}

@Composable
private fun FabAction(
    title: String,
    subtitle: String,
    kind: SynaGlyphKind,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .width(260.dp)
            .shadow(8.dp, shape)
            .clip(shape)
            .background(SynaSurfaceHigh.copy(alpha = 0.95f))
            .border(1.dp, SynaLine.copy(alpha = 0.3f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(
                text = title,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = SynaTextHi,
                textAlign = TextAlign.End,
            )
            Text(
                text = subtitle,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                color = SynaTextLo.copy(alpha = 0.8f),
                textAlign = TextAlign.End,
            )
        }
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SynaSurfaceContainer)
                .border(1.dp, SynaGlow.copy(alpha = 0.2f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            SynaGlyph(kind, size = 18.dp, tint = SynaGlowBright)
        }
    }
}

// ---------------------------------------------------------------------------
// Shared bottom navigation (PLAN.md §2.0)
// ---------------------------------------------------------------------------

@Composable
private fun SynaBottomNav(selectedTab: HomeTab, onSelect: (HomeTab) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(12.dp)
            .background(SynaBg.copy(alpha = 0.95f))
            .navigationBarsPadding(),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairlineSoft))
        Row(Modifier.fillMaxWidth().height(64.dp)) {
            HomeTab.entries.forEach { item ->
                val active = selectedTab == item
                val tint = if (active) SynaTealMuted else SynaTextLo
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelect(item) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    SynaGlyph(item.glyph, size = 24.dp, tint = tint)
                    Text(
                        text = item.label,
                        modifier = Modifier.padding(top = 2.dp),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = tint,
                    )
                }
            }
        }
    }
}
