package com.lgtm.syna.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.lgtm.syna.R

/**
 * Type scale: Inter for UI, IBM Plex Mono only for technical values.
 *
 * The scale is deliberately small and calm (iOS-like): one large title, one
 * title, body at 16, controls at 13, technical meta in mono. Weights are used
 * sparingly — Semibold titles, Medium controls, Regular everything else.
 */
private val Sans = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

private val Mono = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_mono_semibold, FontWeight.SemiBold),
)

object SynaType {
    // --- Primary roles -----------------------------------------------------

    /** Screen title that stays at the top of a tab (iOS large title). */
    val LargeTitle = TextStyle(
        fontFamily = Sans,
        fontSize = 28.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 34.sp,
        letterSpacing = (-0.5f).sp,
    )

    /** Pushed-screen and sheet titles. */
    val Title = TextStyle(
        fontFamily = Sans,
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 28.sp,
        letterSpacing = (-0.3f).sp,
    )

    /** Distance, bearing and stat values. The largest number in the UI. */
    val DisplayNumber = TextStyle(
        fontFamily = Sans,
        fontSize = 34.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 40.sp,
        letterSpacing = (-0.6f).sp,
    )

    /** Body copy, chat text and list snippets. */
    val Body = TextStyle(
        fontFamily = Sans,
        fontSize = 16.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    )

    /** Secondary body copy and supporting lines. */
    val Callout = TextStyle(
        fontFamily = Sans,
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    )

    /** Buttons, chips, tabs and field labels. */
    val Label = TextStyle(
        fontFamily = Sans,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    )

    /** Peer IDs, codes, timestamps and technical meta. */
    val MonoMeta = TextStyle(
        fontFamily = Mono,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 16.sp,
        letterSpacing = 0.1f.sp,
    )

    /** Helper text and quiet meta. Never below 12 sp. */
    val Caption = TextStyle(
        fontFamily = Sans,
        fontSize = 13.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    )

    // --- Legacy Stitch aliases (kept so existing call sites compile) -------

    val DisplayTelemetry = TextStyle(
        fontFamily = Sans,
        fontSize = 56.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 60.sp,
        letterSpacing = (-1.68f).sp,
    )
    val DisplayTelemetryMobile = TextStyle(
        fontFamily = Sans,
        fontSize = 44.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 48.sp,
        letterSpacing = (-1.32f).sp,
    )
    val HeadlineLg = TextStyle(
        fontFamily = Sans,
        fontSize = 32.sp,
        fontWeight = FontWeight.SemiBold,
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
        letterSpacing = (-0.2f).sp,
    )
    val BodyLg = TextStyle(
        fontFamily = Sans,
        fontSize = 17.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    )
    val BodyMd = Body
    val LabelCodeLg = TextStyle(
        fontFamily = Mono,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 18.sp,
        letterSpacing = 0.4f.sp,
    )
    val LabelCodeMd = TextStyle(
        fontFamily = Mono,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 16.sp,
        letterSpacing = 0.3f.sp,
    )
    val LabelCodeSm = TextStyle(
        fontFamily = Mono,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 15.sp,
        letterSpacing = 0.4f.sp,
    )
}

/** Material 3 fallbacks mapped onto the Syna scale. */
val Typography = Typography(
    displayLarge = SynaType.DisplayTelemetry,
    displayMedium = SynaType.DisplayTelemetryMobile,
    headlineLarge = SynaType.HeadlineLg,
    headlineMedium = SynaType.HeadlineMd,
    headlineSmall = SynaType.HeadlineSm,
    titleLarge = SynaType.Title,
    titleMedium = SynaType.HeadlineSm,
    titleSmall = SynaType.Label,
    bodyLarge = SynaType.BodyLg,
    bodyMedium = SynaType.Body,
    bodySmall = SynaType.Caption,
    labelLarge = SynaType.Body.copy(fontWeight = FontWeight.Medium),
    labelMedium = SynaType.Label,
    labelSmall = SynaType.Caption,
)
