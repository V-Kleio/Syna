package com.lgtm.core.model

/**
 * One location reading.
 *
 * @param accuracyM radius of 68% confidence, in metres (Android's Location.accuracy).
 * @param fixTime   when the fix was taken, epoch millis, on the clock of the phone that took it.
 */
data class GeoFix(
    val lat: Double,
    val lon: Double,
    val accuracyM: Float,
    val fixTime: Long,
)