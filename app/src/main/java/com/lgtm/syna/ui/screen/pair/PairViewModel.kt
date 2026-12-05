package com.lgtm.syna.ui.screen.pair

import androidx.lifecycle.ViewModel
import com.lgtm.core.data.model.Friend
import com.lgtm.core.data.repository.ContactRepository
import com.lgtm.core.data.repository.ProfileRepository

/**
 * QR-only pairing (PLAN-ADDITIONS §4).
 *
 * The payload is the real invite for the unlocked profile, and adding a friend
 * persists the QR-verified contact through [ContactRepository]. Errors from the
 * repository (invalid code, own invite, conflicting key) are returned unchanged
 * so the UI can show an honest failure.
 */
class PairViewModel(
    private val profile: ProfileRepository,
    private val contacts: ContactRepository,
) : ViewModel() {

    suspend fun myPayload(): String = profile.qrPayload()

    suspend fun addFriend(raw: String): Result<Friend> =
        runCatching { contacts.addFromQr(raw.trim()) }
}
