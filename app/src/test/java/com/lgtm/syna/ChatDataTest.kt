package com.lgtm.syna

import com.lgtm.core.data.model.DeliveryKey
import com.lgtm.core.data.model.DeliveryStatus
import com.lgtm.core.data.model.Message
import com.lgtm.core.data.model.MessageDelivery
import com.lgtm.core.data.model.MessageDirection
import com.lgtm.syna.ui.screen.chat.deliveryStatusFor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class ChatDataTest {

    @Test
    fun enqueuePersistsAnOutgoingMessageAndItsPendingDelivery() = runBlocking {
        val repository = FakeChatRepository()
        val friendId = UUID.randomUUID()

        val message = repository.enqueueDirectMessage(friendId, "Hello from the ridge")

        assertEquals(MessageDirection.OUT, message.direction)
        assertEquals("Hello from the ridge", message.bodyText)
        assertEquals(listOf(message), repository.observeDirectMessages(friendId).first())
        assertEquals(message, repository.observeLatestDirectMessages().first()[friendId])

        val delivery = repository.observeDirectDeliveries(friendId).first()
            .getValue(message.messageId)
        assertEquals(DeliveryStatus.PENDING, delivery.status)
        assertEquals(friendId, delivery.key.recipientFriendId)
        assertEquals(listOf("Hello from the ridge"), repository.enqueuedTexts)
    }

    @Test
    fun theLatestMapCountsThreadsNotIndividualMessages() = runBlocking {
        val repository = FakeChatRepository()
        val first = UUID.randomUUID()
        val second = UUID.randomUUID()

        repository.enqueueDirectMessage(first, "First thread, old message")
        repository.enqueueDirectMessage(first, "First thread, new message")
        repository.enqueueDirectMessage(second, "Second thread")

        val latest = repository.observeLatestDirectMessages().first()

        // Two conversations, three messages: the UI stat is a thread count.
        assertEquals(2, latest.size)
        assertEquals("First thread, new message", latest.getValue(first).bodyText)
    }

    @Test
    fun enqueueFailureIsSurfacedAndLeavesTheTimelineEmpty() = runBlocking {
        val repository = FakeChatRepository().apply {
            enqueueFailure = IllegalArgumentException("Contact does not exist")
        }
        val friendId = UUID.randomUUID()

        val result = runCatching {
            repository.enqueueDirectMessage(friendId, "Never stored")
        }

        assertTrue(result.isFailure)
        assertEquals("Contact does not exist", result.exceptionOrNull()?.message)
        assertTrue(repository.observeDirectMessages(friendId).first().isEmpty())
    }

    @Test
    fun anEmptyTimelineHasNoMessagesOrDeliveries() = runBlocking {
        val repository = FakeChatRepository()
        val friendId = UUID.randomUUID()

        assertTrue(repository.observeDirectMessages(friendId).first().isEmpty())
        assertTrue(repository.observeDirectDeliveries(friendId).first().isEmpty())
        assertTrue(repository.observeLatestDirectMessages().first().isEmpty())
    }

    @Test
    fun deliveryStatusMapsOnlyForOutgoingMessages() {
        val outgoing = outgoingMessage()
        val incoming = incomingMessage()
        val recipient = UUID.randomUUID()

        assertEquals(
            DeliveryStatus.PENDING,
            deliveryStatusFor(outgoing, mapOf(outgoing.messageId to delivery(outgoing, recipient, DeliveryStatus.PENDING))),
        )
        assertEquals(
            DeliveryStatus.SENT,
            deliveryStatusFor(outgoing, mapOf(outgoing.messageId to delivery(outgoing, recipient, DeliveryStatus.SENT))),
        )
        assertEquals(
            DeliveryStatus.DELIVERED,
            deliveryStatusFor(outgoing, mapOf(outgoing.messageId to delivery(outgoing, recipient, DeliveryStatus.DELIVERED))),
        )
        assertNull(deliveryStatusFor(outgoing, emptyMap()))
        assertNull(
            deliveryStatusFor(
                incoming,
                mapOf(incoming.messageId to delivery(incoming, recipient, DeliveryStatus.DELIVERED)),
            ),
        )
    }

    private fun outgoingMessage(): Message = Message(
        messageId = UUID.randomUUID(),
        conversationId = UUID.randomUUID(),
        direction = MessageDirection.OUT,
        bodyText = "Outgoing",
        sentAtMs = 1_000L,
        createdAtMs = 1_000L,
    )

    private fun incomingMessage(): Message = Message(
        messageId = UUID.randomUUID(),
        conversationId = UUID.randomUUID(),
        direction = MessageDirection.IN,
        bodyText = "Incoming",
        sentAtMs = 1_000L,
        createdAtMs = 1_000L,
        senderFriendId = UUID.randomUUID(),
        receivedAtMs = 1_000L,
    )

    private fun delivery(
        message: Message,
        recipient: UUID,
        status: DeliveryStatus,
    ): MessageDelivery = MessageDelivery(
        key = DeliveryKey(message.messageId, recipient),
        status = status,
        deliveredAtMs = if (status == DeliveryStatus.DELIVERED) 2_000L else null,
    )
}
