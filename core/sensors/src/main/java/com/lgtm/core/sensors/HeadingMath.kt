package com.lgtm.core.sensors

import com.lgtm.core.model.HeadingAccuracy

/**
 * Pure angle maths for the compass (plan 9.3), kept free of Android so it is unit-tested on the JVM.
 * All angles are degrees, clockwise from north.
 */
internal object HeadingMath {

    /** Any angle into 0 until 360. */
    fun normalize(deg: Float): Float {
        val r = deg % 360f
        return if (r < 0f) r + 360f else r
    }

    /**
     * The sensor measures magnetic north; maps and GPS bearings use true north. Declination is
     * east-positive (Android's GeomagneticField), e.g. about -8.5 in Seoul: there a compass needle
     * points 8.5° west of true north, so true = magnetic + declination.
     */
    fun trueAzimuth(magneticDeg: Float, declinationDeg: Float): Float = normalize(magneticDeg + declinationDeg)

    /** The signed shortest turn from [from] to [to], in -180..180: 350 → 10 is +20, not -340. */
    fun shortestDelta(from: Float, to: Float): Float {
        val d = normalize(to - from)
        return if (d > 180f) d - 360f else d
    }

    /** Android's SensorManager.SENSOR_STATUS_* values (0..3) to our model. */
    fun accuracyOf(sensorStatus: Int): HeadingAccuracy = when (sensorStatus) {
        3 -> HeadingAccuracy.HIGH
        2 -> HeadingAccuracy.MEDIUM
        1 -> HeadingAccuracy.LOW
        else -> HeadingAccuracy.UNRELIABLE   // 0, and -1 (SENSOR_STATUS_NO_CONTACT)
    }
}

/**
 * Low-pass filter for a compass angle: each reading moves the output [alpha] of the way towards
 * it, along the shortest turn. A plain average breaks at north: averaging 359° and 1° gives 180°.
 * Not thread-safe; one per sensor listener.
 */
internal class AngleSmoother(private val alpha: Float = 0.15f) {
    private var value: Float? = null

    fun add(deg: Float): Float {
        val current = value
        val next = if (current == null) HeadingMath.normalize(deg) else HeadingMath.normalize(current + alpha * HeadingMath.shortestDelta(current, deg))
        value = next
        return next
    }
}
