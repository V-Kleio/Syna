package com.lgtm.syna.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

/**
 * Syna is always dark: an outdoor, offline-first app whose teal glow and
 * PeerState colors carry meaning. We deliberately do NOT use Material You
 * dynamic color — a wallpaper palette would override SynaGlow and silently
 * change what "connected" looks like on each device.
 */
private val DarkColorScheme = darkColorScheme(
    primary = SynaGlow,
    onPrimary = SynaBg,
    primaryContainer = SynaGlow,
    onPrimaryContainer = SynaBg,
    secondary = SynaBlue,
    onSecondary = SynaBg,
    tertiary = SynaAmber,
    onTertiary = SynaBg,
    background = SynaBg,
    onBackground = SynaTextHi,
    surface = SynaSurface,
    onSurface = SynaTextHi,
    surfaceVariant = SynaSurfaceHigh,
    onSurfaceVariant = SynaTextLo,
    error = SynaDanger,
    onError = SynaBg,
)

@Composable
fun SynaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content,
    )
}
