package com.lgtm.syna.ui.pairing

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lgtm.syna.pairing.PairingUiState
import com.lgtm.syna.radio.RadioState
import com.lgtm.syna.ui.components.RadioIssueDialog
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import java.util.UUID

/**
 * The one pairing modal. Its content changes with [PairingUiState]; the shell
 * stays the same so waiting, incoming, success and cancelled states feel like
 * one continuous flow rather than four unrelated dialogs.
 */
@Composable
fun PairingOverlay(
    state: PairingUiState,
    visible: Boolean,
    radioState: RadioState,
    onDismiss: () -> Unit,
    onRadioRefresh: () -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onCancel: () -> Unit,
    onCloseStatus: () -> Unit,
    onChat: (UUID) -> Unit,
    onHome: () -> Unit,
) {
    if (visible && state !is PairingUiState.Idle) {
        if (radioState !is RadioState.Ready &&
            (state is PairingUiState.Waiting || state is PairingUiState.Error)
        ) {
            RadioIssueDialog(
                state = radioState,
                onDismiss = onDismiss,
                onRefresh = onRadioRefresh,
                extraActionLabel = "Cancel request",
                onExtraAction = onCancel,
            )
        } else {
            PairingStatusDialog(
                state = state,
                onDismiss = if (state is PairingUiState.Waiting || state is PairingUiState.Incoming) {
                    onDismiss
                } else {
                    onCloseStatus
                },
                onAccept = onAccept,
                onDecline = onDecline,
                onCancel = onCancel,
                onCloseStatus = onCloseStatus,
                onChat = onChat,
                onHome = onHome,
            )
        }
    }
}

