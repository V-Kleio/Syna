package com.lgtm.syna.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lgtm.core.data.model.Attachment
import com.lgtm.core.data.model.AttachmentKind
import com.lgtm.core.data.model.AttachmentStatus
import com.lgtm.core.data.model.DeliveryStatus
import com.lgtm.syna.ui.theme.SynaBubbleMine
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaTextMine
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.theme.SynaType
import java.util.UUID

/**
 * One Stitch chat message (PLAN.md §2.6).
 *
 * The bubble itself is 82 % wide at most; the timestamp and delivery ticks live
 * *outside* the bubble, below it, because that is how the design reads. Incoming
 * bubbles use [SynaSurface] with a 2 dp top-left corner, outgoing bubbles use
 * [SynaBubbleMine] with a 2 dp top-right corner.
 *
 * [deliveryStatus] only applies to outgoing messages: PENDING renders a queued
 * caption, SENT a single tick and DELIVERED a double tick. Null means incoming,
 * or an outgoing row whose delivery has not been observed yet.
 */
@Composable
fun ChatBubble(
    text: String,
    fromMe: Boolean,
    modifier: Modifier = Modifier,
    senderName: String? = null,
    deliveryStatus: DeliveryStatus? = null,
    timeLabel: String? = null,
    maxWidth: Dp? = null,
    onLongPress: (() -> Unit)? = null,
    highlighted: Boolean = false,
    attachments: List<Attachment> = emptyList(),
    onAttachmentClick: ((Attachment) -> Unit)? = null,
    audioPlayingId: UUID? = null,
    audioProgress: Float = 0f,
    onAudioToggle: ((Attachment) -> Unit)? = null,
) {
    val bubbleShape = if (fromMe) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 4.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
    } else {
        RoundedCornerShape(topStart = 4.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
    }
    val longPressModifier = if (onLongPress != null) {
        Modifier
            .pointerInput(onLongPress) {
                detectTapGestures(onLongPress = { onLongPress.invoke() })
            }
            .semantics {
                onLongClick(label = "Copy message") {
                    onLongPress.invoke()
                    true
                }
            }
    } else {
        Modifier
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (fromMe) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            modifier = if (maxWidth != null) {
                Modifier.widthIn(max = maxWidth)
            } else {
                Modifier.fillMaxWidth(0.82f)
            },
            horizontalAlignment = if (fromMe) Alignment.End else Alignment.Start,
        ) {
            Surface(
                modifier = longPressModifier,
                shape = bubbleShape,
                color = if (fromMe) SynaBubbleMine else SynaSurface,
                border = if (highlighted) BorderStroke(1.dp, SynaGlowBright) else null,
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 9.dp)) {
                    if (!fromMe && senderName != null) {
                        Text(
                            text = senderName,
                            modifier = Modifier.padding(bottom = 2.dp),
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = SynaTextLo,
                        )
                    }
                    attachments.forEachIndexed { index, attachment ->
                        AttachmentRow(
                            attachment = attachment,
                            onOpen = onAttachmentClick?.let { click -> { click(attachment) } },
                            audioPlaying = attachment.id == audioPlayingId,
                            audioProgress = if (attachment.id == audioPlayingId) audioProgress else 0f,
                            onAudioToggle = onAudioToggle?.let { toggle -> { toggle(attachment) } },
                        )
                        if (index != attachments.lastIndex) Spacer(Modifier.height(4.dp))
                    }
                    if (text.isNotEmpty()) {
                        Text(
                            text = text,
                            fontSize = 15.sp,
                            lineHeight = 24.sp,
                            color = if (fromMe) SynaTextMine else SynaTextHi,
                        )
                    }
                }
            }
            if (timeLabel != null || (fromMe && deliveryStatus != null)) {
                Row(
                    modifier = Modifier.padding(top = 4.dp, start = 6.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (timeLabel != null) {
                        Text(
                            text = timeLabel,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = SynaTextLo,
                        )
                    }
                    if (fromMe && deliveryStatus != null) {
                        when (deliveryStatus) {
                            DeliveryStatus.PENDING -> Text(
                                text = "Queued",
                                style = SynaType.LabelCodeSm,
                                color = SynaTextLo,
                            )
                            DeliveryStatus.SENT -> SynaGlyph(
                                kind = SynaGlyphKind.Done,
                                size = 14.dp,
                                tint = SynaGlowBright,
                            )
                            DeliveryStatus.DELIVERED -> SynaGlyph(
                                kind = SynaGlyphKind.DoneAll,
                                size = 14.dp,
                                tint = SynaGlowBright,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentRow(
    attachment: Attachment,
    onOpen: (() -> Unit)?,
    audioPlaying: Boolean,
    audioProgress: Float,
    onAudioToggle: (() -> Unit)?,
) {
    val openable = onOpen != null &&
        (attachment.status == AttachmentStatus.SENT || attachment.status == AttachmentStatus.DELIVERED ||
            attachment.status == AttachmentStatus.RECEIVED)
    val audio = attachment.kind == AttachmentKind.AUDIO && onAudioToggle != null && openable
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SynaSurfaceHigh)
            .clickable(enabled = audio || openable) {
                if (audio) onAudioToggle?.invoke() else onOpen?.invoke()
            }
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SynaSurface),
                contentAlignment = Alignment.Center,
            ) {
                if (audio) {
                    SynaGlyph(
                        kind = if (audioPlaying) SynaGlyphKind.Pause else SynaGlyphKind.Play,
                        size = 18.dp,
                        tint = SynaGlowBright,
                    )
                } else {
                    SynaGlyph(
                        kind = when (attachment.kind) {
                            AttachmentKind.PHOTO -> SynaGlyphKind.Folder
                            AttachmentKind.AUDIO -> SynaGlyphKind.Volume
                            AttachmentKind.DOCUMENT -> SynaGlyphKind.Attach
                        },
                        size = 18.dp,
                        tint = SynaGlowBright,
                    )
                }
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = attachment.fileName,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    color = SynaTextHi,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = attachmentCaption(attachment),
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = SynaTextLo,
                    maxLines = 2,
                )
            }
            if (openable) {
                SynaGlyph(SynaGlyphKind.ChevronRight, size = 16.dp, tint = SynaTextLo)
            }
        }
        if (audio && audioPlaying) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(SynaHairlineSoft),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(audioProgress.coerceIn(0f, 1f))
                        .height(3.dp)
                        .background(SynaGlowBright),
                )
            }
        } else if ((attachment.status == AttachmentStatus.PENDING || attachment.status == AttachmentStatus.RECEIVING) &&
            attachment.progress > 0f
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(SynaHairlineSoft),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(attachment.progress)
                        .height(3.dp)
                        .background(SynaGlowBright),
                )
            }
        }
    }
}

