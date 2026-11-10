package com.lgtm.syna.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTheme

/**
 * Placeholder until ZXing / ML Kit lands (W2): renders the QR payload as monospace
 * text so the pairing screen is buildable now. Swap the body for a real QR image.
 */
@Composable
fun QrCard(payload: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(16.dp), color = SynaSurfaceHigh) {
        Text(
            payload,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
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
