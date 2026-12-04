package com.lgtm.syna.ui.util

import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.model.FriendLastLocation
import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PeerState
import java.util.UUID

/**
 * The saved fix for a contact. Locations are keyed by friend id, while presence
 * is keyed by the contact's active peer id.
 */
fun FriendContact.fixIn(locations: Map<UUID, FriendLastLocation>): GeoFix? =
    locations[friend.friendId]?.fix

/** Saved fixes for contacts whose current peer state is live. */
fun liveContactFixes(
    contacts: List<FriendContact>,
    locations: Map<UUID, FriendLastLocation>,
    peers: Map<PeerId, PeerState>,
): List<GeoFix> = contacts.mapNotNull { contact ->
    val live = when (peers[contact.activePeerId]) {
        PeerState.SECURED, PeerState.CONNECTING, PeerState.DISCOVERED -> true
        PeerState.LOST, PeerState.NOT_MUTUAL, null -> false
    }
    if (live) contact.fixIn(locations) else null
}
