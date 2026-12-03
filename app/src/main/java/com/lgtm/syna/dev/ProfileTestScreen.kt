package com.lgtm.syna.dev

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.lgtm.core.data.ModuleWiring
import com.lgtm.core.data.repository.AccountSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun ProfileTestScreen() {
    val context = LocalContext.current
    val repository = remember(context.applicationContext) { ModuleWiring.repository(context) }
    val session by repository.session.collectAsState(initial = AccountSession.Loading)
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    val savedName = (session as? AccountSession.Unlocked)?.profile?.displayName
    var name by remember(session::class, savedName) { mutableStateOf(savedName.orEmpty()) }
    var password by remember { mutableStateOf("") }

    fun submit(operation: suspend () -> Unit) {
        if (busy) return
        busy = true
        notice = null
        scope.launch {
            try {
                operation()
            } catch (error: CancellationException) {
                throw error
            } catch (error: IllegalArgumentException) {
                notice = error.message ?: "Check your input."
            } catch (_: Exception) {
                notice = "Profile operation failed. Try again."
            } finally {
                busy = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Local profile test", style = MaterialTheme.typography.headlineSmall)
        when (session) {
            AccountSession.Loading -> Text("Loading profile…")
            AccountSession.Unregistered, AccountSession.Locked -> {
                val registering = session == AccountSession.Unregistered
                if (registering) {
                    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Display name") }, singleLine = true,
                        enabled = !busy)
                }
                OutlinedTextField(
                    password, { password = it }, Modifier.fillMaxWidth(), label = { Text("Password") },
                    singleLine = true, enabled = !busy, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                Button(enabled = !busy && password.isNotEmpty() && (!registering || name.isNotBlank()), onClick = {
                    val secret = password.toCharArray()
                    password = ""
                    submit {
                        try {
                            if (registering) repository.register(name, secret)
                            else if (!repository.login(secret)) notice = "Could not unlock the profile."
                        } finally {
                            secret.fill('\u0000')
                        }
                    }
                }) { Text(if (registering) "Register" else "Log in") }
            }
            is AccountSession.Unlocked -> ContactTestControls(
                sharingEnabled = (session as AccountSession.Unlocked).profile.locationSharingEnabled,
            ) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Display name") },
                    singleLine = true, enabled = !busy)
                Button(enabled = !busy && name.isNotBlank() && name != savedName, onClick = {
                    submit { repository.renameDisplayName(name) }
                }) { Text("Save name") }
                TextButton(enabled = !busy, onClick = { submit {
                    val clipboard = checkNotNull(context.getSystemService(ClipboardManager::class.java))
                    clipboard.setPrimaryClip(ClipData.newPlainText("Syna invite", repository.qrPayload()))
                    notice = "Invitation copied."
                } }) { Text("Copy invite") }
                TextButton(enabled = !busy, onClick = { submit {
                    val invite = Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, repository.qrPayload())
                    context.startActivity(Intent.createChooser(invite, "Share Syna invite"))
                } }) { Text("Share invite") }
                TextButton(enabled = !busy, onClick = { submit { repository.logout() } }) { Text("Log out") }
            }
            AccountSession.MissingIdentity -> {
                Text("The saved profile has no Keystore identity. Reset it to register again.")
                TextButton(enabled = !busy, onClick = { confirmReset = true }) { Text("Reset profile") }
            }
        }
        if (busy) Text("Working…")
        notice?.let { Text(it) }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset profile?") },
            text = { Text("This deletes the local profile so you can register again.") },
            confirmButton = { TextButton(onClick = {
                confirmReset = false
                submit { repository.deleteAccount() }
            }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}
