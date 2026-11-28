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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lgtm.core.network.api.IdentityManager
import com.lgtm.syna.ui.components.InitialsAvatar
import com.lgtm.syna.ui.components.SynaBeaconMark
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaBlue
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairline
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.util.SynaCallsigns
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

private val TitleStyle = SynaType.HeadlineMd
private val BodyStyle = SynaType.BodyMd
private val LabelStyle = SynaType.BodyMd.copy(
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.SemiBold,
)
private val MonoMetaStyle = SynaType.LabelCodeMd.copy(
    fontSize = 11.sp,
    lineHeight = 15.sp,
    letterSpacing = 0.2.sp,
)
private val CaptionStyle = SynaType.BodyMd.copy(fontSize = 11.sp, lineHeight = 16.sp)

/**
 * Local-only sign-in (PLAN-ADDITIONS §3.1).
 *
 * There are no credentials to enter: when a key is already on this device the
 * screen continues it, and when none exists it offers the same local callsign
 * form as Onboarding and then the QR pairing step. This composable never starts
 * the transport; Home owns that.
 */
@Composable
fun LoginScreen(
    identity: IdentityManager,
    displayName: String,
    onNameChange: (String) -> Unit,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onSignedIn: (String) -> Unit,
) {
    val vm: LoginViewModel = viewModel { LoginViewModel(identity) }
    val hasIdentity = remember { vm.hasIdentity() }

    var name by rememberSaveable { mutableStateOf(displayName) }
    var creating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmReplace by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun signIn() {
        val trimmed = name.trim().take(24)
        if (trimmed.isEmpty() || creating) return
        creating = true
        error = null
        scope.launch {
            // Let the Creating frame render before the synchronous fake create.
            yield()
            val result = vm.signIn(trimmed)
            creating = false
            if (result.isSuccess) {
                onNameChange(trimmed)
                onSignedIn(trimmed)
            } else {
                error = "Could not create a local key. Try again."
            }
        }
    }

    fun replaceKey() {
        confirmReplace = false
        val fallback = displayName.trim().take(24).ifBlank { "Local Node" }
        error = null
        val result = vm.replace(fallback)
        if (result.isSuccess) {
            onNameChange(fallback)
            onSignedIn(fallback)
        } else {
            error = "Could not create a local key. Try again."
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
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val scrollable = maxHeight < 640.dp
            val outer = if (scrollable) {
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            } else {
                Modifier.fillMaxSize()
            }
            Column(
                modifier = outer.padding(horizontal = 24.dp, vertical = 24.dp),
                verticalArrangement = if (scrollable) Arrangement.Top else Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 384.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (hasIdentity) {
                        ExistingIdentityContent(
                            callsign = vm.existingName(displayName),
                            handle = vm.handle() ?: "@node",
                            peerIdShort = vm.peerIdShort() ?: "—",
                            fullPeerId = vm.fullPeerId(),
                            canGoBack = canGoBack,
                            onBack = onBack,
                            onContinue = onContinue,
                            onReplace = { confirmReplace = true },
                            error = error,
                        )
                    } else {
                        CreateIdentityContent(
                            name = name,
                            onNameChange = { name = it.take(24) },
                            onRandomize = { name = SynaCallsigns.random(excluding = name) },
                            creating = creating,
                            error = error,
                            canGoBack = canGoBack,
                            onBack = onBack,
                            onSubmit = ::signIn,
                        )
                    }
                }
            }
        }
    }

    if (confirmReplace) {
        ReplaceKeyDialog(
            onDismiss = { confirmReplace = false },
            onConfirm = ::replaceKey,
        )
    }
}

// ---------------------------------------------------------------------------
// No key: local create / recovery
// ---------------------------------------------------------------------------

@Composable
private fun CreateIdentityContent(
    name: String,
    onNameChange: (String) -> Unit,
    onRandomize: () -> Unit,
    creating: Boolean,
    error: String?,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onSubmit: () -> Unit,
) {
    if (canGoBack) {
        BackRow(onBack = onBack)
        Spacer(Modifier.height(12.dp))
    }

    SynaBeaconMark(size = 72.dp)
    Spacer(Modifier.height(16.dp))

    Text(
        text = "LOCAL · THIS DEVICE",
        style = MonoMetaStyle,
        color = SynaTealMuted,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = "Sign in locally",
        style = TitleStyle,
        color = SynaTextHi,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(6.dp))
    Text(
        text = "No account. No server. Your key stays on this device.",
        style = BodyStyle,
        color = SynaTextLo,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = 320.dp),
    )
    Spacer(Modifier.height(24.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SynaSurface)
            .border(1.dp, SynaHairlineSoft, RoundedCornerShape(12.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "Callsign", style = LabelStyle, color = SynaTextLo)
        CallsignField(name = name, onNameChange = onNameChange)
        RandomizeAction(onClick = onRandomize)
        LockNote(text = "Local label only · not an account")
        SignInButton(
            creating = creating,
            enabled = name.isNotBlank() && !creating,
            onClick = onSubmit,
        )
        if (error != null) {
            Text(text = error, style = CaptionStyle, color = SynaDanger)
        }
    }

    Spacer(Modifier.height(24.dp))
    Footer()
}

// ---------------------------------------------------------------------------
// Existing key: continue or replace
// ---------------------------------------------------------------------------

