package com.lgtm.syna.ui.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.util.UUID

/**
 * Decodes chat photo attachments without an image library.
 *
 * Files live as chunks in Room, so every preview goes through the existing
 * attachment byte API. A small sampled thumbnail is cached separately from the
 * larger viewer bitmap; neither is decoded at the camera's full resolution.
 */
class AttachmentImageLoader(
    private val readBytes: suspend (UUID) -> ByteArray?,
    thumbnailCacheBytes: Int = 24 * 1024 * 1024,
    fullCacheBytes: Int = 32 * 1024 * 1024,
    private val thumbnailMaxDimension: Int = 720,
    private val fullMaxDimension: Int = 2048,
) {
    private val lock = Any()
    private val thumbnails = BitmapCache(thumbnailCacheBytes)
    private val fullImages = BitmapCache(fullCacheBytes)

    suspend fun thumbnail(id: UUID): ImageBitmap? =
        load(id, thumbnails, "thumb:$id", thumbnailMaxDimension)

    suspend fun full(id: UUID): ImageBitmap? =
        load(id, fullImages, "full:$id", fullMaxDimension)

    fun clear() {
        synchronized(lock) {
            thumbnails.evictAll()
            fullImages.evictAll()
        }
    }

    private suspend fun load(id: UUID, cache: LruCache<String, Bitmap>, key: String, maxDimension: Int): ImageBitmap? {
        synchronized(lock) { cache.get(key) }?.let { return it.asImageBitmap() }

        val bitmap = runCatching {
            val bytes = withContext(Dispatchers.IO) { readBytes(id) } ?: return@runCatching null
            withContext(Dispatchers.IO) { decodeSampled(bytes, maxDimension) }
        }.getOrNull() ?: return null

        synchronized(lock) { cache.put(key, bitmap) }
        return bitmap.asImageBitmap()
    }

    private fun decodeSampled(bytes: ByteArray, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val sample = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxDimension)
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
        return applyExifOrientation(decoded, exifOrientation(bytes))
    }

    /**
     * Camera apps often store pixels in the sensor orientation and record the
     * correction in EXIF. BitmapFactory ignores that tag, so raw decoding makes
     * portrait photos appear 90 degrees anticlockwise.
     */
    private fun exifOrientation(bytes: ByteArray): Int = runCatching {
        ExifInterface(ByteArrayInputStream(bytes))
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = orientationMatrix(orientation) ?: return bitmap
        val transformed = runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrNull() ?: return bitmap
        if (transformed !== bitmap) bitmap.recycle()
        return transformed
    }

    private fun orientationMatrix(orientation: Int): Matrix? {
        val matrix = Matrix()
        return when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.apply { setScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.apply { setRotate(180f) }
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.apply { setScale(1f, -1f) }
            ExifInterface.ORIENTATION_TRANSPOSE -> matrix.apply {
                setRotate(90f)
                postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.apply { setRotate(90f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> matrix.apply {
                setRotate(-90f)
                postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.apply { setRotate(-90f) }
            else -> null
        }
    }

    private class BitmapCache(maxBytes: Int) : LruCache<String, Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
}

/**
 * Power-of-two sample size that keeps the longest side at or above [maxDimension].
 * Keeping the decoded side slightly larger than the target preserves visual quality
 * when the bitmap is scaled down by Compose.
 */
internal fun sampleSizeFor(width: Int, height: Int, maxDimension: Int): Int {
    if (width <= 0 || height <= 0 || maxDimension <= 0) return 1
    var sample = 1
    var longest = maxOf(width, height)
    while (longest / 2 >= maxDimension) {
        sample *= 2
        longest /= 2
    }
    return sample
}
