package com.lgtm.syna.ui.screen.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.core.network.api.NetworkStatus
import com.lgtm.core.network.api.PeerState
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.auth.BiometricEnableDialog
import com.lgtm.syna.ui.auth.BiometricUnlock
import com.lgtm.syna.radio.RadioState
import com.lgtm.syna.ui.components.FloatingNavItem
import com.lgtm.syna.ui.components.FloatingNavPill
import com.lgtm.syna.ui.components.InitialsAvatar
import com.lgtm.syna.ui.components.PresenceDot
import com.lgtm.syna.ui.components.RadioIssueDialog
import com.lgtm.syna.ui.components.RadioStatusIcon
import com.lgtm.syna.ui.components.RadioStatusRow
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.components.SynaState
import com.lgtm.syna.ui.components.SynaStateKind
import com.lgtm.syna.ui.screen.map.MapTab
import com.lgtm.syna.ui.screen.profile.ProfileTab
import com.lgtm.syna.ui.theme.SynaAmber
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaDangerContainer
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaOnDanger
import com.lgtm.syna.ui.theme.SynaOnGlow
import com.lgtm.syna.ui.theme.SynaOnTealPill
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.Haptics
import com.lgtm.syna.ui.util.RadarMath
import com.lgtm.syna.ui.util.fixIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun HomeScreen(
    container: AppContainer,
    displayName: String,
    onNameChange: (String) -> Unit,
    onOpenChat: (UUID) -> Unit,
    onOpenPair: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: (String) -> Unit,
    onOpenPermissions: () -> Unit,
    onCreateIdentity: () -> Unit,
    trackRequest: UUID? = null,
    onTrackRequestConsumed: () -> Unit = {},
) {
    val vm: HomeViewModel = viewModel {
        HomeViewModel(
            container.network,
            container.location,
            container.identity,
            container.accountId,
            container.contacts,
            container.chat,
            container.locations,
        )
    }
    var tabIndex by rememberSaveable { mutableIntStateOf(HomeTab.CHATS.ordinal) }
    val tab = HomeTab.entries[tabIndex]

    // MapLibre is expensive to create and its GL surface starts blank. Once the Map
    // tab is opened, keep the native map mounted while other tabs are shown, so a
    // return to the map is a visibility change instead of a new map initialization.
    var mapMounted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(tab) {
        if (tab == HomeTab.MAP) mapMounted = true
    }

    val status by vm.status.collectAsStateWithLifecycle()
    val radioState by container.radio.state.collectAsStateWithLifecycle()
    val profileSession by container.profile.session.collectAsStateWithLifecycle(initialValue = AccountSession.Loading)
    val profile = (profileSession as? AccountSession.Unlocked)?.profile
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometric = remember(activity) { activity?.let(::BiometricUnlock) }
    val biometricAvailable = remember(biometric) { biometric?.isAvailable == true }
    var biometricOfferVisible by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(profile?.biometricPromptSeen, biometricAvailable) {
        if (profile != null && !profile.biometricPromptSeen && biometricAvailable) {
            biometricOfferVisible = true
        }
    }
    val bannerIssue = statusIssue(status)
    var dismissedIssue by rememberSaveable { mutableStateOf<String?>(null) }
    var showRadioDialog by rememberSaveable { mutableStateOf(false) }
    var pendingPairMode by rememberSaveable { mutableStateOf<String?>(null) }
    var mapResetKey by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(radioState) {
        if (radioState is RadioState.Ready) {
            showRadioDialog = false
            val mode = pendingPairMode
            if (mode != null) {
                pendingPairMode = null
                onOpenPair(mode)
            }
        }
    }

    fun requestPair(mode: String) {
        if (radioState is RadioState.Ready) {
            onOpenPair(mode)
        } else {
            pendingPairMode = mode
            showRadioDialog = true
        }
    }

    // A cross-screen "Track on map" request always lands on the Map tab; MapTab
    // then owns the friend and consumes the request.
    LaunchedEffect(trackRequest) {
        if (trackRequest != null) tabIndex = HomeTab.MAP.ordinal
    }

    BackHandler(enabled = tab == HomeTab.PROFILE) {
        tabIndex = HomeTab.CHATS.ordinal
    }

    Box(Modifier.fillMaxSize()) {
        if (mapMounted || tab == HomeTab.MAP) {
            Box(
                Modifier
                    .fillMaxSize()
                    .alpha(if (tab == HomeTab.MAP) 1f else 0f)
                    .then(
                        if (tab == HomeTab.MAP) Modifier
                        else Modifier.clearAndSetSemantics {},
                    ),
            ) {
                MapTab(
                    container = container,
                    onOpenChat = onOpenChat,
                    onOpenPair = { requestPair("show") },
                    radioState = radioState,
                    onRadioClick = { showRadioDialog = true },
                    trackRequest = trackRequest,
                    onTrackRequestConsumed = onTrackRequestConsumed,
                    resetToMapKey = mapResetKey,
                    visible = tab == HomeTab.MAP,
                )
            }
        }

        // The map stays mounted for smooth tab returns. While another tab is on top,
        // this scrim keeps a stale map from consuming taps or scrolls underneath it.
        if (mapMounted && tab != HomeTab.MAP) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent().changes.forEach { it.consume() }
                            }
                        }
                    },
            )
        }

        when (tab) {
            HomeTab.CHATS -> Box(Modifier.fillMaxSize().background(SynaBg)) {
                ChatsTab(
                    vm = vm,
                    radioState = radioState,
                    onRadioClick = { showRadioDialog = true },
                    onOpenChat = onOpenChat,
                    onOpenPair = { requestPair(it) },
                    onOpenSearch = onOpenSearch,
                )
            }
            HomeTab.MAP -> Unit
            HomeTab.PROFILE -> Box(Modifier.fillMaxSize().background(SynaBg)) {
                ProfileTab(
                    container = container,
                    displayName = displayName,
                    onNameChange = onNameChange,
                    onOpenSettings = onOpenSettings,
                    onOpenPair = { requestPair("show") },
                    onCreateIdentity = onCreateIdentity,
                    radioState = radioState,
                    onRadioClick = { showRadioDialog = true },
                )
            }
        }

        if (bannerIssue != null && dismissedIssue != bannerIssue) {
            HomeStatusBanner(
                message = bannerIssue,
                onReview = onOpenPermissions,
                onDismiss = { dismissedIssue = bannerIssue },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 88.dp),
            )
        }

        if (showRadioDialog && radioState !is RadioState.Ready) {
            RadioIssueDialog(
                state = radioState,
                onDismiss = {
                    showRadioDialog = false
                    pendingPairMode = null
                },
                onRefresh = { container.radio.refresh() },
            )
        }

        FloatingNavPill(
            items = HomeTab.entries.map { FloatingNavItem(it.label, it.glyph) },
            selectedIndex = tabIndex,
            onSelect = { index ->
                if (index == HomeTab.MAP.ordinal) mapResetKey++
                tabIndex = index
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
        )
    }

    if (biometricOfferVisible && biometric != null) {
        BiometricEnableDialog(
            biometric = biometric,
            onEnabled = {
                scope.launch { container.profile.setBiometricUnlockEnabled(true) }
            },
            onDismiss = {
                biometricOfferVisible = false
                scope.launch { container.profile.markBiometricPromptSeen() }
            },
        )
    }
}

