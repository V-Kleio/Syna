package com.lgtm.syna.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lgtm.syna.ui.theme.SynaAmber
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.util.RadarMath
import kotlin.math.cos
import kotlin.math.sin

/** One friend plotted on the radar: an absolute bearing + its state color. */
data class RadarBlip(val bearingDeg: Float, val color: Color)

/**
 * 360° friend finder. Renders a [CompassRing] rose plus one blip per friend at
 * their relative angle (bearing - heading), a "you" dot at the centre and a fixed
 * teal "ahead" marker at the top.
 */
@Composable
fun RadarView(
    friends: List<RadarBlip>,
    headingDeg: Float,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        CompassRing(headingDeg = headingDeg, modifier = Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            drawLine(
                color = SynaGlow,
                start = Offset(center.x, 0f),
                end = Offset(center.x, radius * 0.15f),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
            )

            friends.forEach { blip ->
                val rel = RadarMath.relativeAngle(blip.bearingDeg, headingDeg)
                val a = Math.toRadians(rel.toDouble())
                val dir = Offset(sin(a).toFloat(), -cos(a).toFloat())
                drawCircle(
                    color = blip.color,
                    radius = 6.dp.toPx(),
                    center = center + dir * (radius * 0.55f),
                )
            }

            drawCircle(color = SynaGlow, radius = 4.dp.toPx(), center = center)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RadarViewPreview() {
    SynaTheme {
        RadarView(
            headingDeg = 0f,
            friends = listOf(
                RadarBlip(bearingDeg = 0f, color = SynaGlow),
                RadarBlip(bearingDeg = 90f, color = SynaAmber),
                RadarBlip(bearingDeg = 200f, color = SynaLost),
            ),
            modifier = Modifier.size(280.dp),
        )
    }
}
