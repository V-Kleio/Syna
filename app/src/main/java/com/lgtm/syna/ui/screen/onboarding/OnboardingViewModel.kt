package com.lgtm.syna.ui.screen.onboarding

import androidx.lifecycle.ViewModel
import com.lgtm.core.network.api.IdentityManager

class OnboardingViewModel(private val identity: IdentityManager) : ViewModel() {

    fun hasIdentity(): Boolean = identity.hasIdentity()

    /** Creates the identity and returns the QR payload to share. */
    fun createIdentity(displayName: String): String {
        identity.createIdentity()
        return identity.myQrPayload(displayName)
    }
}
