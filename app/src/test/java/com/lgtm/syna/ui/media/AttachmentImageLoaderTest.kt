package com.lgtm.syna.ui.media

import org.junit.Assert.assertEquals
import org.junit.Test

class AttachmentImageLoaderTest {
    @Test
    fun keepsImagesBelowTheTargetUnsampled() {
        assertEquals(1, sampleSizeFor(width = 720, height = 480, maxDimension = 720))
        assertEquals(1, sampleSizeFor(width = 480, height = 720, maxDimension = 720))
        assertEquals(1, sampleSizeFor(width = 1000, height = 800, maxDimension = 2048))
    }

    @Test
    fun samplesLargeImagesToTheTargetRange() {
        assertEquals(4, sampleSizeFor(width = 4000, height = 3000, maxDimension = 720))
        assertEquals(2, sampleSizeFor(width = 2048, height = 1536, maxDimension = 1024))
        assertEquals(8, sampleSizeFor(width = 8000, height = 6000, maxDimension = 720))
    }

    @Test
    fun handlesInvalidDimensions() {
        assertEquals(1, sampleSizeFor(width = 0, height = 0, maxDimension = 720))
        assertEquals(1, sampleSizeFor(width = -1, height = 100, maxDimension = 720))
        assertEquals(1, sampleSizeFor(width = 100, height = 100, maxDimension = 0))
    }
}
