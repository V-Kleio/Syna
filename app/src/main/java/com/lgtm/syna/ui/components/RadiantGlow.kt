package com.lgtm.syna.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import kotlin.math.cos
import kotlin.math.sin

/**
 * Radiant ring for track mode: the tracked peer is a glow that clings to the rim
 * of the circle at their bearing, breathing with the fix instead of a radar sweep.
 *
 *  - angle     -> bearing relative to where the phone is facing (0° = ahead)
 *  - intensity / spread -> proximity (closer = brighter and tighter)
 *  - breathing -> freshness (a stale fix settles to a flat, dim glow)
 *
 * Exact distance and bearing stay in the readouts below; this is the ambient
 * "where are they" cue, not a numeric instrument.
 */
@Composable
fun RadiantGlow(
    bearingRelativeDeg: Float,
    distanceMeters: Float?,
    maxDistanceMeters: Float,
    stateColor: Color,
    hasFix: Boolean,
    freshness: Float,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "radiantGlow")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "radiantPulse",
    )

    val proximity = if (distanceMeters != null && maxDistanceMeters > 0f) {
        (1f - (distanceMeters / maxDistanceMeters)).coerceIn(0f, 1f)
    } else {
        0f
    }

    Canvas(modifier) {
        val center = this.center
        val radius = size.minDimension / 2f * 0.86f

        // Static frame: outer rim plus two faint inner guides.
        drawCircle(
            color = SynaHairlineSoft,
            radius = radius,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )
        drawCircle(
            color = SynaHairlineSoft.copy(alpha = 0.35f),
            radius = radius * 0.66f,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )
        drawCircle(
            color = SynaHairlineSoft.copy(alpha = 0.18f),
            radius = radius * 0.33f,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )

        if (!hasFix) return@Canvas

        val safeFreshness = freshness.coerceIn(0f, 1f)
        // Fresh fixes breathe; stale ones settle to a flat, dim glow.
        val breathe = if (safeFreshness > 0.4f) 0.75f + 0.25f * pulse else 1f
        val baseAlpha = (0.22f + 0.55f * proximity) * safeFreshness * breathe
        val spread = 28f + 34f * (1f - proximity)
        val canvasAngle = bearingRelativeDeg - 90f

        // Soft band: stacked translucent arcs fake a glow without a real blur.
        for (i in 0 until 4) {
            val layerSpread = spread + i * 9f
            val layerAlpha = (baseAlpha / (i + 1)).coerceIn(0f, 1f)
            drawArc(
                color = stateColor.copy(alpha = layerAlpha),
                startAngle = canvasAngle - layerSpread / 2f,
                sweepAngle = layerSpread,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(
                    width = radius * 0.09f + i * 4.dp.toPx(),
                    cap = StrokeCap.Round,
                ),
            )
        }

        // Bloom on the rim where the peer sits.
        val angleRad = Math.toRadians(canvasAngle.toDouble())
        val rim = Offset(
            x = center.x + cos(angleRad).toFloat() * radius,
            y = center.y + sin(angleRad).toFloat() * radius,
        )
        val bloomRadius = radius * (0.28f + 0.12f * proximity)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    stateColor.copy(alpha = (0.55f * safeFreshness * breathe).coerceIn(0f, 1f)),
                    Color.Transparent,
                ),
                center = rim,
                radius = bloomRadius,
            ),
            radius = bloomRadius,
            center = rim,
        )

        // Precise outward chevron so the exact direction is still legible.
        drawDirectionChevron(rim = rim, angleRad = angleRad, color = stateColor, radius = radius)
    }
}

private fun DrawScope.drawDirectionChevron(
    rim: Offset,
    angleRad: Double,
    color: Color,
    radius: Float,
) {
    val dir = Offset(cos(angleRad).toFloat(), sin(angleRad).toFloat())
    val perp = Offset(-dir.y, dir.x)
    val tip = rim + dir * (radius * 0.11f)
    val base = rim - dir * (radius * 0.01f)
    val halfWidth = radius * 0.045f
    val left = base + perp * halfWidth
    val right = base - perp * halfWidth
    val path = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(left.x, left.y)
        lineTo(right.x, right.y)
        close()
    }
    drawPath(path = path, color = color)
}
