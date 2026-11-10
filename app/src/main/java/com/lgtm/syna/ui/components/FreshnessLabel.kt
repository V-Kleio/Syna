package com.lgtm.syna.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.util.Format

/** "Updated 12 seconds ago", or "Never shared" when there is no fix. */
@Composable
fun FreshnessLabel(
    fixTime: Long,
    now: Long = System.currentTimeMillis(),
    modifier: Modifier = Modifier,
) {
    val text = if (fixTime <= 0L) "Never shared" else "Updated ${Format.freshness(fixTime, now)}"
    Text(text, style = MaterialTheme.typography.bodySmall, color = SynaTextLo, modifier = modifier)
}

@Preview(showBackground = true)
@Composable
private fun FreshnessLabelPreview() {
    SynaTheme {
        FreshnessLabel(fixTime = System.currentTimeMillis() - 12_000L)
    }
}