@Composable
private fun ExistingIdentityContent(
    callsign: String,
    handle: String,
    peerIdShort: String,
    fullPeerId: String?,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onReplace: () -> Unit,
    error: String?,
) {
    Row(
        Modifier.fillMaxWidth().height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (canGoBack) {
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
        Text(text = "LOCAL SIGN-IN", style = MonoMetaStyle, color = SynaGlowBright)
        Spacer(Modifier.weight(1f))
        Text(text = "THIS DEVICE", style = MonoMetaStyle, color = SynaLost)
    }

    Spacer(Modifier.height(24.dp))

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            InitialsAvatar(
                name = callsign,
                size = 72.dp,
                shape = RoundedCornerShape(16.dp),
                background = SynaSurfaceHighest,
                contentColor = SynaTextHi,
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(14.dp)
                    .background(SynaBg, CircleShape)
                    .padding(3.dp)
                    .background(SynaTealMuted, CircleShape)
                    .semantics { contentDescription = "Key ready" },
            )
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = callsign,
                style = TitleStyle,
                color = SynaTextHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = handle, style = MonoMetaStyle, color = SynaBlue)
            Text(
                text = peerIdShort,
                style = MonoMetaStyle,
                color = SynaTextHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    Spacer(Modifier.height(24.dp))

    PeerIdRow(peerIdShort = peerIdShort, fullPeerId = fullPeerId)

    Spacer(Modifier.height(20.dp))

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(6.dp).background(SynaTealMuted, CircleShape))
        Text(text = "Key ready", style = CaptionStyle, color = SynaTextLo)
    }

    Spacer(Modifier.height(24.dp))

    Button(
        onClick = onContinue,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SynaGlowBright,
            contentColor = SynaOnBrightTeal,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text(
            text = "Continue as $callsign",
            style = LabelStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(8.dp))
        SynaGlyph(SynaGlyphKind.ArrowForward, size = 18.dp, tint = SynaOnBrightTeal)
    }

    Spacer(Modifier.height(12.dp))

    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, SynaHairline, RoundedCornerShape(8.dp))
            .clickable(onClick = onReplace)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(text = "Use a different callsign", style = LabelStyle, color = SynaTextHi)
    }

    if (error != null) {
        Spacer(Modifier.height(8.dp))
        Text(text = error, style = CaptionStyle, color = SynaDanger)
    }

    Spacer(Modifier.height(24.dp))

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SynaGlyph(SynaGlyphKind.Lock, size = 12.dp, tint = SynaTextLo.copy(alpha = 0.7f))
        Text(
            text = "Your key never leaves this device. There is no server backup.",
            style = CaptionStyle,
            color = SynaTextLo.copy(alpha = 0.7f),
        )
    }

    Spacer(Modifier.height(32.dp))
    Footer()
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
private fun CallsignField(name: String, onNameChange: (String) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(8.dp)

    BasicTextField(
        value = name,
        onValueChange = onNameChange,
        singleLine = true,
        textStyle = BodyStyle.copy(fontWeight = FontWeight.Medium, color = SynaTextHi),
        cursorBrush = SolidColor(SynaGlowBright),
        interactionSource = interaction,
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
                    if (name.isEmpty()) {
                        Text(
                            text = "e.g. Raven-1",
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
private fun RandomizeAction(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SynaGlyph(SynaGlyphKind.Shuffle, size = 16.dp, tint = SynaGlowBright)
        Text(text = "Randomize", style = LabelStyle, color = SynaGlowBright)
    }
}

@Composable
private fun LockNote(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SynaGlyph(SynaGlyphKind.Lock, size = 12.dp, tint = SynaTextLo.copy(alpha = 0.7f))
        Text(
            text = text,
            style = CaptionStyle,
            color = SynaTextLo.copy(alpha = 0.7f),
        )
    }
}

@Composable
private fun SignInButton(creating: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "login-create")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
        ),
        label = "login-create-angle",
    )

    Button(
        onClick = onClick,
        enabled = enabled,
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
        if (creating) {
            SynaGlyph(
                SynaGlyphKind.Sync,
                size = 18.dp,
                tint = SynaOnBrightTeal,
                modifier = Modifier.rotate(angle),
            )
            Spacer(Modifier.width(8.dp))
            Text(text = "Creating local key…", style = LabelStyle)
        } else {
            Text(text = "Sign in locally", style = LabelStyle)
            Spacer(Modifier.width(8.dp))
            SynaGlyph(SynaGlyphKind.ArrowForward, size = 18.dp, tint = SynaOnBrightTeal)
        }
    }
}

@Composable
private fun PeerIdRow(peerIdShort: String, fullPeerId: String?) {
    val clipboard = LocalClipboardManager.current
    var copied by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1_500)
            copied = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(SynaHairlineSoft))
        Row(
            Modifier.fillMaxWidth().height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SynaGlyph(SynaGlyphKind.Fingerprint, size = 16.dp, tint = SynaLost)
            Text(text = "Peer ID", style = LabelStyle, color = SynaTextLo)
            Text(
                text = peerIdShort,
                modifier = Modifier.weight(1f),
                style = MonoMetaStyle.copy(fontWeight = FontWeight.SemiBold),
                color = SynaTextHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        fullPeerId?.let { clipboard.setText(AnnotatedString(it)) }
                        copied = true
                    }
                    .semantics { contentDescription = "Copy peer ID" },
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(
                    kind = if (copied) SynaGlyphKind.CheckCircle else SynaGlyphKind.Copy,
                    size = 18.dp,
                    tint = if (copied) SynaGlowBright else SynaTextLo,
                )
            }
        }
    }
}

@Composable
private fun Footer() {
    Text(
        text = "Syna · local only",
        modifier = Modifier.fillMaxWidth(),
        style = MonoMetaStyle,
        color = SynaHairline,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun ReplaceKeyDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SynaSurface,
        titleContentColor = SynaTextHi,
        textContentColor = SynaTextLo,
        title = { Text("Replace local key?") },
        text = {
            Text(
                "This creates a new key and a new peer ID on this device. " +
                    "The old local key cannot be recovered.",
                style = BodyStyle,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = "Replace local key", color = SynaDanger)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
