package com.lgtm.syna.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceHighest

/**
 * The Syna beacon mark extracted from Onboarding so Login can reuse it
 * (PLAN-ADDITIONS Phase 3). At the default 112 dp it is pixel-identical to the
 * original onboarding mark; the glyph and inset scale with [size].
 */
@Composable
fun SynaBeaconMark(
    size: Dp = 112.dp,
    modifier: Modifier = Modifier,
) {
    val scale = size.value / 112f
    val inset = (6f * scale).dp
    val glyphSize = (48f * scale).dp

    Box(
        modifier = modifier
            .size(size)
            .shadow(16.dp, CircleShape)
            .clip(CircleShape)
            .background(SynaSurfaceHigh)
            .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape)
            .padding(inset),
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
            BeaconGlyph(Modifier.size(glyphSize))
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
