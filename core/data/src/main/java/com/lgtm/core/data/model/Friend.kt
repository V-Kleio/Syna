package com.lgtm.core.data.model

import com.lgtm.core.model.PeerId
import java.util.UUID

/** A local contact created from one QR-verified identity. */
enum class PairingState {
    /** We scanned their QR and are waiting for their accept. */
    PENDING_OUT,

    /** They asked us to pair; the request is waiting for this user. */
    PENDING_IN,

    /** Both sides accepted; messages and location may flow. */
    MUTUAL,
}

data class Friend(
    val friendId: UUID,
    val displayName: String,
    val originalDisplayName: String = displayName,
    val addedAtMs: Long,
    val pairingState: PairingState = PairingState.MUTUAL,
)

/** Contact summary and its network routing ID. */
data class FriendContact(
    val friend: Friend,
    val activePeerId: PeerId,
)
