package com.lgtm.syna.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * Syna is always dark: an outdoor, offline-first app whose teal glow and
 * PeerState colors carry meaning. We deliberately do NOT use Material You
 * dynamic color — a wallpaper palette would override SynaGlow and silently
 * change what "connected" looks like on each device.
 *
 * M3 roles are mapped to the Stitch palette in PLAN.md §1.4. Screens still pass
 * their Surface/Scaffold container colour explicitly, because the design
 * alternates the #151922 canvas with #1E2432 cards.
 */
private val DarkColorScheme = darkColorScheme(
    primary = SynaGlow,                    // #34E0C0 primary-container / filled CTAs
    onPrimary = SynaOnGlow,                // #0A0E16
    primaryContainer = SynaGlowBright,     // #5DFDDC
    onPrimaryContainer = SynaOnTealPill,   // #00201A
    secondary = SynaBlue,                  // #A2C9FF
    onSecondary = SynaOnBlueDeep,          // #00315B
    secondaryContainer = SynaBlueContainer, // #0471C6
    onSecondaryContainer = SynaOnBlue,     // #F0F4FF
    tertiary = SynaAmber,                  // #FFBC5D
    onTertiary = SynaOnAmber,              // #452B00
    background = SynaBg,                   // #151922
    onBackground = SynaTextHi,             // #DFE2EE
    surface = SynaSurface,                 // #1E2432
    onSurface = SynaTextHi,
    surfaceVariant = SynaSurfaceHigh,      // #262D3E
    onSurfaceVariant = SynaTextLo,         // #BACAC4
    outline = SynaLost,                    // #85948F
    outlineVariant = SynaLine,             // #3B4A45
    error = SynaDanger,                    // #FFB4AB
    onError = SynaOnErrorDeep,             // #690005
    errorContainer = SynaDangerContainer,  // #93000A
    onErrorContainer = SynaOnDanger,       // #FFDAD6
)

/** Radii: 12 controls, 16 rows/buttons, 22 cards, 28 sheets. */
private val SynaShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SynaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        shapes = SynaShapes,
        content = content,
    )
}

// ---------------------------------------------------------------------------
// Contact sheets (design fixtures, no runtime effect)
// ---------------------------------------------------------------------------

@Composable
private fun Swatch(name: String, value: String, color: Color) {
    Row(
        modifier = Modifier.width(180.dp).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(modifier = Modifier.size(18.dp).background(color, RoundedCornerShape(4.dp))) {}
        Text(
            text = name,
            style = SynaType.LabelCodeSm,
            color = SynaTextHi,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(88.dp),
        )
        Text(text = value, style = SynaType.LabelCodeSm, color = SynaLost)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF151922, widthDp = 820, heightDp = 700)
@Composable
private fun PaletteSheetPreview() {
    Column(
        modifier = Modifier
            .background(SynaBg)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text("SYNA · PALETTE", style = SynaType.LabelCodeSm, color = SynaGlowBright)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column {
                Swatch("SynaBg", "151922", SynaBg)
                Swatch("SynaBgDeep", "0F131C", SynaBgDeep)
                Swatch("SynaSurfaceLow", "181C24", SynaSurfaceLow)
                Swatch("SynaSurfaceContainer", "1C2028", SynaSurfaceContainer)
                Swatch("SynaSurface", "1E2432", SynaSurface)
                Swatch("SynaSurfaceHigh", "262D3E", SynaSurfaceHigh)
                Swatch("SynaSurfaceHighest", "31353E", SynaSurfaceHighest)
                Swatch("SynaSurfaceBright", "353942", SynaSurfaceBright)
                Swatch("SynaSurfaceInset", "0A0E16", SynaSurfaceInset)
                Swatch("SynaMeshLine", "262A33", SynaMeshLine)
                Swatch("SynaLine", "3B4A45", SynaLine)
            }
            Column {
                Swatch("SynaGlow", "34E0C0", SynaGlow)
                Swatch("SynaGlowBright", "5DFDDC", SynaGlowBright)
                Swatch("SynaGlowTint", "31DEBE", SynaGlowTint)
                Swatch("SynaTealMuted", "289E87", SynaTealMuted)
                Swatch("SynaTealDeep", "228B77", SynaTealDeep)
                Swatch("SynaTealSend", "1FB89C", SynaTealSend)
                Swatch("SynaBubbleMine", "143530", SynaBubbleMine)
                Swatch("SynaBlue", "A2C9FF", SynaBlue)
                Swatch("SynaBlueContainer", "0471C6", SynaBlueContainer)
                Swatch("SynaAmber", "FFBC5D", SynaAmber)
                Swatch("SynaDanger", "FFB4AB", SynaDanger)
            }
            Column {
                Swatch("SynaTextHi", "DFE2EE", SynaTextHi)
                Swatch("SynaTextMine", "EAF0FA", SynaTextMine)
                Swatch("SynaTextLo", "BACAC4", SynaTextLo)
                Swatch("SynaLost", "85948F", SynaLost)
                Swatch("SynaOnGlow", "0A0E16", SynaOnGlow)
                Swatch("SynaOnBrightTeal", "00382E", SynaOnBrightTeal)
                Swatch("SynaOnTealPill", "00201A", SynaOnTealPill)
                Swatch("SynaOnBlue", "F0F4FF", SynaOnBlue)
                Swatch("SynaOnDanger", "FFDAD6", SynaOnDanger)
                Swatch("SynaHairline", "1FFFFFFF", SynaHairline)
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF151922, widthDp = 400)
@Composable
private fun TypographySheetPreview() {
    Column(
        modifier = Modifier
            .background(SynaBg)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Display Telemetry", style = SynaType.DisplayTelemetryMobile, color = SynaTextHi)
        Text("Headline Lg — Stay close", style = SynaType.HeadlineLg, color = SynaTextHi)
        Text("Headline Md", style = SynaType.HeadlineMd, color = SynaTextHi)
        Text("Headline Sm", style = SynaType.HeadlineSm, color = SynaTextHi)
        Text("Body Lg — offline mesh copy", style = SynaType.BodyLg, color = SynaTextLo)
        Text("Body Md — offline mesh copy", style = SynaType.BodyMd, color = SynaTextLo)
        Text("LABEL CODE LG", style = SynaType.LabelCodeLg, color = SynaGlowBright)
        Text("label-code-md 04:2f", style = SynaType.LabelCodeMd, color = SynaBlue)
        Text("LABEL CODE SM · P2P LIVE", style = SynaType.LabelCodeSm, color = SynaGlowBright)
    }
}