/** Only real radio problems earn a banner; Running/Stopped stays quiet. */
private fun statusIssue(status: NetworkStatus): String? = when (status) {
    is NetworkStatus.Failed ->
        "The radio failed to start. ${status.reason}"
    NetworkStatus.Running, NetworkStatus.Stopped, NetworkStatus.BluetoothOff,
    is NetworkStatus.MissingPermissions -> null
}

@Composable
internal fun HomeStatusBanner(
    message: String,
    onReview: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(shape)
            .background(SynaSurfaceHigh)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SynaGlyph(SynaGlyphKind.Warning, size = 18.dp, tint = SynaAmber)
        Text(
            text = message,
            modifier = Modifier.weight(1f),
            style = SynaType.Body,
            color = SynaTextHi,
        )
        Text(
            text = "Review",
            modifier = Modifier
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onReview)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            style = SynaType.Label,
            color = SynaGlowBright,
        )
        Box(
            Modifier
                .size(44.dp)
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
    ChatFilter.CONNECTED -> state == PeerState.SECURED
    ChatFilter.NEARBY -> state == PeerState.CONNECTING || state == PeerState.DISCOVERED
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
        PresenceStyle(SynaSurfaceHigh, SynaTextHi, SynaAmber)
    PeerState.LOST, PeerState.NOT_MUTUAL ->
        PresenceStyle(SynaSurfaceHighest, SynaTextLo, SynaLost)
}

