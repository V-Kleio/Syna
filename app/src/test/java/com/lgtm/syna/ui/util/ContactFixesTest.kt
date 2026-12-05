package com.lgtm.syna.ui.util

import com.lgtm.core.data.model.Friend
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.model.FriendLastLocation
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PeerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class ContactFixesTest {

    private fun contact(friendId: UUID, peer: String): FriendContact = FriendContact(
        friend = Friend(friendId = friendId, displayName = peer, addedAtMs = 0L),
        activePeerId = PeerId(peer),
    )

    private fun fix(lat: Double): GeoFix = GeoFix(lat = lat, lon = 127.0, accuracyM = 5f, fixTime = 1_000L)

    private fun location(friendId: UUID, lat: Double) = FriendLastLocation(
        friendId = friendId,
        fix = fix(lat),
        receivedAtMs = 2_000L,
    )

    @Test
    fun aFixIsJoinedByFriendIdNotByPeerId() {
        val friendId = UUID.randomUUID()
        val contact = contact(friendId, "peer:mina")
        val saved = location(friendId, 37.5)

        assertEquals(saved.fix, contact.fixIn(mapOf(friendId to saved)))

        val wrongKey = UUID.nameUUIDFromBytes(contact.activePeerId.value.toByteArray())
        assertNull(contact.fixIn(mapOf(wrongKey to saved)))
    }

    @Test
    fun onlyLivePresenceContributesAFix() {
        val live = contact(UUID.randomUUID(), "peer:live")
        val lost = contact(UUID.randomUUID(), "peer:lost")
        val unknown = contact(UUID.randomUUID(), "peer:unknown")
        val contacts = listOf(live, lost, unknown)
        val locations = mapOf(
            live.friend.friendId to location(live.friend.friendId, 37.51),
            lost.friend.friendId to location(lost.friend.friendId, 37.52),
            unknown.friend.friendId to location(unknown.friend.friendId, 37.53),
        )
        val peers = mapOf(
            live.activePeerId to PeerState.SECURED,
            lost.activePeerId to PeerState.LOST,
        )

        val fixes = liveContactFixes(contacts, locations, peers)

        assertEquals(1, fixes.size)
        assertEquals(locations.getValue(live.friend.friendId).fix, fixes.single())
        assertTrue(fixes.none { it == locations.getValue(lost.friend.friendId).fix })
    }
}
