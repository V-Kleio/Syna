package com.lgtm.syna.ui.screen.launch

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import kotlinx.coroutines.delay

/**
 * A short cold-start moment: the S draws itself, the two peer dots settle, and
 * the wordmark rises. Tapping anywhere skips it; it never waits for the session.
 */
@Composable
fun LaunchScreen(
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var started by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }

    val screenAlpha by animateFloatAsState(
        targetValue = if (leaving) 0f else 1f,
        animationSpec = tween(durationMillis = 240),
        label = "synaLaunchFade",
    )

    val drawProgress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
        label = "synaMarkDraw",
    )
    val dotAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 320, delayMillis = 520),
        label = "synaMarkDots",
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 480, delayMillis = 360),
        label = "synaWordmark",
    )
    val textRise by animateDpAsState(
        targetValue = if (started) 0.dp else 10.dp,
        animationSpec = tween(durationMillis = 480, delayMillis = 360),
        label = "synaWordmarkRise",
    )

    LaunchedEffect(Unit) {
        started = true
        delay(1_450)
        leaving = true
        delay(240)
        onDone()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = screenAlpha }
            .background(SynaBg)
            .pointerInput(Unit) { detectTapGestures { onDone() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier.size(136.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(132.dp)
                        .graphicsLayer { alpha = drawProgress * 0.55f }
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    SynaGlow.copy(alpha = 0.20f),
                                    Color.Transparent,
                                ),
                            ),
                            CircleShape,
                        ),
                )
                SynaMark(
                    drawProgress = drawProgress,
                    dotAlpha = dotAlpha,
                    modifier = Modifier.size(96.dp),
                )
            }

            Spacer(Modifier.height(26.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha
                    translationY = textRise.toPx()
                },
            ) {
                Text(
                    text = "Welcome to",
                    style = SynaType.Caption,
                    color = SynaTextLo,
                    letterSpacing = 1.2.sp,
                )
                Text(
                    text = "Syna",
                    style = SynaType.LargeTitle.copy(
                        fontSize = 40.sp,
                        lineHeight = 44.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.8).sp,
                    ),
                    color = SynaTextHi,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Nearby, private.",
                    style = SynaType.Caption,
                    color = SynaTextLo,
                )
            }
        }
    }
}

@Composable
private fun SynaMark(
    drawProgress: Float,
    dotAlpha: Float,
    modifier: Modifier = Modifier,
) {
    val path = remember {
        Path().apply {
            moveTo(49f, 15f)
            cubicTo(29f, 15f, 21f, 26f, 32f, 32f)
            cubicTo(43f, 38f, 35f, 49f, 15f, 49f)
        }
    }
    val measure = remember { PathMeasure() }

    Canvas(modifier) {
        val s = size.minDimension / 64f
        scale(s, s, pivot = Offset.Zero) {
            measure.setPath(path, false)
            val visible = Path()
            measure.getSegment(0f, measure.length * drawProgress, visible, true)
            drawPath(
                path = visible,
                color = SynaGlow,
                style = Stroke(width = 4.8f, cap = StrokeCap.Round),
            )
            if (dotAlpha > 0.01f) {
                drawCircle(
                    color = SynaTextHi,
                    radius = 4.6f,
                    center = Offset(49f, 15f),
                    alpha = dotAlpha,
                )
                drawCircle(
                    color = SynaTextHi,
                    radius = 4.6f,
                    center = Offset(15f, 49f),
                    alpha = dotAlpha,
                )
            }
        }
    }
}
