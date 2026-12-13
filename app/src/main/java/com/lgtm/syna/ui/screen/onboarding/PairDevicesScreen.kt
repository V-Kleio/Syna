package com.lgtm.syna.ui.screen.onboarding

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import com.lgtm.syna.AppContainer
import com.lgtm.syna.radio.RadioState
import com.lgtm.syna.ui.components.AuthScaffold
import com.lgtm.syna.ui.components.PairMode
import com.lgtm.syna.ui.components.PairModeSwitch
import com.lgtm.syna.ui.components.PairingPanel
import com.lgtm.syna.ui.components.RadioRequiredPanel
import com.lgtm.syna.ui.components.RadioStatusIcon
import com.lgtm.core.network.NearbyPermissions
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType

/**
 * Onboarding step 2: scan first, show only when the user needs to be scanned.
 *
 * The old step showed a QR card and two large Show/Scan buttons at the same
 * time. That made the user choose between two actions while one of them was
 * already on screen. This version starts on the scanner and keeps the other
 * mode one tap away on the compact switch.
 */
@Composable
fun PairDevicesScreen(
    container: AppContainer,
    name: String,
    onDone: () -> Unit,
) {
    var mode by rememberSaveable { mutableStateOf(PairMode.SCAN) }
    var payload by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var showFinishConfirm by rememberSaveable { mutableStateOf(false) }
    val radioState by container.radio.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val enableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { container.radio.refresh() }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { container.radio.refresh() }

    fun requestRadio() {
        when (val state = radioState) {
            RadioState.BluetoothOff -> runCatching {
                enableLauncher.launch(container.radio.enableIntent())
            }.onFailure {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                }
            }

            is RadioState.MissingPermissions ->
                permissionLauncher.launch(state.permissions.toTypedArray())

            RadioState.Unavailable ->
                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))

            RadioState.Ready -> Unit
        }
    }

    BackHandler(enabled = !showFinishConfirm) { showFinishConfirm = true }

    LaunchedEffect(Unit) {
        runCatching { container.pairing.myPayload() }
            .onSuccess { payload = it }
            .onFailure { onDone() }
        loading = false
    }

    AuthScaffold(
        stepLabel = "STEP 2 OF 2",
        title = "Pair your first friend",
        subtitle = "Scan their code, or show yours.",
    ) {
        if (loading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(SynaBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Preparing your code…",
                    style = SynaType.Caption,
                    color = SynaTextLo,
                )
            }
        } else if (radioState !is RadioState.Ready) {
            RadioRequiredPanel(
                state = radioState,
                onAction = ::requestRadio,
            )
        } else {
            PairingPanel(
                mode = mode,
                displayName = name,
                payload = payload,
                onAdd = { raw -> container.pairing.scan(raw) },
                showFootnote = false,
                surface = false,
                trailing = {
                    RadioStatusIcon(
                        state = radioState,
                        connected = false,
                        onClick = ::requestRadio,
                    )
                },
            )
        }

        Spacer(Modifier.height(16.dp))
        if (radioState is RadioState.Ready) {
            PairModeSwitch(
                mode = mode,
                onSelect = { mode = it },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(4.dp))
        }
        PanelTextAction(
            label = "Skip for now",
            color = SynaTextLo,
            onClick = onDone,
        )
    }

    if (showFinishConfirm) {
        AlertDialog(
            onDismissRequest = { showFinishConfirm = false },
            containerColor = SynaSurfaceHigh,
            title = {
                Text(
                    text = "Skip pairing for now?",
                    style = SynaType.Title,
                    color = SynaTextHi,
                )
            },
            text = {
                Text(
                    text = "Your account is already created. You can pair with a friend later from Home.",
                    style = SynaType.Body,
                    color = SynaTextLo,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showFinishConfirm = false
                        onDone()
                    },
                ) {
                    Text("Go to Home", color = SynaGlowBright)
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinishConfirm = false }) {
                    Text("Keep pairing", color = SynaTextLo)
                }
            },
        )
    }
}

@Composable
private fun PanelTextAction(
    label: String,
    onClick: () -> Unit,
    color: Color,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, style = SynaType.Label, color = color)
    }
}
