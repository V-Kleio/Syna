package com.lgtm.syna.ui.screen.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.data.repository.ProfileRepository
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.syna.ui.util.IdentityFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Who the user is on this mesh: identity formatting and the real pairing payload.
 * Technical node data lives in the Settings tab.
 */
class ProfileViewModel(
    profile: ProfileRepository,
    private val identity: IdentityManager,
    private val accountId: String,
) : ViewModel() {

    private val _qrPayload = MutableStateFlow<String?>(null)

    /** Real pairing payload for the unlocked profile; null while unavailable. */
    val qrPayload: StateFlow<String?> = _qrPayload.asStateFlow()

    init {
        viewModelScope.launch {
            _qrPayload.value = runCatching { profile.qrPayload() }.getOrNull()
        }
    }

    fun hasIdentity(): Boolean = identity.hasIdentity(accountId)

    fun peerIdShort(): String? = IdentityFormat.peerIdShort(identity, accountId)

    fun fullPeerId(): String? = IdentityFormat.fullPeerId(identity, accountId)
}
