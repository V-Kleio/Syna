package com.lgtm.syna.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaSurfaceLow
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.theme.SynaType

/**
 * Placeholder until ZXing / ML Kit lands (W2): renders the QR payload as monospace
 * text so the pairing screen is buildable now. Swap the body for a real QR image.
 *
 * Minimal: one quiet surface plus at most one hairline — no shadow, no fill stack.
 */
@Composable
fun QrCard(payload: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = SynaSurfaceLow,
        border = BorderStroke(1.dp, SynaHairlineSoft),
    ) {
        Text(
            text = payload,
            style = SynaType.MonoMeta,
            color = SynaTextHi,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun QrCardPreview() {
    SynaTheme { QrCard(payload = "syna:v1:ab12cd34ef567890:mina") }
}
