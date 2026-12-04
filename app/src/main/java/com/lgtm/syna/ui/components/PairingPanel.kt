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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import com.lgtm.syna.ui.theme.SynaHairline
import com.lgtm.syna.ui.theme.SynaLost
import com.lgtm.syna.ui.theme.SynaOnBrightTeal
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaTealMuted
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
    data class Added(val name: String) : PairState
    data class Error(val message: String) : PairState
}

private val PanelShape = RoundedCornerShape(12.dp)
private val FieldShape = RoundedCornerShape(8.dp)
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
 * - [PairMode.SCAN] explains that the camera is unavailable and adds a pasted
 *   invite through [onAdd]. Only a repository success is reported as added.
 */
@Composable
fun PairingPanel(
    mode: PairMode,
    displayName: String,
    payload: String?,
    onAdd: suspend (String) -> Result<Friend>,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true,
    showFootnote: Boolean = true,
) {
    when (mode) {
        PairMode.SHOW -> ShowPanel(
            displayName = displayName,
            payload = payload,
            modifier = modifier,
            showTitle = showTitle,
            showFootnote = showFootnote,
        )
        PairMode.SCAN -> ScanPanel(
            onAdd = onAdd,
            modifier = modifier,
            showTitle = showTitle,
            showFootnote = showFootnote,
        )
    }
}

@Composable
private fun ShowPanel(
    displayName: String,
    payload: String?,
    modifier: Modifier,
    showTitle: Boolean,
    showFootnote: Boolean,
) {
    val clipboard = LocalClipboardManager.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(SynaSurface)
            .border(1.dp, SynaHairline, PanelShape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showTitle) {
            Text(
                text = "Your pairing code",
                style = SynaType.HeadlineSm,
                color = SynaTextHi,
            )
        }
        Text(
            text = displayName,
            style = CaptionStyle,
            color = SynaTealMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (payload != null) {
            QrCard(payload = payload, modifier = Modifier.fillMaxWidth())
            SecondaryAction(
                label = "Copy code",
                onClick = { clipboard.setText(AnnotatedString(payload)) },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Text(
                text = "Create a local identity first.",
                style = SynaType.BodyMd,
                color = SynaTextLo,
            )
        }
        if (showFootnote) {
            Footnote("This build shows the code as text. A scannable QR image is not included yet.")
        }
    }
}

@Composable
private fun ScanPanel(
    onAdd: suspend (String) -> Result<Friend>,
    modifier: Modifier,
    showTitle: Boolean,
    showFootnote: Boolean,
) {
    var code by rememberSaveable { mutableStateOf("") }
    var state by remember { mutableStateOf<PairState>(PairState.Idle) }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val adding = state == PairState.Adding

    fun submit() {
        if (code.isBlank() || adding) return
        state = PairState.Adding
        scope.launch {
            state = onAdd(code).fold(
                onSuccess = { PairState.Added(it.displayName) },
                onFailure = { PairState.Error(pairErrorMessage(it)) },
            )
        }
    }

    Column(
        modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(SynaSurface)
            .border(1.dp, SynaHairline, PanelShape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showTitle) {
            Text(
                text = "Camera not available",
                style = SynaType.HeadlineSm,
                color = SynaTextHi,
            )
        }
        Text(
            text = "This build has no camera or QR decoder. Paste the friend's pairing code " +
                "below; Syna adds it to your contacts once the code and key check out.",
            style = SynaType.BodyMd,
            color = SynaTextLo,
        )
        Text(text = "Friend's pairing code", style = LabelStyle, color = SynaTextLo)
        CodeField(
            value = code,
            onValueChange = {
                code = it
                state = PairState.Idle
            },
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SecondaryAction(
                label = "Paste",
                onClick = {
                    clipboard.getText()?.text?.let { pasted ->
                        if (pasted.isNotBlank()) {
                            code = pasted
                            state = PairState.Idle
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = ::submit,
                enabled = code.isNotBlank() && !adding,
                shape = FieldShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SynaGlowBright,
                    contentColor = SynaOnBrightTeal,
                    disabledContainerColor = SynaGlowBright.copy(alpha = 0.35f),
                    disabledContentColor = SynaOnBrightTeal.copy(alpha = 0.7f),
                ),
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Text(
                    text = if (adding) "Adding…" else "Add friend",
                    style = LabelStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        when (val result = state) {
            is PairState.Added -> {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Added ${result.name}",
                        style = SynaType.BodyMd.copy(fontWeight = FontWeight.SemiBold),
                        color = SynaTextHi,
                    )
                    Text(
                        text = "Saved to your contacts on this device.",
                        style = CaptionStyle,
                        color = SynaTealMuted,
                    )
                }
            }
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
private fun CodeField(value: String, onValueChange: (String) -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(FieldShape)
            .background(SynaSurfaceHighest.copy(alpha = 0.6f))
            .border(1.dp, SynaHairline, FieldShape)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = "syna://…",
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
}

@Composable
private fun SecondaryAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .height(48.dp)
            .clip(FieldShape)
            .border(1.dp, SynaHairline, FieldShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, style = LabelStyle, color = SynaTextHi)
    }
}

@Composable
private fun Footnote(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SynaGlyph(SynaGlyphKind.Lock, size = 12.dp, tint = SynaLost)
        Text(text = text, style = CaptionStyle, color = SynaLost)
    }
}
