package com.lgtm.syna.ui.screen.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.data.model.FriendContact
import com.lgtm.core.data.model.MessageDirection
import com.lgtm.core.data.model.MessageSearchHit
import com.lgtm.core.data.repository.ChatRepository
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.syna.ui.util.Format
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.util.UUID

/** One rendered message match inside a contact group. */
data class SearchHit(
    val friendId: UUID,
    val messageId: String?,
    val sender: String,
    val timeLabel: String,
    val snippet: String,
    val fromMe: Boolean,
    val sentAtMs: Long,
)

/** All matches for one contact, including a contact-name-only match. */
data class SearchGroup(
    val friend: FriendContact,
    val hits: List<SearchHit>,
    val nameOnly: Boolean = false,
)

data class SearchState(
    val query: String = "",
    val loading: Boolean = false,
    val groups: List<SearchGroup> = emptyList(),
    val error: String? = null,
) {
    val totalChats: Int get() = groups.size
}

/**
 * Local, offline search over the full persisted message history plus contact names.
 *
 * The repository returns one page at a time; this ViewModel drains the pages for the
 * current query so the UI can show a complete grouped list. Contact-name-only matches
 * stay in the result set even when they have no message body match.
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SearchViewModel(
    private val identity: IdentityManager,
    private val accountId: String,
    contacts: ContactRepository,
    private val chat: ChatRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")

    val friends: StateFlow<List<FriendContact>> = contacts.observeContacts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val state: StateFlow<SearchState> = combine(
        query.debounce(250),
        friends,
    ) { text, contacts -> text to contacts }
        .flatMapLatest { (text, contacts) ->
            if (text.trim().isEmpty()) {
                flowOf(SearchState(query = text))
            } else {
                flow {
                    emit(SearchState(query = text, loading = true))
                    runCatching { loadAll(text.trim()) }.fold(
                        onSuccess = { hits -> emit(buildState(text, hits, contacts)) },
                        onFailure = {
                            emit(
                                SearchState(
                                    query = text,
                                    error = it.message?.takeIf(String::isNotBlank)
                                        ?: "Could not search local messages.",
                                ),
                            )
                        },
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchState())

    fun setQuery(value: String) {
        query.value = value.take(80)
    }

    fun hasIdentity(): Boolean = identity.hasIdentity(accountId)

    private suspend fun loadAll(query: String): List<MessageSearchHit> {
        val hits = mutableListOf<MessageSearchHit>()
        var offset = 0
        while (true) {
            val page = chat.searchMessages(query, offset, PAGE_SIZE).first()
            hits += page.hits
            offset += page.hits.size
            if (!page.hasMore || page.hits.isEmpty()) break
        }
        return hits
    }

    private fun buildState(
        query: String,
        hits: List<MessageSearchHit>,
        contacts: List<FriendContact>,
    ): SearchState {
        val byFriend = hits.groupBy { it.friendId }
        val groups = contacts.mapNotNull { contact ->
            val friendId = contact.friend.friendId
            val messageHits = byFriend[friendId].orEmpty()
            when {
                messageHits.isNotEmpty() -> SearchGroup(
                    friend = contact,
                    hits = messageHits.map { it.toUi(contact) },
                )

                contact.friend.displayName.contains(query, ignoreCase = true) -> SearchGroup(
                    friend = contact,
                    hits = listOf(
                        SearchHit(
                            friendId = friendId,
                            messageId = null,
                            sender = contact.friend.displayName,
                            timeLabel = "—",
                            snippet = "Contact match",
                            fromMe = false,
                            sentAtMs = 0L,
                        ),
                    ),
                    nameOnly = true,
                )

                else -> null
            }
        }.sortedWith(
            compareByDescending<SearchGroup> { it.hits.maxOfOrNull { hit -> hit.sentAtMs } ?: 0L }
                .thenBy { it.friend.friend.displayName },
        )

        return SearchState(query = query, groups = groups)
    }

    private fun MessageSearchHit.toUi(contact: FriendContact): SearchHit {
        val fromMe = message.direction == MessageDirection.OUT
        val time = message.sentAtMs.takeIf { it > 0L } ?: message.createdAtMs
        return SearchHit(
            friendId = friendId,
            messageId = message.messageId.toString(),
            sender = if (fromMe) "You" else contact.friend.displayName,
            timeLabel = Format.clockTime(time),
            snippet = message.bodyText,
            fromMe = fromMe,
            sentAtMs = time,
        )
    }

    private companion object {
        const val PAGE_SIZE = 30
    }
}
