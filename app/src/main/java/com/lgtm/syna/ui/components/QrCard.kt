package com.lgtm.syna.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.theme.SynaType

/**
 * Placeholder until ZXing / ML Kit lands (W2): renders the QR payload as monospace
 * text so the pairing screen is buildable now. Swap the body for a real QR image.
 *
 * Minimal: one flat surface, no border, no nested fills. The label and helper are
 * captions; the payload is the only mono text.
 */
@Composable
fun QrCard(payload: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(SynaSurface)
            .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "PAIRING CODE",
            style = SynaType.Caption,
            color = SynaTealMuted,
        )
        Text(
            text = payload,
            style = SynaType.MonoMeta,
            color = SynaTextHi,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Copy this code to the other device",
            style = SynaType.Caption,
            color = SynaTextLo,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0E14)
@Composable
private fun QrCardPreview() {
    SynaTheme { QrCard(payload = "syna:v1:ab12cd34ef567890:mina") }
}
