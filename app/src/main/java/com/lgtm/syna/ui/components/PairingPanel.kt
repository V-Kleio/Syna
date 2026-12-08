package com.lgtm.syna.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lgtm.core.data.model.Friend
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType
import kotlinx.coroutines.launch

/** The two — and only two — pairing actions (PLAN-ADDITIONS §4.1). */
enum class PairMode { SHOW, SCAN }

/** Progress of adding a pasted invite through the real contact repository. */
sealed interface PairState {
    data object Idle : PairState
    data object Adding : PairState
    data class Error(val message: String) : PairState
}

private val PanelShape = RoundedCornerShape(20.dp)
private val FieldShape = RoundedCornerShape(14.dp)
private val CaptionStyle = SynaType.BodyMd.copy(fontSize = 11.sp, lineHeight = 16.sp)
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

/**
 * Shared QR-only pairing UI, used by the onboarding step and the `pair` route so
 * the two entry points cannot drift (PLAN-ADDITIONS §4.5, §4.8).
 *
 * - [PairMode.SHOW] renders the real payload for the unlocked profile.
 * - [PairMode.SCAN] opens the camera and falls back to a pasted invite through
 *   [onAdd]. The app-level pairing modal owns the waiting/success feedback.
 */
@Composable
fun PairingPanel(
    mode: PairMode,
    displayName: String,
    payload: String?,
    onAdd: suspend (String) -> Result<Friend>,
    modifier: Modifier = Modifier,
    showFootnote: Boolean = true,
    surface: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    when (mode) {
        PairMode.SHOW -> ShowPanel(
            displayName = displayName,
            payload = payload,
            modifier = modifier,
            showFootnote = showFootnote,
            surface = surface,
            trailing = trailing,
        )
        PairMode.SCAN -> ScanPanel(
            onAdd = onAdd,
            modifier = modifier,
            showFootnote = showFootnote,
            surface = surface,
            trailing = trailing,
        )
    }
}

@Composable
private fun ShowPanel(
    displayName: String,
    payload: String?,
    modifier: Modifier,
    showFootnote: Boolean,
    surface: Boolean,
    trailing: (@Composable () -> Unit)?,
) {
    val clipboard = LocalClipboardManager.current
    val container = if (surface) {
        modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(SynaSurface)
            .padding(20.dp)
    } else {
        modifier.fillMaxWidth()
    }
    Column(
        container,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (payload != null) {
            QrCard(
                payload = payload,
                header = displayName,
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally),
            )
            CenteredAction(trailing = trailing) {
                TextButton(
                    onClick = { clipboard.setText(AnnotatedString(payload)) },
                ) {
                    Text(
                        text = "Copy pairing code",
                        style = CaptionStyle,
                        color = SynaTextLo,
                    )
                }
            }
        } else {
            Text(
                text = "Create a local identity first.",
                style = SynaType.BodyMd,
                color = SynaTextLo,
            )
        }
        if (showFootnote) {
            Footnote("The QR contains your pairing invite. Share it only with the person you are pairing.")
        }
    }
}

