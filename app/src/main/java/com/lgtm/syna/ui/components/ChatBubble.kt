package com.lgtm.syna.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaTheme

/**
 * One chat message: mine right + teal, theirs left + dark surface.
 * [delivered] only applies to outgoing messages; null = incoming (no ticks).
 */
@Composable
fun ChatBubble(
    text: String,
    fromMe: Boolean,
    modifier: Modifier = Modifier,
    senderName: String? = null,
    delivered: Boolean? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (fromMe) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (fromMe) SynaGlow else SynaSurfaceHigh,
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!fromMe && senderName != null) {
                    Text(senderName, style = MaterialTheme.typography.labelSmall, color = SynaTextLo)
                }
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (fromMe) SynaBg else SynaTextHi,
                )
                if (fromMe && delivered != null) {
                    Text(
                        if (delivered) "✓✓ delivered" else "✓ sent",
                        style = MaterialTheme.typography.labelSmall,
                        color = SynaBg.copy(alpha = 0.75f),
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ChatBubblePreview() {
    SynaTheme {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChatBubble(text = "At the trail fork.", fromMe = false, senderName = "Mina")
            ChatBubble(text = "On my way.", fromMe = true, delivered = true)
        }
    }
}
