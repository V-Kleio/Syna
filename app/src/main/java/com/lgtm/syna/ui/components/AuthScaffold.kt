package com.lgtm.syna.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.lgtm.syna.ui.components.SynaGlyph
import com.lgtm.syna.ui.components.SynaGlyphKind
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaDanger
import com.lgtm.syna.ui.theme.SynaGlow
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaOnGlow
import com.lgtm.syna.ui.theme.SynaSurface
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaType

private val FieldShape = RoundedCornerShape(14.dp)
private val PanelShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val ButtonShape = RoundedCornerShape(14.dp)

/**
 * Shared auth chrome: a narrative header over a bottom action panel.
 *
 * The background is deliberately static — a single teal wash and two quiet
 * hairlines — so the only movement on the screen is the one-shot entrance.
 * The panel sits on the IME and keeps the primary action anchored to the fields.
 */
@Composable
fun AuthScaffold(
    stepLabel: String?,
    title: String,
    subtitle: String,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val headerAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 250),
        label = "authHeaderAlpha",
    )
    val headerRise by animateDpAsState(
        targetValue = if (visible) 0.dp else 8.dp,
        animationSpec = tween(durationMillis = 250),
        label = "authHeaderRise",
    )
    val panelAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 250),
        label = "authPanelAlpha",
    )
    val panelRise by animateDpAsState(
        targetValue = if (visible) 0.dp else 24.dp,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 380f),
        label = "authPanelRise",
    )

    Box(Modifier.fillMaxSize().background(SynaBg)) {
        AmbientBackground()
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(0, headerRise.roundToPx()) }
                    .graphicsLayer { alpha = headerAlpha }
                    .padding(start = 24.dp, end = 24.dp, top = 24.dp),
            ) {
                if (onBack != null) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onBack)
                            .semantics { contentDescription = "Back" },
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        SynaGlyph(SynaGlyphKind.ArrowBack, size = 22.dp, tint = SynaTextHi)
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (stepLabel != null) {
                    Text(
                        text = stepLabel,
                        style = SynaType.Caption,
                        color = SynaTealMuted,
                    )
                    Spacer(Modifier.height(10.dp))
                }
                Text(
                    text = title,
                    style = SynaType.LargeTitle,
                    color = SynaTextHi,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = subtitle,
                    style = SynaType.Body,
                    color = SynaTextLo,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.weight(1f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(0, panelRise.roundToPx()) }
                    .graphicsLayer { alpha = panelAlpha }
                    .clip(PanelShape)
                    .background(SynaSurfaceHigh)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
                    .navigationBarsPadding(),
            ) {
                content()
            }
        }
    }
}

/** Soft 10% teal wash at the top and at most two 4% hairlines. No animation. */
@Composable
private fun AmbientBackground() {
    val glow = SynaGlow.copy(alpha = 0.10f)
    val hairline = SynaHairlineSoft.copy(alpha = 0.04f)
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glow, Color.Transparent),
                        center = Offset(size.width * 0.5f, 0f),
                        radius = size.width * 1.05f,
                    ),
                )
                val stroke = 1.dp.toPx()
                drawLine(
                    color = hairline,
                    start = Offset(-size.width * 0.12f, size.height * 0.20f),
                    end = Offset(size.width * 1.12f, size.height * 0.04f),
                    strokeWidth = stroke,
                )
                drawLine(
                    color = hairline,
                    start = Offset(-size.width * 0.08f, size.height * 0.40f),
                    end = Offset(size.width * 1.08f, size.height * 0.24f),
                    strokeWidth = stroke,
                )
            },
    )
}

/**
 * Labelled text field with a controlled visual state.
 *
 * Password fields own their reveal toggle; other callers can pass a single
 * trailing glyph (for example the callsign shuffle).
 */
@Composable
fun AuthField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    placeholder: String = "",
    error: String? = null,
    trailingIcon: SynaGlyphKind? = null,
    trailingDescription: String = "Action",
    onTrailingClick: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    var revealed by rememberSaveable { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val hasTrailing = isPassword || trailingIcon != null
    val borderColor = when {
        error != null -> SynaDanger
        focused -> SynaGlow
        else -> SynaHairlineSoft
    }

    Column(modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = SynaType.Label,
            color = SynaTextLo,
        )
        Spacer(Modifier.height(6.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = SynaType.Body.copy(fontWeight = FontWeight.Medium, color = SynaTextHi),
            cursorBrush = SolidColor(SynaGlow),
            interactionSource = interaction,
            visualTransformation = if (isPassword && !revealed) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            keyboardOptions = keyboardOptions,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SynaSurface, FieldShape)
                        .border(1.dp, borderColor, FieldShape)
                        .padding(start = 14.dp, end = if (hasTrailing) 4.dp else 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(
                                text = placeholder,
                                style = SynaType.Body.copy(fontWeight = FontWeight.Medium),
                                color = SynaTextLo.copy(alpha = 0.50f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                    if (hasTrailing) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(
                                    enabled = if (isPassword) true else onTrailingClick != null,
                                    role = Role.Button,
                                    onClick = {
                                        if (isPassword) {
                                            revealed = !revealed
                                        } else {
                                            onTrailingClick?.invoke()
                                        }
                                    },
                                )
                                .semantics {
                                    contentDescription = if (isPassword) {
                                        if (revealed) "Hide password" else "Show password"
                                    } else {
                                        trailingDescription
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isPassword) {
                                RevealGlyph(revealed = revealed, tint = SynaTextLo)
                            } else {
                                SynaGlyph(
                                    kind = trailingIcon ?: SynaGlyphKind.Shuffle,
                                    size = 18.dp,
                                    tint = SynaGlow,
                                )
                            }
                        }
                    }
                }
            },
        )
        if (error != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = error,
                style = SynaType.Caption,
                color = SynaDanger,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** One filled action per screen; disabled fills sit at 35% and loading keeps its label. */
@Composable
fun AuthPrimaryButton(
    label: String,
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentAlpha = if (enabled) 1f else 0.35f
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(ButtonShape)
            .background(SynaGlow.copy(alpha = if (enabled) 1f else 0.35f))
            .clickable(
                enabled = enabled && !loading,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = SynaOnGlow.copy(alpha = contentAlpha),
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = label,
                style = SynaType.Label,
                color = SynaOnGlow.copy(alpha = contentAlpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A minimal eye: open when the password is visible, struck through when hidden. */
@Composable
private fun RevealGlyph(revealed: Boolean, tint: Color) {
    Canvas(Modifier.size(20.dp)) {
        val unit = size.minDimension / 24f
        if (unit <= 0f) return@Canvas
        scale(scaleX = unit, scaleY = unit, pivot = Offset.Zero) {
            val stroke = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val eye = Path().apply {
                moveTo(3f, 12f)
                cubicTo(7f, 5.5f, 17f, 5.5f, 21f, 12f)
                cubicTo(17f, 18.5f, 7f, 18.5f, 3f, 12f)
                close()
            }
            drawPath(eye, color = tint, style = stroke)
            drawCircle(color = tint, radius = 3.1f, center = Offset(12f, 12f), style = stroke)
            if (!revealed) {
                drawLine(
                    color = tint,
                    start = Offset(4.5f, 4.5f),
                    end = Offset(19.5f, 19.5f),
                    strokeWidth = 1.8f,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
