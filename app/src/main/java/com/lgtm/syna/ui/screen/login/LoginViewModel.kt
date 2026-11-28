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
class LoginViewModel(
    private val identity: IdentityManager,
    private val accountId: String,
) : ViewModel() {

    fun hasIdentity(): Boolean = identity.hasIdentity(accountId)

    /** The current callsign, or the honest local fallback when none has been set. */
    fun existingName(fallback: String): String =
        fallback.trim().take(MAX_NAME).ifBlank { "Local Node" }

    fun peerIdShort(): String? = IdentityFormat.peerIdShort(identity, accountId)

    fun fullPeerId(): String? = IdentityFormat.fullPeerId(identity, accountId)

    fun handle(): String? = IdentityFormat.handle(identity, accountId)

    /**
     * Sign in with the key already on this device, or create one when the key is
     * missing (the recovery path). An existing key is never rotated here; replacing
     * it is an explicit [replace].
     */
    suspend fun signIn(name: String): Result<Unit> {
        if (identity.hasIdentity(accountId)) return Result.success(Unit)
        return create(name)
    }

    /** Explicitly replace the local key after the user confirms the warning. */
    suspend fun replace(name: String): Result<Unit> = create(name, replaceExisting = true)

    private suspend fun create(name: String, replaceExisting: Boolean = false): Result<Unit> {
        val trimmed = name.trim().take(MAX_NAME)
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Callsign is required"))
        }
        return runCatching {
            if (replaceExisting) identity.wipe(accountId)
            identity.createIdentity(accountId)
        }.map { }
    }

    private companion object {
        const val MAX_NAME = 24
    }
}
