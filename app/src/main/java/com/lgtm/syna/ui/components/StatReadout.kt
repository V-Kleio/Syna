package com.lgtm.syna.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.theme.SynaType

/**
 * Big number + unit + label, for track/distance readouts.
 *
 * Minimal pass: one treatment built on the six roles — a [SynaType.Caption]
 * label in sentence case, a [SynaType.DisplayNumber] value, and a quiet unit.
 * Sizes stay parameterised so callers can share the exact same structure.
 */
@Composable
fun StatReadout(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    labelIcon: SynaGlyphKind? = null,
    labelIconTint: Color = SynaGlowBright,
    labelColor: Color = SynaLost,
    labelSize: TextUnit = 11.sp,
    valueColor: Color = SynaTextHi,
    valueSize: TextUnit = 32.sp,
    valueWeight: FontWeight = FontWeight.Bold,
    valueFontFamily: FontFamily = FontFamily.SansSerif,
    unitColor: Color = SynaTextLo,
    unitSize: TextUnit = 12.sp,
    unitFontFamily: FontFamily = FontFamily.SansSerif,
    caption: String? = null,
    captionColor: Color = SynaLost,
    horizontal: Boolean = false,
) {
    if (horizontal) {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Label(label = label, labelIcon = labelIcon, tint = labelIconTint, color = labelColor, size = labelSize)
            Value(
                value = value,
                valueColor = valueColor,
                valueSize = valueSize,
                valueWeight = valueWeight,
                valueFontFamily = valueFontFamily,
                unit = unit,
                unitColor = unitColor,
                unitSize = unitSize,
                unitFontFamily = unitFontFamily,
                caption = caption,
                captionColor = captionColor,
            )
        }
    } else {
        Column(modifier) {
            Label(label = label, labelIcon = labelIcon, tint = labelIconTint, color = labelColor, size = labelSize)
            Value(
                value = value,
                valueColor = valueColor,
                valueSize = valueSize,
                valueWeight = valueWeight,
                valueFontFamily = valueFontFamily,
                unit = unit,
                unitColor = unitColor,
                unitSize = unitSize,
                unitFontFamily = unitFontFamily,
                caption = caption,
                captionColor = captionColor,
            )
        }
    }
}

@Composable
private fun Label(
    label: String,
    labelIcon: SynaGlyphKind?,
    tint: Color,
    color: Color,
    size: TextUnit,
) {
    Row(
        modifier = Modifier.padding(bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (labelIcon != null) {
            SynaGlyph(labelIcon, size = 15.dp, tint = tint)
        }
        Text(
            text = label,
            style = SynaType.Caption.copy(fontSize = size),
            color = color,
        )
    }
}

@Composable
private fun Value(
    value: String,
    valueColor: Color,
    valueSize: TextUnit,
    valueWeight: FontWeight,
    valueFontFamily: FontFamily,
    unit: String?,
    unitColor: Color,
    unitSize: TextUnit,
    unitFontFamily: FontFamily,
    caption: String?,
    captionColor: Color,
) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = value,
            style = SynaType.DisplayNumber.copy(
                fontSize = valueSize,
                lineHeight = (valueSize.value * 38f / 32f).sp,
                fontWeight = valueWeight,
                fontFamily = valueFontFamily,
            ),
            color = valueColor,
        )
        if (unit != null) {
            Text(
                text = unit,
                modifier = Modifier.padding(start = 6.dp, bottom = 4.dp),
                style = SynaType.MonoMeta.copy(fontSize = unitSize, fontFamily = unitFontFamily),
                color = unitColor,
            )
        }
        if (caption != null) {
            Text(
                text = caption,
                modifier = Modifier.padding(start = 6.dp, bottom = 5.dp),
                style = SynaType.Caption,
                color = captionColor,
                maxLines = 1,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF151922)
@Composable
private fun StatReadoutPreview() {
    SynaTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            StatReadout(
                label = "Distance",
                value = "84",
                unit = "m",
                caption = "±8 m",
            )
            StatReadout(
                label = "Bearing",
                value = "042",
                unit = "NE",
            )
        }
    }
}
