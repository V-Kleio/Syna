package com.lgtm.syna.ui.screen.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.QrCard
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaMeshLine
import com.lgtm.syna.ui.theme.SynaOnGlow
import com.lgtm.syna.ui.theme.SynaSurfaceContainer
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import kotlinx.coroutines.launch

private const val PAIRING_PLACEHOLDER = "Pairing radio lands with W2"

/**
 * Onboarding step 1b (PLAN.md §2.2). Show QR is backed by the real identity
 * payload; Scan peer / Pair Beacon stay honest placeholders until W2.
 */
@Composable
fun PairDevicesScreen(
    container: AppContainer,
    name: String,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    val vm: OnboardingViewModel = viewModel { OnboardingViewModel(container.identity) }
    val hasIdentity = remember { vm.hasIdentity() }
    var showQr by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Process death / deep link with no identity: send the user back to step 1
    // instead of calling myIdentity() and crashing.
    LaunchedEffect(Unit) { if (!hasIdentity) onBack() }

    fun pairingUnavailable() {
        scope.launch { snackbarHostState.showSnackbar(PAIRING_PLACEHOLDER) }
    }

    Scaffold(
        containerColor = SynaBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SynaSurfaceHigh)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    SynaGlyph(SynaGlyphKind.ArrowBack, size = 18.dp, tint = SynaTextHi)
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
                        text = "Connect to the mesh to find nearby friends and outdoor nodes. " +
                            "Zero cellular or internet required.",
                        style = SynaType.BodyMd,
                        color = SynaTextLo,
                    )
                }

                Spacer(Modifier.height(16.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        PairingCard(
                            title = "Show QR",
                            subtitle = "Let nearby friends scan your beacon",
                            glyph = SynaGlyphKind.Qr,
                            onClick = { showQr = true },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                        PairingCard(
                            title = "Scan peer",
                            subtitle = "Pair via optical viewfinder or tap",
                            glyph = SynaGlyphKind.Scan,
                            onClick = ::pairingUnavailable,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                    PairingRow(
                        title = "Pair Beacon",
                        subtitle = "Connect to nearby peer or hardware beacon",
                        glyph = SynaGlyphKind.Sensors,
                        onClick = ::pairingUnavailable,
                    )
                }

                Spacer(Modifier.height(16.dp))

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
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.size(6.dp).background(SynaGlowBright, CircleShape))
                        Text(
                            text = "Local radio active & ready",
                            style = SynaType.BodyMd.copy(fontSize = 12.sp),
                            color = SynaTextLo,
                        )
                    }
                }
            }
        }
    }

    if (showQr && hasIdentity) {
        QrDialog(name = name, payload = vm.myQrPayload(name), onDismiss = { showQr = false })
    }
}

@Composable
private fun PairingCard(
    title: String,
    subtitle: String,
    glyph: SynaGlyphKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = modifier
            .shadow(4.dp, shape)
            .clip(shape)
            .background(SynaSurfaceContainer)
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier.size(40.dp).background(SynaMeshLine, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(glyph, size = 24.dp, tint = SynaTealMuted)
            }
            SynaGlyph(
                SynaGlyphKind.ArrowForward,
                size = 18.dp,
                tint = SynaTextLo.copy(alpha = 0.60f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = SynaType.BodyMd.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = SynaTextHi,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = SynaType.BodyMd.copy(fontSize = 12.sp, lineHeight = 16.5.sp),
            color = SynaTextLo,
        )
    }
}

@Composable
private fun PairingRow(
    title: String,
    subtitle: String,
    glyph: SynaGlyphKind,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, shape)
            .clip(shape)
            .background(SynaSurfaceContainer)
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier.size(40.dp).background(SynaMeshLine, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            SynaGlyph(glyph, size = 24.dp, tint = SynaTealMuted)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = SynaType.BodyMd.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = SynaTextHi,
            )
            Spacer(Modifier.height(4.dp))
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

@Composable
private fun QrDialog(name: String, payload: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 340.dp)
                .background(SynaSurfaceHigh, RoundedCornerShape(16.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Your beacon code",
                style = SynaType.HeadlineSm,
                color = SynaTextHi,
            )
            Text(
                text = "Let a nearby friend scan this to pair with $name.",
                style = SynaType.BodyMd.copy(fontSize = 12.sp),
                color = SynaTextLo,
            )
            QrCard(payload = payload, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SynaGlow,
                    contentColor = SynaOnGlow,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Close",
                    style = SynaType.BodyMd.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
