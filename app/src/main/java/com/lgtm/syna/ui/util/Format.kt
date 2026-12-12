package com.lgtm.syna.ui.util

import com.lgtm.core.network.api.PeerState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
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

    /**
     * Compact relative time for chat rows (PLAN.md §2.3):
     * "Just now", "3m ago", "14m ago", "2h ago", "3d ago".
     * A missing timestamp (<= 0) renders as an em dash.
     */
    fun shortAgo(fixTime: Long, now: Long): String {
        if (fixTime <= 0L) return "—"
        val secs = (now - fixTime) / 1000
        return when {
            secs < 60 -> "Just now"
            secs < 3600 -> "${secs / 60}m ago"
            secs < 86400 -> "${secs / 3600}h ago"
            else -> "${secs / 86400}d ago"
        }
    }

    /** Wall-clock time for a chat line, "HH:mm" (PLAN.md §2.6). */
    fun clockTime(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        DateTimeFormatter.ofPattern("HH:mm", Locale.US)
            .format(Instant.ofEpochMilli(epochMillis).atZone(zone))

    /** Date and time for media metadata, e.g. "12 Dec 2026, 22:04". */
    fun mediaDate(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.US)
            .format(Instant.ofEpochMilli(epochMillis).atZone(zone))

    /**
     * Latitude/longitude as degrees, minutes and seconds with a hemisphere
     * suffix, e.g. `46°51'10" N · 121°45'32" W` (PLAN.md §2.6).
     */
    fun coordinates(lat: Double, lon: Double): String =
        "${dms(lat, isLatitude = true)} · ${dms(lon, isLatitude = false)}"

    private fun dms(value: Double, isLatitude: Boolean): String {
        val hemisphere = when {
            isLatitude && value >= 0.0 -> "N"
            isLatitude -> "S"
            value >= 0.0 -> "E"
            else -> "W"
        }
        val totalSeconds = (abs(value) * 3600.0).roundToInt()
        val degrees = totalSeconds / 3600
        val rem = totalSeconds % 3600
        val minutes = rem / 60
        val seconds = rem % 60
        return String.format(Locale.US, "%d°%02d'%02d\" %s", degrees, minutes, seconds, hemisphere)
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
        PeerState.DISCOVERED -> "Connecting"
        PeerState.CONNECTING -> "Connecting"
        PeerState.SECURED -> "Connected"
        PeerState.NOT_MUTUAL -> "Not mutual"
        PeerState.LOST -> "Lost"
    }
}
