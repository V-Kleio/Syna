package com.lgtm.syna.ui.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class PhotoCompressorTest {

    @Test
    fun largeJpegGetsSmallerAndKeepsJpegMagicAndDimensionLimit() {
        val width = 2600
        val height = 1800
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val random = Random(42)
        val pixels = IntArray(width * height) {
            Color.rgb(random.nextInt(256), random.nextInt(256), random.nextInt(256))
        }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)

        val original = ByteArrayOutputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, output)
            output.toByteArray()
        }
        bitmap.recycle()

        val compressed = PhotoCompressor.compressJpeg(original)
        assertNotNull(compressed)
        assertTrue(compressed!!.size < original.size)
        assertEquals(0xFF.toByte(), compressed[0])
        assertEquals(0xD8.toByte(), compressed[1])
        assertEquals(0xFF.toByte(), compressed[2])

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(compressed, 0, compressed.size, bounds)
        assertTrue(maxOf(bounds.outWidth, bounds.outHeight) <= PhotoCompressor.MAX_DIMENSION)
    }
}
