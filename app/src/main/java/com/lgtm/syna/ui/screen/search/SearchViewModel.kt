package com.lgtm.syna.ui.screen.search

import androidx.lifecycle.ViewModel
import com.lgtm.core.model.PeerId
import kotlinx.coroutines.flow.StateFlow
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.core.network.fake.FakeChatLine
import com.lgtm.core.network.fake.FakeFriend
import com.lgtm.core.network.fake.FakeSynaNetwork
import com.lgtm.syna.ui.util.Format

/** One matching line or contact greeting inside a friend group. */
data class SearchHit(
    val peer: PeerId,
    val sender: String,
    val timeLabel: String,
    val snippet: String,
    val fromMe: Boolean,
)

/** Search results grouped by the friend they belong to. */
data class SearchGroup(
    val friend: FakeFriend,
    val hits: List<SearchHit>,
)

/**
 * Local, offline search over the scripted transcript plus friend names and
 * greetings (PLAN-ADDITIONS §7). It never touches a server: the transcript is
 * the same in-memory list Chat renders.
 */
class SearchViewModel(
    private val identity: IdentityManager,
    private val accountId: String,
    private val network: FakeSynaNetwork,
) : ViewModel() {

    val friends: List<FakeFriend> = network.friends

    /** The same local transcript Chat reads; the screen recomputes matches on change. */
    val transcript: StateFlow<List<FakeChatLine>> = network.transcript

    fun hasIdentity(): Boolean = identity.hasIdentity(accountId)

    fun search(query: String, lines: List<FakeChatLine>): List<SearchGroup> =
        searchTranscript(query, friends, lines)
}

/**
 * Pure matcher so the result grouping is deterministic. Message hits are newest
 * first; a contact name/greeting match is included once even without a line hit.
 */
fun searchTranscript(
    query: String,
    friends: List<FakeFriend>,
    lines: List<FakeChatLine>,
): List<SearchGroup> {
    val needle = query.trim()
    if (needle.isEmpty()) return emptyList()

    return friends.mapNotNull { friend ->
        val messageHits = lines
            .filter { it.peer == friend.peerId && it.text.contains(needle, ignoreCase = true) }
            .sortedByDescending { it.time }
            .map { line ->
                SearchHit(
                    peer = friend.peerId,
                    sender = if (line.fromMe) "You" else friend.displayName,
                    timeLabel = Format.clockTime(line.time),
                    snippet = line.text,
                    fromMe = line.fromMe,
                )
            }

        val contactMatch = friend.displayName.contains(needle, ignoreCase = true) ||
            friend.greeting.contains(needle, ignoreCase = true)
        val contactHit = if (contactMatch && messageHits.isEmpty()) {
            val last = lines.filter { it.peer == friend.peerId }.maxByOrNull { it.time }
            SearchHit(
                peer = friend.peerId,
                sender = friend.displayName,
                timeLabel = last?.let { Format.clockTime(it.time) } ?: "—",
                snippet = friend.greeting,
                fromMe = false,
            )
        } else {
            null
        }

        val hits = listOfNotNull(contactHit) + messageHits
        if (hits.isEmpty()) null else SearchGroup(friend = friend, hits = hits)
    }
}
