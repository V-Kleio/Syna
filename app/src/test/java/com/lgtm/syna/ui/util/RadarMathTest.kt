package com.lgtm.syna.ui.util

import com.lgtm.core.model.GeoFix
import org.junit.Assert.assertEquals
import org.junit.Test

class RadarMathTest {

    private val origin = GeoFix(lat = 0.0, lon = 0.0, accuracyM = 0f, fixTime = 0L)

    @Test
    fun bearingToNorthIsZero() {
        val north = GeoFix(1.0, 0.0, 0f, 0L)
        assertEquals(0f, RadarMath.bearingDeg(origin, north), 0.5f)
    }

    @Test
    fun bearingToEastIsNinety() {
        val east = GeoFix(0.0, 1.0, 0f, 0L)
        assertEquals(90f, RadarMath.bearingDeg(origin, east), 0.5f)
    }

    @Test
    fun bearingToSouthIsOneEighty() {
        val south = GeoFix(-1.0, 0.0, 0f, 0L)
        assertEquals(180f, RadarMath.bearingDeg(origin, south), 0.5f)
    }

    @Test
    fun bearingToWestIsTwoSeventy() {
        val west = GeoFix(0.0, -1.0, 0f, 0L)
        assertEquals(270f, RadarMath.bearingDeg(origin, west), 0.5f)
    }

    @Test
    fun relativeAngleWrapsAcrossNorth() {
        // Friend 10° west of north while facing north -> 10° left.
        assertEquals(-10f, RadarMath.relativeAngle(bearingDeg = 350f, headingDeg = 0f), 0.01f)
        // Facing 350°, friend at 10° -> 20° to the right.
        assertEquals(20f, RadarMath.relativeAngle(bearingDeg = 10f, headingDeg = 350f), 0.01f)
    }

    @Test
    fun relativeAngleStaysWithinHalfTurn() {
        assertEquals(170f, RadarMath.relativeAngle(bearingDeg = 170f, headingDeg = 0f), 0.01f)
        assertEquals(-170f, RadarMath.relativeAngle(bearingDeg = 190f, headingDeg = 0f), 0.01f)
    }

    @Test
    fun distanceOneDegreeLatitudeIsAbout111Km() {
        val oneNorth = GeoFix(1.0, 0.0, 0f, 0L)
        assertEquals(111_000.0, RadarMath.distanceMeters(origin, oneNorth), 1_000.0)
    }
}
