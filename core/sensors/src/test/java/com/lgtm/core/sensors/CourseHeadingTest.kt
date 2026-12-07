package com.lgtm.core.sensors

import com.lgtm.core.model.GeoFix
import com.lgtm.core.model.HeadingAccuracy
import com.lgtm.core.model.MIN_COURSE_SPEED_MPS
import com.lgtm.core.model.courseHeading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CourseHeadingTest {

    private val eps = 1e-3f

    private fun fix(course: Float?, speed: Float?) = GeoFix(
        lat = 37.5665,
        lon = 126.9780,
        accuracyM = 8f,
        fixTime = 1_000L,
        courseDeg = course,
        speedMps = speed,
    )

    @Test
    fun `uses course while moving`() {
        val heading = fix(course = 42f, speed = 1.4f).courseHeading()

        assertEquals(42f, heading?.azimuthDeg ?: 0f, eps)
        assertEquals(HeadingAccuracy.LOW, heading?.accuracy)
    }

    @Test
    fun `ignores a stationary fix`() {
        assertNull(fix(course = 42f, speed = 0.1f).courseHeading())
    }

    @Test
    fun `requires both course and speed`() {
        assertNull(fix(course = 42f, speed = null).courseHeading())
        assertNull(fix(course = null, speed = 1.4f).courseHeading())
    }

    @Test
    fun `normalizes a negative course`() {
        assertEquals(350f, fix(course = -10f, speed = 1.4f).courseHeading()?.azimuthDeg ?: 0f, eps)
    }

    @Test
    fun `respects a custom speed threshold`() {
        assertEquals(0.7f, MIN_COURSE_SPEED_MPS, eps)
        assertNull(fix(course = 42f, speed = 0.5f).courseHeading(minSpeedMps = 0.7f))
        assertEquals(42f, fix(course = 42f, speed = 0.8f).courseHeading(minSpeedMps = 0.7f)?.azimuthDeg ?: 0f, eps)
    }
}
