package com.lgtm.syna.ui.screen.login

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.core.data.repository.ProfileRepository
import com.lgtm.syna.ui.components.SynaBeaconMark
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairline
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaSurfaceLow
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import kotlinx.coroutines.launch

private val HeroTitleStyle = SynaType.Title.copy(fontSize = 24.sp, lineHeight = 30.sp)
private val BodyStyle = SynaType.Body
private val LabelStyle = SynaType.Label
private val CaptionStyle = SynaType.Caption

private enum class UnlockState { Idle, Unlocking, Resetting }

/**
 * Password unlock for the local account.
 *
 * A locked profile sees the password form; a profile whose identity key is gone
 * sees the recovery panel and can reset the local profile. Successful unlock and
 * reset are both reflected by [AccountSession], so SynaNav owns the next route.
 */
@Composable
fun LoginScreen(
    profile: ProfileRepository,
    session: AccountSession,
    canGoBack: Boolean,
    onBack: () -> Unit,
) {
    val vm: LoginViewModel = viewModel { LoginViewModel(profile) }
    var password by remember { mutableStateOf("") }
    var state by remember { mutableStateOf(UnlockState.Idle) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val missingIdentity = session == AccountSession.MissingIdentity

    fun unlock() {
        if (state != UnlockState.Idle || password.isEmpty()) return
        val buffer = password.toCharArray()
        error = null
        state = UnlockState.Unlocking
        scope.launch {
            try {
                if (!vm.unlock(buffer)) error = "Wrong password"
                // Success is routed by the session flow in SynaNav.
            } catch (_: Exception) {
                error = "Could not unlock. Try again."
            } finally {
                buffer.fill('\u0000')
                state = UnlockState.Idle
            }
        }
    }

    fun resetProfile() {
        if (state != UnlockState.Idle) return
        error = null
        state = UnlockState.Resetting
        scope.launch {
            try {
                vm.resetLocalProfile()
                // The session becomes Unregistered; SynaNav moves to onboarding.
            } catch (_: Exception) {
                error = "Could not reset the local profile. Try again."
            } finally {
                state = UnlockState.Idle
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(SynaBg)
            .imePadding()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 384.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (canGoBack) {
                    BackRow(onBack = onBack)
                    Spacer(Modifier.height(12.dp))
                }

                SynaBeaconMark(size = 72.dp)
                Spacer(Modifier.height(16.dp))

                Text(
                    text = "LOCAL ACCOUNT",
                    style = LabelStyle,
                    color = SynaTealMuted,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (missingIdentity) "Identity missing" else "Unlock Syna",
                    style = HeroTitleStyle,
                    color = SynaTextHi,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (missingIdentity) {
                        "The account is still here, but its identity key is gone from this device."
                    } else {
                        "Enter your password to open this local profile."
                    },
                    style = BodyStyle,
                    color = SynaTextLo,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 320.dp),
                )
                Spacer(Modifier.height(24.dp))

                if (missingIdentity) {
                    MissingIdentityPanel(
                        resetting = state == UnlockState.Resetting,
                        error = error,
                        onReset = ::resetProfile,
                    )
                } else {
                    PasswordField(
                        password = password,
                        onPasswordChange = { password = it },
                    )
                    Spacer(Modifier.height(12.dp))
                    UnlockButton(
                        state = state,
                        enabled = password.isNotEmpty(),
                        onUnlock = ::unlock,
                    )
                    if (error != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = error.orEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            style = CaptionStyle,
                            color = SynaDanger,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))
                Text(
                    text = "Syna · local account",
                    modifier = Modifier.fillMaxWidth(),
                    style = CaptionStyle,
                    color = SynaHairline,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Password unlock
// ---------------------------------------------------------------------------

@Composable
private fun PasswordField(
    password: String,
    onPasswordChange: (String) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(8.dp)

    BasicTextField(
        value = password,
        onValueChange = onPasswordChange,
        singleLine = true,
        textStyle = BodyStyle.copy(fontWeight = FontWeight.Medium, color = SynaTextHi),
        cursorBrush = SolidColor(SynaGlowBright),
        interactionSource = interaction,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth().height(48.dp),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SynaSurfaceHighest.copy(alpha = 0.60f), shape)
                    .border(1.dp, if (focused) SynaGlowBright else SynaHairline, shape)
                    .padding(start = 14.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (password.isEmpty()) {
                        Text(
                            text = "Password",
                            style = BodyStyle.copy(fontWeight = FontWeight.Medium),
                            color = SynaTextLo.copy(alpha = 0.50f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            }
        },
    )
}

@Composable
private fun UnlockButton(state: UnlockState, enabled: Boolean, onUnlock: () -> Unit) {
    Button(
        onClick = onUnlock,
        enabled = enabled && state == UnlockState.Idle,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SynaGlowBright,
            contentColor = SynaOnBrightTeal,
            disabledContainerColor = SynaGlowBright.copy(alpha = 0.35f),
            disabledContentColor = SynaOnBrightTeal.copy(alpha = 0.60f),
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        if (state == UnlockState.Unlocking) {
            SynaGlyph(
                SynaGlyphKind.Sync,
                size = 18.dp,
                tint = SynaOnBrightTeal,
                modifier = Modifier.rotate(spinAngle()),
            )
            Spacer(Modifier.width(8.dp))
            Text(text = "Unlocking…", style = LabelStyle)
        } else {
            Text(text = "Unlock", style = LabelStyle)
            Spacer(Modifier.width(8.dp))
            SynaGlyph(SynaGlyphKind.ArrowForward, size = 18.dp, tint = SynaOnBrightTeal)
        }
    }
}

// ---------------------------------------------------------------------------
// Missing identity recovery
// ---------------------------------------------------------------------------

@Composable
private fun MissingIdentityPanel(
    resetting: Boolean,
    error: String?,
    onReset: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SynaSurfaceLow)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SynaGlyph(SynaGlyphKind.KeyOff, size = 18.dp, tint = SynaDanger)
            Text(text = "Key not found", style = LabelStyle, color = SynaTextHi)
        }
        Text(
            text = "Syna cannot unlock this profile without the identity key that was stored on " +
                "this device. Resetting creates an empty local profile and removes the old one.",
            style = CaptionStyle,
            color = SynaTextLo,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, SynaHairline, RoundedCornerShape(8.dp))
                .clickable(enabled = !resetting, onClick = onReset)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (resetting) {
                SynaGlyph(
                    SynaGlyphKind.Sync,
                    size = 16.dp,
                    tint = SynaDanger,
                    modifier = Modifier.rotate(spinAngle()),
                )
                Spacer(Modifier.width(8.dp))
                Text(text = "Resetting…", style = LabelStyle, color = SynaDanger)
            } else {
                SynaGlyph(SynaGlyphKind.DeleteSweep, size = 16.dp, tint = SynaDanger)
                Spacer(Modifier.width(8.dp))
                Text(text = "Reset local profile", style = LabelStyle, color = SynaDanger)
            }
        }
        if (error != null) {
            Text(text = error, style = CaptionStyle, color = SynaDanger)
        }
    }
}

// ---------------------------------------------------------------------------
// Shared pieces
// ---------------------------------------------------------------------------

@Composable
private fun BackRow(onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onBack)
                .semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center,
        ) {
            SynaGlyph(SynaGlyphKind.ArrowBack, size = 18.dp, tint = SynaTextHi)
        }
    }
}

@Composable
private fun spinAngle(): Float {
    val transition = rememberInfiniteTransition(label = "unlock-spin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
        ),
        label = "unlock-angle",
    )
    return angle
}
