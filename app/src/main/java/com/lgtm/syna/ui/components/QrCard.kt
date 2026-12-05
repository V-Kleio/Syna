package com.lgtm.syna.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.qrImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A real, scannable QR code. The card is intentionally light: QR scanners need a
 * white quiet zone and dark modules more than they need to match the dark chrome.
 */
@Composable
fun QrCard(
    payload: String,
    modifier: Modifier = Modifier,
    header: String? = null,
) {
    val qr by produceState<ImageBitmap?>(initialValue = null, payload) {
        value = withContext(Dispatchers.Default) { qrImageBitmap(payload) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFFF2F5F9))
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!header.isNullOrBlank()) {
            Text(
                text = header,
                modifier = Modifier.fillMaxWidth(),
                style = SynaType.Title,
                color = Color(0xFF0B0E14),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val image = qr
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = "Pairing QR code",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .padding(4.dp),
            )
        } else {
            Text(
                text = "Could not render this code. Use Copy code instead.",
                style = SynaType.Caption,
                color = Color(0xFF0B0E14),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0E14)
@Composable
private fun QrCardPreview() {
    SynaTheme {
        QrCard(
            payload = "syna:v1:ab12cd34ef567890:mina",
            header = "Mina",
        )
    }
}
