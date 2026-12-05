package com.lgtm.syna.ui.screen.onboarding

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.AuthField
import com.lgtm.syna.ui.components.AuthPrimaryButton
import com.lgtm.syna.ui.components.AuthScaffold
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.util.SynaCallsigns
import kotlinx.coroutines.launch

private enum class CreateState { Idle, Submitting }

/**
 * Onboarding step 1: create the local identity.
 *
 * The form is real — [OnboardingViewModel] owns validation and [ProfileRepository]
 * persists the account. A successful registration hands the callsign to the pair
 * step; the QR hand-off no longer lives on this screen.
 */
@Composable
fun OnboardingScreen(
    container: AppContainer,
    onContinue: (String) -> Unit,
) {
    val vm: OnboardingViewModel = viewModel { OnboardingViewModel(container.profile) }
    var name by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var state by rememberSaveable { mutableStateOf(CreateState.Idle) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun createAccount() {
        if (state != CreateState.Idle) return
        val trimmed = name.trim()
        val buffer = password.toCharArray()
        error = null
        state = CreateState.Submitting
        scope.launch {
            try {
                vm.register(trimmed, buffer).fold(
                    onSuccess = { onContinue(trimmed) },
                    onFailure = { failure ->
                        error = if (failure is IllegalArgumentException) {
                            failure.message ?: "Check your name and password"
                        } else {
                            "Could not create your profile. Try again."
                        }
                    },
                )
            } finally {
                buffer.fill('\u0000')
                state = CreateState.Idle
            }
        }
    }

    fun randomize() {
        name = SynaCallsigns.random(excluding = name)
        error = null
    }

    AuthScaffold(
        stepLabel = "STEP 1 OF 2",
        title = "Create your identity",
        subtitle = "Your callsign is what friends see. The password unlocks this device only.",
    ) {
        AuthField(
            label = "Callsign",
            value = name,
            onValueChange = {
                name = it.take(64)
                error = null
            },
            placeholder = "Your callsign",
            trailingIcon = SynaGlyphKind.Shuffle,
            trailingDescription = "Randomize callsign",
            onTrailingClick = ::randomize,
        )
        Spacer(Modifier.height(18.dp))
        AuthField(
            label = "Password",
            value = password,
            onValueChange = {
                password = it
                error = null
            },
            isPassword = true,
            placeholder = "Enter a password",
            error = error,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        Spacer(Modifier.height(20.dp))
        AuthPrimaryButton(
            label = if (state == CreateState.Submitting) "Creating…" else "Create identity",
            enabled = name.isNotBlank() && password.isNotEmpty(),
            loading = state == CreateState.Submitting,
            onClick = ::createAccount,
        )
    }
}
