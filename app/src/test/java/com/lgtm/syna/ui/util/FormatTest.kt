package com.lgtm.syna.ui.util

import com.lgtm.core.network.api.PeerState
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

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
    fun shortAgoMissingTimestamp() {
        assertEquals("—", Format.shortAgo(fixTime = 0L, now = 100_000L))
    }

    @Test
    fun shortAgoJustNow() {
        assertEquals("Just now", Format.shortAgo(fixTime = 95_000L, now = 100_000L))
    }

    @Test
    fun shortAgoMinutes() {
        assertEquals("3m ago", Format.shortAgo(fixTime = 1_000L, now = 1_000L + 3 * 60_000L))
        assertEquals("14m ago", Format.shortAgo(fixTime = 1_000L, now = 1_000L + 14 * 60_000L))
        assertEquals("34m ago", Format.shortAgo(fixTime = 1_000L, now = 1_000L + 34 * 60_000L))
    }

    @Test
    fun shortAgoHoursAndDays() {
        assertEquals("2h ago", Format.shortAgo(fixTime = 1_000L, now = 1_000L + 2 * 3_600_000L))
        assertEquals("3d ago", Format.shortAgo(fixTime = 1_000L, now = 1_000L + 3 * 86_400_000L))
    }

    @Test
    fun peerStateLabels() {
        assertEquals("Connected", Format.peerState(PeerState.SECURED))
        assertEquals("Connecting", Format.peerState(PeerState.DISCOVERED))
        assertEquals("Lost", Format.peerState(PeerState.LOST))
    }

    @Test
    fun clockTimePadsToHoursAndMinutes() {
        val epoch = Instant.parse("2026-11-16T09:05:00Z").toEpochMilli()
        assertEquals("09:05", Format.clockTime(epoch, ZoneOffset.UTC))
    }

    @Test
    fun clockTimeMidnight() {
        assertEquals("00:00", Format.clockTime(0L, ZoneOffset.UTC))
    }

    @Test
    fun mediaDateIncludesDayAndTime() {
        val epoch = Instant.parse("2026-11-16T09:05:00Z").toEpochMilli()
        assertEquals("16 Nov 2026, 09:05", Format.mediaDate(epoch, ZoneOffset.UTC))
    }

    @Test
    fun coordinatesUseDegreeMinuteSecondHemispheres() {
        assertEquals(
            "46°51'10\" N · 121°45'32\" W",
            Format.coordinates(46.8527778, -121.7588889),
        )
        assertEquals(
            "37°39'27\" S · 126°58'44\" E",
            Format.coordinates(-37.6575, 126.9790),
        )
    }
}
