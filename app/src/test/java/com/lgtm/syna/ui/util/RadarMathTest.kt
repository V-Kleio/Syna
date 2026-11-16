package com.lgtm.syna.ui.util

import com.lgtm.core.model.GeoFix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test
    fun cardinalUsesSixteenPointRose() {
        assertEquals("NE", RadarMath.cardinal(42f))
        assertEquals("SSW", RadarMath.cardinal(195f))
        assertEquals("NW", RadarMath.cardinal(310f))
        assertEquals("ESE", RadarMath.cardinal(118f))
    }

    @Test
    fun cardinalWrapsAroundNorth() {
        assertEquals("N", RadarMath.cardinal(0f))
        assertEquals("N", RadarMath.cardinal(360f))
        assertEquals("NNW", RadarMath.cardinal(-22f))
    }

    @Test
    fun cardinalLongUsesEightPointRose() {
        assertEquals("Northeast", RadarMath.cardinalLong(42f))
        assertEquals("South", RadarMath.cardinalLong(180f))
        assertEquals("Northwest", RadarMath.cardinalLong(310f))
    }

    @Test
    fun projectToMapPutsCardinalsAroundTheCentre() {
        val north = RadarMath.projectToMap(0f, 50.0, 100.0)
        assertEquals(0.5f, north.x, 0.001f)
        assertTrue("north must be above centre", north.y < 0.58f)

        val east = RadarMath.projectToMap(90f, 50.0, 100.0)
        assertTrue("east must be right of centre", east.x > 0.5f)
        assertEquals(0.58f, east.y, 0.001f)

        val south = RadarMath.projectToMap(180f, 50.0, 100.0)
        assertEquals(0.5f, south.x, 0.001f)
        assertTrue("south must be below centre", south.y > 0.58f)

        val west = RadarMath.projectToMap(270f, 50.0, 100.0)
        assertTrue("west must be left of centre", west.x < 0.5f)
        assertEquals(0.58f, west.y, 0.001f)
    }

    @Test
    fun projectToMapClampsDistanceAndStaysOnCanvas() {
        val near = RadarMath.projectToMap(45f, 1.0, 1_000.0)
        val far = RadarMath.projectToMap(45f, 5_000.0, 1_000.0)
        assertTrue(near.x in 0.08f..0.92f && near.y in 0.08f..0.92f)
        assertTrue(far.x in 0.08f..0.92f && far.y in 0.08f..0.92f)
        assertEquals(0.12f, kotlin.math.hypot(near.x - 0.5f, near.y - 0.58f), 0.002f)
        assertEquals(0.42f, kotlin.math.hypot(far.x - 0.5f, far.y - 0.58f), 0.002f)
    }
}
