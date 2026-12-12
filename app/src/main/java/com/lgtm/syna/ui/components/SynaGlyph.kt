package com.lgtm.syna.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.theme.SynaType

/**
 * Syna's line-icon set drawn on a 24 dp grid with a 1.8 dp round stroke.
 *
 * Hand-drawn on Canvas on purpose: the design source uses Material Symbols, but
 * `material-icons-extended` is a new dependency and emoji are banned
 * (PLAN.md §3 and §5). Every icon is a vector path, so it stays crisp at any
 * size and tints with the current palette.
 */
enum class SynaGlyphKind {
    Beacon,
    Search,
    Badge,
    Shuffle,
    Fingerprint,
    Lock,
    Key,
    Sync,
    CheckCircle,
    Qr,
    Scan,
    Sensors,
    ArrowForward,
    ArrowBack,
    MoreVert,
    Compass,
    Layers,
    Tune,
    NearMe,
    Navigation,
    CellTower,
    Sos,
    Close,
    Chat,
    ChatOutline,
    Map,
    Radar,
    User,
    Location,
    Mic,
    Attach,
    SendUp,
    Done,
    DoneAll,
    Satellite,
    PersonOff,
    History,
    Hub,
    Battery,
    Folder,
    Refresh,
    Warning,
    KeyOff,
    DeleteSweep,
    Copy,
    Edit,
    Straighten,
    Campaign,
    Volume,
    Shield,
    Group,
    ChevronRight,
    Focus,
    Info,
    Play,
    Pause,
    Stop,
    Bluetooth,
    Download,
    Camera,
    Flash,
    FlipCamera,
}

@Composable
fun SynaGlyph(
    kind: SynaGlyphKind,
    size: Dp = 24.dp,
    tint: Color = SynaTextHi,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val unit = this.size.minDimension / 24f
        if (unit <= 0f) return@Canvas
        scale(scaleX = unit, scaleY = unit, pivot = Offset.Zero) {
            drawGlyph(kind, tint)
        }
    }
}

// ---------------------------------------------------------------------------
// Drawing helpers — every coordinate below is on the 24-unit design grid.
// ---------------------------------------------------------------------------

private class GlyphCanvas(private val scope: DrawScope, private val color: Color) {
    private val stroke = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
        scope.drawLine(color, Offset(x1, y1), Offset(x2, y2), 1.8f, StrokeCap.Round)
    }

    fun path(build: Path.() -> Unit) {
        val p = Path().apply(build)
        scope.drawPath(p, color, style = stroke)
    }

    fun poly(vararg points: Float, closed: Boolean = false) {
        path {
            moveTo(points[0], points[1])
            var i = 2
            while (i + 1 < points.size) {
                lineTo(points[i], points[i + 1])
                i += 2
            }
            if (closed) close()
        }
    }

    fun circle(cx: Float, cy: Float, r: Float) {
        scope.drawCircle(color, r, Offset(cx, cy), style = stroke)
    }

    fun disc(cx: Float, cy: Float, r: Float) {
        scope.drawCircle(color, r, Offset(cx, cy))
    }

    fun arc(cx: Float, cy: Float, r: Float, start: Float, sweep: Float) {
        scope.drawArc(
            color = color,
            startAngle = start,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = stroke,
        )
    }

    fun rect(l: Float, t: Float, r: Float, b: Float, radius: Float = 0f) {
        scope.drawRoundRect(
            color = color,
            topLeft = Offset(l, t),
            size = Size(r - l, b - t),
            cornerRadius = CornerRadius(radius),
            style = stroke,
        )
    }

    fun fillRect(l: Float, t: Float, r: Float, b: Float, radius: Float = 0f) {
        scope.drawRoundRect(
            color = color,
            topLeft = Offset(l, t),
            size = Size(r - l, b - t),
            cornerRadius = CornerRadius(radius),
        )
    }

    fun rotated(degrees: Float, block: () -> Unit) {
        scope.rotate(degrees, Offset(12f, 12f)) { block() }
    }
}

