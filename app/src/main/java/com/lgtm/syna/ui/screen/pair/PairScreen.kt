package com.lgtm.syna.ui.screen.pair

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lgtm.syna.AppContainer
import com.lgtm.syna.radio.RadioState
import com.lgtm.syna.ui.components.PairMode
import com.lgtm.syna.ui.components.PairingPanel
import com.lgtm.syna.ui.components.RadioIssueDialog
import com.lgtm.syna.ui.components.RadioRequiredPanel
import com.lgtm.syna.ui.components.RadioStatusIcon
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairline
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaOnGlow
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType


private val BodyStyle = SynaType.BodyMd
private val LabelStyle = SynaType.BodyMd.copy(
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.SemiBold,
)

/**
 * Shared QR-only pairing route: `pair?mode=show|scan` (PLAN-ADDITIONS §4.2).
 *
 * `show` renders a real scannable QR for the unlocked profile; `scan` uses the
 * camera decoder and also accepts a pasted code as a fallback. Nothing is paired
 * or saved here; the repository validates the invite.
 *
 * The Show/Scan switch is a single segmented control pinned to the bottom, so
 * the same thumb that opens the page can flip modes without reaching the top.
 */
@Composable
fun PairScreen(
    container: AppContainer,
    initialMode: String,
    displayName: String,
    onBack: () -> Unit,
    onCreateIdentity: () -> Unit,
) {
    val vm = container.pairing
    var mode by rememberSaveable {
        mutableStateOf(if (initialMode == "scan") PairMode.SCAN else PairMode.SHOW)
    }
    var payload by remember { mutableStateOf<String?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    var showLocalInfo by rememberSaveable { mutableStateOf(false) }
    var showRadioDialog by rememberSaveable { mutableStateOf(false) }
    val radioState by container.radio.state.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(initialPage = mode.ordinal) { 2 }

    LaunchedEffect(radioState) {
        if (radioState is RadioState.Ready) showRadioDialog = false
    }

    LaunchedEffect(mode) {
        val page = if (mode == PairMode.SCAN) 1 else 0
        if (pagerState.currentPage != page) pagerState.animateScrollToPage(page)
    }
    LaunchedEffect(pagerState.currentPage) {
        val next = if (pagerState.currentPage == 1) PairMode.SCAN else PairMode.SHOW
        if (mode != next) mode = next
    }

    LaunchedEffect(Unit) {
        runCatching { vm.myPayload() }
            .onSuccess { payload = it }
            .onFailure { loadFailed = true }
        loaded = true
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(SynaBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.ArrowBack, size = 20.dp, tint = SynaTextHi)
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Pair with a QR code",
                style = SynaType.HeadlineSm,
                color = SynaTextHi,
            )
            Spacer(Modifier.weight(1f))
            RadioStatusIcon(
                state = radioState,
                connected = false,
                onClick = {
                    if (radioState !is RadioState.Ready) showRadioDialog = true
                },
            )
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showLocalInfo = true }
                    .semantics { contentDescription = "About local storage" },
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.Info, size = 20.dp, tint = SynaTextLo)
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            val pageMode = if (page == 1) PairMode.SCAN else PairMode.SHOW
            Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    when {
                        !loaded -> Unit

                        loadFailed -> NoIdentityPanel(onCreateIdentity = onCreateIdentity)

                        radioState !is RadioState.Ready -> RadioRequiredPanel(
                            state = radioState,
                            onAction = { showRadioDialog = true },
                            onDismiss = onBack,
                        )

                        else -> PairingPanel(
                            mode = pageMode,
                            displayName = displayName,
                            payload = payload,
                            onAdd = vm::scan,
                            showFootnote = false,
                            surface = false,
                        )
                    }
                }
            }
        }

        // Thumb-reachable mode switch: bottom of the screen, full width, two segments.
        if (loaded && !loadFailed && radioState is RadioState.Ready) {
            PairModeSwitch(
                mode = mode,
                onSelect = { mode = it },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 8.dp, bottom = 16.dp),
            )
        }
    }

    if (showRadioDialog && radioState !is RadioState.Ready) {
        RadioIssueDialog(
            state = radioState,
            onDismiss = { showRadioDialog = false },
            onRefresh = { container.radio.refresh() },
        )
    }

    if (showLocalInfo) {
        AlertDialog(
            onDismissRequest = { showLocalInfo = false },
            title = { Text("Stored on this device") },
            text = {
                Text(
                    "Pairing codes and contacts stay on this phone. Syna does not " +
                        "upload them to a server. Only a valid friend invite is added; " +
                        "your own invite and a conflicting key are rejected.",
                )
            },
            confirmButton = {
                TextButton(onClick = { showLocalInfo = false }) { Text("Got it") }
            },
            containerColor = SynaSurface,
            titleContentColor = SynaTextHi,
            textContentColor = SynaTextLo,
        )
    }
}

@Composable
private fun PairModeSwitch(
    mode: PairMode,
    onSelect: (PairMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(30.dp)
    Row(
        modifier
            .clip(shape)
            .background(SynaSurfaceHigh.copy(alpha = 0.94f))
            .border(1.dp, SynaHairlineSoft, shape)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PairSegment(
            label = "Show QR",
            kind = SynaGlyphKind.Qr,
            selected = mode == PairMode.SHOW,
            onClick = { onSelect(PairMode.SHOW) },
        )
        PairSegment(
            label = "Scan QR",
            kind = SynaGlyphKind.Scan,
            selected = mode == PairMode.SCAN,
            onClick = { onSelect(PairMode.SCAN) },
        )
    }
}

@Composable
private fun PairSegment(
    label: String,
    kind: SynaGlyphKind,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (selected) SynaSurfaceHighest else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SynaGlyph(
            kind = kind,
            size = 18.dp,
            tint = if (selected) SynaGlowBright else SynaTextLo,
        )
        Text(
            text = label,
            style = LabelStyle,
            color = if (selected) SynaGlowBright else SynaTextLo,
            maxLines = 1,
        )
    }
}

@Composable
private fun NoIdentityPanel(onCreateIdentity: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SynaSurfaceHigh)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Create a local identity first",
            style = SynaType.HeadlineSm,
            color = SynaTextHi,
        )
        Text(
            text = "Pairing needs a local key on this device. Create one to show or validate a QR code.",
            style = BodyStyle,
            color = SynaTextLo,
        )
        Row(
            Modifier
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SynaGlow)
                .clickable(onClick = onCreateIdentity)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = "Create identity", style = LabelStyle, color = SynaOnGlow)
            SynaGlyph(SynaGlyphKind.ArrowForward, size = 16.dp, tint = SynaOnGlow)
        }
    }
}
