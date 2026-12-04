package com.lgtm.syna.ui.screen.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.model.Message
import com.lgtm.core.data.model.MessageDirection
import com.lgtm.core.data.repository.ChatRepository
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.model.PeerId
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.syna.ui.util.Format
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import java.util.UUID

/** One matching latest message or contact name inside a friend group. */
data class SearchHit(
    val friendId: UUID,
    val activePeerId: PeerId,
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
 * Local, offline search over the real latest message per contact plus contact
 * names (PLAN-ADDITIONS §7). It never touches a server.
 */
class SearchViewModel(
    private val identity: IdentityManager,
    private val accountId: String,
    contacts: ContactRepository,
    chat: ChatRepository,
) : ViewModel() {

    val friends: StateFlow<List<FriendContact>> = contacts.observeContacts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Latest persisted message per friend; the screen recomputes matches on change. */
    val latest: StateFlow<Map<UUID, Message>> = chat.observeLatestDirectMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun hasIdentity(): Boolean = identity.hasIdentity(accountId)

    fun search(query: String, latest: Map<UUID, Message>): List<SearchGroup> =
        searchLatest(query, friends.value, latest)
}

/**
 * Pure matcher so the result grouping is deterministic.
 *
 * Only the latest message per contact is searched: the repository exposes a
 * latest-per-friend map and there is no full-history search API yet.
 */
fun searchLatest(
    query: String,
    friends: List<FriendContact>,
    latest: Map<UUID, Message>,
): List<SearchGroup> {
    val needle = query.trim()
    if (needle.isEmpty()) return emptyList()

    return friends.mapNotNull { contact ->
        val friendId = contact.friend.friendId
        val peerId = contact.activePeerId
        val name = contact.friend.displayName
        val message = latest[friendId]
        val messageHit = message
            ?.takeIf { it.bodyText.contains(needle, ignoreCase = true) }
            ?.let { match ->
                SearchHit(
                    friendId = friendId,
                    activePeerId = peerId,
                    sender = if (match.direction == MessageDirection.OUT) "You" else name,
                    timeLabel = Format.clockTime(
                        match.sentAtMs.takeIf { it > 0L } ?: match.createdAtMs,
                    ),
                    snippet = match.bodyText,
                    fromMe = match.direction == MessageDirection.OUT,
                )
            }

        val contactMatch = name.contains(needle, ignoreCase = true)
        val contactHit = if (contactMatch && messageHit == null) {
            SearchHit(
                friendId = friendId,
                activePeerId = peerId,
                sender = name,
                timeLabel = message?.let {
                    Format.clockTime(it.sentAtMs.takeIf { t -> t > 0L } ?: it.createdAtMs)
                } ?: "—",
                snippet = message?.bodyText ?: "No messages yet",
                fromMe = false,
            )
        } else {
            null
        }

        val hits = listOfNotNull(contactHit, messageHit)
        if (hits.isEmpty()) null else SearchGroup(friend = contact, hits = hits)
    }
}
