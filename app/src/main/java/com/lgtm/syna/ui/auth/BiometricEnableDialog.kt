package com.lgtm.syna.ui.auth

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lgtm.syna.ui.components.FingerprintMark
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import kotlinx.coroutines.delay

private enum class OfferPhase { Ask, Authenticating, Enabled }

/**
 * One-time, explicit opt-in for the local biometric gate. The check morphs in
 * briefly after success so enabling feels acknowledged without adding a second
 * confirmation screen.
 */
@Composable
fun BiometricEnableDialog(
    biometric: BiometricUnlock,
    onEnabled: () -> Unit,
    onDismiss: () -> Unit,
) {
    var phase by remember { mutableStateOf(OfferPhase.Ask) }
    var error by remember { mutableStateOf<String?>(null) }
    val enabled = phase == OfferPhase.Enabled
    val scale by animateFloatAsState(
        targetValue = if (enabled) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "biometricEnabledScale",
    )
    val tint by animateColorAsState(
        targetValue = if (enabled) SynaGlowBright else SynaTextHi,
        animationSpec = tween(180),
        label = "biometricEnabledTint",
    )

    LaunchedEffect(enabled) {
        if (enabled) {
            delay(650)
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = { if (phase == OfferPhase.Ask) onDismiss() },
        containerColor = SynaSurfaceHigh,
        title = {
            Text(
                text = "Unlock with fingerprint?",
                style = SynaType.Title,
                color = SynaTextHi,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(56.dp).scale(scale), contentAlignment = Alignment.Center) {
                    if (enabled) {
                        SynaGlyph(
                            kind = SynaGlyphKind.CheckCircle,
                            size = 34.dp,
                            tint = tint,
                        )
                    } else {
                        FingerprintMark(size = 34.dp, tint = tint)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (enabled) {
                        "Fingerprint unlock is on."
                    } else {
                        "Use your fingerprint instead of your password on this device."
                    },
                    style = SynaType.Body,
                    color = SynaTextLo,
                    textAlign = TextAlign.Center,
                )
                error?.let { message ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = message,
                        style = SynaType.Caption,
                        color = SynaDanger,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = phase == OfferPhase.Ask,
                onClick = {
                    error = null
                    phase = OfferPhase.Authenticating
                    biometric.authenticate(
                        onSuccess = {
                            phase = OfferPhase.Enabled
                            onEnabled()
                        },
                        onError = { message ->
                            phase = OfferPhase.Ask
                            error = message
                        },
                        onCancelled = {
                            if (phase == OfferPhase.Authenticating) phase = OfferPhase.Ask
                        },
                    )
                },
            ) {
                Text(
                    text = when (phase) {
                        OfferPhase.Ask -> "Enable"
                        OfferPhase.Authenticating -> "Waiting…"
                        OfferPhase.Enabled -> "Enabled"
                    },
                    color = SynaGlowBright,
                )
            }
        },
        dismissButton = {
            TextButton(enabled = phase == OfferPhase.Ask, onClick = onDismiss) {
                Text("Not now", color = SynaTextLo)
            }
        },
    )
}