@Composable
private fun PairingStatusDialog(
    state: PairingUiState,
    onDismiss: () -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onCancel: () -> Unit,
    onCloseStatus: () -> Unit,
    onChat: (UUID) -> Unit,
    onHome: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = SynaSurface,
                tonalElevation = 0.dp,
            ) {
                Column(
                    Modifier.padding(horizontal = 24.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when (state) {
                        PairingUiState.Idle -> Unit

                        is PairingUiState.Waiting -> WaitingContent(
                            name = state.contact.friend.displayName,
                            requestSent = state.requestSent,
                            onCancel = onCancel,
                            onClose = onDismiss,
                        )

                        is PairingUiState.Incoming -> IncomingContent(
                            name = state.request.displayName,
                            onAccept = onAccept,
                            onDecline = onDecline,
                        )

                        is PairingUiState.Accepted -> AcceptedContent(
                            name = state.contact.friend.displayName,
                            friendId = state.contact.friend.friendId,
                            onChat = onChat,
                            onHome = onHome,
                        )

                        is PairingUiState.Declined -> StatusContent(
                            title = "Request declined",
                            body = if (state.byMe) {
                                "You declined the request from ${state.name}."
                            } else {
                                "${state.name} declined your pairing request."
                            },
                            onClose = onCloseStatus,
                        )

                        is PairingUiState.Cancelled -> StatusContent(
                            title = "Pairing cancelled",
                            body = if (state.byMe) {
                                "Your request to ${state.name} was cancelled."
                            } else {
                                "${state.name} cancelled the pairing request."
                            },
                            onClose = onCloseStatus,
                        )

                        is PairingUiState.Expired -> StatusContent(
                            title = "No response",
                            body = "${state.name} did not respond. Scan again when they are nearby.",
                            onClose = onCloseStatus,
                        )

                        is PairingUiState.Error -> StatusContent(
                            title = "Pairing failed",
                            body = state.message,
                            onClose = onCloseStatus,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WaitingContent(
    name: String,
    requestSent: Boolean,
    onCancel: () -> Unit,
    onClose: () -> Unit,
) {
    CircularProgressIndicator(
        modifier = Modifier.size(30.dp),
        color = SynaGlowBright,
        strokeWidth = 2.5.dp,
    )
    Spacer(Modifier.height(18.dp))
    Text(
        text = "Waiting for $name",
        style = SynaType.HeadlineSm,
        color = SynaTextHi,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = if (requestSent) {
            "They need to accept the request on their phone."
        } else {
            "Keep both phones nearby. The request will be sent when $name appears."
        },
        style = SynaType.BodyMd,
        color = SynaTextLo,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(22.dp))
    PrimaryAction(label = "Cancel request", onClick = onCancel, destructive = true)
    TextButton(onClick = onClose) { Text("Close", color = SynaTextLo) }
}

@Composable
private fun IncomingContent(
    name: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    Box(
        Modifier
            .size(58.dp)
            .clip(CircleShape)
            .background(SynaSurfaceHigh),
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(SynaGlyphKind.Group, size = 24.dp, tint = SynaGlowBright)
    }
    Spacer(Modifier.height(18.dp))
    Text(
        text = "Pair with $name?",
        style = SynaType.HeadlineSm,
        color = SynaTextHi,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = "Accepting adds each other as contacts. It does not share your location.",
        style = SynaType.BodyMd,
        color = SynaTextLo,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(22.dp))
    PrimaryAction(label = "Accept", onClick = onAccept)
    TextButton(onClick = onDecline) { Text("Decline", color = SynaTextLo) }
}

@Composable
private fun AcceptedContent(
    name: String,
    friendId: UUID,
    onChat: (UUID) -> Unit,
    onHome: () -> Unit,
) {
    PairingSuccessMark()
    Spacer(Modifier.height(16.dp))
    Text(
        text = "Paired with $name",
        style = SynaType.HeadlineSm,
        color = SynaTextHi,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = "You can start chatting now.",
        style = SynaType.BodyMd,
        color = SynaTextLo,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(22.dp))
    PrimaryAction(label = "Chat with $name", onClick = { onChat(friendId) })
    TextButton(onClick = onHome) { Text("Go to Home", color = SynaTextLo) }
}

@Composable
private fun StatusContent(
    title: String,
    body: String,
    onClose: () -> Unit,
) {
    Text(
        text = title,
        style = SynaType.HeadlineSm,
        color = SynaTextHi,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = body,
        style = SynaType.BodyMd,
        color = SynaTextLo,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(22.dp))
    PrimaryAction(label = "Close", onClick = onClose)
}

@Composable
private fun PrimaryAction(
    label: String,
    onClick: () -> Unit,
    destructive: Boolean = false,
) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (destructive) SynaSurfaceHigh else SynaGlowBright,
            contentColor = if (destructive) SynaDanger else SynaOnBrightTeal,
        ),
    ) {
        Text(label, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Minimal success mark: the ring closes, then the check draws in. No confetti,
 * no bouncing card, just one short confirmation.
 */
@Composable
private fun PairingSuccessMark() {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 720, easing = FastOutSlowInEasing))
    }
    androidx.compose.foundation.Canvas(Modifier.size(76.dp)) {
        val center = this.center
        val radius = size.minDimension / 2f - 2.dp.toPx()
        val ring = progress.value.coerceIn(0f, 1f)
        drawCircle(
            color = SynaGlowBright.copy(alpha = 0.14f),
            radius = radius,
            center = center,
        )
        drawArc(
            color = SynaGlowBright,
            startAngle = -90f,
            sweepAngle = 360f * ring,
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(center.x - radius, center.y - radius),
            size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
        )
        val check = progress.value.coerceIn(0f, 1f)
        if (check > 0.42f) {
            val t = (check - 0.42f) / 0.58f
            val path = Path().apply {
                moveTo(center.x - radius * 0.42f, center.y + radius * 0.02f)
                lineTo(center.x - radius * 0.10f, center.y + radius * 0.32f)
                lineTo(center.x + radius * 0.46f, center.y - radius * 0.28f)
            }
            drawPath(
                path = path,
                color = SynaGlowBright.copy(alpha = t.coerceIn(0f, 1f)),
                style = Stroke(
                    width = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}

/** Persistent, small reminder that a request is still waiting after the modal closes. */
@Composable
fun PairingWaitingChip(
    state: PairingUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = when (state) {
        is PairingUiState.Waiting -> "Waiting for ${state.contact.friend.displayName}"
        is PairingUiState.Incoming -> "Pair request from ${state.request.displayName}"
        else -> return
    }
    Surface(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = SynaSurfaceHigh.copy(alpha = 0.97f),
        tonalElevation = 0.dp,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                color = SynaGlowBright,
                strokeWidth = 2.dp,
            )
            Text(
                text = label,
                style = SynaType.Caption.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                color = SynaTextHi,
            )
        }
    }
}
