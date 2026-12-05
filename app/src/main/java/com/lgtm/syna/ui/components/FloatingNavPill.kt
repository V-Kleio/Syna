package com.lgtm.syna.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaGlowBright
import com.lgtm.syna.ui.theme.SynaHairlineSoft
import com.lgtm.syna.ui.theme.SynaSurfaceHigh
import com.lgtm.syna.ui.theme.SynaTealMuted
import com.lgtm.syna.ui.theme.SynaTextLo

/** One tab in the floating navigation pill. Labels are for accessibility only. */
data class FloatingNavItem(val label: String, val glyph: SynaGlyphKind)

/**
 * Floating, rounded navigation pill: icons only, 48 dp targets and a quiet teal
 * bubble behind the active tab. It is meant to sit over edge-to-edge content, so
 * the caller adds navigation-bar padding and spreads the tab content behind it.
 */
@Composable
fun FloatingNavPill(
    items: List<FloatingNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier
            .shadow(elevation = 14.dp, shape = shape, clip = false)
            .clip(shape)
            .background(SynaSurfaceHigh.copy(alpha = 0.94f))
            .border(1.dp, SynaHairlineSoft, shape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            val active = index == selectedIndex
            val bubble by animateColorAsState(
                targetValue = if (active) SynaTealMuted.copy(alpha = 0.16f) else Color.Transparent,
                animationSpec = tween(durationMillis = 180),
                label = "navBubble",
            )
            val tint by animateColorAsState(
                targetValue = if (active) SynaGlowBright else SynaTextLo,
                animationSpec = tween(durationMillis = 180),
                label = "navTint",
            )
            val scale by animateFloatAsState(
                targetValue = if (active) 1.06f else 1f,
                animationSpec = spring(dampingRatio = 0.7f),
                label = "navScale",
            )

            Box(
                Modifier
                    .size(width = 56.dp, height = 44.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(RoundedCornerShape(22.dp))
                    .background(bubble)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onSelect(index) }
                    .semantics {
                        contentDescription = item.label
                        selected = active
                        role = Role.Tab
                    },
                contentAlignment = Alignment.Center,
            ) {
                SynaGlyph(item.glyph, size = 22.dp, tint = tint)
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F131C)
@Composable
private fun FloatingNavPillPreview() {
    Box(Modifier.background(SynaBg).padding(24.dp)) {
        FloatingNavPill(
            items = listOf(
                FloatingNavItem("Chats", SynaGlyphKind.Chat),
                FloatingNavItem("Map", SynaGlyphKind.Map),
                FloatingNavItem("You", SynaGlyphKind.User),
            ),
            selectedIndex = 0,
            onSelect = {},
        )
    }
}
