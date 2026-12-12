package com.lgtm.syna.ui.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** Saves a received photo into the user's gallery, under Pictures/Syna. */
internal object PhotoDownloader {

    suspend fun save(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val safeName = safeName(fileName, mimeType)
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, safeName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/Syna",
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create a gallery entry")
            try {
                resolver.openOutputStream(uri)?.use { output ->
                    output.write(bytes)
                } ?: error("Could not open the gallery entry")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } catch (failure: Throwable) {
                resolver.delete(uri, null, null)
                throw failure
            }
        }
    }

    private fun safeName(fileName: String, mimeType: String): String {
        val fallbackExtension = when (mimeType.lowercase(Locale.ROOT)) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        val cleaned = fileName
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(80)
            .ifBlank { "syna-photo.$fallbackExtension" }
        val stem = cleaned.substringBeforeLast('.', cleaned).ifBlank { "syna-photo" }
        val extension = cleaned.substringAfterLast('.', fallbackExtension)
        return "${stem}_${System.currentTimeMillis()}.$extension"
    }
}
