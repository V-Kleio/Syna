package com.lgtm.syna.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lgtm.core.data.model.AttachmentKind
import com.lgtm.core.data.model.Message
import com.lgtm.core.data.model.MessageDirection
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType

@Composable
internal fun ReplyQuote(
    message: Message?,
    peerName: String,
    fromMe: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = if (fromMe) 0.06f else 0.04f))
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(horizontal = 8.dp, vertical = 7.dp),
    ) {
        Box(
            Modifier
                .width(2.dp)
                .height(30.dp)
                .background(SynaGlowBright, RoundedCornerShape(1.dp)),
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = replyAuthorName(message, peerName, fromMe),
                style = SynaType.Label,
                color = SynaGlowBright,
                maxLines = 1,
            )
            Text(
                text = replyPreviewText(message),
                style = SynaType.Caption,
                color = if (message == null) SynaTextLo else SynaTextHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun replyAuthorName(message: Message?, peerName: String, fromMe: Boolean): String = when {
    message == null -> "Message"
    message.direction == MessageDirection.OUT -> "You"
    fromMe -> peerName.ifBlank { "Them" }
    else -> peerName.ifBlank { "Them" }
}

internal fun replyPreviewText(message: Message?): String {
    if (message == null) return "Original message unavailable"
    if (message.bodyText.isNotBlank()) return message.bodyText
    val attachment = message.attachments.firstOrNull() ?: return "Message"
    return when (attachment.kind) {
        AttachmentKind.PHOTO -> "Photo"
        AttachmentKind.AUDIO -> "Voice note"
        AttachmentKind.DOCUMENT -> attachment.fileName
    }
}
