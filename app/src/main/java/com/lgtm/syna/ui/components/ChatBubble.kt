package com.lgtm.syna.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lgtm.core.data.model.DeliveryStatus
import com.lgtm.syna.ui.theme.SynaBubbleMine
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaTextMine
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.theme.SynaType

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
) {
    val bubbleShape = if (fromMe) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 2.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
    } else {
        RoundedCornerShape(topStart = 2.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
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
                border = if (fromMe) {
                    BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
                } else {
                    BorderStroke(1.dp, SynaHairlineSoft)
                },
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    if (!fromMe && senderName != null) {
                        Text(
                            text = senderName,
                            modifier = Modifier.padding(bottom = 2.dp),
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = SynaTextLo,
                        )
                    }
                    Text(
                        text = text,
                        fontSize = 15.sp,
                        lineHeight = 24.sp,
                        color = if (fromMe) SynaTextMine else SynaTextHi,
                    )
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
