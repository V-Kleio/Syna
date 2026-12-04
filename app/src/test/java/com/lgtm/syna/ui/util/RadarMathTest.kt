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
}
