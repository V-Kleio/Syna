package com.lgtm.syna.ui.util

import com.lgtm.core.model.GeoFix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileStatsTest {

    private val my = GeoFix(lat = 0.0, lon = 0.0, accuracyM = 5f, fixTime = 1L)

    @Test
    fun noFixesMeansNoNearestDistance() {
        assertNull(ProfileStats.nearestMeters(my, emptyList()))
    }

    @Test
    fun noLocalFixMeansNoNearestDistance() {
        val peer = GeoFix(0.01, 0.0, 5f, 1L)
        assertNull(ProfileStats.nearestMeters(null, listOf(peer)))
    }

    @Test
    fun oneFixReturnsItsDistance() {
        val peer = GeoFix(lat = 1.0, lon = 0.0, accuracyM = 5f, fixTime = 1L)
        val distance = ProfileStats.nearestMeters(my, listOf(peer))
        assertEquals(111_000.0, distance ?: Double.NaN, 1_000.0)
    }

    @Test
    fun multipleFixesReturnsTheClosest() {
        val near = GeoFix(lat = 0.1, lon = 0.0, accuracyM = 5f, fixTime = 1L)
        val far = GeoFix(lat = 0.5, lon = 0.0, accuracyM = 5f, fixTime = 1L)
        val distance = ProfileStats.nearestMeters(my, listOf(far, near))
        assertEquals(11_100.0, distance ?: Double.NaN, 1_000.0)
    }

    @Test
    fun aFixAtTheSamePointIsLiveAndZero() {
        val here = GeoFix(lat = 0.0, lon = 0.0, accuracyM = 5f, fixTime = 1L)
        assertEquals(0.0, ProfileStats.nearestMeters(my, listOf(here)) ?: Double.NaN, 0.001)
    }
}
