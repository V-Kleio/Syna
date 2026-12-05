package com.lgtm.syna.ui.screen.search

import com.lgtm.core.data.model.Friend
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.model.Message
import com.lgtm.core.data.model.MessageDirection
import com.lgtm.core.model.PeerId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class SearchLatestTest {

    private val friendId = UUID.randomUUID()
    private val contact = FriendContact(
        friend = Friend(friendId = friendId, displayName = "Mina", addedAtMs = 0L),
        activePeerId = PeerId("peer:mina"),
    )

    @Test
    fun theLatestMessageBodyMatchesAndCarriesTheFriendId() {
        val latest = outgoing("Meet me at the north junction")

        val groups = searchLatest("north", listOf(contact), mapOf(friendId to latest))

        val hit = groups.single().hits.single()
        assertEquals(friendId, hit.friendId)
        assertEquals(contact.activePeerId, hit.activePeerId)
        assertTrue(hit.fromMe)
    }

    @Test
    fun aContactNameMatchesEvenWithoutAMessageHit() {
        val groups = searchLatest("mina", listOf(contact), emptyMap())

        val hit = groups.single().hits.single()
        assertEquals(friendId, hit.friendId)
        assertEquals("No messages yet", hit.snippet)
    }

    @Test
    fun onlyTheLatestMessagePerContactIsSearchable() {
        val latest = outgoing("Battery is low")

        val groups = searchLatest("north", listOf(contact), mapOf(friendId to latest))

        assertTrue(groups.isEmpty())
    }

    private fun outgoing(text: String): Message = Message(
        messageId = UUID.randomUUID(),
        conversationId = friendId,
        direction = MessageDirection.OUT,
        bodyText = text,
        sentAtMs = 1_000L,
        createdAtMs = 1_000L,
    )
}
