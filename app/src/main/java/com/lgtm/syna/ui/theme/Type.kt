package com.lgtm.syna.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.lgtm.syna.R

/**
 * Stitch type scale (see PLAN.md §1.2).
 *
 * Sans is the platform sans (Inter is not bundled yet); mono is IBM Plex Mono,
 * bundled in res/font so technical readouts look the same on every device.
 */
private val Sans = FontFamily.SansSerif   // closest bundled match to Inter
private val Mono = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_mono_semibold, FontWeight.SemiBold),
)

/**
 * Explicit design styles for screens where the Stitch scale matters.
 *
 * The minimal system has six roles (PLAN-ADDITIONS §6.2):
 * [DisplayNumber], [Title], [Body], [Label], [MonoMeta], [Caption].
 * The older Stitch names below are kept as aliases so unedited previews and
 * components still compile; edited screens use the six roles.
 */
object SynaType {
    // --- Six minimal roles -------------------------------------------------

    /** Distance, bearing and stat values. The largest number in the UI. */
    val DisplayNumber = TextStyle(
        fontFamily = Sans,
        fontSize = 32.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 38.sp,
        letterSpacing = (-0.5f).sp,
    )

    /**
     * Callsigns and screen/section titles. The 24/30 hero size is
     * `Title.copy(fontSize = 24.sp, lineHeight = 30.sp)`; 20/26 is the default.
     */
    val Title = TextStyle(
        fontFamily = Sans,
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 26.sp,
        letterSpacing = 0.sp,
    )

    /** Body copy, chat text and list snippets. */
    val Body = TextStyle(
        fontFamily = Sans,
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    )

    /** Buttons, chips, tabs and field labels. */
    val Label = TextStyle(
        fontFamily = Sans,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
    )

    /** Peer IDs, codes, timestamps and technical meta. */
    val MonoMeta = TextStyle(
        fontFamily = Mono,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 15.sp,
        letterSpacing = 0.2f.sp,
    )

    /** Helper text, quiet meta and captions. Never below 11 sp. */
    val Caption = TextStyle(
        fontFamily = Sans,
        fontSize = 11.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
    )

    // --- Legacy Stitch aliases (not used by edited screens) ----------------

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
