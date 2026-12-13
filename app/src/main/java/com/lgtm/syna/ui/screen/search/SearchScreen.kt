package com.lgtm.syna.ui.screen.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.InitialsAvatar
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.components.SynaState
import com.lgtm.syna.ui.components.SynaStateKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairline
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaSurfaceContainer
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.UUID

private val ScreenTitleStyle = SynaType.HeadlineSm
private val LabelStyle = SynaType.BodyMd.copy(
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.SemiBold,
)
private val BodyStyle = SynaType.BodyMd
private val MonoMetaStyle = SynaType.LabelCodeMd.copy(
    fontSize = 11.sp,
    lineHeight = 15.sp,
    letterSpacing = 0.2.sp,
)
private val CaptionStyle = SynaType.BodyMd.copy(fontSize = 11.sp, lineHeight = 16.sp)

/**
 * Chat search route `search?q={q}`. Searches every persisted message plus contact
 * names, groups the complete result set by contact, and lets the up/down arrows walk
 * the chat groups without closing the keyboard.
 */
@Composable
fun SearchScreen(
    container: AppContainer,
    initialQuery: String,
    onBack: () -> Unit,
    onOpenChat: (UUID, String?) -> Unit,
) {
    val vm: SearchViewModel = viewModel {
        SearchViewModel(container.identity, container.accountId, container.contacts, container.chat)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var selected by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val hasIdentity = vm.hasIdentity()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    LaunchedEffect(query) {
        vm.setQuery(query)
    }
    LaunchedEffect(state.groups.size) {
        if (selected > state.groups.lastIndex) {
            selected = state.groups.lastIndex.coerceAtLeast(0)
        }
    }
    LaunchedEffect(listState, state.hasMore, state.loadingMore, state.groups.size) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .distinctUntilChanged()
            .collect { lastVisible ->
                if (state.hasMore && !state.loadingMore && lastVisible >= state.groups.size - 3) {
                    vm.loadMore()
                }
            }
    }

    fun move(delta: Int) {
        val last = state.groups.lastIndex
        if (last < 0) return
        if (delta > 0 && selected >= last && state.hasMore) {
            vm.loadMore()
            return
        }
        selected = (selected + delta).coerceIn(0, last)
        scope.launch { listState.animateScrollToItem(selected) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(SynaBg)
            .navigationBarsPadding(),
    ) {
        SearchHeader(onBack = onBack)
        SearchField(
            query = query,
            onQueryChange = {
                query = it
                selected = 0
            },
            current = if (state.totalChats == 0) 0 else selected + 1,
            total = state.totalChats,
            onPrevious = { move(-1) },
            onNext = { move(1) },
            focusRequester = focusRequester,
        )

        when {
            !hasIdentity -> StatePanel(
                kind = SynaStateKind.Offline,
                title = "No local identity",
                body = "Create a local identity first to search local messages.",
            )

            query.isBlank() -> StatePanel(
                kind = SynaStateKind.Empty,
                title = "Search messages",
                body = "Search every message and contact stored on this device.",
            )

            state.loading -> StatePanel(
                kind = SynaStateKind.Empty,
                title = "Searching",
                body = "Reading local messages.",
            )

            state.error != null -> StatePanel(
                kind = SynaStateKind.Offline,
                title = "Search failed",
                body = state.error.orEmpty(),
            )

            state.groups.isEmpty() -> StatePanel(
                kind = SynaStateKind.Empty,
                title = "No results",
                body = "No message or contact matches “$query”.",
            )

            else -> {
                Text(
                    text = "${state.totalChats} chat${if (state.totalChats == 1) "" else "s"} matched",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    style = CaptionStyle,
                    color = SynaLost,
                )
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(
                        items = state.groups,
                        key = { _, group -> "group-${group.friend.friend.friendId}" },
                    ) { index, group ->
                        SearchGroupCard(
                            group = group,
                            selected = index == selected,
                            onOpenChat = onOpenChat,
                        )
                    }
                }
                if (state.hasMore) {
                    Text(
                        text = if (state.loadingMore) "Loading more results…" else "Scroll for more results",
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                        style = CaptionStyle,
                        color = SynaLost,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Header + field
// ---------------------------------------------------------------------------

@Composable
private fun SearchHeader(onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(SynaBg)
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack)
                .semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center,
        ) {
            SynaGlyph(SynaGlyphKind.ArrowBack, size = 20.dp, tint = SynaTextHi)
        }
        Spacer(Modifier.width(4.dp))
        Text(text = "Search", style = ScreenTitleStyle, color = SynaTextHi)
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    current: Int,
    total: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    focusRequester: FocusRequester,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp)
            .height(48.dp)
            .clip(shape)
            .background(SynaSurfaceContainer)
            .border(1.dp, SynaHairline, shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SynaGlyph(SynaGlyphKind.Search, size = 18.dp, tint = SynaTextLo)
        Box(Modifier.weight(1f).padding(start = 8.dp)) {
            if (query.isEmpty()) {
                Text(
                    text = "Search messages and contacts",
                    style = BodyStyle,
                    color = SynaTextLo.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                singleLine = true,
                textStyle = BodyStyle.copy(color = SynaTextHi),
                cursorBrush = SolidColor(SynaGlowBright),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            )
        }
        if (query.isNotEmpty() && total > 0) {
            Text(
                text = "$current / $total",
                style = MonoMetaStyle,
                color = SynaTextLo,
                maxLines = 1,
            )
            SearchArrow(
                up = true,
                enabled = current > 1,
                description = "Previous matched chat",
                onClick = onPrevious,
            )
            SearchArrow(
                up = false,
                enabled = current < total,
                description = "Next matched chat",
                onClick = onNext,
            )
        }
        if (query.isNotEmpty()) {
            Box(
                Modifier
                    .size(32.dp)
                    .clickable { onQueryChange("") }
                    .semantics { contentDescription = "Clear search" },
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.Close, size = 16.dp, tint = SynaTextLo)
            }
        }
    }
}

@Composable
private fun SearchArrow(
    up: Boolean,
    enabled: Boolean,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(
            kind = SynaGlyphKind.ArrowForward,
            size = 16.dp,
            tint = if (enabled) SynaTextHi else SynaTextLo.copy(alpha = 0.35f),
            modifier = Modifier.rotate(if (up) -90f else 90f),
        )
    }
}

// ---------------------------------------------------------------------------
// Results
// ---------------------------------------------------------------------------

@Composable
private fun SearchGroupCard(
    group: SearchGroup,
    selected: Boolean,
    onOpenChat: (UUID, String?) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) SynaSurfaceHighest else SynaSurfaceContainer)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        GroupHeader(
            name = group.friend.friend.displayName,
            count = group.hits.size,
            nameOnly = group.nameOnly,
        )
        group.hits.forEachIndexed { index, hit ->
            ResultRow(hit = hit, onClick = { onOpenChat(hit.friendId, hit.messageId) })
            if (index != group.hits.lastIndex) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairlineSoft))
            }
        }
    }
}

