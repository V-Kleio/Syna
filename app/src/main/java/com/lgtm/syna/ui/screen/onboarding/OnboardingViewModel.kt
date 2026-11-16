package com.lgtm.syna.ui.screen.onboarding

import androidx.lifecycle.ViewModel
import com.lgtm.core.network.api.IdentityManager

class OnboardingViewModel(private val identity: IdentityManager) : ViewModel() {

    fun hasIdentity(): Boolean = identity.hasIdentity()

    /** Creates the identity key and returns the QR payload for [displayName]. */
    fun createIdentity(displayName: String): String {
        identity.createIdentity()
        return myQrPayload(displayName)
    }

    /** Real pairing payload rendered by PairDevicesScreen's Show QR dialog. */
    fun myQrPayload(displayName: String): String = identity.myQrPayload(displayName)
}
