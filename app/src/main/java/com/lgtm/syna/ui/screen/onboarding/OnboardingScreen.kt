package com.lgtm.syna.ui.screen.onboarding

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.SynaBeaconMark
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.SynaCallsigns
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class CreateState { Idle, Deriving }

/**
 * Onboarding step 1 (PLAN.md §2.1). Identity creation is real; the QR hand-off
 * lives on the Pair Devices step instead of inline here.
 *
 * Deliberately minimal: a beacon, the name, one field, one button. The page
 * reveals itself on a short stagger so arriving feels deliberate rather than static.
 */
@Composable
fun OnboardingScreen(
    container: AppContainer,
    onReturning: () -> Unit,
    onContinue: (String) -> Unit,
) {
    val vm: OnboardingViewModel = viewModel { OnboardingViewModel(container.identity, container.accountId) }
    val returning = remember { vm.hasIdentity() }
    var name by rememberSaveable { mutableStateOf("") }
    var state by rememberSaveable { mutableStateOf(CreateState.Idle) }
    var visible by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (returning) onReturning()
        visible = true
    }

    fun createIdentity() {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || state != CreateState.Idle) return
        state = CreateState.Deriving
        scope.launch {
            val created = runCatching { vm.createIdentity(trimmed) }.isSuccess
            delay(800)
            state = CreateState.Idle
            if (created) onContinue(trimmed)
        }
    }

    fun randomize() {
        name = SynaCallsigns.random(excluding = name)
    }

    Box(Modifier.fillMaxSize().background(SynaBg).imePadding()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 384.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Reveal(visible, delayMillis = 0) {
                    Box(contentAlignment = Alignment.Center) {
                        BeaconGlow()
                        SynaBeaconMark()
                    }
                }
                Spacer(Modifier.height(20.dp))
                Reveal(visible, delayMillis = 90) {
                    Text(
                        text = "Syna",
                        style = SynaType.Title.copy(fontSize = 28.sp, lineHeight = 34.sp),
                        color = SynaTextHi,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Reveal(visible, delayMillis = 150) {
                    Text(
                        text = "Stay close. Even offline.",
                        style = SynaType.Title.copy(fontWeight = FontWeight.Medium),
                        color = SynaTealMuted,
                    )
                }
                Spacer(Modifier.height(32.dp))
                Reveal(visible, delayMillis = 220, modifier = Modifier.fillMaxWidth()) {
                    CallsignField(
                        name = name,
                        onNameChange = { name = it.take(24) },
                        onRandomize = ::randomize,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Reveal(visible, delayMillis = 290, modifier = Modifier.fillMaxWidth()) {
                    CreateButton(
                        state = state,
                        enabled = name.isNotBlank(),
                        onCreate = ::createIdentity,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Entrance animation
// ---------------------------------------------------------------------------

@Composable
private fun Reveal(
    visible: Boolean,
    delayMillis: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 420, delayMillis = delayMillis),
        label = "revealAlpha",
    )
    val offset by animateFloatAsState(
        targetValue = if (visible) 0f else 18f,
        animationSpec = tween(durationMillis = 420, delayMillis = delayMillis),
        label = "revealOffset",
    )
    Box(
        modifier.graphicsLayer {
            this.alpha = alpha
            translationY = offset
        },
    ) {
        content()
    }
}

/** Slow, soft teal halo behind the beacon — the only motion on an otherwise still page. */
@Composable
private fun BeaconGlow() {
    val transition = rememberInfiniteTransition(label = "beacon")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "beaconPulse",
    )
    Box(
        Modifier
            .size(150.dp)
            .background(
                Brush.radialGradient(
                    listOf(SynaGlowBright.copy(alpha = 0.10f + 0.16f * pulse), Color.Transparent),
                ),
                CircleShape,
            ),
    )
}

// ---------------------------------------------------------------------------
// Callsign field + CTA
// ---------------------------------------------------------------------------

@Composable
private fun CallsignField(
    name: String,
    onNameChange: (String) -> Unit,
    onRandomize: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(8.dp)

    BasicTextField(
        value = name,
        onValueChange = onNameChange,
        singleLine = true,
        textStyle = SynaType.Body.copy(fontWeight = FontWeight.Medium, color = SynaTextHi),
        cursorBrush = SolidColor(SynaGlowBright),
        interactionSource = interaction,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SynaSurfaceHighest.copy(alpha = 0.60f), shape)
                    .border(1.dp, if (focused) SynaGlowBright else SynaHairlineSoft, shape)
                    .padding(start = 14.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (name.isEmpty()) {
                        Text(
                            text = "Your callsign",
                            style = SynaType.Body.copy(fontWeight = FontWeight.Medium),
                            color = SynaTextLo.copy(alpha = 0.50f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onRandomize)
                        .semantics { contentDescription = "Randomize callsign" },
                    contentAlignment = Alignment.Center,
                ) {
                    SynaGlyph(SynaGlyphKind.Shuffle, size = 18.dp, tint = SynaGlowBright)
                }
            }
        },
    )
}

@Composable
private fun CreateButton(state: CreateState, enabled: Boolean, onCreate: () -> Unit) {
    Button(
        onClick = onCreate,
        enabled = enabled && state == CreateState.Idle,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SynaGlowBright,
            contentColor = SynaOnBrightTeal,
            disabledContainerColor = SynaGlowBright.copy(alpha = 0.35f),
            disabledContentColor = SynaOnBrightTeal.copy(alpha = 0.60f),
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        if (state == CreateState.Deriving) {
            SynaGlyph(
                SynaGlyphKind.Sync,
                size = 18.dp,
                tint = SynaOnBrightTeal,
                modifier = Modifier.rotate(deriveAngle()),
            )
            Spacer(Modifier.size(8.dp))
            Text(text = "Creating identity…", style = SynaType.Label)
        } else {
            Text(text = "Create identity", style = SynaType.Label)
            Spacer(Modifier.size(8.dp))
            SynaGlyph(SynaGlyphKind.ArrowForward, size = 18.dp, tint = SynaOnBrightTeal)
        }
    }
}

@Composable
private fun deriveAngle(): Float {
    val transition = rememberInfiniteTransition(label = "derive")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
        ),
        label = "angle",
    )
    return angle
}
