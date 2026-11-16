package com.lgtm.syna.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lgtm.core.model.PeerId
import com.lgtm.syna.ui.theme.SynaBgDeep
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaGlowTint
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaMeshLine
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaSurfaceLow
import com.lgtm.syna.ui.theme.SynaTealSend
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaTheme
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
 * North-up spatial compass shared by the Radar tab and the focused finder.
 *
 * It renders the Stitch terrain/rings/crosshair on a Canvas and overlays initials
 * avatars so blips can be selected. Distance scales the radius; a peer without a
 * fix sits at 0.55 of the radius. [headingDeg] is only used for the device-heading
 * tick, keeping the cardinal rose truthful.
 */
@Composable
fun RadarView(
    friends: List<RadarBlip>,
    headingDeg: Float,
    modifier: Modifier = Modifier,
    showTerrain: Boolean = true,
    rings: List<Float> = listOf(0.907f, 0.667f, 0.413f),
    maxDistanceMeters: Double? = null,
    onBlipClick: ((RadarBlip) -> Unit)? = null,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val diameter = minOf(maxWidth, maxHeight)
        if (diameter.value <= 0f) return@BoxWithConstraints

        Box(Modifier.size(diameter).clipToBounds()) {
            Canvas(Modifier.fillMaxSize()) {
                drawRadarFace(
                    friends = friends,
                    headingDeg = headingDeg,
                    showTerrain = showTerrain,
                    rings = rings,
                    maxDistanceMeters = maxDistanceMeters,
                )
            }

            // Cardinal labels sit just inside the rim.
            Text(
                text = "N",
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 4.dp),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = SynaGlowBright,
            )
            Text(
                text = "E",
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 6.dp),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = SynaLost,
            )
            Text(
                text = "S",
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = SynaLost,
            )
            Text(
                text = "W",
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 6.dp),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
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
                                Modifier.clickable { onBlipClick(blip) }
                            } else {
                                Modifier
                            },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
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
                            modifier = Modifier.padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (blip.selected) {
                                Text(
                                    text = blip.name,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SynaTextHi,
                                    maxLines = 1,
                                )
                                Text(
                                    text = " " + (blip.distanceMeters?.let { Format.distance(it) } ?: "—"),
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                    color = SynaGlowBright,
                                    maxLines = 1,
                                )
                            } else {
                                Text(
                                    text = blip.name,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SynaTextLo,
                                    maxLines = 1,
                                )
                                Text(
                                    text = " " + (blip.distanceMeters?.let { Format.distance(it) } ?: "—"),
                                    fontSize = 9.sp,
                                    lineHeight = 13.sp,
                                    color = SynaLost,
                                    maxLines = 1,
                                )
                            }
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

private fun DrawScope.drawRadarFace(
    friends: List<RadarBlip>,
    headingDeg: Float,
    showTerrain: Boolean,
    rings: List<Float>,
    maxDistanceMeters: Double?,
) {
    val radius = size.minDimension / 2f
    val centre = Offset(size.width / 2f, size.height / 2f)

    // Radial wash behind the ring face.
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(SynaTealSend.copy(alpha = 0.08f), SynaBgDeep.copy(alpha = 0.90f)),
            center = centre,
            radius = radius,
        ),
        radius = radius,
    )
    drawCircle(SynaSurfaceLow.copy(alpha = 0.70f), radius, centre)
    drawCircle(SynaGlow.copy(alpha = 0.10f), radius, centre, style = Stroke(width = 1.dp.toPx()))

    if (showTerrain) drawTerrain(centre, radius)

    rings.forEachIndexed { index, fraction ->
        val effect = when (index) {
            1 -> PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx()))
            2 -> PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx()))
            else -> null
        }
        drawCircle(
            color = SynaSurfaceHighest,
            radius = radius * fraction,
            center = centre,
            alpha = if (index == 0) 0.40f else 0.35f,
            style = Stroke(width = 1.dp.toPx(), pathEffect = effect),
        )
    }

    // Crosshair.
    drawLine(
        SynaMeshLine, Offset(centre.x, 0f), Offset(centre.x, size.height),
        0.8.dp.toPx(),
    )
    drawLine(
        SynaMeshLine, Offset(0f, centre.y), Offset(size.width, centre.y),
        0.8.dp.toPx(),
    )

    // Cardinal ticks: N is teal, the rest are hairlines.
    drawTick(centre, radius, 0f, 0.93f, 0.97f, SynaGlowBright, 1.5.dp.toPx())
    listOf(90f, 180f, 270f).forEach { angle ->
        drawTick(centre, radius, angle, 0.94f, 0.97f, SynaLost.copy(alpha = 0.6f), 1.dp.toPx())
    }

    // Device-heading tick on the rim (kept truthful, north-up rose).
    drawTick(centre, radius, headingDeg, 0.72f, 0.80f, SynaGlow.copy(alpha = 0.55f), 1.dp.toPx())

    // Dashed target vector to the selected blip.
    val target = friends.firstOrNull { it.selected } ?: friends.firstOrNull()
    if (target != null) {
        val fraction = blipRadiusFraction(target, maxDistanceMeters)
        val angle = Math.toRadians(target.bearingDeg.toDouble())
        val end = Offset(
            centre.x + sin(angle).toFloat() * radius * fraction,
            centre.y - cos(angle).toFloat() * radius * fraction,
        )
        drawLine(
            color = SynaGlowTint.copy(alpha = 0.70f),
            start = centre,
            end = end,
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())),
        )
    }

    // "You" origin: disc, border, glow, dot, and the little heading triangle.
    drawCircle(SynaSurfaceHigh, radius = 14.dp.toPx(), center = centre)
    drawCircle(
        SynaSurfaceHighest.copy(alpha = 0.6f),
        radius = 14.dp.toPx(),
        center = centre,
        style = Stroke(width = 1.dp.toPx()),
    )
    drawCircle(SynaGlowTint.copy(alpha = 0.35f), radius = 9.dp.toPx(), center = centre)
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

