package com.lgtm.syna.ui.screen.login

import androidx.lifecycle.ViewModel
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.syna.ui.util.IdentityFormat

/**
 * Local-only sign-in (PLAN-ADDITIONS §3.1.6).
 *
 * There is nothing to authenticate against: this ViewModel only continues the key
 * already held by [IdentityManager] or creates one through `createIdentity()`.
 * It deliberately knows nothing about the transport, location, or remote storage.
 */
class LoginViewModel(private val identity: IdentityManager) : ViewModel() {

    fun hasIdentity(): Boolean = identity.hasIdentity()

    /** The current callsign, or the honest local fallback when none has been set. */
    fun existingName(fallback: String): String =
        fallback.trim().take(MAX_NAME).ifBlank { "Local Node" }

    fun peerIdShort(): String? = IdentityFormat.peerIdShort(identity)

    fun fullPeerId(): String? = IdentityFormat.fullPeerId(identity)

    fun handle(): String? = IdentityFormat.handle(identity)

    /**
     * Sign in with the key already on this device, or create one when the key is
     * missing (the recovery path). An existing key is never rotated here; replacing
     * it is an explicit [replace].
     */
    fun signIn(name: String): Result<Unit> {
        if (identity.hasIdentity()) return Result.success(Unit)
        return create(name)
    }

    /** Explicitly replace the local key after the user confirms the warning. */
    fun replace(name: String): Result<Unit> = create(name)

    private fun create(name: String): Result<Unit> {
        val trimmed = name.trim().take(MAX_NAME)
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Callsign is required"))
        }
        return runCatching { identity.createIdentity() }.map { }
    }

    private companion object {
        const val MAX_NAME = 24
    }
}
