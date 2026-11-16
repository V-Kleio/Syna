package com.lgtm.syna.ui.screen.onboarding

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaBlueContainer
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaLine
import com.lgtm.syna.ui.theme.SynaOnBlue
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurfaceContainer
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private val Callsigns = listOf(
    "Elena Vance",
    "Apex Rover",
    "Nomad-7",
    "Sierra Echo",
    "Ghost Fox",
    "Kestrel-4",
)

private enum class CreateState { Idle, Deriving, Ready }

/**
 * Onboarding step 1 (PLAN.md §2.1). Identity creation is real; the QR hand-off
 * lives on the Pair Devices step instead of inline here.
 */
@Composable
fun OnboardingScreen(
    container: AppContainer,
    onReturning: () -> Unit,
    onContinue: (String) -> Unit,
) {
    val vm: OnboardingViewModel = viewModel { OnboardingViewModel(container.identity) }
    val returning = remember { vm.hasIdentity() }
    var name by rememberSaveable { mutableStateOf("") }
    var state by rememberSaveable { mutableStateOf(CreateState.Idle) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { if (returning) onReturning() }

    fun createIdentity() {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || state != CreateState.Idle) return
        state = CreateState.Deriving
        scope.launch {
            val created = runCatching { vm.createIdentity(trimmed) }.isSuccess
            delay(800)
            if (!created) {
                state = CreateState.Idle
                return@launch
            }
            state = CreateState.Ready
            delay(500)
            onContinue(trimmed)
            // The Onboarding entry stays on the back stack; reset so returning
            // from Pair shows an editable, actionable form again.
            state = CreateState.Idle
        }
    }

    fun randomize() {
        val available = Callsigns.filter { it != name }
        name = available[Random.nextInt(available.size)]
    }

    Box(Modifier.fillMaxSize().background(SynaBg).imePadding()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val scrollable = maxHeight < 640.dp
            val outer = if (scrollable) {
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            } else {
                Modifier.fillMaxSize()
            }
            Column(
                modifier = outer.padding(horizontal = 24.dp, vertical = 24.dp),
                verticalArrangement = if (scrollable) Arrangement.Top else Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 384.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BeaconMark()
                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = "Syna",
                        style = SynaType.HeadlineLg.copy(letterSpacing = (-0.80f).sp),
                        color = SynaTextHi,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Stay close. Even offline.",
                        style = SynaType.HeadlineSm.copy(fontWeight = FontWeight.Medium),
                        color = SynaTealMuted,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Encrypted peer-to-peer mesh. No cell towers, no servers, zero internet required.",
                        style = SynaType.BodyMd,
                        color = SynaTextLo,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 320.dp).padding(horizontal = 4.dp),
                    )
                    Spacer(Modifier.height(24.dp))

                    NameCard(
                        name = name,
                        onNameChange = { name = it.take(24) },
                        onRandomize = ::randomize,
                        state = state,
                        onCreate = ::createIdentity,
                    )
                }
            }
        }
    }
}

@Composable
private fun BeaconMark() {
    Box(
        modifier = Modifier
            .size(112.dp)
            .shadow(16.dp, CircleShape)
            .clip(CircleShape)
            .background(SynaSurfaceHigh)
            .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape)
            .padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(SynaSurfaceHighest)
                .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            BeaconGlyph(Modifier.size(48.dp))
        }
    }
}

/** The exact 48-unit Stitch beacon: filled centre, two 2.5 strokes, two 2.0 arcs at 60 %. */
@Composable
private fun BeaconGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension / 48f
        val centre = Offset(24f * s, 24f * s)
        drawCircle(SynaGlowBright, radius = 6f * s, center = centre)

        fun arc(radius: Float, startAngle: Float, alpha: Float, width: Float) {
            drawArc(
                color = SynaGlowBright.copy(alpha = alpha),
                startAngle = startAngle,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(centre.x - radius * s, centre.y - radius * s),
                size = Size(radius * 2f * s, radius * 2f * s),
                style = Stroke(width = width * s, cap = StrokeCap.Round),
            )
        }

        arc(radius = 12f, startAngle = 135f, alpha = 1f, width = 2.5f)
        arc(radius = 12f, startAngle = -45f, alpha = 1f, width = 2.5f)
        arc(radius = 19.5f, startAngle = 135f, alpha = 0.6f, width = 2f)
        arc(radius = 19.5f, startAngle = -45f, alpha = 0.6f, width = 2f)
    }
}