private fun DrawScope.drawGlyph(kind: SynaGlyphKind, color: Color) {
    val g = GlyphCanvas(this, color)
    when (kind) {
        SynaGlyphKind.Beacon -> {
            g.disc(12f, 12f, 2.6f)
            g.arc(12f, 12f, 6.0f, -55f, 110f)
            g.arc(12f, 12f, 6.0f, 125f, 110f)
            g.arc(12f, 12f, 9.0f, -45f, 90f)
            g.arc(12f, 12f, 9.0f, 135f, 90f)
        }

        SynaGlyphKind.Search -> {
            g.circle(10.5f, 10.5f, 6.2f)
            g.line(15.1f, 15.1f, 20.5f, 20.5f)
        }

        SynaGlyphKind.Badge -> {
            g.rect(3.5f, 3f, 20.5f, 21f, 2.5f)
            g.circle(12f, 9.5f, 2.7f)
            g.line(8f, 16f, 16f, 16f)
            g.line(9.5f, 18.5f, 14.5f, 18.5f)
        }

        SynaGlyphKind.Shuffle -> {
            g.path {
                moveTo(3f, 7.5f)
                lineTo(7f, 7.5f)
                cubicTo(13f, 7.5f, 11f, 16.5f, 17f, 16.5f)
                lineTo(21f, 16.5f)
            }
            g.path {
                moveTo(3f, 16.5f)
                lineTo(7f, 16.5f)
                cubicTo(13f, 16.5f, 11f, 7.5f, 17f, 7.5f)
                lineTo(21f, 7.5f)
            }
            g.poly(17.5f, 13.2f, 21f, 16.5f, 17.5f, 19.8f)
            g.poly(17.5f, 4.2f, 21f, 7.5f, 17.5f, 10.8f)
        }

        SynaGlyphKind.Fingerprint -> {
            g.arc(12f, 14f, 2.2f, 200f, 140f)
            g.arc(12f, 14f, 4.8f, 200f, 140f)
            g.arc(12f, 14f, 7.4f, 205f, 130f)
            g.arc(12f, 14f, 10f, 210f, 120f)
            g.line(8.4f, 17.2f, 8.4f, 20f)
            g.line(15.6f, 17.2f, 15.6f, 20f)
        }

        SynaGlyphKind.Lock -> {
            g.rect(5f, 10f, 19f, 21f, 2.5f)
            g.arc(12f, 10f, 4f, 180f, 180f)
            g.disc(12f, 15.2f, 1.4f)
        }

        SynaGlyphKind.Info -> {
            g.circle(12f, 12f, 8.5f)
            g.disc(12f, 7.6f, 1.15f)
            g.line(12f, 10.8f, 12f, 16.6f)
        }

        SynaGlyphKind.Key -> {
            g.circle(7.5f, 7.5f, 4.2f)
            g.line(10.6f, 10.6f, 20f, 20f)
            g.line(16.2f, 16.2f, 18.6f, 13.8f)
            g.line(18.8f, 18.8f, 21.2f, 16.4f)
        }

        SynaGlyphKind.Sync -> {
            g.arc(12f, 12f, 7f, -35f, 285f)
            g.poly(13f, 3.6f, 16.6f, 5.6f, 14.5f, 9.2f, closed = true)
        }

        SynaGlyphKind.CheckCircle -> {
            g.circle(12f, 12f, 8.3f)
            g.poly(8f, 12.3f, 10.9f, 15.2f, 16.4f, 9.2f)
        }

        SynaGlyphKind.Qr -> {
            g.rect(3.5f, 3.5f, 9.5f, 9.5f, 1.2f)
            g.rect(14.5f, 3.5f, 20.5f, 9.5f, 1.2f)
            g.rect(3.5f, 14.5f, 9.5f, 20.5f, 1.2f)
            g.disc(6.5f, 6.5f, 1.1f)
            g.disc(17.5f, 6.5f, 1.1f)
            g.disc(6.5f, 17.5f, 1.1f)
            g.fillRect(13.5f, 13.5f, 15.4f, 15.4f, 0.3f)
            g.fillRect(17.5f, 17.5f, 20.5f, 20.5f, 0.4f)
            g.fillRect(14.3f, 18.4f, 16.2f, 20.3f, 0.3f)
        }

        SynaGlyphKind.Scan -> {
            g.poly(3f, 8f, 3f, 3f, 8f, 3f)
            g.poly(16f, 3f, 21f, 3f, 21f, 8f)
            g.poly(21f, 16f, 21f, 21f, 16f, 21f)
            g.poly(8f, 21f, 3f, 21f, 3f, 16f)
            g.line(6.5f, 12f, 17.5f, 12f)
        }

        SynaGlyphKind.Sensors -> {
            g.disc(12f, 19.5f, 1.5f)
            g.arc(12f, 19.5f, 4f, 200f, 140f)
            g.arc(12f, 19.5f, 6.8f, 202f, 136f)
            g.arc(12f, 19.5f, 9.5f, 204f, 132f)
        }

        SynaGlyphKind.ArrowForward -> {
            g.line(4f, 12f, 20f, 12f)
            g.poly(15f, 7.5f, 20f, 12f, 15f, 16.5f)
        }

        SynaGlyphKind.ArrowBack -> {
            g.line(4f, 12f, 20f, 12f)
            g.poly(9f, 7.5f, 4f, 12f, 9f, 16.5f)
        }

        SynaGlyphKind.MoreVert -> {
            g.disc(12f, 5f, 1.5f)
            g.disc(12f, 12f, 1.5f)
            g.disc(12f, 19f, 1.5f)
        }

        SynaGlyphKind.Compass -> {
            g.circle(12f, 12f, 8.4f)
            g.poly(16.2f, 7.8f, 13.2f, 13.2f, 7.8f, 16.2f, 10.8f, 10.8f, closed = true)
        }

        SynaGlyphKind.Layers -> {
            g.poly(12f, 3.5f, 21f, 8.5f, 12f, 13.5f, 3f, 8.5f, closed = true)
            g.poly(3f, 12.5f, 12f, 17.5f, 21f, 12.5f)
            g.poly(3f, 16.5f, 12f, 21.5f, 21f, 16.5f)
        }

        SynaGlyphKind.Tune -> {
            g.line(3f, 6.5f, 6.5f, 6.5f)
            g.line(10.5f, 6.5f, 21f, 6.5f)
            g.circle(8.5f, 6.5f, 2f)
            g.line(3f, 12f, 13f, 12f)
            g.line(17f, 12f, 21f, 12f)
            g.circle(15f, 12f, 2f)
            g.line(3f, 17.5f, 7.5f, 17.5f)
            g.line(11.5f, 17.5f, 21f, 17.5f)
            g.circle(9.5f, 17.5f, 2f)
        }

        SynaGlyphKind.NearMe -> {
            g.poly(5f, 3f, 19.5f, 11.2f, 12.8f, 12.8f, 11.2f, 19.5f, closed = true)
        }

        SynaGlyphKind.Navigation -> {
            g.poly(12f, 2.5f, 20.5f, 21f, 12f, 17.3f, 3.5f, 21f, closed = true)
        }

        SynaGlyphKind.CellTower -> {
            g.line(12f, 21f, 12f, 9f)
            g.line(8.4f, 11f, 15.6f, 15f)
            g.line(15.6f, 11f, 8.4f, 15f)
            g.arc(12f, 10f, 4f, -55f, 110f)
            g.arc(12f, 10f, 4f, 125f, 110f)
            g.arc(12f, 10f, 7.2f, -50f, 100f)
            g.arc(12f, 10f, 7.2f, 130f, 100f)
        }

        SynaGlyphKind.Sos -> {
            g.circle(12f, 12f, 8.3f)
            g.circle(12f, 12f, 3.6f)
            g.line(14.5f, 14.5f, 17.9f, 17.9f)
            g.line(9.5f, 14.5f, 6.1f, 17.9f)
            g.line(9.5f, 9.5f, 6.1f, 6.1f)
            g.line(14.5f, 9.5f, 17.9f, 6.1f)
        }

        SynaGlyphKind.Close -> {
            g.line(5.2f, 5.2f, 18.8f, 18.8f)
            g.line(18.8f, 5.2f, 5.2f, 18.8f)
        }

        SynaGlyphKind.Chat -> {
            g.rect(3.5f, 4f, 20.5f, 17f, 3f)
            g.poly(8f, 16.5f, 8f, 21f, 12.5f, 16.8f)
            g.disc(8f, 10.5f, 1.2f)
            g.disc(12f, 10.5f, 1.2f)
            g.disc(16f, 10.5f, 1.2f)
        }

        SynaGlyphKind.ChatOutline -> {
            g.rect(3.5f, 4f, 20.5f, 17f, 3f)
            g.poly(8f, 16.5f, 8f, 21f, 12.5f, 16.8f)
        }

        SynaGlyphKind.Map -> {
            g.poly(
                3f, 6f,
                9f, 3.5f,
                15f, 6f,
                21f, 3.5f,
                21f, 18f,
                15f, 20.5f,
                9f, 18f,
                3f, 20.5f,
                closed = true,
            )
            g.line(9f, 3.5f, 9f, 18f)
            g.line(15f, 6f, 15f, 20.5f)
        }

        SynaGlyphKind.Radar -> {
            g.circle(12f, 12f, 8.4f)
            g.circle(12f, 12f, 3.2f)
            g.line(12f, 12f, 18f, 6f)
            g.disc(18f, 6f, 1.4f)
        }

        SynaGlyphKind.User -> {
            g.circle(12f, 8f, 3.4f)
            g.path {
                moveTo(4.5f, 20.5f)
                cubicTo(4.5f, 16.2f, 7.5f, 13.8f, 12f, 13.8f)
                cubicTo(16.5f, 13.8f, 19.5f, 16.2f, 19.5f, 20.5f)
            }
        }

        SynaGlyphKind.Location -> {
            g.circle(12f, 9f, 5.8f)
            g.line(7.9f, 13.2f, 12f, 21f)
            g.line(16.1f, 13.2f, 12f, 21f)
            g.disc(12f, 9f, 2.2f)
        }

        SynaGlyphKind.Mic -> {
            g.rect(9f, 3f, 15f, 14f, 3f)
            g.arc(12f, 10.5f, 4.9f, 0f, 180f)
            g.line(12f, 15.4f, 12f, 21f)
            g.line(8.8f, 21f, 15.2f, 21f)
        }

        SynaGlyphKind.Attach -> {
            g.rotated(45f) {
                g.rect(8.9f, 2.5f, 15.5f, 21.5f, 3.3f)
                g.rect(10.6f, 6f, 13.8f, 17.5f, 1.6f)
            }
        }

        SynaGlyphKind.SendUp -> {
            g.line(12f, 20f, 12f, 5f)
            g.poly(7.2f, 9.8f, 12f, 5f, 16.8f, 9.8f)
        }

        SynaGlyphKind.Done -> {
            g.poly(4.5f, 12.3f, 9.7f, 17.5f, 19.5f, 6.5f)
        }

        SynaGlyphKind.Download -> {
            g.line(12f, 3.5f, 12f, 15f)
            g.poly(7.5f, 10.5f, 12f, 15f, 16.5f, 10.5f)
            g.poly(4.5f, 17.5f, 4.5f, 20.5f, 19.5f, 20.5f, 19.5f, 17.5f)
        }

        SynaGlyphKind.Camera -> {
            g.rect(3.5f, 7f, 20.5f, 19.5f, 3f)
            g.circle(12f, 13.2f, 3.8f)
            g.circle(12f, 13.2f, 1.7f)
            g.poly(7.5f, 7f, 9.2f, 4.2f, 14.8f, 4.2f, 16.5f, 7f)
        }

        SynaGlyphKind.Flash -> {
            g.poly(13.2f, 2.5f, 6.5f, 13.2f, 11.5f, 13.2f, 10.2f, 21.5f, 17.5f, 10.2f, 12.5f, 10.2f, closed = true)
        }

        SynaGlyphKind.FlipCamera -> {
            g.line(4f, 9f, 19f, 9f)
            g.poly(16f, 6f, 20f, 9f, 16f, 12f)
            g.line(20f, 15f, 5f, 15f)
            g.poly(8f, 12f, 4f, 15f, 8f, 18f)
        }

        SynaGlyphKind.DoneAll -> {
            g.poly(2.5f, 12.5f, 6.7f, 16.7f, 13.2f, 9.2f)
            g.poly(9.2f, 13.2f, 13.4f, 17.4f, 21.5f, 8.2f)
        }

        SynaGlyphKind.Satellite -> {
            g.disc(12f, 12f, 2f)
            g.line(12f, 3.5f, 12f, 10f)
            g.line(12f, 14f, 12f, 20.5f)
            g.rect(3f, 8.5f, 8.5f, 15.5f, 1.2f)
            g.rect(15.5f, 8.5f, 21f, 15.5f, 1.2f)
            g.line(8.5f, 12f, 10f, 12f)
            g.line(14f, 12f, 15.5f, 12f)
        }

        SynaGlyphKind.PersonOff -> {
            g.circle(9.5f, 8f, 3.2f)
            g.path {
                moveTo(3.5f, 20.5f)
                cubicTo(3.5f, 16f, 6f, 13.7f, 9.5f, 13.7f)
                cubicTo(13f, 13.7f, 15.5f, 16f, 15.5f, 20.5f)
            }
            g.line(4f, 4f, 20f, 20f)
        }

        SynaGlyphKind.History -> {
            g.circle(12f, 12f, 8.4f)
            g.line(12f, 12f, 12f, 6.8f)
            g.line(12f, 12f, 16f, 14.6f)
            g.poly(2.6f, 8.8f, 3.5f, 4.6f, 7.7f, 5.7f, closed = true)
        }

        SynaGlyphKind.Hub -> {
            g.disc(12f, 12f, 2.4f)
            g.circle(5f, 5f, 2.2f)
            g.circle(19f, 5f, 2.2f)
            g.circle(5f, 19f, 2.2f)
            g.circle(19f, 19f, 2.2f)
            g.line(9.9f, 9.9f, 6.8f, 6.8f)
            g.line(14.1f, 9.9f, 17.2f, 6.8f)
            g.line(9.9f, 14.1f, 6.8f, 17.2f)
            g.line(14.1f, 14.1f, 17.2f, 17.2f)
        }

        SynaGlyphKind.Battery -> {
            g.rect(2f, 7f, 19.5f, 17f, 2f)
            g.fillRect(20f, 10.5f, 22f, 13.5f, 0.8f)
            g.fillRect(4.5f, 9.5f, 10.5f, 14.5f, 0.8f)
        }

        SynaGlyphKind.Folder -> {
            g.path {
                moveTo(3f, 6.5f)
                lineTo(9f, 6.5f)
                lineTo(11.2f, 9f)
                lineTo(21f, 9f)
                lineTo(21f, 19f)
                lineTo(3f, 19f)
                close()
            }
        }

        SynaGlyphKind.Refresh -> {
            g.arc(12f, 12f, 7f, -40f, 140f)
            g.arc(12f, 12f, 7f, 140f, 140f)
            g.poly(14.4f, 4f, 18.2f, 6.2f, 16.8f, 10f)
            g.poly(9.6f, 20f, 5.8f, 17.8f, 7.2f, 14f)
        }

        SynaGlyphKind.Warning -> {
            g.poly(12f, 3f, 22f, 20.5f, 2f, 20.5f, closed = true)
            g.line(12f, 9f, 12f, 14.8f)
            g.disc(12f, 17.6f, 1.1f)
        }

        SynaGlyphKind.KeyOff -> {
            g.circle(7.5f, 7.5f, 4.2f)
            g.line(10.6f, 10.6f, 20f, 20f)
            g.line(16.2f, 16.2f, 18.6f, 13.8f)
            g.line(3.5f, 3.5f, 20.5f, 20.5f)
        }

        SynaGlyphKind.DeleteSweep -> {
            g.line(3.5f, 6.5f, 20.5f, 6.5f)
            g.poly(9f, 6.5f, 9f, 3f, 15f, 3f, 15f, 6.5f)
            g.path {
                moveTo(5.3f, 6.5f)
                lineTo(6.6f, 21f)
                lineTo(17.4f, 21f)
                lineTo(18.7f, 6.5f)
            }
            g.line(10.2f, 10f, 10.9f, 17.5f)
            g.line(13.8f, 10f, 13.1f, 17.5f)
        }

        SynaGlyphKind.Copy -> {
            g.rect(8.5f, 8.5f, 20.5f, 20.5f, 2f)
            g.rect(3.5f, 3.5f, 15.5f, 15.5f, 2f)
        }

        SynaGlyphKind.Edit -> {
            g.line(4f, 20f, 16f, 8f)
            g.line(8f, 22f, 20f, 10f)
            g.line(4f, 20f, 8f, 22f)
            g.line(16f, 8f, 20f, 10f)
        }

        SynaGlyphKind.Straighten -> {
            g.rect(2f, 8.5f, 22f, 15.5f, 1f)
            g.line(7f, 15.5f, 7f, 12f)
            g.line(12f, 15.5f, 12f, 12f)
            g.line(17f, 15.5f, 17f, 12f)
        }

        SynaGlyphKind.Campaign -> {
            g.poly(3f, 9.5f, 14f, 4.5f, 14f, 19.5f, 3f, 14.5f, closed = true)
            g.line(6.8f, 14.8f, 7.8f, 20f)
            g.arc(14.5f, 12f, 3.5f, -50f, 100f)
            g.arc(14.5f, 12f, 6.2f, -45f, 90f)
        }

        SynaGlyphKind.Volume -> {
            g.poly(3f, 9.5f, 7f, 9.5f, 12f, 5f, 12f, 19f, 7f, 14.5f, 3f, 14.5f, closed = true)
            g.arc(12f, 12f, 3.5f, -50f, 100f)
            g.arc(12f, 12f, 6.2f, -50f, 100f)
        }

        SynaGlyphKind.Shield -> {
            g.path {
                moveTo(12f, 2.5f)
                lineTo(20f, 6f)
                lineTo(20f, 12f)
                cubicTo(20f, 17f, 16.5f, 20.5f, 12f, 21.5f)
                cubicTo(7.5f, 20.5f, 4f, 17f, 4f, 12f)
                lineTo(4f, 6f)
                close()
            }
        }

        SynaGlyphKind.Group -> {
            g.circle(8f, 8.5f, 2.8f)
            g.circle(16f, 8.5f, 2.8f)
            g.path {
                moveTo(2.8f, 20.5f)
                cubicTo(2.8f, 16.5f, 5f, 14.6f, 8f, 14.6f)
                cubicTo(11f, 14.6f, 13.2f, 16.5f, 13.2f, 20.5f)
            }
            g.path {
                moveTo(10.8f, 20.5f)
                cubicTo(10.8f, 16.5f, 13f, 14.6f, 16f, 14.6f)
                cubicTo(19f, 14.6f, 21.2f, 16.5f, 21.2f, 20.5f)
            }
        }

        SynaGlyphKind.ChevronRight -> {
            g.poly(9f, 5f, 16f, 12f, 9f, 19f)
        }

        SynaGlyphKind.Focus -> {
            g.poly(3f, 8f, 3f, 3f, 8f, 3f)
            g.poly(16f, 3f, 21f, 3f, 21f, 8f)
            g.poly(21f, 16f, 21f, 21f, 16f, 21f)
            g.poly(8f, 21f, 3f, 21f, 3f, 16f)
            g.circle(12f, 12f, 3.2f)
        }

        SynaGlyphKind.Play -> {
            g.poly(8f, 5f, 19f, 12f, 8f, 19f, closed = true)
        }

        SynaGlyphKind.Pause -> {
            g.line(9f, 5f, 9f, 19f)
            g.line(15f, 5f, 15f, 19f)
        }

        SynaGlyphKind.Stop -> {
            g.fillRect(6.5f, 6.5f, 17.5f, 17.5f, 2f)
        }

        SynaGlyphKind.Bluetooth -> {
            g.path {
                moveTo(12f, 2.5f)
                lineTo(12f, 21.5f)
                lineTo(19f, 16f)
                lineTo(5f, 8f)
                moveTo(12f, 2.5f)
                lineTo(19f, 8f)
                lineTo(5f, 16f)
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF151922, widthDp = 420)
@Composable
private fun SynaGlyphSheetPreview() {
    SynaTheme {
        Column(
            modifier = Modifier
                .background(SynaBg)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SynaGlyphKind.entries.chunked(6).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { kind ->
                        Column(
                            modifier = Modifier.width(60.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(SynaBg, RoundedCornerShape(8.dp)),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SynaGlyph(kind = kind, size = 24.dp, tint = SynaGlowBright)
                            }
                            Text(
                                text = kind.name,
                                style = SynaType.LabelCodeSm.copy(fontSize = 7.sp),
                                color = SynaTextLo,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
