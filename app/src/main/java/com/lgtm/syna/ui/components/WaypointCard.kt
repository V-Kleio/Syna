package com.lgtm.syna.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lgtm.syna.ui.theme.SynaBgDeep
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairline
import com.lgtm.syna.ui.theme.SynaOnGlow
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format
import com.lgtm.syna.ui.util.RadarMath
import java.util.Locale

/**
 * Inline live-waypoint card for the direct chat thread (PLAN.md §2.6).
 *
 * There is no location message type in the fake transcript yet, so the screen
 * renders this from the live peer fix; M2 should attach it to a real location
 * message instead (TODO in ChatScreen).
 */
@Composable
fun WaypointCard(
    lat: Double,
    lon: Double,
    bearingDeg: Float,
    distanceMeters: Double,
    accuracyM: Float?,
    onLocate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth(0.88f)
            .clip(shape)
            .background(SynaSurface)
            .border(1.dp, SynaHairline, shape),
    ) {
        Box(Modifier.fillMaxWidth().height(144.dp).background(Color(0xFF181D28))) {
            Canvas(Modifier.fillMaxSize()) {
                val centre = Offset(size.width / 2f, size.height / 2f)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            SynaGlowBright.copy(alpha = 0.08f),
                            SynaBgDeep.copy(alpha = 0.80f),
                        ),
                        center = centre,
                        radius = size.minDimension * 0.75f,
                    ),
                )
                drawCircle(
                    color = SynaGlowBright.copy(alpha = 0.20f),
                    radius = 48.dp.toPx(),
                    center = centre,
                    style = Stroke(width = 1.dp.toPx()),
                )
                drawCircle(
                    color = SynaGlowBright.copy(alpha = 0.40f),
                    radius = 24.dp.toPx(),
                    center = centre,
                    style = Stroke(width = 1.dp.toPx()),
                )
                drawCircle(Color.White.copy(alpha = 0.60f), radius = 7.dp.toPx(), center = centre)
                drawCircle(SynaGlowBright, radius = 6.dp.toPx(), center = centre)
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(SynaGlowBright.copy(alpha = 0.15f))
                    .border(1.dp, SynaGlowBright.copy(alpha = 0.30f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(Modifier.size(6.dp).background(SynaGlowBright, CircleShape))
                Text(
                    text = "${Format.distance(distanceMeters).replace(" ", "")} AWAY".uppercase(Locale.US),
                    style = SynaType.LabelCodeSm.copy(fontSize = 10.sp, letterSpacing = 0.5.sp),
                    color = SynaGlowBright,
                )
            }
        }

        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SynaGlyph(SynaGlyphKind.Location, size = 18.dp, tint = SynaGlowBright)
                Text(
                    text = Format.coordinates(lat, lon),
                    modifier = Modifier.weight(1f),
                    style = SynaType.LabelCodeMd.copy(fontWeight = FontWeight.SemiBold),
                    color = SynaTextHi,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Bearing ${Format.bearing(bearingDeg)} ${RadarMath.cardinal(bearingDeg)}",
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = SynaTextLo,
                    maxLines = 1,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (accuracyM != null) {
                    Text(
                        text = "±${accuracyM.toInt()} m precision",
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = SynaTextLo.copy(alpha = 0.7f),
                    )
                } else {
                    Text(
                        text = "Direct range",
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = SynaTextLo.copy(alpha = 0.7f),
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(SynaGlowBright)
                        .clickable(onClick = onLocate)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SynaGlyph(SynaGlyphKind.NearMe, size = 16.dp, tint = SynaOnGlow)
                    Text(
                        text = "Locate on Radar",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SynaOnGlow,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF151922, widthDp = 390)
@Composable
private fun WaypointCardPreview() {
    SynaTheme {
        Box(Modifier.padding(16.dp)) {
            WaypointCard(
                lat = 46.8527778,
                lon = -121.7588889,
                bearingDeg = 42f,
                distanceMeters = 84.0,
                accuracyM = 8f,
                onLocate = {},
            )
        }
    }
}
