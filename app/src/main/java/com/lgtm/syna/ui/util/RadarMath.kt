package com.lgtm.syna.ui.util

import com.lgtm.core.model.GeoFix
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure geometry for the radar/compass UI. All angles are degrees, 0 = north,
 * increasing clockwise. Positive relative angle = the friend is to your right.
 */
object RadarMath {

    private const val EARTH_RADIUS_M = 6_371_000.0

    /** Great-circle bearing from [from] to [to], normalised to 0..360. */
    fun bearingDeg(from: GeoFix, to: GeoFix): Float {
        val dLon = Math.toRadians(to.lon - from.lon)
        val lat1 = Math.toRadians(from.lat)
        val lat2 = Math.toRadians(to.lat)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val deg = Math.toDegrees(atan2(y, x))
        return ((deg + 360.0) % 360.0).toFloat()
    }

    /** Bearing minus heading, wrapped to -180..180. */
    fun relativeAngle(bearingDeg: Float, headingDeg: Float): Float {
        var d = (bearingDeg - headingDeg) % 360f
        if (d > 180f) d -= 360f
        if (d < -180f) d += 360f
        return d
    }

    /** Haversine distance between two fixes, in metres. */
    fun distanceMeters(from: GeoFix, to: GeoFix): Double {
        val lat1 = Math.toRadians(from.lat)
        val lat2 = Math.toRadians(to.lat)
        val dLat = lat2 - lat1
        val dLon = Math.toRadians(to.lon - from.lon)
        val a = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_M * asin(sqrt(a))
    }
}
