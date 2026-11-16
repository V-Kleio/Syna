package com.lgtm.syna.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Stitch type scale (see PLAN.md §1.2).
 *
 * Inter and JetBrains Mono are loaded from Google Fonts in the HTML and are not
 * bundled; no dependency is added here. SansSerif/Monospace preserve every
 * size/line/weight/tracking value of the design.
 */
private val Sans = FontFamily.SansSerif   // closest bundled match to Inter
private val Mono = FontFamily.Monospace   // closest bundled match to JetBrains Mono

/** Explicit design styles for screens where the Stitch scale matters. */
object SynaType {
    val DisplayTelemetry = TextStyle(
        fontFamily = Sans,
        fontSize = 56.sp,
        fontWeight = FontWeight.ExtraBold,
        lineHeight = 60.sp,
        letterSpacing = (-1.68f).sp,
    )
    val DisplayTelemetryMobile = TextStyle(
        fontFamily = Sans,
        fontSize = 44.sp,
        fontWeight = FontWeight.ExtraBold,
        lineHeight = 48.sp,
        letterSpacing = (-1.32f).sp,
    )
    val HeadlineLg = TextStyle(
        fontFamily = Sans,
        fontSize = 32.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 38.sp,
        letterSpacing = (-0.64f).sp,
    )
    val HeadlineMd = TextStyle(
        fontFamily = Sans,
        fontSize = 24.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 30.sp,
        letterSpacing = (-0.24f).sp,
    )
    val HeadlineSm = TextStyle(
        fontFamily = Sans,
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 26.sp,
        letterSpacing = 0.sp,
    )
    val BodyLg = TextStyle(
        fontFamily = Sans,
        fontSize = 16.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    )
    val BodyMd = TextStyle(
        fontFamily = Sans,
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    )
    val LabelCodeLg = TextStyle(
        fontFamily = Mono,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 18.sp,
        letterSpacing = 0.70f.sp,
    )
    val LabelCodeMd = TextStyle(
        fontFamily = Mono,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 16.sp,
        letterSpacing = 0.48f.sp,
    )
    val LabelCodeSm = TextStyle(
        fontFamily = Mono,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 14.sp,
        letterSpacing = 0.80f.sp,
    )
}

/** Material 3 fallbacks mapped onto the Stitch scale (PLAN.md §1.2.2). */
val Typography = Typography(
    displayLarge = SynaType.DisplayTelemetry,
    displayMedium = SynaType.DisplayTelemetryMobile,
    headlineLarge = SynaType.HeadlineLg,
    headlineMedium = SynaType.HeadlineMd,
    headlineSmall = SynaType.HeadlineSm,
    titleLarge = SynaType.HeadlineSm,
    bodyLarge = SynaType.BodyLg,
    bodyMedium = SynaType.BodyMd,
    bodySmall = SynaType.BodyMd.copy(fontSize = 12.sp, lineHeight = 16.sp),
    // M3 Button uses labelLarge; Stitch CTAs are sans, so this stays non-mono.
    labelLarge = SynaType.BodyMd.copy(fontWeight = FontWeight.Medium),
    labelMedium = SynaType.BodyMd.copy(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.3.sp),
    labelSmall = SynaType.LabelCodeSm,
)
