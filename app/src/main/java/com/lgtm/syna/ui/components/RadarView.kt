package com.lgtm.syna.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lgtm.core.model.PeerId
import com.lgtm.syna.ui.theme.SynaBgDeep
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaMeshLine
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceLow
import com.lgtm.syna.ui.theme.SynaTealSend
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format
import kotlin.math.cos
import kotlin.math.sin

/** One friend plotted on the radar: an absolute bearing, state colour, and optional telemetry. */
data class RadarBlip(
    val bearingDeg: Float,
    val color: Color,
    val name: String? = null,
    val distanceMeters: Double? = null,
    val peerId: PeerId? = null,
    val selected: Boolean = false,
)

/**
 * North-up spatial compass used by the Map track mode.
 *
 * Minimal track face (PLAN-ADDITIONS §5.2 / §6.5): three quiet rings, one blip,
 * one 60° display sweep and a north-up rose. North is always up; [headingDeg]
 * only moves the device tick. [showSweep] is decoration, not a claim of ranging
 * hardware, and [showTerrain] is retained for call-site compatibility while the
 * decorative contour noise stays off the track surface.
 */
@Composable
fun RadarView(
    friends: List<RadarBlip>,
    headingDeg: Float,
    modifier: Modifier = Modifier,
    showTerrain: Boolean = false,
    rings: List<Float> = listOf(0.88f, 0.64f, 0.40f),
    maxDistanceMeters: Double? = null,
    onBlipClick: ((RadarBlip) -> Unit)? = null,
    showSweep: Boolean = false,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val diameter = minOf(maxWidth, maxHeight)
        if (diameter.value <= 0f) return@BoxWithConstraints

        // One 5 s linear sweep and one soft selected-blip pulse. Both are display
        // animation, not a claim of ranging hardware.
        val motion = rememberInfiniteTransition(label = "radarMotion")
        val sweepAngle by motion.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "radarSweep",
        )
        val pulse by motion.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "blipPulse",
        )

        Box(Modifier.size(diameter).clipToBounds()) {
            Canvas(Modifier.fillMaxSize()) {
                drawRadarFace(
                    friends = friends,
                    headingDeg = headingDeg,
                    rings = rings,
                    maxDistanceMeters = maxDistanceMeters,
                    showSweep = showSweep,
                    sweepAngle = sweepAngle,
                    pulse = pulse,
                )
            }

            // Cardinal labels sit just inside the rim. N is teal, the rest neutral.
            Text(
                text = "N",
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp),
                style = SynaType.MonoMeta,
                color = SynaGlowBright,
            )
            Text(
                text = "E",
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp),
                style = SynaType.Caption,
                color = SynaLost,
            )
            Text(
                text = "S",
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
                style = SynaType.Caption,
                color = SynaLost,
            )
            Text(
                text = "W",
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp),
                style = SynaType.Caption,
                color = SynaLost,
            )

            val labelWidth = 118.dp
            friends.forEach { blip ->
                val radiusFraction = blipRadiusFraction(blip, maxDistanceMeters)
                val angle = Math.toRadians(blip.bearingDeg.toDouble())
                val xFraction = 0.5f + sin(angle).toFloat() * radiusFraction * 0.5f
                val yFraction = 0.5f - cos(angle).toFloat() * radiusFraction * 0.5f
                val avatarSize = if (blip.selected) 32.dp else 24.dp

                Column(
                    modifier = Modifier
                        .offset(
                            x = diameter * xFraction - labelWidth / 2f,
                            y = diameter * yFraction - avatarSize / 2f,
                        )
                        .width(labelWidth)
                        .then(
                            if (onBlipClick != null) {
                                Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { onBlipClick(blip) }
                                    .semantics {
                                        contentDescription = "Track ${blip.name ?: "peer"}"
                                    }
                            } else {
                                Modifier
                            },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        if (blip.selected) {
                            Box(
                                Modifier
                                    .align(Alignment.Center)
                                    .size(avatarSize + 10.dp + 8.dp * pulse)
                                    .border(
                                        width = 1.dp,
                                        color = blip.color.copy(alpha = 0.40f * (1f - pulse)),
                                        shape = CircleShape,
                                    ),
                            )
                        }
                        InitialsAvatar(
                            name = blip.name ?: "?",
                            size = avatarSize,
                            shape = CircleShape,
                            background = if (blip.selected) SynaSurfaceHigh else SynaSurfaceLow,
                            contentColor = SynaTextHi,
                            ring = if (blip.selected) SynaGlowBright else blip.color.copy(alpha = 0.6f),
                            ringWidth = 1.dp,
                        )
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .size(6.dp)
                                .background(blip.color, CircleShape),
                        )
                    }
                    if (blip.name != null) {
                        Row(
                            modifier = Modifier.padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = blip.name,
                                style = SynaType.Caption.copy(fontWeight = FontWeight.SemiBold),
                                color = SynaTextHi,
                                maxLines = 1,
                            )
                            Text(
                                text = "  " + (blip.distanceMeters?.let { Format.distance(it) } ?: "—"),
                                style = SynaType.MonoMeta,
                                color = if (blip.selected) SynaGlowBright else SynaTextLo,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Canvas face
// ---------------------------------------------------------------------------

private fun blipRadiusFraction(blip: RadarBlip, maxDistanceMeters: Double?): Float {
    val distance = blip.distanceMeters ?: return 0.55f
    val max = maxDistanceMeters ?: return 0.55f
    if (max <= 0.0) return 0.55f
    return (distance / max).toFloat().coerceIn(0.20f, 0.86f)
}

private fun blipCentre(
    blip: RadarBlip,
    centre: Offset,
    radius: Float,
    maxDistanceMeters: Double?,
): Offset {
    val fraction = blipRadiusFraction(blip, maxDistanceMeters)
    val angle = Math.toRadians(blip.bearingDeg.toDouble())
    return Offset(
        centre.x + sin(angle).toFloat() * radius * fraction,
        centre.y - cos(angle).toFloat() * radius * fraction,
    )
}

private fun DrawScope.drawRadarFace(
    friends: List<RadarBlip>,
    headingDeg: Float,
    rings: List<Float>,
    maxDistanceMeters: Double?,
    showSweep: Boolean,
    sweepAngle: Float,
    pulse: Float,
) {
    val radius = size.minDimension / 2f
    val centre = Offset(size.width / 2f, size.height / 2f)

    // One quiet radial wash, then a single rim hairline.
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(SynaTealSend.copy(alpha = 0.06f), SynaBgDeep.copy(alpha = 0.90f)),
            center = centre,
            radius = radius,
        ),
        radius = radius,
    )
    drawCircle(SynaGlow.copy(alpha = 0.10f), radius, centre, style = Stroke(width = 1.dp.toPx()))

    // One 60° display sweep, rotating once every 5 s. Not a hardware scan.
    if (showSweep) {
        val arcSize = Size(radius * 2f, radius * 2f)
        drawArc(
            brush = Brush.radialGradient(
                colors = listOf(SynaGlow.copy(alpha = 0.10f), SynaGlow.copy(alpha = 0f)),
                center = centre,
                radius = radius,
            ),
            startAngle = sweepAngle - 120f,
            sweepAngle = 60f,
            useCenter = true,
            topLeft = Offset(centre.x - radius, centre.y - radius),
            size = arcSize,
        )
    }

    // Three rings, one treatment: a solid 1 dp hairline, near/mid/far.
    rings.forEach { fraction ->
        drawCircle(
            color = SynaMeshLine,
            radius = radius * fraction,
            center = centre,
            style = Stroke(width = 1.dp.toPx()),
        )
    }

    // Cardinal ticks: N is teal, the rest are hairlines.
    drawTick(centre, radius, 0f, 0.93f, 0.97f, SynaGlowBright, 1.5.dp.toPx())
    listOf(90f, 180f, 270f).forEach { angle ->
        drawTick(centre, radius, angle, 0.94f, 0.97f, SynaLost.copy(alpha = 0.6f), 1.dp.toPx())
    }

    // Device-heading tick on the rim (kept truthful, north-up rose).
    drawTick(centre, radius, headingDeg, 0.72f, 0.80f, SynaGlow.copy(alpha = 0.55f), 1.dp.toPx())

    // One directional glow behind the selected blip, state colour at ≤12 %.
    // It breathes with the selected-blip pulse so liveness reads without data changing.
    val target = friends.firstOrNull { it.selected } ?: friends.firstOrNull()
    if (target != null) {
        val end = blipCentre(target, centre, radius, maxDistanceMeters)
        val glowRadius = 48.dp.toPx() + 12.dp.toPx() * pulse
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    target.color.copy(alpha = 0.08f + 0.04f * pulse),
                    target.color.copy(alpha = 0f),
                ),
                center = end,
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = end,
        )
    }

    // "You" origin: a single 10 dp teal dot with a small heading triangle.
    drawCircle(SynaGlowBright, radius = 5.dp.toPx(), center = centre)
    val triangle = Path().apply {
        moveTo(centre.x - 3.dp.toPx(), centre.y - 16.dp.toPx())
        lineTo(centre.x + 3.dp.toPx(), centre.y - 16.dp.toPx())
        lineTo(centre.x, centre.y - 21.dp.toPx())
        close()
    }
    drawPath(triangle, SynaGlowBright)
}

private fun DrawScope.drawTick(
    centre: Offset,
    radius: Float,
    angleDeg: Float,
    inner: Float,
    outer: Float,
    color: Color,
    width: Float,
) {
    val a = Math.toRadians(angleDeg.toDouble())
    val sx = centre.x + sin(a).toFloat() * radius * inner
    val sy = centre.y - cos(a).toFloat() * radius * inner
    val ex = centre.x + sin(a).toFloat() * radius * outer
    val ey = centre.y - cos(a).toFloat() * radius * outer
    drawLine(color, Offset(sx, sy), Offset(ex, ey), width, StrokeCap.Round)
}

@Preview(showBackground = true, backgroundColor = 0xFF0F131C)
@Composable
private fun RadarViewPreview() {
    SynaTheme {
        RadarView(
            headingDeg = 42f,
            friends = listOf(
                RadarBlip(42f, SynaGlow, "Mina", 84.0, selected = true),
            ),
            maxDistanceMeters = 420.0,
            showSweep = true,
            modifier = Modifier.size(320.dp),
        )
    }
}
