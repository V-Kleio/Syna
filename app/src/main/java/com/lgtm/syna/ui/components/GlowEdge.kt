package com.lgtm.syna.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaTheme
import kotlin.math.cos
import kotlin.math.sin

/**
 * Directional edge glow: a soft halo hugging the screen edge, brightest toward
 * [relativeAngleDeg] (0 = straight ahead, positive = to the right). Lay it
 * behind the radar; it tracks the target as you turn.
 */
@Composable
fun GlowEdge(
    relativeAngleDeg: Float,
    modifier: Modifier = Modifier,
    color: Color = SynaGlow,
) {
    BoxWithConstraints(modifier) {
        val w = maxWidth.value
        val h = maxHeight.value
        val rad = Math.toRadians(relativeAngleDeg.toDouble())
        val off = maxOf(w, h) * 0.8f
        val cx = w / 2f + (sin(rad) * off).toFloat()
        val cy = h / 2f - (cos(rad) * off).toFloat()

        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(color.copy(alpha = 0.45f), color.copy(alpha = 0f)),
                        center = Offset(cx, cy),
                        radius = maxOf(w, h) * 1.1f,
                    ),
                ),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun GlowEdgePreview() {
    SynaTheme {
        Box(Modifier.height(240.dp)) {
            GlowEdge(relativeAngleDeg = 30f, modifier = Modifier.fillMaxSize())
        }
    }
}
