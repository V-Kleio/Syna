package com.lgtm.syna.dev

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lgtm.core.network.fake.FakeSynaNetwork

private enum class DevScreen { MENU, TRANSPORT, SECURE, SENSORS, FAKE, PROFILE }

@Composable
fun DevHome() {
    var screen by rememberSaveable { mutableStateOf(DevScreen.MENU) }
    BackHandler(enabled = screen != DevScreen.MENU) { screen = DevScreen.MENU }

    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
        Box(Modifier.padding(padding)) {
            when (screen) {
                DevScreen.MENU -> DevMenu(
                    onTransport = { screen = DevScreen.TRANSPORT },
                    onSecure = { screen = DevScreen.SECURE },
                    onSensors = { screen = DevScreen.SENSORS },
                    onFake = { screen = DevScreen.FAKE },
                    onProfile = { screen = DevScreen.PROFILE },
                )
                DevScreen.TRANSPORT -> TransportTestScreen()
                DevScreen.SECURE -> SecureChatTestScreen()
                DevScreen.SENSORS -> SensorsTestScreen()
                DevScreen.PROFILE -> ProfileTestScreen()
                DevScreen.FAKE -> {
                    val scope = rememberCoroutineScope()
                    val network = remember { FakeSynaNetwork(scope) }
                    FakeNetworkDemoScreen(network)
                }
            }
        }
    }
}

@Composable
private fun DevMenu(
    onTransport: () -> Unit,
    onSecure: () -> Unit,
    onSensors: () -> Unit,
    onFake: () -> Unit,
    onProfile: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Syna · developer menu", style = MaterialTheme.typography.headlineSmall)
        Button(onClick = onTransport, modifier = Modifier.fillMaxWidth()) {
            Text("Raw transport test (T1)")
        }
        Button(onClick = onSecure, modifier = Modifier.fillMaxWidth()) {
            Text("Secure chat test (T2/T3)")
        }
        Button(onClick = onSensors, modifier = Modifier.fillMaxWidth()) {
            Text("Sensors test (GPS + compass)")
        }
        Button(onClick = onFake, modifier = Modifier.fillMaxWidth()) {
            Text("Fake network demo")
        }
        Button(onClick = onProfile, modifier = Modifier.fillMaxWidth()) {
            Text("Local profile test (M2)")
        }
    }
}
