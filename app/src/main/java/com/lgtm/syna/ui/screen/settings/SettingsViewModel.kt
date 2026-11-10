package com.lgtm.syna.ui.screen.settings

import androidx.lifecycle.ViewModel
import com.lgtm.core.network.api.IdentityManager

class SettingsViewModel(private val identity: IdentityManager) : ViewModel() {
    fun peerIdHint(): String = identity.myIdentity().peerId.hint
    fun myQr(): String = identity.myQrPayload("You")
    fun wipe() = identity.wipe()
}
