package com.lgtm.syna.ui.screen.login

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.core.data.repository.ProfileRepository
import com.lgtm.syna.ui.auth.BiometricUnlock
import com.lgtm.syna.ui.components.AuthField
import com.lgtm.syna.ui.components.AuthPrimaryButton
import com.lgtm.syna.ui.components.AuthScaffold
import com.lgtm.syna.ui.components.FingerprintMark
import com.lgtm.syna.ui.components.InitialsAvatar
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import kotlinx.coroutines.launch

private enum class UnlockState { Idle, Unlocking, Resetting }

/**
 * Password unlock for the local account.
 *
 * A locked profile sees the callsign it is unlocking plus a bottom-anchored
 * password panel. A profile whose identity key is gone gets the same chrome but
 * a single recovery action, guarded by an explicit destructive confirmation.
 */
@Composable
fun LoginScreen(
    profile: ProfileRepository,
    session: AccountSession,
    canGoBack: Boolean,
    onBack: () -> Unit,
) {
    val vm: LoginViewModel = viewModel { LoginViewModel(profile) }
    var password by remember { mutableStateOf("") }
    var state by remember { mutableStateOf(UnlockState.Idle) }
    var unlockError by rememberSaveable { mutableStateOf<String?>(null) }
    var resetError by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometric = remember(activity) { activity?.let(::BiometricUnlock) }
    val biometricAvailable = remember(biometric) { biometric?.isAvailable == true }
    var biometricPrompted by remember { mutableStateOf(false) }
    var biometricEnabled by remember { mutableStateOf(false) }
    val missingIdentity = session == AccountSession.MissingIdentity
    val callsign = (session as? AccountSession.Unlocked)
        ?.profile
        ?.displayName
        ?.takeIf { it.isNotBlank() }
        ?: "Your node"

    fun unlock() {
        if (state != UnlockState.Idle || password.isEmpty()) return
        val buffer = password.toCharArray()
        unlockError = null
        state = UnlockState.Unlocking
        scope.launch {
            try {
                if (!vm.unlock(buffer)) unlockError = "Wrong password"
                // Success is routed by the session flow in SynaNav.
            } catch (_: Exception) {
                unlockError = "Could not unlock. Try again."
            } finally {
                buffer.fill('\u0000')
                state = UnlockState.Idle
            }
        }
    }

    fun unlockWithBiometric() {
        if (state != UnlockState.Idle) return
        unlockError = null
        state = UnlockState.Unlocking
        scope.launch {
            try {
                if (!vm.unlockWithBiometric()) {
                    unlockError = "Could not unlock. Use your password."
                }
            } catch (_: Exception) {
                unlockError = "Could not unlock. Use your password."
            } finally {
                state = UnlockState.Idle
            }
        }
    }

    fun promptBiometric() {
        val prompt = biometric ?: return
        if (!biometricEnabled || state != UnlockState.Idle) return
        unlockError = null
        prompt.authenticate(
            onSuccess = { unlockWithBiometric() },
            onError = { message -> unlockError = message },
        )
    }

    LaunchedEffect(session) {
        if (!missingIdentity) biometricEnabled = vm.isBiometricUnlockEnabled()
    }

    LaunchedEffect(biometricAvailable, biometricEnabled, missingIdentity) {
        if (biometricAvailable && biometricEnabled && !missingIdentity && !biometricPrompted) {
            biometricPrompted = true
            promptBiometric()
        }
    }

    fun resetProfile() {
        if (state != UnlockState.Idle) return
        resetError = null
        state = UnlockState.Resetting
        scope.launch {
            try {
                vm.resetLocalProfile()
                // The session becomes Unregistered; SynaNav moves to onboarding.
            } catch (_: Exception) {
                resetError = "Could not reset the local profile. Try again."
            } finally {
                state = UnlockState.Idle
            }
        }
    }

    fun requestReset() {
        if (state != UnlockState.Idle) return
        resetError = null
        confirmReset = true
    }

    if (missingIdentity) {
        AuthScaffold(
            stepLabel = null,
            title = "Identity missing",
            subtitle = "The account is still here, but its identity key is gone from this device.",
            onBack = if (canGoBack) onBack else null,
        ) {
            Text(
                text = "Key not found",
                style = SynaType.Label,
                color = SynaDanger,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Syna cannot unlock this profile without the identity key that was stored " +
                    "on this device. Resetting creates an empty local profile and removes the old one.",
                style = SynaType.Body,
                color = SynaTextLo,
            )
            val error = resetError
            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = error,
                    style = SynaType.Caption,
                    color = SynaDanger,
                )
            }
            Spacer(Modifier.height(20.dp))
            AuthPrimaryButton(
                label = if (state == UnlockState.Resetting) "Resetting…" else "Reset local profile",
                enabled = state == UnlockState.Idle,
                loading = state == UnlockState.Resetting,
                onClick = ::requestReset,
            )
        }
    } else {
        AuthScaffold(
            stepLabel = null,
            title = "Welcome back",
            subtitle = if (biometricAvailable && biometricEnabled) {
                "Unlock with your fingerprint or enter your password."
            } else {
                "Enter your password to unlock this device."
            },
            onBack = if (canGoBack) onBack else null,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InitialsAvatar(
                    name = callsign,
                    size = 64.dp,
                    shape = RoundedCornerShape(20.dp),
                    background = SynaSurface,
                    contentColor = SynaTextHi,
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = callsign,
                        style = SynaType.Body.copy(fontWeight = FontWeight.SemiBold),
                        color = SynaTextHi,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Local account",
                        style = SynaType.Caption,
                        color = SynaTextLo,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            AuthField(
                label = "Password",
                value = password,
                onValueChange = {
                    password = it
                    unlockError = null
                },
                isPassword = true,
                placeholder = "Enter your password",
                error = unlockError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AuthPrimaryButton(
                    label = if (state == UnlockState.Unlocking) "Unlocking…" else "Unlock",
                    enabled = password.isNotEmpty(),
                    loading = state == UnlockState.Unlocking,
                    onClick = ::unlock,
                    modifier = Modifier.weight(1f),
                )
                if (biometricAvailable && biometricEnabled) {
                    FingerprintButton(
                        enabled = state == UnlockState.Idle,
                        onClick = ::promptBiometric,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            PanelTextAction(
                label = "Use a different account",
                enabled = state == UnlockState.Idle,
                onClick = ::requestReset,
            )
            val error = resetError
            if (error != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = error,
                    style = SynaType.Caption,
                    color = SynaDanger,
                )
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = SynaSurfaceHigh,
            titleContentColor = SynaTextHi,
            textContentColor = SynaTextLo,
            title = {
                Text(if (missingIdentity) "Reset local profile?" else "Use a different account?")
            },
            text = {
                Text(
                    "This removes the local profile and its saved data on this device. " +
                        "You will return to onboarding to create a new identity.",
                )
            },
            confirmButton = {
                TextButton(
                    enabled = state == UnlockState.Idle,
                    onClick = {
                        confirmReset = false
                        resetProfile()
                    },
                ) {
                    Text("Reset local profile", color = SynaDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun BackRow(onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth()) {
        BackButton(onBack = onBack)
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onBack)
            .semantics { contentDescription = "Back" },
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(SynaGlyphKind.ArrowBack, size = 18.dp, tint = SynaTextHi)
    }
}

@Composable
private fun FingerprintButton(enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .semantics { contentDescription = "Unlock with fingerprint" },
        contentAlignment = Alignment.Center,
    ) {
        FingerprintMark(
            size = 26.dp,
            tint = SynaTextHi.copy(alpha = if (enabled) 1f else 0.35f),
        )
    }
}

@Composable
private fun PanelTextAction(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    color: Color = SynaTextLo,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = SynaType.Label,
            color = color.copy(alpha = if (enabled) 1f else 0.35f),
        )
    }
}
