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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.lgtm.core.model.PeerId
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
 * Chat search route `search?q={q}` (PLAN-ADDITIONS §7).
 *
 * It searches the local transcript across every friend and opens the matching
 * chat. No remote index, no identity requirement beyond the honest empty state.
 */
@Composable
fun SearchScreen(
    container: AppContainer,
    initialQuery: String,
    onBack: () -> Unit,
    onOpenChat: (PeerId) -> Unit,
) {
    val vm: SearchViewModel = viewModel {
        SearchViewModel(container.identity, container.accountId, container.contacts, container.network)
    }
    val transcript by vm.transcript.collectAsStateWithLifecycle()
    val friends by vm.friends.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf(initialQuery) }

    val hasIdentity = vm.hasIdentity()
    val groups = remember(query, transcript, friends) { vm.search(query, transcript) }
    val hitCount = groups.sumOf { it.hits.size }

    Column(
        Modifier
            .fillMaxSize()
            .background(SynaBg)
            .navigationBarsPadding(),
    ) {
        SearchHeader(onBack = onBack)
        SearchField(query = query, onQueryChange = { query = it.take(80) })

        when {
            !hasIdentity -> StatePanel(
                kind = SynaStateKind.Offline,
                title = "No local identity",
                body = "Create a local identity first to search the mesh transcript.",
            )

            query.isBlank() -> StatePanel(
                kind = SynaStateKind.Empty,
                title = "Search messages",
                body = "Search every transcript and contact stored on this device.",
            )

            groups.isEmpty() -> StatePanel(
                kind = SynaStateKind.Empty,
                title = "No results",
                body = "No transcript or contact matches “$query”.",
            )

            else -> {
                Text(
                    text = "$hitCount result${if (hitCount == 1) "" else "s"} · grouped by contact",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    style = CaptionStyle,
                    color = SynaLost,
                )
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    groups.forEach { group ->
                        item(key = "group-${group.friend.activePeerId.value}") {
                            GroupHeader(
                                name = group.friend.friend.displayName,
                                count = group.hits.size,
                            )
                        }
                        itemsIndexed(
                            items = group.hits,
                            key = { index, hit ->
                                "${group.friend.activePeerId.value}-$index-${hit.timeLabel}-${hit.snippet.hashCode()}"
                            },
                        ) { _, hit ->
                            ResultRow(hit = hit, onClick = { onOpenChat(group.friend.activePeerId) })
                        }
                    }
                }
                Text(
                    text = "Local transcript only · nothing is sent to search",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    style = CaptionStyle,
                    color = SynaLost,
                )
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
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    val shape = RoundedCornerShape(8.dp)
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
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = BodyStyle.copy(color = SynaTextHi),
                cursorBrush = SolidColor(SynaGlowBright),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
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

// ---------------------------------------------------------------------------
// Results
// ---------------------------------------------------------------------------

@Composable
private fun GroupHeader(name: String, count: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 4.dp),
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
            text = "$count match${if (count == 1) "" else "es"}",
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
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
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
        Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairlineSoft))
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
