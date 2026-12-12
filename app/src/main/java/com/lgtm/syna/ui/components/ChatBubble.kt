package com.lgtm.syna.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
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
import com.lgtm.core.data.model.Message
import com.lgtm.syna.ui.media.AttachmentImageLoader
import com.lgtm.syna.ui.theme.SynaBubbleMine
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaTextMine
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.theme.SynaType
import java.util.UUID
import kotlinx.coroutines.launch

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
    deliveryStatus: DeliveryStatus? = null,
    timeLabel: String? = null,
    maxWidth: Dp? = null,
    onLongPress: (() -> Unit)? = null,
    highlighted: Boolean = false,
    attachments: List<Attachment> = emptyList(),
    onAttachmentClick: ((Attachment) -> Unit)? = null,
    imageLoader: AttachmentImageLoader? = null,
    onPhotoClick: ((Attachment) -> Unit)? = null,
    replyToMessageId: UUID? = null,
    replyToMessage: Message? = null,
    peerName: String = "",
    onReplyClick: (() -> Unit)? = null,
    onSwipeReply: (() -> Unit)? = null,
    audioPlayingId: UUID? = null,
    audioIsPlaying: Boolean = false,
    audioProgress: Float = 0f,
    audioPositionMs: Long = 0L,
    audioDurationMs: Long = 0L,
    onAudioSeek: ((Float) -> Unit)? = null,
    onAudioToggle: ((Attachment) -> Unit)? = null,
) {
    val bubbleShape = if (fromMe) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 4.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
    } else {
        RoundedCornerShape(topStart = 4.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
    }
    val photoOnly = replyToMessageId == null &&
        text.isEmpty() &&
        attachments.isNotEmpty() &&
        attachments.all { it.kind == AttachmentKind.PHOTO && it.status.isComplete() } &&
        imageLoader != null &&
        onPhotoClick != null
    var swipeOffset by remember { mutableStateOf(0f) }
    val swipeScope = rememberCoroutineScope()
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
    val swipeModifier = if (onSwipeReply != null) {
        Modifier.pointerInput(onSwipeReply) {
            var total = 0f
            detectHorizontalDragGestures(
                onDragStart = { total = 0f },
                onHorizontalDrag = { change, dragAmount ->
                    total = (total + dragAmount).coerceIn(0f, size.width * 0.36f)
                    swipeOffset = total
                    change.consume()
                },
                onDragEnd = {
                    if (total > size.width * 0.18f) onSwipeReply.invoke()
                    swipeScope.launch {
                        animate(
                            initialValue = swipeOffset,
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        ) { value, _ -> swipeOffset = value }
                    }
                },
                onDragCancel = {
                    swipeScope.launch {
                        animate(
                            initialValue = swipeOffset,
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        ) { value, _ -> swipeOffset = value }
                    }
                },
            )
        }
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { translationX = swipeOffset },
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
                modifier = longPressModifier.then(swipeModifier),
                shape = bubbleShape,
                color = when {
                    photoOnly -> Color.Transparent
                    fromMe -> SynaBubbleMine
                    else -> SynaSurface
                },
                border = if (!photoOnly && highlighted) BorderStroke(1.dp, SynaGlowBright) else null,
            ) {
                Column(
                    Modifier.padding(
                        horizontal = if (photoOnly) 0.dp else 16.dp,
                        vertical = if (photoOnly) 0.dp else 9.dp,
                    ),
                ) {
                    if (replyToMessageId != null) {
                        ReplyQuote(
                            message = replyToMessage,
                            peerName = peerName,
                            fromMe = fromMe,
                            onClick = onReplyClick,
                        )
                        if (attachments.isNotEmpty() || text.isNotEmpty()) Spacer(Modifier.height(4.dp))
                    }
                    attachments.forEachIndexed { index, attachment ->
                        if (attachment.kind == AttachmentKind.PHOTO &&
                            attachment.status.isComplete() &&
                            imageLoader != null &&
                            onPhotoClick != null
                        ) {
                            PhotoAttachmentRow(
                                attachment = attachment,
                                loader = imageLoader,
                                onOpen = { onPhotoClick(attachment) },
                            )
                        } else {
                            AttachmentRow(
                                attachment = attachment,
                                fromMe = fromMe,
                                onOpen = onAttachmentClick?.let { click -> { click(attachment) } },
                                audioActive = attachment.id == audioPlayingId,
                                audioPlaying = attachment.id == audioPlayingId && audioIsPlaying,
                                audioProgress = if (attachment.id == audioPlayingId) audioProgress else 0f,
                                audioPositionMs = if (attachment.id == audioPlayingId) audioPositionMs else 0L,
                                audioDurationMs = if (attachment.id == audioPlayingId) audioDurationMs else 0L,
                                onAudioSeek = onAudioSeek,
                                onAudioToggle = onAudioToggle?.let { toggle -> { toggle(attachment) } },
                            )
                        }
                        if (index != attachments.lastIndex) Spacer(Modifier.height(4.dp))
                    }
                    if (text.isNotEmpty()) {
                        if (attachments.isNotEmpty()) Spacer(Modifier.height(4.dp))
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
                    val status = deliveryStatus
                    if (fromMe && status != null) {
                        AnimatedContent(
                            targetState = status,
                            transitionSpec = {
                                (fadeIn(tween(140)) + scaleIn(initialScale = 0.9f, animationSpec = tween(140))) togetherWith
                                    (fadeOut(tween(100)) + scaleOut(targetScale = 0.9f, animationSpec = tween(100)))
                            },
                            contentAlignment = Alignment.Center,
                            label = "deliveryTick",
                        ) { state ->
                            when (state) {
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
}

@Composable
private fun PhotoAttachmentRow(
    attachment: Attachment,
    loader: AttachmentImageLoader,
    onOpen: () -> Unit,
) {
    var state by remember(attachment.id) { mutableStateOf<PhotoThumbnailState>(PhotoThumbnailState.Loading) }
    LaunchedEffect(attachment.id) {
        state = runCatching { loader.thumbnail(attachment.id) }
            .fold(
                onSuccess = { image ->
                    if (image == null) PhotoThumbnailState.Failed else PhotoThumbnailState.Ready(image)
                },
                onFailure = { PhotoThumbnailState.Failed },
            )
    }

    val stateValue = state
    val imageRatio = (stateValue as? PhotoThumbnailState.Ready)?.let { ready ->
        (ready.image.width.toFloat() / ready.image.height.toFloat()).coerceIn(0.72f, 1.78f)
    } ?: (4f / 3f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(imageRatio)
            .clip(RoundedCornerShape(12.dp))
            .background(SynaSurface)
            .clickable(onClick = onOpen)
            .semantics { contentDescription = "Open photo ${attachment.fileName}" },
        contentAlignment = Alignment.Center,
    ) {
        when (val current = stateValue) {
            PhotoThumbnailState.Loading -> CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = SynaGlowBright,
            )

            PhotoThumbnailState.Failed -> Text(
                text = "Photo unavailable",
                style = SynaType.Caption,
                color = SynaTextLo,
            )

            is PhotoThumbnailState.Ready -> Image(
                bitmap = current.image,
                contentDescription = attachment.fileName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private sealed interface PhotoThumbnailState {
    data object Loading : PhotoThumbnailState
    data class Ready(val image: ImageBitmap) : PhotoThumbnailState
    data object Failed : PhotoThumbnailState
}

private fun AttachmentStatus.isComplete(): Boolean =
    this == AttachmentStatus.SENT || this == AttachmentStatus.DELIVERED || this == AttachmentStatus.RECEIVED

@Composable
private fun AttachmentRow(
    attachment: Attachment,
    fromMe: Boolean,
    onOpen: (() -> Unit)?,
    audioActive: Boolean,
    audioPlaying: Boolean,
    audioProgress: Float,
    audioPositionMs: Long,
    audioDurationMs: Long,
    onAudioSeek: ((Float) -> Unit)?,
    onAudioToggle: (() -> Unit)?,
) {
    val openable = onOpen != null &&
        (attachment.status == AttachmentStatus.SENT || attachment.status == AttachmentStatus.DELIVERED ||
            attachment.status == AttachmentStatus.RECEIVED)
    val audio = attachment.kind == AttachmentKind.AUDIO && onAudioToggle != null && openable
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .then(
                    if (audio) {
                        Modifier
                    } else {
                        Modifier.clickable(enabled = openable) { onOpen?.invoke() }
                    },
                )
                .padding(vertical = 5.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .then(
                            if (audio) {
                                Modifier
                                    .clickable { onAudioToggle?.invoke() }
                                    .semantics {
                                        contentDescription = if (audioPlaying) {
                                            "Pause voice note"
                                        } else {
                                            "Play voice note"
                                        }
                                    }
                            } else {
                                Modifier
                            },
                        ),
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
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = attachment.fileName,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        color = if (fromMe) SynaTextMine else SynaTextHi,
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
            }
        }

        if (audio && audioActive && onAudioSeek != null) {
            AudioSeekBar(
                progress = audioProgress,
                positionMs = audioPositionMs,
                durationMs = audioDurationMs,
                onSeek = onAudioSeek,
            )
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

@Composable
private fun AudioSeekBar(
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    onSeek: (Float) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AudioSeekTrack(
            progress = progress,
            onSeek = onSeek,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "${audioTime(positionMs)} / ${audioTime(durationMs)}",
            style = SynaType.Caption,
            color = SynaTextLo,
            maxLines = 1,
        )
    }
}

@Composable
private fun AudioSeekTrack(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier
            .height(18.dp)
            .pointerInput(onSeek) {
                detectTapGestures { offset ->
                    if (size.width > 0) onSeek((offset.x / size.width).coerceIn(0f, 1f))
                }
            }
            .pointerInput(onSeek) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) onSeek((change.position.x / size.width).coerceIn(0f, 1f))
                }
            }
            .semantics { contentDescription = "Seek audio" },
    ) {
        val y = size.height / 2f
        val x = size.width * progress.coerceIn(0f, 1f)
        drawLine(
            color = SynaHairlineSoft,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        if (x > 0f) {
            drawLine(
                color = SynaGlowBright,
                start = Offset(0f, y),
                end = Offset(x, y),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        drawCircle(
            color = SynaGlowBright,
            radius = 4.dp.toPx(),
            center = Offset(x, y),
        )
    }
}

private fun audioTime(ms: Long): String {
    val seconds = (ms / 1000L).coerceAtLeast(0L)
    return String.format(java.util.Locale.US, "%d:%02d", seconds / 60L, seconds % 60L)
}

private fun attachmentCaption(attachment: Attachment): String {
    val kind = when (attachment.kind) {
        AttachmentKind.PHOTO -> "Photo"
        AttachmentKind.AUDIO -> "Audio"
        AttachmentKind.DOCUMENT -> "Document"
    }
    val size = formatBytes(attachment.byteSize)
    return if (attachment.status == AttachmentStatus.FAILED) {
        "$kind · $size · ${attachment.error ?: "failed"}"
    } else {
        "$kind · $size"
    }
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