@Composable
private fun GroupHeader(name: String, count: Int, nameOnly: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        InitialsAvatar(
            name = name,
            size = 28.dp,
            background = SynaSurfaceHighest,
            contentColor = SynaTealMuted,
        )
        Text(
            text = name,
            modifier = Modifier.weight(1f),
            style = LabelStyle,
            color = SynaTextHi,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (nameOnly) "contact" else "$count match${if (count == 1) "" else "es"}",
            style = CaptionStyle,
            color = SynaLost,
        )
    }
}

@Composable
private fun ResultRow(hit: SearchHit, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (hit.fromMe) "You" else hit.sender,
                modifier = Modifier.weight(1f),
                style = LabelStyle,
                color = if (hit.fromMe) SynaTealMuted else SynaTextLo,
                maxLines = 1,
            )
            Text(text = hit.timeLabel, style = MonoMetaStyle, color = SynaLost)
            Spacer(Modifier.width(4.dp))
            SynaGlyph(SynaGlyphKind.ChevronRight, size = 14.dp, tint = SynaLost)
        }
        Text(
            text = hit.snippet,
            style = BodyStyle,
            color = SynaTextHi,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ---------------------------------------------------------------------------
// States
// ---------------------------------------------------------------------------

@Composable
private fun StatePanel(kind: SynaStateKind, title: String, body: String) {
    Box(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 24.dp)) {
        SynaState(
            kind = kind,
            title = title,
            body = body,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