private fun attachmentCaption(attachment: Attachment): String {
    val kind = when (attachment.kind) {
        AttachmentKind.PHOTO -> "Photo"
        AttachmentKind.AUDIO -> "Audio"
        AttachmentKind.DOCUMENT -> "Document"
    }
    val state = when (attachment.status) {
        AttachmentStatus.PENDING -> "queued"
        AttachmentStatus.SENT -> "sent"
        AttachmentStatus.DELIVERED -> "delivered"
        AttachmentStatus.RECEIVING -> "receiving"
        AttachmentStatus.RECEIVED -> "received"
        AttachmentStatus.FAILED -> attachment.error ?: "failed"
    }
    return "$kind · ${formatBytes(attachment.byteSize)} · $state"
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024 -> String.format("%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

@Preview(showBackground = true, backgroundColor = 0xFF151922)
@Composable
private fun ChatBubblePreview() {
    SynaTheme {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChatBubble(
                text = "Hey Elena, made it past the timberline. Radio silence on cell towers.",
                fromMe = false,
                senderName = "Rafael",
                timeLabel = "16:40",
            )
            ChatBubble(
                text = "Same here, fully offline. Mesh hopped through Ahsan's beacon.",
                fromMe = true,
                deliveryStatus = DeliveryStatus.DELIVERED,
                timeLabel = "16:41",
            )
            ChatBubble(
                text = "Queued until the next hop comes back.",
                fromMe = true,
                deliveryStatus = DeliveryStatus.PENDING,
                timeLabel = "16:42",
            )
        }
    }
}
