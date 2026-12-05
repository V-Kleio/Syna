package com.lgtm.syna.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lgtm.syna.ui.theme.SynaAmber
import com.lgtm.syna.ui.theme.SynaBlue
import com.lgtm.syna.ui.theme.SynaBlueContainer
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaOnBlue
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaSurfaceHighest
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaTextLo
import com.lgtm.syna.ui.theme.SynaTheme
import com.lgtm.syna.ui.theme.SynaLost

/**
 * Initials avatar — no image loading, no network dependency.
 *
 * The design uses photos, but this build has only the contact's display name
 * (PLAN.md §2.10). Initials are deterministic, so a peer always looks the same.
 */
@Composable
fun InitialsAvatar(
    name: String,
    size: Dp = 40.dp,
    shape: Shape = CircleShape,
    background: Color = SynaSurfaceHigh,
    contentColor: Color = SynaTextHi,
    ring: Color? = null,
    ringWidth: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(background, shape)
            .then(
                if (ring != null && ringWidth > 0.dp) Modifier.border(ringWidth, ring, shape) else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initialsOf(name),
            color = contentColor,
            fontSize = (size.value * 0.36f).sp,
            letterSpacing = 0.3.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/** First letters of the first two words, uppercase. Blank input yields "?". */
fun initialsOf(name: String): String {
    val words = name.trim().split(' ').filter { it.isNotBlank() }
    val letters = words.take(2).mapNotNull { word -> word.firstOrNull()?.uppercaseChar() }
    return if (letters.isEmpty()) "?" else letters.joinToString("")
}

@Preview(showBackground = true, backgroundColor = 0xFF151922)
@Composable
private fun InitialsAvatarPreview() {
    SynaTheme {
        Row(
            modifier = Modifier.background(SynaBg).size(width = 360.dp, height = 120.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InitialsAvatar(
                name = "Elena Vance",
                size = 36.dp,
                background = SynaSurfaceHigh,
                contentColor = SynaTextHi,
                ring = SynaLost.copy(alpha = 0.2f),
                ringWidth = 2.dp,
            )
            InitialsAvatar(
                name = "Ahsan Malik",
                size = 40.dp,
                background = SynaBlueContainer,
                contentColor = SynaOnBlue,
                ring = SynaAmber.copy(alpha = 0.4f),
                ringWidth = 1.dp,
            )
            InitialsAvatar(
                name = "Soren",
                size = 44.dp,
                background = SynaSurfaceHighest,
                contentColor = SynaTextLo,
            )
            InitialsAvatar(
                name = "Nomad-7",
                size = 48.dp,
                shape = RoundedCornerShape(12.dp),
                background = SynaBlue,
                contentColor = SynaBg,
            )
        }
    }
}
