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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.PairMode
import com.lgtm.syna.ui.components.PairingPanel
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairline
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaOnGlow
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType

private val BodyStyle = SynaType.BodyMd
private val LabelStyle = SynaType.BodyMd.copy(
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.SemiBold,
)
private val CaptionStyle = SynaType.BodyMd.copy(fontSize = 11.sp, lineHeight = 16.sp)

/**
 * Shared QR-only pairing route: `pair?mode=show|scan` (PLAN-ADDITIONS §4.2).
 *
 * There is no camera and no decoder in this build. `show` displays the honest
 * text payload; `scan` explains the missing camera and validates a pasted code
 * with the local identity parser. Nothing is ever paired or saved here.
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
    val vm: PairViewModel = viewModel { PairViewModel(container.profile, container.contacts) }
    var mode by rememberSaveable {
        mutableStateOf(if (initialMode == "scan") PairMode.SCAN else PairMode.SHOW)
    }
    var payload by remember { mutableStateOf<String?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }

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
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "One QR code is the whole pairing flow. Show yours, or enter a friend's code.",
                style = BodyStyle,
                color = SynaTextLo,
            )

            when {
                !loaded -> Unit

                loadFailed -> NoIdentityPanel(onCreateIdentity = onCreateIdentity)

                mode == PairMode.SCAN -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Camera not available",
                            style = SynaType.HeadlineSm,
                            color = SynaTextHi,
                        )
                        Text(
                            text = "Paste a friend's code instead. Syna adds it only if it is a " +
                                "valid invite from someone else.",
                            style = CaptionStyle,
                            color = SynaTextLo,
                        )
                    }
                    PairingPanel(
                        mode = PairMode.SCAN,
                        displayName = displayName,
                        payload = payload,
                        onAdd = vm::addFriend,
                        showTitle = false,
                        showFootnote = false,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SynaGlyph(SynaGlyphKind.Lock, size = 12.dp, tint = SynaLost)
                        Text(
                            text = "Contacts are stored on this device only.",
                            style = CaptionStyle,
                            color = SynaLost,
                        )
                    }
                }

                else -> PairingPanel(
                    mode = PairMode.SHOW,
                    displayName = displayName,
                    payload = payload,
                    onAdd = vm::addFriend,
                )
            }
        }

        // Thumb-reachable mode switch: bottom of the screen, full width, two segments.
        if (loaded && !loadFailed) {
            PairModeSwitch(
                mode = mode,
                onSelect = { mode = it },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 280.dp)
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 16.dp),
            )
        }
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
            modifier = Modifier.weight(1f),
        )
        PairSegment(
            label = "Scan QR",
            kind = SynaGlyphKind.Scan,
            selected = mode == PairMode.SCAN,
            onClick = { onSelect(PairMode.SCAN) },
            modifier = Modifier.weight(1f),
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
            .background(if (selected) SynaGlow else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SynaGlyph(
            kind = kind,
            size = 18.dp,
            tint = if (selected) SynaOnGlow else SynaTextLo,
        )
        Text(
            text = label,
            style = LabelStyle,
            color = if (selected) SynaOnGlow else SynaTextLo,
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