@Composable
private fun NameCard(
    name: String,
    onNameChange: (String) -> Unit,
    onRandomize: () -> Unit,
    state: CreateState,
    onCreate: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(12.dp, shape)
            .background(SynaSurfaceContainer, shape)
            .border(1.dp, SynaLine.copy(alpha = 0.40f), shape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SynaGlyph(SynaGlyphKind.Badge, size = 16.dp, tint = SynaGlowBright)
                Text(
                    text = "NAME / CALLSIGN",
                    style = SynaType.LabelCodeMd.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.60f.sp,
                    ),
                    color = SynaTextLo,
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onRandomize)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SynaGlyph(SynaGlyphKind.Shuffle, size = 16.dp, tint = SynaGlowBright)
                Text(
                    text = "Randomize",
                    style = SynaType.BodyMd.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    color = SynaGlowBright,
                )
            }
        }

        CallsignField(name = name, onNameChange = onNameChange)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SynaGlyph(
                SynaGlyphKind.Lock,
                size = 12.dp,
                tint = SynaTextLo.copy(alpha = 0.70f),
            )
            Text(
                text = "Transmitted only locally via offline radio beacon",
                style = SynaType.BodyMd.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = SynaTextLo.copy(alpha = 0.70f),
            )
        }

        CreateButton(state = state, enabled = name.isNotBlank(), onCreate = onCreate)
    }
}

@Composable
private fun CallsignField(name: String, onNameChange: (String) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(8.dp)

    BasicTextField(
        value = name,
        onValueChange = onNameChange,
        singleLine = true,
        textStyle = SynaType.BodyMd.copy(fontWeight = FontWeight.Medium, color = SynaTextHi),
        cursorBrush = SolidColor(SynaGlowBright),
        interactionSource = interaction,
        modifier = Modifier.fillMaxWidth().height(44.dp),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SynaSurfaceHighest.copy(alpha = 0.60f), shape)
                    .border(1.dp, if (focused) SynaGlowBright else SynaLine, shape)
                    .padding(start = 14.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (name.isEmpty()) {
                        Text(
                            text = "e.g. Elena Vance or Raven-1",
                            style = SynaType.BodyMd.copy(fontWeight = FontWeight.Medium),
                            color = SynaTextLo.copy(alpha = 0.50f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                SynaGlyph(
                    SynaGlyphKind.Fingerprint,
                    size = 18.dp,
                    tint = SynaGlowBright.copy(alpha = 0.80f),
                )
            }
        },
    )
}

@Composable
private fun CreateButton(state: CreateState, enabled: Boolean, onCreate: () -> Unit) {
    val ready = state == CreateState.Ready
    Button(
        onClick = onCreate,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (ready) SynaBlueContainer else SynaGlowBright,
            contentColor = if (ready) SynaOnBlue else SynaOnBrightTeal,
            disabledContainerColor = SynaGlowBright.copy(alpha = 0.35f),
            disabledContentColor = SynaOnBrightTeal.copy(alpha = 0.60f),
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 4.dp),
    ) {
        when (state) {
            CreateState.Idle -> {
                SynaGlyph(SynaGlyphKind.Key, size = 18.dp, tint = SynaOnBrightTeal)
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "Create Identity & Join Mesh",
                    style = SynaType.BodyMd.copy(fontWeight = FontWeight.SemiBold),
                )
            }

            CreateState.Deriving -> {
                SynaGlyph(
                    SynaGlyphKind.Sync,
                    size = 18.dp,
                    tint = SynaOnBrightTeal,
                    modifier = Modifier.rotate(deriveAngle()),
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "Deriving Keys...",
                    style = SynaType.BodyMd.copy(fontWeight = FontWeight.SemiBold),
                )
            }

            CreateState.Ready -> {
                SynaGlyph(SynaGlyphKind.CheckCircle, size = 18.dp, tint = SynaOnBlue)
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "Mesh Key Ready",
                    style = SynaType.BodyMd.copy(fontWeight = FontWeight.SemiBold),
                )
            }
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
