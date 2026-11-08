package com.lgtm.core.network.fake

import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.PublicIdentity

/** A scripted friend for FakeSynaNetwork. */
data class FakeFriend(
    val identity: PublicIdentity,
    val displayName: String,
    val greeting: String,
    /** Centre of the small circle this friend "walks" around while sharing location. */
    val home: GeoFix,
) {
    val peerId: PeerId get() = identity.peerId

    companion object {
        /** Two hikers near Baegundae, Bukhansan. Deterministic IDs, so previews look the same every time. */
        fun defaults(): List<FakeFriend> = listOf(
            FakeFriend(
                identity = fakeIdentity("friend:mina"),
                displayName = "Mina",
                greeting = "I'm at the summit, where are you?",
                home = GeoFix(lat = 37.6588, lon = 126.9778, accuracyM = 8f, fixTime = 0L),
            ),
            FakeFriend(
                identity = fakeIdentity("friend:joon"),
                displayName = "Joon",
                greeting = "Lost signal near the valley, using Syna now",
                home = GeoFix(lat = 37.6552, lon = 126.9821, accuracyM = 8f, fixTime = 0L),
            ),
        )
    }
}

/**
 * Fake-only convenience: one chat line, in or out. Lets previews show a conversation without
 * M2's database. Real screens read chat history from M2's repository, not from the network.
 */
data class FakeChatLine(
    val peer: PeerId,
    val fromMe: Boolean,
    val messageId: String,
    val text: String,
    val time: Long,
    val delivered: Boolean,
)
