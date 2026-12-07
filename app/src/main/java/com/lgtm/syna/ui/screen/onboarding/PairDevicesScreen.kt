package com.lgtm.syna.ui.screen.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.components.AuthPrimaryButton
import com.lgtm.syna.ui.components.AuthScaffold
import com.lgtm.syna.ui.components.PairMode
import com.lgtm.syna.ui.components.PairingPanel
import com.lgtm.syna.ui.components.QrCard
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.screen.pair.PairViewModel
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import kotlinx.coroutines.launch

/**
 * Onboarding step 2: pair the first friend and leave for Home.
 *
 * The real invite still comes from [PairViewModel.myPayload]; the dialog is the
 * existing [PairingPanel] in SHOW or SCAN mode. A successful add is surfaced on
 * the step instead of silently unlocking the app, and "Skip for now" becomes
 * "Open Syna" once a friend has been paired.
 */
@Composable
fun PairDevicesScreen(
    container: AppContainer,
    name: String,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    val vm: PairViewModel = viewModel { PairViewModel(container.profile, container.contacts, container.network) }
    var payload by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var dialogMode by rememberSaveable { mutableStateOf<String?>(null) }
    var pairedName by rememberSaveable { mutableStateOf<String?>(null) }
    var pairedPending by rememberSaveable { mutableStateOf(false) }
    val incoming by vm.incoming.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        runCatching { vm.myPayload() }
            .onSuccess { payload = it }
            .onFailure { onBack() }
        loading = false
    }

    AuthScaffold(
        stepLabel = "STEP 2 OF 2",
        title = "Pair your first friend",
        subtitle = "One QR code connects you. You can add more later.",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onBack)
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.ArrowBack, size = 20.dp, tint = SynaTextHi)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Your pairing code",
                style = SynaType.Label,
                color = SynaTextLo,
            )
        }
        Spacer(Modifier.height(10.dp))

        val currentPayload = payload
        if (currentPayload != null) {
            QrCard(payload = currentPayload, modifier = Modifier.fillMaxWidth())
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(SynaBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (loading) "Preparing your code…" else "Code unavailable",
                    style = SynaType.Caption,
                    color = SynaTextLo,
                )
            }
        }

        val paired = pairedName
        if (paired != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (pairedPending) "Waiting for $paired to accept" else "Paired with $paired",
                style = SynaType.Caption,
                color = SynaTealMuted,
            )
        }

        Spacer(Modifier.height(20.dp))
        AuthPrimaryButton(
            label = "Scan their QR",
            enabled = true,
            loading = false,
            onClick = { dialogMode = "scan" },
        )
        Spacer(Modifier.height(8.dp))
        PanelTextAction(
            label = "Show my QR",
            enabled = payload != null,
            color = SynaTextHi,
            onClick = { dialogMode = "show" },
        )
        Spacer(Modifier.height(4.dp))
        PanelTextAction(
            label = if (paired != null) "Open Syna" else "Skip for now",
            color = SynaTextLo,
            onClick = onDone,
        )
    }

    val mode = dialogMode
    if (mode != null) {
        Dialog(onDismissRequest = { dialogMode = null }) {
            PairingPanel(
                mode = if (mode == "scan") PairMode.SCAN else PairMode.SHOW,
                displayName = name,
                payload = payload,
                onAdd = { raw ->
                    vm.addFriend(raw).also { result ->
                        result.getOrNull()?.let { friend ->
                            pairedName = friend.displayName
                            pairedPending = friend.pairingState != com.lgtm.core.data.model.PairingState.MUTUAL
                            dialogMode = null
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    incoming?.let { request ->
        AlertDialog(
            onDismissRequest = vm::dismissIncoming,
            title = { Text("Pair request") },
            text = {
                Text(
                    "${request.displayName} wants to pair with you. " +
                        "Accepting adds each other as contacts; it does not share your location.",
                )
            },
            confirmButton = {
                TextButton(onClick = { scope.launch { vm.accept(request) } }) { Text("Accept") }
            },
            dismissButton = {
                TextButton(onClick = { scope.launch { vm.decline(request) } }) { Text("Decline") }
            },
            containerColor = com.lgtm.syna.ui.theme.SynaSurface,
            titleContentColor = SynaTextHi,
            textContentColor = SynaTextLo,
        )
    }
}

@Composable
private fun PanelTextAction(
    label: String,
    onClick: () -> Unit,
    color: Color,
    enabled: Boolean = true,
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
