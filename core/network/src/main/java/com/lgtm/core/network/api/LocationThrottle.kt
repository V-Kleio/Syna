package com.lgtm.core.network.api

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Decides which GPS fixes M2 should pass to [SynaNetwork.broadcastLocation] (plan 9.2): the first
 * one, then one whenever the phone moved more than [minDistanceM] from the last fix sent, or
 * [maxIntervalMs] passed since it, whichever comes first. Saves battery and radio time while
 * standing still, and keeps friends' maps fresh within 30 s.
 *
 * Usage: `if (throttle.shouldSend(fix, now)) network.broadcastLocation(fix)`. One instance per
 * logged-in session; call [reset] when sharing is switched on again. Not thread-safe.
 */
class LocationThrottle(
    private val minDistanceM: Double = 10.0,
    private val maxIntervalMs: Long = 30_000,
) {
    private var lastSent: Outgoing.Location? = null
    private var lastSentAt = 0L

    /** True if [fix] should be sent now; if so, it becomes the new reference point. */
    fun shouldSend(fix: Outgoing.Location, nowMs: Long): Boolean {
        val last = lastSent
        val send = last == null ||
            nowMs - lastSentAt >= maxIntervalMs ||
            distanceM(last.lat, last.lon, fix.lat, fix.lon) > minDistanceM
        if (send) {
            lastSent = fix
            lastSentAt = nowMs
        }
        return send
    }

    fun reset() {
        lastSent = null
    }

    private companion object {
        const val EARTH_RADIUS_M = 6_371_008.8   // mean radius

        /** Great-circle (haversine) distance; plenty accurate at the 10 m scale. */
        fun distanceM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
            return 2 * EARTH_RADIUS_M * asin(sqrt(a))
        }
    }
}