@Composable
private fun ChatsTab(
    vm: HomeViewModel,
    radioState: RadioState,
    onRadioClick: () -> Unit,
    onOpenChat: (UUID) -> Unit,
    onOpenPair: (String) -> Unit,
    onOpenSearch: (String) -> Unit,
) {
    val peers by vm.peers.collectAsStateWithLifecycle()
    val latest by vm.latest.collectAsStateWithLifecycle()
    val friends by vm.friends.collectAsStateWithLifecycle()
    val locations by vm.locations.collectAsStateWithLifecycle()
    val myLocation by vm.myLocation.collectAsStateWithLifecycle()
    val connected = peers.values.any { it == PeerState.SECURED }

    var filterIndex by rememberSaveable { mutableIntStateOf(0) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var fabOpen by rememberSaveable { mutableStateOf(false) }
    val haptics = Haptics.remember()

    // Relative times stay fresh without re-reading the clock on every recomposition.
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            nowMs = System.currentTimeMillis()
        }
    }

    val filter = ChatFilter.entries[filterIndex]
    val visible = friends.filter { contact ->
        val snippet = latest[contact.friend.friendId]?.bodyText ?: "No messages yet"
        filter.matches(peers[contact.activePeerId]) &&
            (query.isBlank() ||
                contact.friend.displayName.contains(query, ignoreCase = true) ||
                snippet.contains(query, ignoreCase = true))
    }

    // Before the first contact the filter chips, search and pairing FAB
    // are all noise; the only useful action is pairing.
    if (friends.isEmpty()) {
        Column(Modifier.fillMaxSize()) {
            ChatsHeader(
                searchOpen = false,
                searchEnabled = false,
                radioState = radioState,
                radioConnected = connected,
                onRadioClick = onRadioClick,
                onSearchToggle = {},
            )
            NoContactsState(
                onScanQr = { onOpenPair("scan") },
                onShowQr = { onOpenPair("show") },
                modifier = Modifier.fillMaxSize().weight(1f),
            )
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        ChatsHeader(
            searchOpen = false,
            radioState = radioState,
            radioConnected = connected,
            onRadioClick = onRadioClick,
            onSearchToggle = { onOpenSearch("") },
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
            onSelect = { filterIndex = it.ordinal },
        )
        Box(Modifier.fillMaxSize().weight(1f)) {
            if (chatsEmpty(friends.size, visible.size) == ChatsEmpty.Filtered) {
                EmptyFilterState(onReset = { filterIndex = 0; query = "" })
            } else {
                val myFix = myLocation
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 150.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(visible, key = { it.friend.friendId.toString() }) { contact ->
                        val state = peers[contact.activePeerId] ?: PeerState.LOST
                        val fix = contact.fixIn(locations)
                        val distance = if (myFix != null && fix != null) {
                            RadarMath.distanceMeters(myFix, fix)
                        } else {
                            null
                        }
                        val message = latest[contact.friend.friendId]
                        val timeMs = message?.createdAtMs ?: contact.friend.addedAtMs
                        ChatRow(
                            contact = contact,
                            state = state,
                            distanceMeters = distance,
                            timeLabel = Format.shortAgo(timeMs, nowMs),
                            snippet = message?.bodyText ?: "No messages yet",
                            modifier = Modifier.animateItem(),
                            onClick = { onOpenChat(contact.friend.friendId) },
                        )
                    }
                }
            }

            PairingFab(
                expanded = fabOpen,
                onToggle = { fabOpen = !fabOpen },
                onScanQr = {
                    fabOpen = false
                    haptics.tap()
                    onOpenPair("scan")
                },
                onShowMyQr = {
                    fabOpen = false
                    haptics.tap()
                    onOpenPair("show")
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 88.dp),
            )
        }
    }
}

