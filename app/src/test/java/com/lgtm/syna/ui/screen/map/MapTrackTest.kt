package com.lgtm.syna.ui.screen.map

import com.lgtm.core.data.model.Friend
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PeerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class MapTrackTest {

    private fun contact(name: String, peer: String) = FriendContact(
        friend = Friend(
            friendId = UUID.nameUUIDFromBytes(peer.toByteArray()),
            displayName = name,
            addedAtMs = 0L,
        ),
        activePeerId = PeerId(peer),
    )

    private val friends = listOf(
        contact("Mina", "friend:mina"),
        contact("Joon", "friend:joon"),
    )
    private val mine = GeoFix(lat = 37.6580, lon = 126.9770, accuracyM = 6f, fixTime = 1_000L)
    private val peerFix = GeoFix(lat = 37.6590, lon = 126.9780, accuracyM = 8f, fixTime = 2_000L)

    @Test
    fun unknownPeerIsNotResolved() {
        val peer = PeerId("not-a-known-friend")

        val tracked = resolveTrackedPeer(
            peerId = peer,
            my = mine,
            friends = friends,
            locations = mapOf(peer to peerFix),
            peers = mapOf(peer to PeerState.SECURED),
        )

        assertNull(tracked)
    }

    @Test
    fun knownPeerWithBothFixesHasDistanceAndBearing() {
        val friend = friends.first()

        val tracked = resolveTrackedPeer(
            peerId = friend.activePeerId,
            my = mine,
            friends = friends,
            locations = mapOf(friend.activePeerId to peerFix),
            peers = mapOf(friend.activePeerId to PeerState.SECURED),
        )

        assertNotNull(tracked)
        tracked as TrackedPeer
        assertEquals(friend.activePeerId, tracked.contact.activePeerId)
        assertEquals(PeerState.SECURED, tracked.state)
        assertTrue(tracked.hasFix)
        assertNotNull(tracked.distanceMeters)
        assertNotNull(tracked.bearingDeg)
        assertEquals(8f, tracked.accuracyM)
        assertFalse(tracked.isLost)
    }

    @Test
    fun knownPeerWithoutAFixInventsNoDistance() {
        val friend = friends.first()

        val tracked = resolveTrackedPeer(
            peerId = friend.activePeerId,
            my = mine,
            friends = friends,
            locations = emptyMap(),
            peers = mapOf(friend.activePeerId to PeerState.DISCOVERED),
        )

        assertNotNull(tracked)
        tracked as TrackedPeer
        assertNull(tracked.fix)
        assertNull(tracked.distanceMeters)
        assertNull(tracked.bearingDeg)
        assertFalse(tracked.hasFix)
        assertNull(tracked.accuracyM)
    }

    @Test
    fun missingLocalFixProducesNoRangeEvenWhenThePeerHasOne() {
        val friend = friends.first()

        val tracked = resolveTrackedPeer(
            peerId = friend.activePeerId,
            my = null,
            friends = friends,
            locations = mapOf(friend.activePeerId to peerFix),
            peers = mapOf(friend.activePeerId to PeerState.SECURED),
        )

        assertNotNull(tracked)
        tracked as TrackedPeer
        assertNotNull(tracked.fix)
        assertNull(tracked.distanceMeters)
        assertNull(tracked.bearingDeg)
        assertFalse(tracked.hasFix)
    }

    @Test
    fun lostPeerKeepsItsLastFixButIsMarkedLost() {
        val friend = friends.first()

        val tracked = resolveTrackedPeer(
            peerId = friend.activePeerId,
            my = mine,
            friends = friends,
            locations = mapOf(friend.activePeerId to peerFix),
            peers = mapOf(friend.activePeerId to PeerState.LOST),
        )

        assertNotNull(tracked)
        tracked as TrackedPeer
        assertTrue(tracked.isLost)
        assertFalse(tracked.state == PeerState.SECURED)
        assertNotNull(tracked.fix)
        assertTrue(tracked.hasFix)
    }

    @Test
    fun trackGuidanceNeverInventsABearing() {
        val friend = friends.first()
        val tracked = resolveTrackedPeer(
            peerId = friend.activePeerId,
            my = null,
            friends = friends,
            locations = mapOf(friend.activePeerId to peerFix),
            peers = mapOf(friend.activePeerId to PeerState.SECURED),
        )

        assertEquals("Waiting for a live location fix", trackGuidance(tracked, 0f))
        assertEquals("Peer not found", trackGuidance(null, 0f))
    }
}
