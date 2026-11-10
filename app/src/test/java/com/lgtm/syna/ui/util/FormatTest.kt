package com.lgtm.syna.ui.util

import com.lgtm.core.network.api.PeerState
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {

    @Test
    fun distanceMetres() {
        assertEquals("84 m", Format.distance(84.0))
    }

    @Test
    fun distanceKilometres() {
        assertEquals("1.2 km", Format.distance(1_234.0))
    }

    @Test
    fun bearingPadsThreeDigits() {
        assertEquals("042°", Format.bearing(42f))
        assertEquals("359°", Format.bearing(359f))
    }

    @Test
    fun bearingWrapsNegative() {
        assertEquals("350°", Format.bearing(-10f))
    }

    @Test
    fun freshnessNever() {
        assertEquals("Never", Format.freshness(fixTime = 0L, now = 100_000L))
    }

    @Test
    fun freshnessSeconds() {
        assertEquals("12 seconds ago", Format.freshness(fixTime = 1_000L, now = 13_000L))
    }

    @Test
    fun freshnessMinutes() {
        assertEquals("2 minutes ago", Format.freshness(fixTime = 1_000L, now = 121_000L))
    }

    @Test
    fun peerStateLabels() {
        assertEquals("Connected", Format.peerState(PeerState.SECURED))
        assertEquals("Nearby", Format.peerState(PeerState.DISCOVERED))
        assertEquals("Lost", Format.peerState(PeerState.LOST))
    }
}
