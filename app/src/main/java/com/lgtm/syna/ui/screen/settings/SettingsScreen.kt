package com.lgtm.syna.ui.screen.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.auth.BiometricUnlock
import com.lgtm.syna.ui.components.InitialsAvatar
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.isDebuggable
import kotlinx.coroutines.delay

private val InnerShape = RoundedCornerShape(12.dp)

/**
 * Minimal Settings: who this device is, location sharing, radio permissions and
 * the single destructive action. Everything sits flat on the background with no
 * cards and no telemetry.
 */
@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenPermissions: () -> Unit = {},
    onOpenDebug: () -> Unit = {},
    onWipeComplete: () -> Unit,
) {
    val vm: SettingsViewModel = viewModel {
        SettingsViewModel(
            container.identity,
            container.accountId,
            container.profile,
        )
    }
    val locationSharing by vm.locationSharing.collectAsStateWithLifecycle()
    val biometricEnabled by vm.biometricUnlockEnabled.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometric = remember(activity) { activity?.let(::BiometricUnlock) }
    val biometricAvailable = remember(biometric) { biometric?.isAvailable == true }
    var biometricError by rememberSaveable { mutableStateOf<String?>(null) }

    var wipeOpen by rememberSaveable { mutableStateOf(false) }
    var mapCacheOpen by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(SynaBg)
            .navigationBarsPadding(),
    ) {
        SettingsHeader(onBack = onBack)

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 40.dp),
        ) {
            SectionLabel("Network")
            ToggleRow(
                title = "Share my location",
                subtitle = "Broadcasts to secured friends",
                checked = locationSharing,
                onCheckedChange = vm::setLocationSharing,
            )
            MenuDivider()
            LinkRow(
                title = "Radio & permissions",
                onClick = onOpenPermissions,
            )

            Spacer(Modifier.height(20.dp))
            SectionLabel("Security")
            ToggleRow(
                title = "Unlock with fingerprint",
                subtitle = when {
                    !biometricAvailable -> "Set up a fingerprint in Android settings"
                    biometricEnabled -> "Use your fingerprint instead of your password"
                    else -> "Use your fingerprint to unlock this device"
                },
                checked = biometricEnabled,
                enabled = biometricAvailable || biometricEnabled,
                onCheckedChange = { enabled ->
                    biometricError = null
                    if (!enabled) {
                        vm.setBiometricUnlock(false)
                    } else {
                        biometric?.authenticate(
                            onSuccess = { vm.setBiometricUnlock(true) },
                            onError = { biometricError = it },
                        )
                    }
                },
            )
            if (biometricError != null) {
                Text(
                    text = biometricError.orEmpty(),
                    modifier = Modifier.padding(bottom = 6.dp),
                    style = SynaType.Caption,
                    color = SynaDanger,
                )
            }
            if (!biometricAvailable) {
                LinkRow(
                    title = "Set up fingerprint",
                    onClick = { openBiometricSettings(context) },
                )
            }

            if (context.isDebuggable()) {
                Spacer(Modifier.height(20.dp))
                SectionLabel("Developer")
                LinkRow(
                    title = "Debug states",
                    onClick = onOpenDebug,
                )
            }

            Spacer(Modifier.height(20.dp))

            SectionLabel("Data")
            InfoRow(
                title = "Map cache",
                onClick = { mapCacheOpen = true },
            )
            MenuDivider()
            DangerRow(
                title = "Clear local identity",
                subtitle = "Removes the key on this device",
                onClick = { wipeOpen = true },
            )
        }
    }

    if (mapCacheOpen) {
        AlertDialog(
            onDismissRequest = { mapCacheOpen = false },
            title = { Text("Map cache") },
            text = {
                Text(
                    "Only map areas you have already viewed are cached on this device. " +
                        "New areas need a connection. Syna does not download map packs.",
                )
            },
            confirmButton = {
                TextButton(onClick = { mapCacheOpen = false }) { Text("OK") }
            },
            containerColor = SynaSurface,
            titleContentColor = SynaTextHi,
            textContentColor = SynaTextLo,
        )
    }

    if (wipeOpen) {
        AlertDialog(
            onDismissRequest = { wipeOpen = false },
            title = { Text("Clear local identity?") },
            text = {
                Text(
                    "This removes the local identity key and the data saved on this device. " +
                        "You will return to onboarding to create a new node identity.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        wipeOpen = false
                        vm.wipe()
                        onWipeComplete()
                    },
                ) {
                    Text("Clear identity", color = SynaDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { wipeOpen = false }) { Text("Cancel") }
            },
            containerColor = SynaSurface,
            titleContentColor = SynaTextHi,
            textContentColor = SynaTextLo,
        )
    }
}

// ---------------------------------------------------------------------------
// Header
// ---------------------------------------------------------------------------

@Composable
private fun SettingsHeader(onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(SynaBg)
            .statusBarsPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(InnerShape)
                    .clickable(onClick = onBack)
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(SynaGlyphKind.ArrowBack, size = 24.dp, tint = SynaTextHi)
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Settings",
                modifier = Modifier.weight(1f),
                style = SynaType.Title,
                color = SynaTextHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Flat menu rows
// ---------------------------------------------------------------------------

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
        style = SynaType.Caption,
        color = SynaTextLo,
    )
}

@Composable
private fun MenuDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(SynaHairlineSoft),
    )
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = SynaType.Body.copy(fontWeight = FontWeight.SemiBold),
                color = SynaTextHi,
            )
            Text(
                text = subtitle,
                style = SynaType.Caption,
                color = SynaLost,
                maxLines = 2,
            )
        }
        SynaSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun InfoRow(
    title: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = SynaType.Body.copy(fontWeight = FontWeight.SemiBold),
            color = SynaTextHi,
        )
        SynaGlyph(SynaGlyphKind.Info, size = 18.dp, tint = SynaTextLo)
    }
}

@Composable
private fun LinkRow(
    title: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = SynaType.Body.copy(fontWeight = FontWeight.SemiBold),
            color = SynaTextHi,
        )
        SynaGlyph(SynaGlyphKind.ChevronRight, size = 18.dp, tint = SynaTextLo)
    }
}

@Composable
private fun DangerRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = SynaType.Body.copy(fontWeight = FontWeight.Medium),
                color = SynaDanger,
            )
            Text(text = subtitle, style = SynaType.Caption, color = SynaLost, maxLines = 1)
        }
        SynaGlyph(SynaGlyphKind.ChevronRight, size = 18.dp, tint = SynaLost)
    }
}

@Composable
private fun SynaSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val track by animateColorAsState(
        targetValue = if (checked) SynaGlowBright else SynaSurfaceHigh,
        animationSpec = tween(160),
        label = "biometricTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 0.dp,
        animationSpec = tween(160),
        label = "biometricThumb",
    )
    Box(
        Modifier
            .size(width = 48.dp, height = 24.dp)
            .clip(CircleShape)
            .background(track)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(2.dp),
    ) {
        Box(
            Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .background(if (checked) SynaOnBrightTeal else SynaLost, CircleShape),
        )
    }
}

private fun openBiometricSettings(context: android.content.Context) {
    val intent = Intent(Settings.ACTION_BIOMETRIC_ENROLL)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