@Composable
private fun ScanPanel(
    onAdd: suspend (String) -> Result<Friend>,
    modifier: Modifier,
    showFootnote: Boolean,
    surface: Boolean,
    trailing: (@Composable () -> Unit)?,
) {
    var code by rememberSaveable { mutableStateOf("") }
    var state by remember { mutableStateOf<PairState>(PairState.Idle) }
    var cameraOpen by rememberSaveable { mutableStateOf(true) }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val adding = state == PairState.Adding

    fun submit(raw: String = code) {
        if (raw.isBlank() || adding) return
        state = PairState.Adding
        scope.launch {
            state = onAdd(raw).fold(
                onSuccess = { PairState.Idle },
                onFailure = { PairState.Error(pairErrorMessage(it)) },
            )
        }
    }

    val container = if (surface) {
        modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(SynaSurface)
            .padding(20.dp)
    } else {
        modifier.fillMaxWidth()
    }
    Column(
        container,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (cameraOpen) {
            QrScanner(
                onCode = { raw ->
                    cameraOpen = false
                    submit(raw)
                },
                modifier = Modifier.fillMaxWidth(),
            )
            CenteredAction(trailing = trailing) {
                TextButton(
                    onClick = { cameraOpen = false },
                ) {
                    Text(
                        text = "Enter code instead",
                        style = CaptionStyle,
                        color = SynaTextLo,
                    )
                }
            }
        } else {
            CodeField(
                value = code,
                onValueChange = {
                    code = it
                    state = PairState.Idle
                },
                onPaste = {
                    clipboard.getText()?.text?.let { pasted ->
                        if (pasted.isNotBlank()) {
                            code = pasted
                            state = PairState.Idle
                        }
                    }
                },
            )
            Button(
                onClick = { submit() },
                enabled = code.isNotBlank() && !adding,
                shape = FieldShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SynaGlowBright,
                    contentColor = SynaOnBrightTeal,
                    disabledContainerColor = SynaGlowBright.copy(alpha = 0.35f),
                    disabledContentColor = SynaOnBrightTeal.copy(alpha = 0.7f),
                ),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text(
                    text = if (adding) "Adding…" else "Add friend",
                    style = LabelStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            CenteredAction(trailing = trailing) {
                TextButton(
                    onClick = { cameraOpen = true },
                ) {
                    Text(
                        text = "Scan with camera instead",
                        style = CaptionStyle,
                        color = SynaTextLo,
                    )
                }
            }
        }

        when (val result = state) {
            is PairState.Error -> Text(
                text = result.message,
                style = SynaType.BodyMd,
                color = SynaDanger,
            )
            PairState.Adding, PairState.Idle -> Unit
        }

        if (showFootnote) {
            Footnote("Only a valid friend invite is added. Your own invite and a conflicting key are rejected.")
        }
    }
}

/** Repository errors are already user-facing; keep them, with a safe fallback. */
private fun pairErrorMessage(error: Throwable): String =
    error.message?.takeIf { it.isNotBlank() } ?: "That is not a valid Syna pairing code."

@Composable
private fun CodeField(
    value: String,
    onValueChange: (String) -> Unit,
    onPaste: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(FieldShape)
            .background(SynaSurfaceHighest.copy(alpha = 0.6f))
            .padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = "Pairing code",
                    style = MonoMetaStyle,
                    color = SynaTextLo.copy(alpha = 0.5f),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = MonoMetaStyle.copy(color = SynaTextHi),
                cursorBrush = SolidColor(SynaGlowBright),
            )
        }
        Box(
            Modifier
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onPaste)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Paste",
                style = LabelStyle,
                color = SynaGlowBright,
            )
        }
    }
}

@Composable
private fun CenteredAction(
    trailing: (@Composable () -> Unit)?,
    action: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        action()
        if (trailing != null) {
            Box(Modifier.align(Alignment.CenterEnd)) {
                trailing()
            }
        }
    }
}

@Composable
private fun Footnote(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SynaGlyph(SynaGlyphKind.Lock, size = 12.dp, tint = SynaLost)
        Text(text = text, style = CaptionStyle, color = SynaLost)
    }
}

/** Shared Show/Scan selector so the pair route and onboarding cannot drift. */
@Composable
fun PairModeSwitch(
    mode: PairMode,
    onSelect: (PairMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(30.dp)
    Row(
        modifier
            .clip(shape)
            .background(SynaSurfaceHigh.copy(alpha = 0.94f))
            .border(1.dp, SynaHairlineSoft, shape)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PairModeSegment(
            label = "Show",
            kind = SynaGlyphKind.Qr,
            selected = mode == PairMode.SHOW,
            onClick = { onSelect(PairMode.SHOW) },
        )
        PairModeSegment(
            label = "Scan",
            kind = SynaGlyphKind.Scan,
            selected = mode == PairMode.SCAN,
            onClick = { onSelect(PairMode.SCAN) },
        )
    }
}

@Composable
private fun PairModeSegment(
    label: String,
    kind: SynaGlyphKind,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (selected) SynaSurfaceHighest else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SynaGlyph(
            kind = kind,
            size = 18.dp,
            tint = if (selected) SynaGlowBright else SynaTextLo,
        )
        Text(
            text = label,
            style = LabelStyle,
            color = if (selected) SynaGlowBright else SynaTextLo,
            maxLines = 1,
        )
    }
}
