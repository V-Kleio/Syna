package com.lgtm.syna.ui.screen.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.core.network.fake.FakeChatLine
import com.lgtm.core.network.fake.FakeSynaNetwork
import com.lgtm.syna.ui.util.Format
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** One matching line or contact name inside a friend group. */
data class SearchHit(
    val peer: PeerId,
    val sender: String,
    val timeLabel: String,
    val snippet: String,
    val fromMe: Boolean,
)

/** Search results grouped by the contact they belong to. */
data class SearchGroup(
    val friend: FriendContact,
    val hits: List<SearchHit>,
)

/**
 * Local, offline search over the scripted transcript plus real contact names
 * (PLAN-ADDITIONS §7). It never touches a server: the transcript is the same
 * in-memory list Chat renders.
 */
class SearchViewModel(
    private val identity: IdentityManager,
    private val accountId: String,
    contacts: ContactRepository,
    network: FakeSynaNetwork,
) : ViewModel() {

    val friends: StateFlow<List<FriendContact>> = contacts.observeContacts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The same local transcript Chat reads; the screen recomputes matches on change. */
    val transcript: StateFlow<List<FakeChatLine>> = network.transcript

    fun hasIdentity(): Boolean = identity.hasIdentity(accountId)

    fun search(query: String, lines: List<FakeChatLine>): List<SearchGroup> =
        searchTranscript(query, friends.value, lines)
}

/**
 * Pure matcher so the result grouping is deterministic. Message hits are newest
 * first; a contact-name match is included once even without a line hit.
 */
fun searchTranscript(
    query: String,
    friends: List<FriendContact>,
    lines: List<FakeChatLine>,
): List<SearchGroup> {
    val needle = query.trim()
    if (needle.isEmpty()) return emptyList()

    return friends.mapNotNull { contact ->
        val peerId = contact.activePeerId
        val name = contact.friend.displayName
        val messageHits = lines
            .filter { it.peer == peerId && it.text.contains(needle, ignoreCase = true) }
            .sortedByDescending { it.time }
            .map { line ->
                SearchHit(
                    peer = peerId,
                    sender = if (line.fromMe) "You" else name,
                    timeLabel = Format.clockTime(line.time),
                    snippet = line.text,
                    fromMe = line.fromMe,
                )
            }

        val contactMatch = name.contains(needle, ignoreCase = true)
        val contactHit = if (contactMatch && messageHits.isEmpty()) {
            val last = lines.filter { it.peer == peerId }.maxByOrNull { it.time }
            SearchHit(
                peer = peerId,
                sender = name,
                timeLabel = last?.let { Format.clockTime(it.time) } ?: "—",
                snippet = last?.text ?: "No messages yet",
                fromMe = false,
            )
        } else {
            null
        }

        val hits = listOfNotNull(contactHit) + messageHits
        if (hits.isEmpty()) null else SearchGroup(friend = contact, hits = hits)
    }
}
