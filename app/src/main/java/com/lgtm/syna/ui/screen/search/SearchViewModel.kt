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
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
    val loadingMore: Boolean = false,
    val groups: List<SearchGroup> = emptyList(),
    val totalChats: Int = 0,
    val totalMessages: Int = 0,
    val hasMore: Boolean = false,
    val error: String? = null,
)

/**
 * Local search over persisted messages plus contact names.
 *
 * The first query fetches one page. Scrolling calls [loadMore] to append the next page;
 * the complete result set is never loaded in one shot. The counter uses the repository's
 * full chat count, even while later pages are still pending.
 */
@OptIn(FlowPreview::class)
class SearchViewModel(
    private val identity: IdentityManager,
    private val accountId: String,
    contacts: ContactRepository,
    private val chat: ChatRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val _state = MutableStateFlow(SearchState())
    val state: StateFlow<SearchState> = _state.asStateFlow()

    private var hits: MutableList<MessageSearchHit> = mutableListOf()
    private var offset = 0
    private var generation = 0
    private var currentQuery = ""

    val friends: StateFlow<List<FriendContact>> = contacts.observeContacts()
        .map { list -> list.filter { it.friend.pairingState == com.lgtm.core.data.model.PairingState.MUTUAL } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            query.debounce(250).distinctUntilChanged().collectLatest { text ->
                val trimmed = text.trim()
                currentQuery = trimmed
                generation += 1
                val thisGeneration = generation
                hits = mutableListOf()
                offset = 0
                if (trimmed.isEmpty()) {
                    _state.value = SearchState(query = text)
                    return@collectLatest
                }

                _state.value = SearchState(query = text, loading = true)
                runCatching { chat.searchMessages(trimmed, 0, PAGE_SIZE).first() }
                    .fold(
                        onSuccess = { page ->
                            if (thisGeneration != generation) return@fold
                            hits += page.hits
                            offset = page.hits.size
                            _state.value = buildState(
                                text, hits, friends.value, page.totalChats, page.totalMessages,
                                hasMore = page.hasMore && page.hits.isNotEmpty(),
                            )
                        },
                        onFailure = { failure ->
                            if (thisGeneration != generation) return@fold
                            _state.value = SearchState(
                                query = text,
                                error = failure.message?.takeIf(String::isNotBlank)
                                    ?: "Could not search local messages.",
                            )
                        },
                    )
            }
        }

        viewModelScope.launch {
            friends.collect { contacts ->
                val current = _state.value
                if (current.query.isNotBlank() && !current.loading && current.groups.isNotEmpty()) {
                    _state.value = buildState(
                        current.query, hits, contacts, current.totalChats,
                        current.totalMessages, current.hasMore,
                    )
                }
            }
        }
    }

    fun setQuery(value: String) {
        query.value = value.take(80)
    }

    fun loadMore() {
        val current = _state.value
        if (current.loading || current.loadingMore || !current.hasMore || currentQuery.isEmpty()) return
        val thisGeneration = generation
        _state.value = current.copy(loadingMore = true)
        viewModelScope.launch {
            runCatching { chat.searchMessages(currentQuery, offset, PAGE_SIZE).first() }
                .fold(
                    onSuccess = { page ->
                        if (thisGeneration != generation) return@fold
                        hits += page.hits
                        offset += page.hits.size
                        _state.value = buildState(
                            current.query, hits, friends.value, page.totalChats, page.totalMessages,
                            hasMore = page.hasMore && page.hits.isNotEmpty(),
                        )
                    },
                    onFailure = { failure ->
                        if (thisGeneration != generation) return@fold
                        _state.value = _state.value.copy(
                            loadingMore = false,
                            error = failure.message?.takeIf(String::isNotBlank)
                                ?: "Could not load more results.",
                        )
                    },
                )
        }
    }

    fun hasIdentity(): Boolean = identity.hasIdentity(accountId)

    private fun buildState(
        query: String,
        hits: List<MessageSearchHit>,
        contacts: List<FriendContact>,
        pageTotalChats: Int,
        pageTotalMessages: Int,
        hasMore: Boolean,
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

                contact.friend.displayName.contains(query.trim(), ignoreCase = true) -> SearchGroup(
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

        return SearchState(
            query = query,
            groups = groups,
            totalChats = maxOf(pageTotalChats, groups.size),
            totalMessages = pageTotalMessages,
            hasMore = hasMore,
        )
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
