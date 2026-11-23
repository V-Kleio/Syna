package com.lgtm.core.sensors

import com.lgtm.core.model.HeadingAccuracy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeadingMathTest {

    private val eps = 1e-3f

    @Test
    fun `normalize wraps into 0 until 360`() {
        assertEquals(350f, HeadingMath.normalize(-10f), eps)
        assertEquals(10f, HeadingMath.normalize(370f), eps)
        assertEquals(0f, HeadingMath.normalize(360f), eps)
        assertEquals(180f, HeadingMath.normalize(-180f), eps)   // getOrientation gives -180..180
    }

    @Test
    fun `true north adds the declination and wraps`() {
        assertEquals(353.5f, HeadingMath.trueAzimuth(2f, -8.5f), eps)       // Seoul: about 8.5° west
        assertEquals(5f, HeadingMath.trueAzimuth(355f, 10f), eps)
    }

    @Test
    fun `shortest delta turns the short way round`() {
        assertEquals(20f, HeadingMath.shortestDelta(350f, 10f), eps)
        assertEquals(-20f, HeadingMath.shortestDelta(10f, 350f), eps)
        assertEquals(90f, HeadingMath.shortestDelta(0f, 90f), eps)
    }

    @Test
    fun `smoothing across north stays near north`() {
        val smoother = AngleSmoother(alpha = 0.5f)
        smoother.add(359f)
        val out = smoother.add(1f)                                 // a plain average would say 180
        assertEquals(0f, out, eps)

        repeat(40) { smoother.add(10f) }
        assertEquals(10f, smoother.add(10f), 0.01f)                 // converges on a steady reading
    }

    @Test
    fun `smoothing damps a single spike`() {
        val smoother = AngleSmoother()                              // default alpha 0.15
        smoother.add(90f)
        val out = smoother.add(180f)
        assertTrue("moved to $out", out in 100f..110f)
    }

    @Test
    fun `sensor status maps to the model, unknown values are UNRELIABLE`() {
        assertEquals(listOf(HeadingAccuracy.UNRELIABLE, HeadingAccuracy.LOW, HeadingAccuracy.MEDIUM, HeadingAccuracy.HIGH),
            (0..3).map(HeadingMath::accuracyOf))
        assertEquals(HeadingAccuracy.UNRELIABLE, HeadingMath.accuracyOf(-1))
    }
}
