package com.lgtm.syna.ui.debug

import com.lgtm.core.data.model.DeliveryStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class MockChatStoreTest {

    @Test
    fun sendingTextAppendsTheMessageAndSimulatesDelivery() = runTest {
        val friendId = UUID.randomUUID()
        val store = MockChatStore(backgroundScope, friendId)
        val before = store.observeDirectMessages(friendId).first().size

        val message = store.enqueueDirectMessage(friendId, "Hello from the mock")
        val after = store.observeDirectMessages(friendId).first()

        assertEquals(before + 1, after.size)
        assertEquals("Hello from the mock", message.bodyText)
        assertEquals(
            DeliveryStatus.PENDING,
            store.observeDirectDeliveries(friendId).first()[message.messageId]?.status,
        )

        advanceTimeBy(700)
        runCurrent()
        assertEquals(
            DeliveryStatus.SENT,
            store.observeDirectDeliveries(friendId).first()[message.messageId]?.status,
        )

        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(
            DeliveryStatus.DELIVERED,
            store.observeDirectDeliveries(friendId).first()[message.messageId]?.status,
        )
    }

    @Test
    fun searchFindsSeededAndTypedMessages() = runTest {
        val friendId = UUID.randomUUID()
        val store = MockChatStore(backgroundScope, friendId)
        store.enqueueDirectMessage(friendId, "A searchable line")

        val page = store.searchMessages("searchable").first()

        assertTrue(page.hits.any { it.message.bodyText == "A searchable line" })
        assertEquals(1, page.totalMessages)
    }
}
