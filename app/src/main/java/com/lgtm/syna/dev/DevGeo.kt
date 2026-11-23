package com.lgtm.syna.dev

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Distance and bearing between two GPS points, for the debug screens only. The product version
 * belongs to M2 (plan 9.3: ":core:sensors feeds M2's distance and bearing math").
 */
internal object DevGeo {
    private const val EARTH_RADIUS_M = 6_371_008.8

    /** Great-circle (haversine) distance in metres. */
    fun distanceM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * EARTH_RADIUS_M * asin(sqrt(a))
    }

    /** Initial bearing from point 1 to point 2, degrees clockwise from TRUE north, 0 until 360. */
    fun bearingDeg(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dLon = Math.toRadians(lon2 - lon1)
        val y = sin(dLon) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dLon)
        return normalize(Math.toDegrees(atan2(y, x)).toFloat())
    }

    fun normalize(deg: Float): Float {
        val r = deg % 360f
        return if (r < 0f) r + 360f else r
    }

    fun formatDistance(m: Double): String = if (m < 1_000) "${m.roundToInt()} m" else "%.1f km".format(m / 1_000)

    fun formatAge(ms: Long): String = when {
        ms < 60_000 -> "${ms / 1_000} s ago"
        ms < 3_600_000 -> "${ms / 60_000} min ago"
        else -> "${ms / 3_600_000} h ago"
    }
}
