package com.lgtm.syna.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaTheme
import kotlin.math.cos
import kotlin.math.sin

private val CARDINALS = listOf("N", "E", "S", "W")

/**
 * A compass rose: circle, 12 ticks, N/E/S/W labels. The whole rose rotates by
 * -heading so the direction you face is always "up" and north sits at its true
 * bearing. Reused by the radar and the map header.
 */
@Composable
fun CompassRing(
    headingDeg: Float,
    modifier: Modifier = Modifier,
    contentColor: Color = SynaTextHi,
) {
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        drawCircle(
            color = SynaTextLo.copy(alpha = 0.15f),
            radius = radius,
            center = center,
            style = Stroke(1.dp.toPx()),
        )

        rotate(degrees = -headingDeg, pivot = center) {
            for (i in 0 until 12) {
                val a = Math.toRadians((i * 30).toDouble())
                val dir = Offset(sin(a).toFloat(), -cos(a).toFloat())
                val cardinal = i % 3 == 0
                drawLine(
                    color = if (cardinal) contentColor else SynaTextLo.copy(alpha = 0.5f),
                    start = center + dir * (radius * (if (cardinal) 0.8f else 0.9f)),
                    end = center + dir * radius,
                    strokeWidth = if (cardinal) 3f else 1f,
                )
                if (cardinal) {
                    val layout = textMeasurer.measure(
                        CARDINALS[i / 3],
                        style = TextStyle(fontSize = 11.sp, color = contentColor),
                    )
                    drawText(
                        layout,
                        topLeft = center + dir * (radius * 0.62f) -
                            Offset(layout.size.width / 2f, layout.size.height / 2f),
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CompassRingPreview() {
    SynaTheme {
        CompassRing(headingDeg = 45f, modifier = Modifier.size(160.dp))
    }
}
