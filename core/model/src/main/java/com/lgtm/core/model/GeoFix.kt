package com.lgtm.core.model

/**
 * One location reading.
 *
 * @param accuracyM radius of 68% confidence, in metres (Android's Location.accuracy).
 * @param fixTime   when the fix was taken, epoch millis, on the clock of the phone that took it.
 * @param courseDeg direction of travel in degrees clockwise from true north, when the fix has one.
 * @param speedMps  speed in metres per second, when the fix has one.
 */
data class GeoFix(
    val lat: Double,
    val lon: Double,
    val accuracyM: Float,
    val fixTime: Long,
    val courseDeg: Float? = null,
    val speedMps: Float? = null,
)

/**
 * GPS course as a heading fallback while the device is moving.
 *
 * This is the direction of travel, not the direction the phone is facing. It must only be
 * used when the fix has a usable speed, and it must never replace a real compass reading.
 */
fun GeoFix.courseHeading(minSpeedMps: Float = MIN_COURSE_SPEED_MPS): Heading? {
    val course = courseDeg ?: return null
    val speed = speedMps ?: return null
    if (!course.isFinite() || !speed.isFinite() || speed < minSpeedMps) return null
    return Heading(
        azimuthDeg = ((course % 360f) + 360f) % 360f,
        accuracy = HeadingAccuracy.LOW,
    )
}

const val MIN_COURSE_SPEED_MPS = 0.7f