private fun DrawScope.drawTerrain(centre: Offset, radius: Float) {
    val scale = radius / 150f
    fun p(x: Float, y: Float) = Offset(centre.x + (x - 150f) * scale, centre.y + (y - 150f) * scale)
    val stroke = Stroke(width = 0.8.dp.toPx(), cap = StrokeCap.Round)
    val color = SynaGlow.copy(alpha = 0.18f)

    fun path(block: Path.() -> Unit): Path = Path().apply(block)

    val first = path {
        moveTo(p(42f, 165f).x, p(42f, 165f).y)
        cubicTo(p(65f, 140f).x, p(65f, 140f).y, p(95f, 152f).x, p(95f, 152f).y, p(125f, 132f).x, p(125f, 132f).y)
        cubicTo(p(150f, 115f).x, p(150f, 115f).y, p(178f, 126f).x, p(178f, 126f).y, p(210f, 105f).x, p(210f, 105f).y)
        cubicTo(p(235f, 88f).x, p(235f, 88f).y, p(258f, 92f).x, p(258f, 92f).y, p(274f, 72f).x, p(274f, 72f).y)
    }
    val second = path {
        moveTo(p(32f, 195f).x, p(32f, 195f).y)
        cubicTo(p(60f, 178f).x, p(60f, 178f).y, p(88f, 190f).x, p(88f, 190f).y, p(118f, 168f).x, p(118f, 168f).y)
        cubicTo(p(148f, 146f).x, p(148f, 146f).y, p(185f, 155f).x, p(185f, 155f).y, p(218f, 138f).x, p(218f, 138f).y)
        cubicTo(p(248f, 122f).x, p(248f, 122f).y, p(268f, 130f).x, p(268f, 130f).y, p(282f, 118f).x, p(282f, 118f).y)
    }
    val third = path {
        moveTo(p(28f, 226f).x, p(28f, 226f).y)
        cubicTo(p(62f, 215f).x, p(62f, 215f).y, p(96f, 228f).x, p(96f, 228f).y, p(130f, 205f).x, p(130f, 205f).y)
        cubicTo(p(160f, 185f).x, p(160f, 185f).y, p(202f, 196f).x, p(202f, 196f).y, p(236f, 172f).x, p(236f, 172f).y)
        cubicTo(p(260f, 155f).x, p(260f, 155f).y, p(276f, 160f).x, p(276f, 160f).y, p(288f, 152f).x, p(288f, 152f).y)
    }
    val fourth = path {
        moveTo(p(50f, 120f).x, p(50f, 120f).y)
        cubicTo(p(72f, 98f).x, p(72f, 98f).y, p(108f, 108f).x, p(108f, 108f).y, p(142f, 86f).x, p(142f, 86f).y)
        cubicTo(p(172f, 67f).x, p(172f, 67f).y, p(210f, 74f).x, p(210f, 74f).y, p(240f, 55f).x, p(240f, 55f).y)
        cubicTo(p(255f, 45f).x, p(255f, 45f).y, p(266f, 48f).x, p(266f, 48f).y, p(278f, 40f).x, p(278f, 40f).y)
    }
    val fifth = path {
        moveTo(p(65f, 258f).x, p(65f, 258f).y)
        cubicTo(p(98f, 245f).x, p(98f, 245f).y, p(135f, 252f).x, p(135f, 252f).y, p(168f, 234f).x, p(168f, 234f).y)
        cubicTo(p(198f, 218f).x, p(198f, 218f).y, p(235f, 222f).x, p(235f, 222f).y, p(262f, 206f).x, p(262f, 206f).y)
    }
    listOf(first, second, third, fourth, fifth).forEach { drawPath(it, color, style = stroke) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F131C)
@Composable
private fun RadarViewPreview() {
    SynaTheme {
        RadarView(
            headingDeg = 42f,
            friends = listOf(
                RadarBlip(42f, SynaGlow, "Rafael", 84.0, selected = true),
                RadarBlip(195f, SynaLost, "Ahsan", 120.0),
                RadarBlip(310f, SynaGlowBright, "Maya", 45.0),
            ),
            maxDistanceMeters = 420.0,
            modifier = Modifier.size(320.dp),
        )
    }
}