@Composable
private fun ChatsHeader(
    searchOpen: Boolean,
    searchEnabled: Boolean = true,
    radioState: RadioState,
    radioConnected: Boolean,
    onRadioClick: () -> Unit,
    onSearchToggle: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(SynaBg.copy(alpha = 0.95f))
            .statusBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Syna",
                modifier = Modifier.weight(1f),
                style = SynaType.LargeTitle,
                color = SynaTextHi,
            )
            RadioStatusIcon(
                state = radioState,
                connected = radioConnected,
                onClick = onRadioClick,
            )
            if (searchEnabled) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onSearchToggle)
                        .semantics {
                            contentDescription = if (searchOpen) "Close search" else "Search chats"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    SynaGlyph(
                        kind = if (searchOpen) SynaGlyphKind.Close else SynaGlyphKind.Search,
                        size = 20.dp,
                        tint = SynaTextLo,
                    )
                }
            }
        }
        if (radioState !is RadioState.Ready) {
            RadioStatusRow(state = radioState, onClick = onRadioClick)
        }
    }
}

@Composable
private fun ChatSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSeeAll: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 6.dp)
                .height(46.dp)
                .clip(shape)
                .background(SynaSurface)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SynaGlyph(SynaGlyphKind.Search, size = 16.dp, tint = SynaTextLo)
            Box(Modifier.weight(1f).padding(start = 8.dp)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search chats",
                        style = SynaType.Body,
                        color = SynaTextLo.copy(alpha = 0.6f),
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = SynaType.Body.copy(color = SynaTextHi),
                    cursorBrush = SolidColor(SynaGlowBright),
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clickable { onQueryChange("") }
                        .semantics { contentDescription = "Clear search" },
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
                    .heightIn(min = 44.dp)
                    .clickable(onClick = onSeeAll)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SynaGlyph(SynaGlyphKind.Search, size = 14.dp, tint = SynaGlowBright)
                Text(
                    text = "See all results",
                    modifier = Modifier.weight(1f),
                    style = SynaType.Label,
                    color = SynaGlowBright,
                )
                SynaGlyph(SynaGlyphKind.ArrowForward, size = 14.dp, tint = SynaTextLo)
            }
        }
    }
}

@Composable
private fun FilterBar(
    selected: ChatFilter,
    onSelect: (ChatFilter) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChatFilter.entries.forEach { filter ->
                ChatFilterChip(
                    label = filter.label,
                    selected = filter == selected,
                    dotColor = filter.dotColor,
                    onClick = { onSelect(filter) },
                )
            }
        }
    }
}

@Composable
private fun ChatFilterChip(
    label: String,
    selected: Boolean,
    dotColor: Color?,
    onClick: () -> Unit,
) {
    val background by animateColorAsState(
        targetValue = if (selected) SynaSurfaceHighest else Color.Transparent,
        animationSpec = tween(140),
        label = "filterBackground",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) SynaTextHi else SynaTextLo,
        animationSpec = tween(140),
        label = "filterText",
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.98f,
        animationSpec = tween(140),
        label = "filterScale",
    )
    Row(
        Modifier
            .height(34.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dotColor != null) {
            Box(Modifier.size(6.dp).background(dotColor, CircleShape))
        }
        Text(
            text = label,
            style = SynaType.Label,
            color = textColor,
        )
    }
}

@Composable
private fun rememberPressScale(interaction: MutableInteractionSource): Float {
    val pressed by interaction.collectIsPressedAsState()
    return animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "pressScale",
    ).value
}

