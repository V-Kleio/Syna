package com.lgtm.syna.ui.screen.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.core.data.repository.ProfileRepository
import com.lgtm.core.network.api.IdentityManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Settings data: the local identity, the location-sharing preference and the
 * destructive wipe. Technical mesh telemetry is deliberately not exposed.
 */
class SettingsViewModel(
    private val identity: IdentityManager,
    private val accountId: String,
    private val profile: ProfileRepository,
) : ViewModel() {

    /** Persisted preference for the unlocked account; this is what the switch edits. */
    val locationSharing: StateFlow<Boolean> = profile.session
        .map { (it as? AccountSession.Unlocked)?.profile?.locationSharingEnabled == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setLocationSharing(enabled: Boolean) {
        viewModelScope.launch { profile.setLocationSharingEnabled(enabled) }
    }

    /** The only supported destructive action: removes the local identity key. */
    fun wipe() = identity.wipe(accountId)
}
