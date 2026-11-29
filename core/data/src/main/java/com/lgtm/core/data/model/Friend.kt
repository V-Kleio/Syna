package com.lgtm.core.data.model

import com.lgtm.core.model.PeerId
import java.util.UUID

/** A local contact created from one QR-verified identity. */
data class Friend(
    val friendId: UUID,
    val displayName: String,
    val addedAtMs: Long,
)

/** Contact summary and its network routing ID. */
data class FriendContact(
    val friend: Friend,
    val activePeerId: PeerId,
)
