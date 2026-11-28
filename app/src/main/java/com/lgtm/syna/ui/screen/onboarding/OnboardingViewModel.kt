package com.lgtm.syna.ui.screen.onboarding

import androidx.lifecycle.ViewModel
import com.lgtm.core.network.api.IdentityManager

class OnboardingViewModel(
    private val identity: IdentityManager,
    private val accountId: String,
) : ViewModel() {

    fun hasIdentity(): Boolean = identity.hasIdentity(accountId)

    /** Creates the identity key and returns the QR payload for [displayName]. */
    suspend fun createIdentity(displayName: String): String {
        identity.createIdentity(accountId)
        return qrPayload(displayName)
    }

    /** Real pairing payload rendered by PairDevicesScreen's Show QR dialog. */
    fun qrPayload(displayName: String): String = identity.qrPayload(accountId, displayName)
}
