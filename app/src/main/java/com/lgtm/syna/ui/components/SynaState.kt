package com.lgtm.syna.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lgtm.syna.ui.theme.SynaAmber
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceLow
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType

/** The four honest states shared by Map, Track, Chat and Peer details (§7). */
enum class SynaStateKind { Empty, NoFix, Error, Offline }

private val StateShape = RoundedCornerShape(12.dp)
private val TitleStyle = SynaType.HeadlineSm
private val BodyStyle = SynaType.BodyMd
private val ActionStyle = SynaType.BodyMd.copy(
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.SemiBold,
)

/**
 * Quiet empty/error panel: one icon, a title, an explanation and an optional
 * action. It replaces bare `—` panels so a missing fix or contact never looks
 * like a broken screen.
 */
@Composable
fun SynaState(
    kind: SynaStateKind,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    val glyph = when (kind) {
        SynaStateKind.Empty -> SynaGlyphKind.Satellite
        SynaStateKind.NoFix -> SynaGlyphKind.NearMe
        SynaStateKind.Error -> SynaGlyphKind.Warning
        SynaStateKind.Offline -> SynaGlyphKind.CellTower
    }
    val tint: Color = when (kind) {
        SynaStateKind.Empty -> SynaGlowBright
        SynaStateKind.NoFix -> SynaAmber
        SynaStateKind.Error -> SynaDanger
        SynaStateKind.Offline -> SynaLost
    }

    Column(
        modifier = modifier
            .clip(StateShape)
            .background(SynaSurfaceLow)
            .border(1.dp, SynaHairlineSoft, StateShape)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(48.dp).background(SynaSurfaceHigh, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            SynaGlyph(kind = glyph, size = 24.dp, tint = tint)
        }
        Text(
            text = title,
            style = TitleStyle,
            color = SynaTextHi,
            textAlign = TextAlign.Center,
        )
        Text(
            text = body,
            style = BodyStyle,
            color = SynaTextLo,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Box(
                Modifier
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, SynaHairlineSoft, RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(text = actionLabel, style = ActionStyle, color = SynaGlowBright)
            }
        }
        if (secondaryActionLabel != null && onSecondaryAction != null) {
            Box(
                Modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSecondaryAction)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = secondaryActionLabel, style = ActionStyle, color = SynaTextLo)
            }
        }
    }
}
