package com.lgtm.core.data.model

import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.Heading
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class FriendDirection(
    val distanceM: Double,
    /** Clockwise from true north. Null when the fixes do not support a useful direction. */
    val bearingDeg: Float?,
    /** Clockwise from the top of the device. Requires a usable bearing and a heading. */
    val arrowRotationDeg: Float?,
    /** Sum of the two reported horizontal accuracy radii, used to detect overlap. */
    val combinedAccuracyM: Double,
    val hasCoarseFix: Boolean = false,
) {
    val accuracyRadiiOverlap: Boolean get() = distanceM <= combinedAccuracyM
}

object FriendDirections {
    /** Finder guides users over short distances and needs a usable fix on both devices. */
    const val MAX_FIX_ACCURACY_M = 50
    private const val EARTH_RADIUS_M = 6_371_008.8

    /** Computes distance and initial bearing from the local fix to the friend's saved fix. */
    fun calculate(origin: GeoFix, destination: GeoFix, heading: Heading?): FriendDirection {
        require(origin.isValidLocation() && destination.isValidLocation()) { "Invalid location" }
        val startLat = Math.toRadians(origin.lat)
        val endLat = Math.toRadians(destination.lat)
        val deltaLon = Math.toRadians(destination.lon - origin.lon)
        val halfLat = sin((endLat - startLat) / 2)
        val halfLon = sin(deltaLon / 2)
        val haversine = halfLat * halfLat + cos(startLat) * cos(endLat) * halfLon * halfLon
        val distance = 2 * EARTH_RADIUS_M * asin(sqrt(haversine.coerceIn(0.0, 1.0)))
        val combinedAccuracy = origin.accuracyM.toDouble() + destination.accuracyM
        if (maxOf(origin.accuracyM, destination.accuracyM) > MAX_FIX_ACCURACY_M) {
            return FriendDirection(distance, null, null, combinedAccuracy, hasCoarseFix = true)
        }
        if (distance <= combinedAccuracy) return FriendDirection(distance, null, null, combinedAccuracy)

        val y = sin(deltaLon) * cos(endLat)
        val x = cos(startLat) * sin(endLat) - sin(startLat) * cos(endLat) * cos(deltaLon)
        val bearing = if (x * x + y * y < 1e-24) null else normalize(Math.toDegrees(atan2(y, x)).toFloat())
        val rotation = if (bearing != null && heading != null && heading.azimuthDeg.isFinite()) {
            normalize(bearing - heading.azimuthDeg)
        } else null
        return FriendDirection(distance, bearing, rotation, combinedAccuracy)
    }

    private fun normalize(degrees: Float): Float = ((degrees % 360f) + 360f) % 360f
}
