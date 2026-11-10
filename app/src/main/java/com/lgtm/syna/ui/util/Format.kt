package com.lgtm.syna.ui.util

import com.lgtm.core.network.api.PeerState
import java.util.Locale
import kotlin.math.roundToInt

/** Human-readable rendering of raw values, kept pure so it is unit-testable. */
object Format {

    /** 84 -> "84 m", 1234 -> "1.2 km". */
    fun distance(meters: Double): String {
        val (value, unit) = distanceParts(meters)
        return if (unit != null) "$value $unit" else value
    }

    /** Value + unit split, for the StatReadout component. */
    fun distanceParts(meters: Double): Pair<String, String?> = when {
        meters < 1000.0 -> meters.roundToInt().toString() to "m"
        else -> String.format(Locale.US, "%.1f", meters / 1000.0) to "km"
    }

    /** 42 -> "042°", 359 -> "359°"; wraps negatives. */
    fun bearing(deg: Float): String {
        val normalized = ((deg % 360f) + 360f) % 360f
        return String.format(Locale.US, "%03.0f°", normalized)
    }

    /** "Updated X ago" from an epoch-millis fix time; <=0 means "Never". */
    fun freshness(fixTime: Long, now: Long): String {
        if (fixTime <= 0L) return "Never"
        val secs = (now - fixTime) / 1000
        return when {
            secs < 0 -> "now"
            secs < 60 -> "$secs second${if (secs == 1L) "" else "s"} ago"
            secs < 3600 -> { val m = secs / 60; "$m minute${if (m == 1L) "" else "s"} ago" }
            secs < 86400 -> { val h = secs / 3600; "$h hour${if (h == 1L) "" else "s"} ago" }
            else -> { val d = secs / 86400; "$d day${if (d == 1L) "" else "s"} ago" }
        }
    }

    fun peerState(state: PeerState): String = when (state) {
        PeerState.DISCOVERED -> "Nearby"
        PeerState.CONNECTING -> "Connecting"
        PeerState.SECURED -> "Connected"
        PeerState.NOT_MUTUAL -> "Not mutual"
        PeerState.LOST -> "Lost"
    }
}