@Composable
internal fun ChatRow(
    contact: FriendContact,
    state: PeerState,
    distanceMeters: Double?,
    timeLabel: String,
    snippet: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val lost = state == PeerState.LOST || state == PeerState.NOT_MUTUAL
    val style = presenceStyle(state)
    val contentAlpha = if (lost) 0.75f else 1f
    val interaction = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(interaction)

    Row(
        modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box {
            InitialsAvatar(
                name = contact.friend.displayName,
                size = 40.dp,
                background = style.avatarBackground,
                contentColor = style.avatarContent.copy(alpha = contentAlpha),
            )
            PresenceDot(
                state = state,
                color = style.dot,
                ring = SynaBg,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }

        Column(Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = contact.friend.displayName,
                    modifier = Modifier.weight(1f),
                    style = SynaType.Body.copy(fontWeight = FontWeight.Medium),
                    color = SynaTextHi.copy(alpha = contentAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = distanceMeters?.let { Format.distance(it) } ?: "—",
                    style = SynaType.Caption,
                    color = SynaTextLo.copy(alpha = 0.7f * contentAlpha),
                    maxLines = 1,
                )
                Text(
                    text = "·",
                    style = SynaType.Caption,
                    color = SynaTextLo.copy(alpha = contentAlpha),
                )
                Text(
                    text = timeLabel,
                    style = SynaType.Caption,
                    color = SynaTextLo.copy(alpha = (if (lost) 0.6f else 0.8f) * contentAlpha),
                    maxLines = 1,
                )
            }
            Text(
                text = snippet,
                modifier = Modifier.padding(top = 2.dp),
                style = SynaType.Body,
                color = SynaTextLo.copy(alpha = 0.9f * contentAlpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** What the Chats tab should show when the visible list is empty. */
internal enum class ChatsEmpty { None, FirstRun, Filtered }

internal fun chatsEmpty(friendCount: Int, visibleCount: Int): ChatsEmpty = when {
    friendCount == 0 -> ChatsEmpty.FirstRun
    visibleCount == 0 -> ChatsEmpty.Filtered
    else -> ChatsEmpty.None
}

@Composable
internal fun NoContactsState(
    onScanQr: () -> Unit,
    onShowQr: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.padding(16.dp), contentAlignment = Alignment.Center) {
        SynaState(
            kind = SynaStateKind.Empty,
            title = "No contacts yet",
            body = "Pair with someone nearby to start a private chat.",
            actionLabel = "Scan their QR",
            onAction = onScanQr,
            secondaryActionLabel = "Show my QR",
            onSecondaryAction = onShowQr,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun EmptyFilterState(onReset: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        SynaState(
            kind = SynaStateKind.Empty,
            title = "No nodes matching",
            body = "No nodes in this filter range. Try another filter or check your mesh relay.",
            actionLabel = "Reset filters",
            onAction = onReset,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ---------------------------------------------------------------------------
// Pairing FAB
// ---------------------------------------------------------------------------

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
            val menuShape = RoundedCornerShape(20.dp)
            Column(
                Modifier
                    .width(208.dp)
                    .clip(menuShape)
                    .background(SynaSurfaceHigh),
            ) {
                FabAction(
                    title = "Scan a friend's QR",
                    kind = SynaGlyphKind.Scan,
                    onClick = onScanQr,
                )
                Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairlineSoft))
                FabAction(
                    title = "Show my QR",
                    kind = SynaGlyphKind.Qr,
                    onClick = onShowMyQr,
                )
            }
        }
        val interaction = remember { MutableInteractionSource() }
        val pressScale = rememberPressScale(interaction)
        Box(
            Modifier
                .size(48.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .shadow(12.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .background(SynaGlow)
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    onClick = onToggle,
                )
                .semantics {
                    contentDescription = if (expanded) "Close pairing options" else "Pairing options"
                },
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
    kind: SynaGlyphKind,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(
                text = title,
                style = SynaType.Label,
                color = SynaTextHi,
                textAlign = TextAlign.End,
            )
        }
        SynaGlyph(kind, size = 20.dp, tint = SynaGlowBright)
    }
}


