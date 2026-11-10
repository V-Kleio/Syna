package com.lgtm.syna.ui.screen.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.QrCard
import com.lgtm.syna.ui.components.ScanQrButton
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo

@Composable
fun OnboardingScreen(container: AppContainer, onDone: () -> Unit) {
    val vm: OnboardingViewModel = viewModel { OnboardingViewModel(container.identity) }
    val returning = remember { vm.hasIdentity() }
    var name by rememberSaveable { mutableStateOf("") }
    var qr by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { if (returning) onDone() }

    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "Stay close. Even offline.",
                style = MaterialTheme.typography.headlineMedium,
                color = SynaTextHi,
                textAlign = TextAlign.Center,
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Display name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { qr = vm.createIdentity(name.ifBlank { "You" }) },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Create identity")
            }
            qr?.let {
                Text(
                    "Share this code, or scan a friend's.",
                    style = MaterialTheme.typography.labelSmall,
                    color = SynaTextLo,
                )
                QrCard(payload = it, modifier = Modifier.fillMaxWidth())
                ScanQrButton(modifier = Modifier.fillMaxWidth())
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Start exploring") }
            }
        }
    }
}
