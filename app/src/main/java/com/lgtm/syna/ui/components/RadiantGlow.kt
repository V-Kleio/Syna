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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Radiant ring for track mode: a soft glow that clings to the rim at the peer's
 * bearing and fades around the rest of the circle.
 *
 * This is one smooth lobe, not a waveform:
 *  - the rim bulges outward where the peer is, with an asymmetric falloff
 *    (a shorter leading edge, a longer trailing tail) so it feels organic;
 *  - proximity increases the bulge and the brightness;
 *  - freshness lets a stale fix settle into a flat, dim rim;
 *  - a very slow wobble keeps it alive without reading as an audio wave.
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
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "radiantPhase",
    )
    val breathe by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "radiantBreathe",
    )

    val proximity = if (distanceMeters != null && maxDistanceMeters > 0f) {
        (1f - (distanceMeters / maxDistanceMeters)).coerceIn(0f, 1f)
    } else {
        0f
    }

    Canvas(modifier) {
        val center = this.center
        val radius = size.minDimension / 2f * 0.86f

        drawCircle(
            color = SynaHairlineSoft,
            radius = radius,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )
        drawCircle(
            color = SynaHairlineSoft.copy(alpha = 0.18f),
            radius = radius * 0.62f,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )

        if (!hasFix) return@Canvas
        val safeFreshness = freshness.coerceIn(0f, 1f)
        if (safeFreshness <= 0.01f) return@Canvas

        val bearingRad = Math.toRadians((bearingRelativeDeg - 90f).toDouble()).toFloat()
        val peak = radius * (0.055f + 0.115f * proximity) * safeFreshness * breathe

        // Three soft fills: halo, body, core. The bulge is the shape; the layers
        // are only there to soften its edge into a glow.
        drawLobe(
            center = center,
            radius = radius,
            bearingRad = bearingRad,
            peak = peak * 1.7f,
            phase = phase,
            color = stateColor.copy(alpha = 0.05f),
        )
        drawLobe(
            center = center,
            radius = radius,
            bearingRad = bearingRad,
            peak = peak * 1.25f,
            phase = phase,
            color = stateColor.copy(alpha = 0.10f),
        )
        drawLobe(
            center = center,
            radius = radius,
            bearingRad = bearingRad,
            peak = peak,
            phase = phase,
            color = stateColor.copy(alpha = (0.20f + 0.10f * proximity).coerceIn(0f, 1f)),
        )

        // A short bright crest at the peak, not a full outline.
        drawCrest(
            center = center,
            radius = radius,
            bearingRad = bearingRad,
            peak = peak,
            phase = phase,
            color = stateColor.copy(alpha = (0.55f + 0.35f * proximity) * safeFreshness),
        )

        // Bloom behind the crest so the light has somewhere to sit.
        val rim = Offset(
            x = center.x + cos(bearingRad) * radius,
            y = center.y + sin(bearingRad) * radius,
        )
        val bloomRadius = radius * (0.20f + 0.08f * proximity)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    stateColor.copy(alpha = (0.26f * safeFreshness * breathe).coerceIn(0f, 1f)),
                    Color.Transparent,
                ),
                center = rim,
                radius = bloomRadius,
            ),
            radius = bloomRadius,
            center = rim,
        )
    }
}

/**
 * A closed band around the rim whose outer edge rises to [peak] at the bearing.
 * The falloff is asymmetric: tighter ahead of the peer, longer behind it.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLobe(
    center: Offset,
    radius: Float,
    bearingRad: Float,
    peak: Float,
    phase: Float,
    color: Color,
) {
    val samples = 96
    val outer = ArrayList<Offset>(samples)
    val inner = ArrayList<Offset>(samples)

    for (i in 0 until samples) {
        val angle = (i.toFloat() / samples) * (2f * PI.toFloat())
        val delta = shortestAngle(angle, bearingRad)
        val sigma = if (delta < 0f) 0.62f else 0.92f
        val envelope = exp(-(delta * delta) / (2f * sigma * sigma))
        // A slow, low-amplitude wobble; deliberately not a harmonic stack.
        val wobble = 1f + 0.05f * sin(3f * angle + phase)
        val lift = peak * envelope * wobble
        outer += Offset(
            x = center.x + cos(angle) * (radius + lift),
            y = center.y + sin(angle) * (radius + lift),
        )
        inner += Offset(
            x = center.x + cos(angle) * (radius - lift * 0.42f),
            y = center.y + sin(angle) * (radius - lift * 0.42f),
        )
    }

    val path = Path()
    path.moveTo(outer.first().x, outer.first().y)
    for (i in 1 until outer.size) path.lineTo(outer[i].x, outer[i].y)
    for (i in inner.indices.reversed()) path.lineTo(inner[i].x, inner[i].y)
    path.close()

    drawPath(path = path, color = color)
}

/** Bright segment along the outer edge around the bearing. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCrest(
    center: Offset,
    radius: Float,
    bearingRad: Float,
    peak: Float,
    phase: Float,
    color: Color,
) {
    val steps = 24
    val halfSpan = 0.55f
    val path = Path()
    for (i in 0..steps) {
        val angle = bearingRad - halfSpan + (2f * halfSpan) * (i.toFloat() / steps)
        val delta = shortestAngle(angle, bearingRad)
        val sigma = if (delta < 0f) 0.62f else 0.92f
        val envelope = exp(-(delta * delta) / (2f * sigma * sigma))
        val wobble = 1f + 0.05f * sin(3f * angle + phase)
        val r = radius + peak * envelope * wobble
        val x = center.x + cos(angle) * r
        val y = center.y + sin(angle) * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
    )
}

/** Shortest signed distance from [angle] to [target], in radians. */
private fun shortestAngle(angle: Float, target: Float): Float {
    var d = angle - target
    val twoPi = 2f * PI.toFloat()
    while (d > PI.toFloat()) d -= twoPi
    while (d < -PI.toFloat()) d += twoPi
    return d
}
