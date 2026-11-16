package com.lgtm.syna.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.Format

/**
 * "Updated 12 seconds ago", or "Never shared" when there is no fix.
 *
 * [compact] switches to the finder's 10 sp mono line built from
 * [Format.shortAgo]; [suffix] is appended after a middot, e.g. "Direct P2P link".
 */
@Composable
fun FreshnessLabel(
    fixTime: Long,
    now: Long = System.currentTimeMillis(),
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    suffix: String? = null,
) {
    if (compact) {
        val line = buildString {
            append("Updated ")
            append(Format.shortAgo(fixTime, now))
            if (suffix != null) {
                append(" · ")
                append(suffix)
            }
        }
        Text(text = line, style = SynaType.LabelCodeSm, color = SynaTextLo, modifier = modifier)
    } else {
        val text = if (fixTime <= 0L) "Never shared" else "Updated ${Format.freshness(fixTime, now)}"
        Text(text = text, style = SynaType.LabelCodeSm, color = SynaTextLo, modifier = modifier)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF151922)
@Composable
private fun FreshnessLabelPreview() {
    SynaTheme {
        FreshnessLabel(fixTime = System.currentTimeMillis() - 12_000L)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF151922)
@Composable
private fun FreshnessLabelCompactPreview() {
    SynaTheme {
        FreshnessLabel(
            fixTime = System.currentTimeMillis() - 12_000L,
            compact = true,
            suffix = "Direct P2P link",
        )
    }
}
