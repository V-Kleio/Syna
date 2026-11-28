package com.lgtm.syna.ui.screen.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.PairMode
import com.lgtm.syna.ui.components.PairingPanel
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.screen.pair.PairViewModel
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairline
import com.lgtm.syna.ui.theme.SynaOnGlow
import com.lgtm.syna.ui.theme.SynaSurfaceContainer
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType

/**
 * Onboarding step 1b (PLAN.md §2.2, PLAN-ADDITIONS §4.5).
 *
 * Pairing is QR-only and has exactly two actions: show my payload, or validate a
 * friend's pasted payload. There is no camera, decoder, or beacon pairing here.
 */
@Composable
fun PairDevicesScreen(
    container: AppContainer,
    name: String,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    val vm: PairViewModel = viewModel { PairViewModel(container.identity) }
    val hasIdentity = remember { vm.hasIdentity() }
    val payload = remember(name) { vm.qrPayload(name) }
    var dialogMode by rememberSaveable { mutableStateOf<String?>(null) }

    // Process death / deep link with no identity: send the user back to step 1
    // instead of calling myQrPayload() and crashing.
    LaunchedEffect(Unit) { if (!hasIdentity) onBack() }

    Scaffold(
        containerColor = SynaBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Minimal top utility bar: a back arrow and nothing else.
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    SynaGlyph(SynaGlyphKind.ArrowBack, size = 20.dp, tint = SynaTextHi)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Welcome, $name",
                        style = SynaType.HeadlineLg.copy(letterSpacing = (-0.80f).sp),
                        color = SynaTextHi,
                    )
                    Text(
                        text = "One QR code is the whole pairing flow. Show yours, or " +
                            "enter a friend's code.",
                        style = SynaType.BodyMd,
                        color = SynaTextLo,
                    )
                }

                Spacer(Modifier.height(20.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PairActionRow(
                        title = "Show my QR",
                        subtitle = "Your code, ready to copy",
                        glyph = SynaGlyphKind.Qr,
                        onClick = { dialogMode = "show" },
                    )
                    PairActionRow(
                        title = "Scan a friend's QR",
                        subtitle = "Camera unavailable · paste a code",
                        glyph = SynaGlyphKind.Scan,
                        onClick = { dialogMode = "scan" },
                    )
                }

                Spacer(Modifier.height(20.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Button(
                        onClick = onDone,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SynaGlow,
                            contentColor = SynaOnGlow,
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text(
                            text = "Enter Mesh",
                            style = SynaType.BodyMd.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                        Spacer(Modifier.size(8.dp))
                        SynaGlyph(SynaGlyphKind.ArrowForward, size = 18.dp, tint = SynaOnGlow)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .background(SynaGlowBright, CircleShape),
                        )
                        Text(
                            text = "Local key ready · QR pairing",
                            style = SynaType.BodyMd.copy(fontSize = 12.sp),
                            color = SynaTextLo,
                        )
                    }
                }
            }
        }
    }

    val mode = dialogMode
    if (mode != null && hasIdentity) {
        Dialog(onDismissRequest = { dialogMode = null }) {
            PairingPanel(
                mode = if (mode == "scan") PairMode.SCAN else PairMode.SHOW,
                displayName = name,
                payload = payload,
                onValidate = vm::validate,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun PairActionRow(
    title: String,
    subtitle: String,
    glyph: SynaGlyphKind,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SynaSurfaceContainer)
            .border(1.dp, SynaHairline, shape)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SynaSurfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            SynaGlyph(glyph, size = 22.dp, tint = SynaGlowBright)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = SynaType.BodyMd.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = SynaTextHi,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = SynaType.BodyMd.copy(fontSize = 12.sp, lineHeight = 16.5.sp),
                color = SynaTextLo,
            )
        }
        SynaGlyph(
            SynaGlyphKind.ArrowForward,
            size = 18.dp,
            tint = SynaTextLo.copy(alpha = 0.60f),
        )
    }
}
