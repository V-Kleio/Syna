package com.lgtm.syna.ui.screen.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.lgtm.core.data.model.Message
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.components.replyAuthorName
import com.lgtm.syna.ui.components.replyPreviewText
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType

@Composable
internal fun MessageActionsDialog(
    message: Message,
    peerName: String,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.width(320.dp),
            shape = RoundedCornerShape(20.dp),
            color = SynaSurfaceHigh,
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = replyAuthorName(message, peerName, fromMe = false),
                    style = SynaType.Label,
                    color = SynaGlowBright,
                    maxLines = 1,
                )
                Text(
                    text = replyPreviewText(message),
                    modifier = Modifier.padding(top = 3.dp),
                    style = SynaType.Body,
                    color = SynaTextHi,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(14.dp))
                ActionRow(
                    label = "Reply",
                    kind = SynaGlyphKind.ChatOutline,
                    onClick = onReply,
                )
                if (message.bodyText.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    ActionRow(
                        label = "Copy",
                        kind = SynaGlyphKind.Copy,
                        onClick = onCopy,
                    )
                }
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text("Cancel", color = SynaTextLo)
                }
            }
        }
    }
}

@Composable
private fun ActionRow(
    label: String,
    kind: SynaGlyphKind,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            SynaGlyph(kind, size = 18.dp, tint = SynaTextHi)
        }
        Text(label, style = SynaType.Body, color = SynaTextHi)
    }
}
