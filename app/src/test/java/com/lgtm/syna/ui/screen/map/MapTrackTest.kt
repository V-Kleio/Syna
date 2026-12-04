package com.lgtm.syna.ui.screen.map

import com.lgtm.core.data.model.FriendDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class MapTrackTest {

    private fun direction(
        distanceM: Double = 20.0,
        bearingDeg: Float? = 90f,
        arrowRotationDeg: Float? = 0f,
    ) = FriendDirection(
        distanceM = distanceM,
        bearingDeg = bearingDeg,
        arrowRotationDeg = arrowRotationDeg,
        combinedAccuracyM = 10.0,
    )

    @Test
    fun facingGuidanceWhenTheArrowPointsAhead() {
        assertEquals(
            "You are facing Mina",
            trackGuidance(direction(arrowRotationDeg = 5f), "Mina"),
        )
        assertEquals(
            "You are facing Mina",
            trackGuidance(direction(arrowRotationDeg = -14.9f), "Mina"),
        )
    }

    @Test
    fun cardinalGuidanceWhenTheArrowPointsAway() {
        assertEquals(
            "Face E",
            trackGuidance(direction(bearingDeg = 90f, arrowRotationDeg = 45f), "Mina"),
        )
    }

    @Test
    fun guidanceWaitsWhenDirectionOrBearingIsMissing() {
        assertEquals("Waiting for a live location fix", trackGuidance(null, "Mina"))
        assertEquals(
            "Waiting for a live location fix",
            trackGuidance(direction(bearingDeg = null, arrowRotationDeg = null), "Mina"),
        )
    }

    @Test
    fun missingArrowStillGuidesByBearing() {
        assertEquals(
            "Face E",
            trackGuidance(direction(bearingDeg = 90f, arrowRotationDeg = null), "Mina"),
        )
    }
}
