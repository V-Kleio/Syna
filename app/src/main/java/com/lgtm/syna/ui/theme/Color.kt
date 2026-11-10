package com.lgtm.syna.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Syna palette — dark, outdoor, glow-on-dark.
 *
 * The accent carries meaning (PeerState -> color), so these values are FIXED and
 * must not be remapped by Material You dynamic color (see Theme.kt).
 */

// Backgrounds & surfaces
val SynaBg = Color(0xFF0B0F17)            // near-black navy background
val SynaSurface = Color(0xFF141A26)       // cards / list items
val SynaSurfaceHigh = Color(0xFF1B2434)   // elevated surfaces, input fields

// Accents
val SynaGlow = Color(0xFF34E0C0)          // PRIMARY — teal/cyan: connected, radar glow
val SynaGlowDim = SynaGlow.copy(alpha = 0.25f) // glow halo fill
val SynaBlue = Color(0xFF5AA7FF)          // secondary — map water, heading arrow
val SynaAmber = Color(0xFFF5A623)         // friend markers, "discovered/nearby"
val SynaDanger = Color(0xFFFF5C7A)        // error, "not mutual"

// Text
val SynaTextHi = Color(0xFFEAF0FA)        // primary text
val SynaTextLo = Color(0xFF96A2B8)        // secondary text, freshness, hints
val SynaLost = Color(0xFF55617A)          // "lost/offline" state, inactive UI
