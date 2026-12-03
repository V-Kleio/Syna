package com.lgtm.core.data.model

import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.Heading
import com.lgtm.core.model.HeadingAccuracy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FriendDirectionsTest {
    @Test
    fun computesBearingAndRotationRelativeToPhone() {
        val origin = GeoFix(0.0, 0.0, 5f, 0L)
        val east = origin.copy(lon = 1.0)
        val south = Heading(180f, HeadingAccuracy.HIGH)
        val direction = FriendDirections.calculate(origin, east, south)

        assertEquals(111_195.0, direction.distanceM, 1.0)
        assertEquals(90f, checkNotNull(direction.bearingDeg), 0.001f)
        assertEquals(270f, checkNotNull(direction.arrowRotationDeg), 0.001f)
    }

    @Test
    fun retainsDistanceAndBearingWithoutHeading() {
        val origin = GeoFix(0.0, 179.5, 5f, 0L)
        val destination = origin.copy(lon = -179.5)
        val direction = FriendDirections.calculate(origin, destination, null)
        assertEquals(111_195.0, direction.distanceM, 1.0)
        assertEquals(90f, checkNotNull(direction.bearingDeg), 0.001f)
        assertNull(direction.arrowRotationDeg)
    }

    @Test
    fun omitsDirectionWhenEstimatedGpsRadiiOverlap() {
        val origin = GeoFix(0.0, 0.0, 8f, 0L)
        val north = Heading(0f, HeadingAccuracy.HIGH)
        val close = FriendDirections.calculate(origin, origin.copy(lon = 0.0001, accuracyM = 5f), north)
        assertEquals(11.12, close.distanceM, 0.01)
        assertTrue(close.accuracyRadiiOverlap)
        assertNull(close.bearingDeg)
        assertNull(close.arrowRotationDeg)

        val farther = origin.copy(lon = 0.0005, accuracyM = 5f)
        val east = FriendDirections.calculate(origin, farther, north)
        val west = FriendDirections.calculate(farther, origin, north)
        assertEquals(90f, checkNotNull(east.arrowRotationDeg), 0.001f)
        assertEquals(270f, checkNotNull(west.arrowRotationDeg), 0.001f)
    }

    @Test
    fun omitsDirectionWhenEitherFixIsTooCoarseForFinder() {
        val coarse = GeoFix(0.0, 0.0, 300f, 0L)
        val friend = GeoFix(0.0, 0.00722, 38.137f, 0L)
        val north = Heading(0f, HeadingAccuracy.HIGH)

        for (direction in listOf(FriendDirections.calculate(coarse, friend, north), FriendDirections.calculate(friend, coarse, north))) {
            assertEquals(803.0, direction.distanceM, 1.0)
            assertTrue(direction.hasCoarseFix)
            assertNull(direction.bearingDeg)
            assertNull(direction.arrowRotationDeg)
        }
    }

    @Test
    fun omitsAnUndefinedBearing() {
        val origin = GeoFix(0.0, 0.0, 5f, 0L)
        val north = Heading(0f, HeadingAccuracy.HIGH)
        val samePoint = FriendDirections.calculate(origin, origin, north)
        assertEquals(0.0, samePoint.distanceM, 0.0)
        assertNull(samePoint.bearingDeg)
        assertNull(samePoint.arrowRotationDeg)

        val opposite = FriendDirections.calculate(origin, origin.copy(lon = 180.0), north)
        assertNull(opposite.bearingDeg)
        assertNull(opposite.arrowRotationDeg)
    }
}
