package com.lgtm.core.model

/**
 * Which way the phone points.
 *
 * @param azimuthDeg 0..360, measured from TRUE north (magnetic declination already applied).
 */
data class Heading(
    val azimuthDeg: Float,
    val accuracy: HeadingAccuracy,
)

/** Mirrors SensorManager.SENSOR_STATUS_*
 * UNRELIABLE or LOW should show the calibration hint (NFR-09). */
enum class HeadingAccuracy { UNRELIABLE, LOW, MEDIUM, HIGH }