package com.lgtm.syna.dev

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lgtm.core.data.ModuleWiring
import com.lgtm.core.data.model.Friend
import com.lgtm.core.data.model.MessageDirection
import com.lgtm.core.network.api.Outgoing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Date
import java.util.TimeZone

@Composable
internal fun ChatTestControls(friend: Friend) {
    val context = LocalContext.current
    val chat = remember(context.applicationContext) { ModuleWiring.chat(context) }
    val deliveries = remember(context.applicationContext) { ModuleWiring.deliveries(context) }
    val timeline = remember(chat, friend.friendId) { chat.observeDirectMessages(friend.friendId) }
    val statuses = remember(deliveries, friend.friendId) { deliveries.observeDirectDeliveries(friend.friendId) }
    val messages by timeline.collectAsState(initial = emptyList())
    val deliveryByMessage by statuses.collectAsState(initial = emptyMap())
    val configuration = LocalConfiguration.current
    val timeZone = TimeZone.getDefault()
    val timeFormat = remember(context, configuration, timeZone.id, DateFormat.is24HourFormat(context)) {
        DateFormat.getTimeFormat(context).apply { this.timeZone = timeZone }
    }
    val secondsFormat = remember(configuration) {
        NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }
    }
    val scope = rememberCoroutineScope()
    var draft by remember(friend.friendId) { mutableStateOf("") }
    var sending by remember(friend.friendId) { mutableStateOf(false) }
    var error by remember(friend.friendId) { mutableStateOf<String?>(null) }

    HorizontalDivider()
    Text("Chat with ${friend.displayName}", style = MaterialTheme.typography.titleMedium)
    if (messages.isEmpty()) Text("No messages yet")
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val bubbleWidth = maxWidth * 0.82f
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            messages.forEach { message ->
                val outgoing = message.direction == MessageDirection.OUT
                val delivery = if (outgoing) deliveryByMessage[message.messageId] else null
                val lastAttempt = delivery?.lastAttemptAtMs
                val acknowledgedAt = delivery?.deliveredAtMs
                val ackTime = if (lastAttempt != null && acknowledgedAt != null && acknowledgedAt >= lastAttempt) {
                    secondsFormat.format((acknowledgedAt - lastAttempt) / 1000.0)
                } else null
                val details = buildList {
                    add(timeFormat.format(Date(message.sentAtMs)))
                    delivery?.let { add("${it.status} · attempts: ${it.attemptCount}") }
                }.joinToString(" · ")

                Box(
                    Modifier.fillMaxWidth(),
                    contentAlignment = if (outgoing) Alignment.CenterEnd else Alignment.CenterStart,
                ) {
                    Surface(
                        modifier = Modifier.widthIn(max = bubbleWidth),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(message.bodyText)
                            Text(details, style = MaterialTheme.typography.bodySmall)
                            ackTime?.let { Text("Attempt → ACK: $it s", style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
        }
    }
    OutlinedTextField(
        draft, { draft = it }, Modifier.fillMaxWidth(), label = { Text("Message") }, enabled = !sending,
    )
    Button(enabled = !sending && draft.isNotBlank() && draft.length <= Outgoing.Chat.MAX_CHAT_CHARS, onClick = {
        sending = true
        error = null
        val text = draft
        scope.launch {
            try {
                chat.enqueueDirectMessage(friend.friendId, text)
                draft = ""
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                error = "Could not save the message. Try again."
            } finally {
                sending = false
            }
        }
    }) { Text("Send") }
    if (draft.length > Outgoing.Chat.MAX_CHAT_CHARS) Text("Use 4000 characters or fewer.")
    error?.let { Text(it) }
}
