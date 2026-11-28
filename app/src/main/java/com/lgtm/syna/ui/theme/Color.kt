package com.lgtm.syna.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Syna palette — dark, outdoor, glow-on-dark, reconciled to the Stitch design.
 *
 * The accent carries meaning (PeerState -> color), so these values are FIXED and
 * must not be remapped by Material You dynamic color (see Theme.kt).
 *
 * Values come from the rendered/inline colours in the Stitch HTML exports
 * (see PLAN.md §1.1). The PNG canvas is #151922, cards are #1E2432; the deeper
 * Tailwind config tokens are kept as chrome/inset colours.
 */

// Canvas, surfaces & lines
val SynaBg = Color(0xFF151922)                // app canvas (was 0xFF0B0F17)
val SynaBgDeep = Color(0xFF0F131C)            // deep chrome / radar canvas
val SynaSurfaceLow = Color(0xFF181C24)        // low surface, empty state
val SynaSurfaceContainer = Color(0xFF1C2028)  // cards, chips, header tiles
val SynaSurface = Color(0xFF1E2432)           // card / row / bubble surface (was 0xFF141A26)
val SynaSurfaceHigh = Color(0xFF262D3E)       // raised chips, modals, ribbons
val SynaSurfaceHighest = Color(0xFF31353E)    // highest surface, initials avatars
val SynaSurfaceBright = Color(0xFF353942)     // bright surface, switch-off track
val SynaSurfaceInset = Color(0xFF0A0E16)      // inset / on-teal text surface
val SynaMeshLine = Color(0xFF262A33)          // mesh lines, radar rings, crosshair
val SynaLine = Color(0xFF3B4A45)              // strong hairline, input borders

// Accents
// One accent (PLAN-ADDITIONS §6.4): teal is interactive, active and brand.
// Amber/blue/red are status colours — a 6 dp dot or a short caption, never a pill.
val SynaGlow = Color(0xFF34E0C0)              // PRIMARY — connected, radar glow (unchanged)
val SynaGlowBright = Color(0xFF5DFDDC)        // bright accent: icons, taglines, live status
val SynaGlowDim = SynaGlowBright.copy(alpha = 0.25f) // glow halo fill
val SynaGlowTint = Color(0xFF31DEBE)          // radar vector, glows
val SynaTealMuted = Color(0xFF289E87)         // muted teal: active labels, nav active
val SynaTealDeep = Color(0xFF228B77)          // deep teal: map heading cone, range rings
val SynaTealSend = Color(0xFF1FB89C)          // chat send button
val SynaTealSendPressed = Color(0xFF17957E)   // send-button pressed
val SynaBubbleMine = Color(0xFF143530)        // outgoing bubble fill
val SynaBlue = Color(0xFFA2C9FF)              // secondary — "you" pin, handles (was 0xFF5AA7FF)
val SynaBlueContainer = Color(0xFF0471C6)     // blue container, nearby avatars
val SynaAmber = Color(0xFFFFBC5D)             // tertiary — nearby/nearby pins (was 0xFFF5A623)
val SynaAmberSoft = Color(0xFFFFE0BB)         // warm text
val SynaOnAmber = Color(0xFF452B00)           // text on amber
val SynaDanger = Color(0xFFFFB4AB)            // error text (was 0xFFFF5C7A)
val SynaDangerContainer = Color(0xFF93000A)   // danger fill, SOS button

// Text on surfaces / on fills
val SynaTextHi = Color(0xFFDFE2EE)            // primary text (was 0xFFEAF0FA)
val SynaTextMine = Color(0xFFEAF0FA)          // outgoing bubble text only
val SynaTextLo = Color(0xFFBACAC4)            // secondary text (was 0xFF96A2B8)
val SynaLost = Color(0xFF85948F)              // lost / outline text (was 0xFF55617A)
val SynaOnGlow = Color(0xFF0A0E16)            // text on filled teal
val SynaOnBrightTeal = Color(0xFF00382E)      // text on bright teal fills
val SynaOnTealPill = Color(0xFF00201A)        // text on selected teal pill
val SynaOnBlue = Color(0xFFF0F4FF)            // text on blue container
val SynaOnBlueDeep = Color(0xFF00315B)        // text on blue
val SynaOnDanger = Color(0xFFFFDAD6)          // text on danger container
val SynaOnErrorDeep = Color(0xFF690005)       // text on error

// Common alpha hairlines
val SynaHairline = Color(0x1FFFFFFF)          // white 12% — default card/header/nav border
val SynaHairlineSoft = Color(0x1AFFFFFF)      // white 10% — chat header/composer, lost rows
