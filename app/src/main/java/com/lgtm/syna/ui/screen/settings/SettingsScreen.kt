package com.lgtm.syna.ui.screen.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.QrCard
import com.lgtm.syna.ui.components.ScanQrButton
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: SettingsViewModel = viewModel { SettingsViewModel(container.identity) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Text("‹") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Your Syna ID", style = MaterialTheme.typography.titleSmall, color = SynaTextLo)
            Text(
                vm.peerIdHint(),
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = FontFamily.Monospace,
                color = SynaTextHi,
            )
            Text("My QR", style = MaterialTheme.typography.titleSmall, color = SynaTextLo)
            QrCard(payload = vm.myQr(), modifier = Modifier.fillMaxWidth())
            ScanQrButton(modifier = Modifier.fillMaxWidth())
            HorizontalDivider(color = SynaSurfaceHigh)
            TextButton(onClick = { vm.wipe(); onBack() }, modifier = Modifier.fillMaxWidth()) {
                Text("Delete account", color = SynaDanger)
            }
        }
    }
}
