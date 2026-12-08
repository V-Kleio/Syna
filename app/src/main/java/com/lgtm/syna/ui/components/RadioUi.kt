package com.lgtm.syna.ui.components

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lgtm.core.network.NearbyPermissions
import com.lgtm.syna.radio.RadioState
import com.lgtm.syna.ui.theme.SynaAmber
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType

@Composable
fun RadioStatusIcon(
    state: RadioState,
    connected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val off = state !is RadioState.Ready
    val tint = if (off) SynaTextLo.copy(alpha = 0.35f) else SynaTextHi
    val dot = when {
        connected && !off -> SynaGlowBright
        state is RadioState.MissingPermissions -> SynaAmber
        else -> null
    }
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = when {
                    state is RadioState.BluetoothOff -> "Bluetooth is off"
                    state is RadioState.MissingPermissions -> "Nearby access is off"
                    state is RadioState.Unavailable -> "Bluetooth is unavailable"
                    connected -> "Bluetooth is on and connected"
                    else -> "Bluetooth is on"
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        SynaGlyph(SynaGlyphKind.Bluetooth, size = 21.dp, tint = tint)
        if (dot != null) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 5.dp, bottom = 5.dp)
                    .size(8.dp)
                    .background(dot, CircleShape)
                    .border(2.dp, SynaBg, CircleShape),
            )
        }
    }
}

@Composable
fun RadioStatusRow(
    state: RadioState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = radioLabel(state)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "$label. Open Bluetooth settings" }
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SynaGlyph(SynaGlyphKind.Bluetooth, size = 17.dp, tint = SynaTextLo.copy(alpha = 0.45f))
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = SynaType.BodyMd,
            color = SynaTextHi,
            maxLines = 1,
        )
        SynaGlyph(SynaGlyphKind.ChevronRight, size = 16.dp, tint = SynaTextLo)
    }
}

@Composable
fun RadioRequiredPanel(
    state: RadioState,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SynaGlyph(
            kind = SynaGlyphKind.Bluetooth,
            size = 28.dp,
            tint = SynaTextLo.copy(alpha = 0.5f),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = radioTitle(state),
            style = SynaType.HeadlineSm,
            color = SynaTextHi,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = radioBody(state),
            style = SynaType.BodyMd,
            color = SynaTextLo,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onAction,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SynaGlowBright,
                contentColor = SynaOnBrightTeal,
            ),
        ) {
            Text(radioAction(state), fontWeight = FontWeight.SemiBold)
        }
        if (onDismiss != null) {
            TextButton(onClick = onDismiss) {
                Text("Not now", color = SynaTextLo)
            }
        }
    }
}

@Composable
fun RadioIssueDialog(
    state: RadioState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    extraActionLabel: String? = null,
    onExtraAction: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val enableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { onRefresh() }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { onRefresh() }

    fun primaryAction() {
        when (state) {
            RadioState.BluetoothOff -> {
                val missing = NearbyPermissions.missing(context)
                if (missing.isNotEmpty()) {
                    permissionLauncher.launch(missing.toTypedArray())
                } else {
                    runCatching {
                        enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                    }.onFailure {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        }
                    }
                }
            }

            is RadioState.MissingPermissions ->
                permissionLauncher.launch(state.permissions.toTypedArray())

            RadioState.Unavailable -> onDismiss()
            RadioState.Ready -> onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier.fillMaxSize().padding(horizontal = 28.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = SynaSurface,
                tonalElevation = 0.dp,
            ) {
                Column(
                    Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SynaGlyph(
                        kind = SynaGlyphKind.Bluetooth,
                        size = 22.dp,
                        tint = SynaTextLo.copy(alpha = 0.55f),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = radioTitle(state),
                        style = SynaType.HeadlineSm,
                        color = SynaTextHi,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = radioBody(state),
                        style = SynaType.BodyMd,
                        color = SynaTextLo,
                        textAlign = TextAlign.Center,
                    )
                    if (state == RadioState.BluetoothOff) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Your saved chats still work.",
                            style = SynaType.Caption,
                            color = SynaTextLo.copy(alpha = 0.75f),
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = ::primaryAction,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SynaGlowBright,
                            contentColor = SynaOnBrightTeal,
                        ),
                    ) {
                        Text(radioAction(state), fontWeight = FontWeight.SemiBold)
                    }
                    if (extraActionLabel != null && onExtraAction != null) {
                        TextButton(onClick = onExtraAction) {
                            Text(extraActionLabel, color = SynaDanger)
                        }
                    }
                    if (state != RadioState.Unavailable) {
                        TextButton(onClick = onDismiss) {
                            Text("Not now", color = SynaTextLo)
                        }
                    }
                }
            }
        }
    }
}

private fun radioLabel(state: RadioState): String = when (state) {
    RadioState.Ready -> "Bluetooth is on"
    RadioState.BluetoothOff -> "Bluetooth is off"
    is RadioState.MissingPermissions -> "Nearby access is off"
    RadioState.Unavailable -> "Bluetooth is unavailable"
}

private fun radioTitle(state: RadioState): String = when (state) {
    RadioState.Ready -> "Bluetooth is on"
    RadioState.BluetoothOff -> "Bluetooth is off"
    is RadioState.MissingPermissions -> "Nearby access is off"
    RadioState.Unavailable -> "Bluetooth is unavailable"
}

private fun radioBody(state: RadioState): String = when (state) {
    RadioState.Ready -> "Syna can find other phones nearby."
    RadioState.BluetoothOff -> "Turn it on to find and pair with people nearby."
    is RadioState.MissingPermissions -> "Allow nearby access so Syna can find other phones."
    RadioState.Unavailable -> "This device does not expose a Bluetooth adapter."
}

private fun radioAction(state: RadioState): String = when (state) {
    RadioState.Ready -> "Close"
    RadioState.BluetoothOff -> "Turn on Bluetooth"
    is RadioState.MissingPermissions -> "Allow access"
    RadioState.Unavailable -> "Close"
}
