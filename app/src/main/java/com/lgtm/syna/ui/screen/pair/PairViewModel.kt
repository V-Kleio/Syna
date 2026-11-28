package com.lgtm.syna.ui.screen.pair

import androidx.lifecycle.ViewModel
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.syna.ui.components.PairValidation
import com.lgtm.syna.ui.util.IdentityFormat

/**
 * QR-only pairing state (PLAN-ADDITIONS §4).
 *
 * Validation is the honest interim for the missing camera: it runs the real
 * `IdentityManager.parseQr` format check and stops there. It never adds a
 * contact, mutates the network, or reports a successful pairing.
 */
class PairViewModel(
    private val identity: IdentityManager,
    private val accountId: String,
) : ViewModel() {

    fun hasIdentity(): Boolean = identity.hasIdentity(accountId)

    /** The real text payload, or null when there is no local identity to share. */
    fun qrPayload(displayName: String): String? =
        if (identity.hasIdentity(accountId)) identity.qrPayload(accountId, displayName) else null

    /** Validates a pasted payload's shape; never persists the result. */
    fun validate(raw: String): PairValidation {
        val code = raw.trim()
        if (code.isEmpty()) return PairValidation.Invalid
        return identity.parseQr(code).fold(
            onSuccess = { invite ->
                PairValidation.Valid(
                    displayName = invite.displayName,
                    peerIdShort = IdentityFormat.peerIdShort(invite.identity.peerId),
                )
            },
            onFailure = { PairValidation.Invalid },
        )
    }
}
