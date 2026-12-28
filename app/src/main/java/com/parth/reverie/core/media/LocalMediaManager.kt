package com.parth.reverie.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.parth.reverie.core.storage.LocalStorageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

data class ImportedImage(
    val imagePath: String,
    val thumbnailPath: String,
)

data class ImportedAudio(
    val filePath: String,
    val displayTitle: String,
    val durationMs: Long,
)

/**
 * Pure sampling calculator keeping decoded bitmaps memory-safe on lower-memory devices.
 */
object BitmapSampleCalculator {
    fun calculateInSampleSize(width: Int, height: Int, maxEdgePx: Int): Int {
        var sampleSize = 1
        val largest = max(width, height)
        if (largest <= maxEdgePx || maxEdgePx <= 0) return 1
        while (largest / (sampleSize * 2) >= maxEdgePx) {
            sampleSize *= 2
        }
        return sampleSize.coerceAtLeast(1)
    }

    fun scaleToMaxEdge(width: Int, height: Int, maxEdgePx: Int): Pair<Int, Int> {
        val largest = max(width, height)
        if (largest <= maxEdgePx || largest <= 0 || maxEdgePx <= 0) return width to height
        val ratio = maxEdgePx.toFloat() / largest.toFloat()
        return (width * ratio).toInt().coerceAtLeast(1) to (height * ratio).toInt().coerceAtLeast(1)
    }
}

@Singleton
class LocalMediaManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storageManager: LocalStorageManager,
) {
    /**
     * Copies a Photo Picker URI into app-private storage, applies EXIF orientation,
     * downscales the full image (max 1600px edge), and generates a fast thumbnail (max 480px).
     */
    suspend fun importVisionImage(uri: Uri): ImportedImage? = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val tempFile = File(context.cacheDir, "img_import_$id.tmp")
        val fullFile = File(storageManager.getVisionMediaDir(), "slide_$id.jpg")
        val thumbFile = File(storageManager.getVisionThumbnailsDir(), "thumb_$id.jpg")

        try {
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
                true
            } ?: false
            if (!copied || tempFile.length() == 0L) return@withContext null

            val rotation = readExifRotationDegrees(tempFile)
            val fullBitmap = decodeSampledBitmap(tempFile, maxEdgePx = 1600, rotationDegrees = rotation)
                ?: return@withContext null

            try {
                FileOutputStream(fullFile).use { out ->
                    fullBitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
                }

                val (tw, th) = BitmapSampleCalculator.scaleToMaxEdge(fullBitmap.width, fullBitmap.height, 480)
                val thumbBitmap = if (tw < fullBitmap.width || th < fullBitmap.height) {
                    Bitmap.createScaledBitmap(fullBitmap, tw, th, true)
                } else {
                    fullBitmap
                }
                try {
                    FileOutputStream(thumbFile).use { out ->
                        thumbBitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
                    }
                } finally {
                    if (thumbBitmap !== fullBitmap) thumbBitmap.recycle()
                }
            } finally {
                fullBitmap.recycle()
            }

            ImportedImage(
                imagePath = fullFile.absolutePath,
                thumbnailPath = thumbFile.absolutePath,
            )
        } catch (_: Exception) {
            fullFile.delete()
            thumbFile.delete()
            null
        } finally {
            tempFile.delete()
        }
    }

    /**
     * Copies a user-selected local audio document into app-private storage so playback stays
     * reliable offline across app restarts.
     */
    suspend fun importBackgroundMusic(uri: Uri): ImportedAudio? = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val displayName = resolveDisplayName(uri) ?: "Background Audio"
        val ext = displayName.substringAfterLast('.', missingDelimiterValue = "m4a")
            .lowercase()
            .filter { it.isLetterOrDigit() }
            .take(5)
            .ifBlank { "m4a" }
        val target = File(storageManager.getBackgroundMusicDir(), "music_$id.$ext")

        try {
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
                true
            } ?: false
            if (!copied || target.length() == 0L) {
                target.delete()
                return@withContext null
            }

            val durationMs = readAudioDurationMs(target.absolutePath)
            ImportedAudio(
                filePath = target.absolutePath,
                displayTitle = displayName.substringBeforeLast('.').ifBlank { displayName },
                durationMs = durationMs,
            )
        } catch (_: Exception) {
            target.delete()
            null
        }
    }

    private fun decodeSampledBitmap(file: File, maxEdgePx: Int, rotationDegrees: Float): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = BitmapSampleCalculator.calculateInSampleSize(
                bounds.outWidth,
                bounds.outHeight,
                maxEdgePx,
            )
            inPreferredConfig = Bitmap.Config.RGB_565 // 50% lower RAM footprint for photos
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
        val (scaledW, scaledH) = BitmapSampleCalculator.scaleToMaxEdge(decoded.width, decoded.height, maxEdgePx)

        val matrix = Matrix().apply {
            if (scaledW < decoded.width || scaledH < decoded.height) {
                val sx = scaledW.toFloat() / decoded.width.toFloat()
                val sy = scaledH.toFloat() / decoded.height.toFloat()
                postScale(sx, sy)
            }
            if (rotationDegrees != 0f) {
                postRotate(rotationDegrees)
            }
        }
        return if (matrix.isIdentity) {
            decoded
        } else {
            val transformed = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (transformed !== decoded) decoded.recycle()
            transformed
        }
    }

    private fun readExifRotationDegrees(file: File): Float = runCatching {
        val exif = ExifInterface(file.absolutePath)
        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    }.getOrDefault(0f)

    private fun readAudioDurationMs(path: String): Long = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } finally {
            retriever.release()
        }
    }.getOrDefault(0L)

    private fun resolveDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}
