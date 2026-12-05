package com.lgtm.syna.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Small, non-blocking haptic intents used by the UI.
 *
 * Compose exposes haptics through [LocalHapticFeedback]; this wrapper keeps the
 * call sites declarative and avoids importing the platform types everywhere.
 * Haptics only fire on deliberate actions (send, ping, QR, destructive confirm),
 * never on scroll or recomposition.
 */
class HapticEmitter internal constructor(private val feedback: HapticFeedback) {

    /** Light acknowledgement for a completed, non-destructive action. */
    fun tap() {
        feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    /** Stronger confirmation for a broadcast or a destructive commit. */
    fun confirm() {
        feedback.performHapticFeedback(HapticFeedbackType.LongPress)
    }
}

/** Entry point used by screens: `val haptics = Haptics.remember()`. */
object Haptics {
    @Composable
    fun remember(): HapticEmitter {
        val feedback = LocalHapticFeedback.current
        return remember(feedback) { HapticEmitter(feedback) }
    }
}
