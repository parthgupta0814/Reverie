package com.parth.reverie.core.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.core.media.BitmapSampleCalculator
import com.parth.reverie.core.media.LocalBitmapCache
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min

data class ProcessedAvatar(
    val localPath: String,
    val remoteUrl: String,
    val uploadedToStorage: Boolean,
)

/**
 * Compresses circular profile pictures, saves them locally, and uploads them to Firebase Storage.
 * If the Firebase Storage bucket has not been enabled yet, gracefully stores a compact
 * compressed JPEG data URI in the user's Firestore profile so cross-device restore still works.
 */
@Singleton
class ProfileAvatarManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val firebaseStorage: FirebaseStorage,
) {
    private val avatarDir: File
        get() = File(context.filesDir, "profile_avatars").apply { mkdirs() }

    suspend fun preparePreviewFile(uri: Uri, uid: String): String? = withContext(Dispatchers.IO) {
        val tempIn = File(context.cacheDir, "avatar_raw_${System.currentTimeMillis()}.tmp")
        val previewOut = File(context.cacheDir, "avatar_preview_${uid.ifBlank { "pending" }}.jpg")
        try {
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempIn).use { output -> input.copyTo(output) }
                true
            } ?: false
            if (!copied || tempIn.length() == 0L) return@withContext null

            val rotation = readExifRotationDegrees(tempIn)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempIn.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = BitmapSampleCalculator.calculateInSampleSize(bounds.outWidth, bounds.outHeight, 1024)
            }
            val raw = BitmapFactory.decodeFile(tempIn.absolutePath, opts) ?: return@withContext null
            val rotated = if (rotation != 0) {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                    if (it !== raw) raw.recycle()
                }
            } else {
                raw
            }
            val (tw, th) = BitmapSampleCalculator.scaleToMaxEdge(rotated.width, rotated.height, 1024)
            val sized = if (tw < rotated.width || th < rotated.height) {
                Bitmap.createScaledBitmap(rotated, tw, th, true).also {
                    if (it !== rotated) rotated.recycle()
                }
            } else {
                rotated
            }
            try {
                FileOutputStream(previewOut).use { out ->
                    sized.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
            } finally {
                sized.recycle()
            }
            previewOut.absolutePath
        } catch (_: Exception) {
            previewOut.delete()
            null
        } finally {
            tempIn.delete()
        }
    }

    suspend fun cropAndSaveAvatar(
        previewPath: String,
        uid: String,
        zoom: Float = 1f,
        offsetXFrac: Float = 0f,
        offsetYFrac: Float = 0f,
    ): Result<ProcessedAvatar> = withContext(Dispatchers.IO) {
        runCatching {
            val source = File(previewPath)
            require(source.exists() && source.length() > 0L) { "Selected image could not be read." }
            val croppedTemp = File(context.cacheDir, "avatar_cropped_${uid.ifBlank { "user" }}.jpg")
            val decoded = BitmapFactory.decodeFile(source.absolutePath)
                ?: error("Could not decode selected photo.")
            try {
                val baseSide = min(decoded.width, decoded.height).toFloat()
                val safeZoom = zoom.coerceIn(1f, 3f)
                val cropSide = (baseSide / safeZoom).toInt().coerceIn(1, min(decoded.width, decoded.height))
                val maxShiftX = ((decoded.width - cropSide) / 2f).coerceAtLeast(0f)
                val maxShiftY = ((decoded.height - cropSide) / 2f).coerceAtLeast(0f)
                val centerX = decoded.width / 2f - offsetXFrac.coerceIn(-1f, 1f) * maxShiftX
                val centerY = decoded.height / 2f - offsetYFrac.coerceIn(-1f, 1f) * maxShiftY
                val left = (centerX - cropSide / 2f).toInt().coerceIn(0, (decoded.width - cropSide).coerceAtLeast(0))
                val top = (centerY - cropSide / 2f).toInt().coerceIn(0, (decoded.height - cropSide).coerceAtLeast(0))

                val cropped = Bitmap.createBitmap(decoded, left, top, cropSide, cropSide)
                val finalBmp = if (cropSide > 512) {
                    Bitmap.createScaledBitmap(cropped, 512, 512, true).also {
                        if (it !== cropped) cropped.recycle()
                    }
                } else {
                    cropped
                }
                try {
                    FileOutputStream(croppedTemp).use { out ->
                        finalBmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    }
                } finally {
                    finalBmp.recycle()
                }
            } finally {
                decoded.recycle()
            }
            val result = saveAndUploadAvatar(croppedTemp.absolutePath, uid)
            runCatching { croppedTemp.delete() }
            result.getOrThrow()
        }
    }

    suspend fun saveAndUploadAvatar(previewPath: String, uid: String): Result<ProcessedAvatar> =
        withContext(Dispatchers.IO) {
            runCatching {
                val source = File(previewPath)
                require(source.exists() && source.length() > 0L) { "Selected image could not be read." }

                val localTarget = File(avatarDir, "avatar_${uid.ifBlank { "user" }}.jpg")
                source.copyTo(localTarget, overwrite = true)
                val fullBytes = localTarget.readBytes()

                // First try real Firebase Storage upload
                val storageAttempt = runCatching {
                    val ref = firebaseStorage.reference.child("users/$uid/profile/avatar.jpg")
                    val metadata = StorageMetadata.Builder()
                        .setContentType("image/jpeg")
                        .build()
                    ref.putBytes(fullBytes, metadata).await()
                    ref.downloadUrl.await().toString()
                }

                if (storageAttempt.isSuccess) {
                    val url = storageAttempt.getOrThrow()
                    LocalBitmapCache.clear()
                    ProcessedAvatar(
                        localPath = localTarget.absolutePath,
                        remoteUrl = url,
                        uploadedToStorage = true,
                    )
                } else {
                    // Compact compressed JPEG fallback (<= 60 KB data URI) for seamless cross-device sync
                    val dataUri = encodeCompactAvatarDataUri(localTarget)
                        ?: throw IllegalStateException("Could not prepare profile picture.")
                    LocalBitmapCache.clear()
                    ProcessedAvatar(
                        localPath = localTarget.absolutePath,
                        remoteUrl = dataUri,
                        uploadedToStorage = false,
                    )
                }
            }
        }

    suspend fun deleteAvatar(uid: String, localPath: String?) = withContext(Dispatchers.IO) {
        if (!localPath.isNullOrBlank()) {
            runCatching { File(localPath).delete() }
        }
        runCatching { File(avatarDir, "avatar_${uid.ifBlank { "user" }}.jpg").delete() }
        runCatching {
            firebaseStorage.reference.child("users/$uid/profile/avatar.jpg").delete().await()
        }
        LocalBitmapCache.clear()
    }

    suspend fun clearLocalAvatars() = withContext(Dispatchers.IO) {
        runCatching { avatarDir.listFiles()?.forEach { it.delete() } }
        LocalBitmapCache.clear()
    }

    private fun encodeCompactAvatarDataUri(file: File): String? = runCatching {
        val decoded = decodeCenterSquare(file, targetSize = 224, rotationDegrees = 0) ?: return null
        try {
            var quality = 76
            var bytes: ByteArray
            do {
                val out = ByteArrayOutputStream()
                decoded.compress(Bitmap.CompressFormat.JPEG, quality, out)
                bytes = out.toByteArray()
                quality -= 12
            } while (bytes.size > 42_000 && quality >= 36)
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (base64.length > 78_000) return null
            "data:image/jpeg;base64,$base64"
        } finally {
            decoded.recycle()
        }
    }.getOrNull()

    private fun decodeCenterSquare(file: File, targetSize: Int, rotationDegrees: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val opts = BitmapFactory.Options().apply {
            inSampleSize = BitmapSampleCalculator.calculateInSampleSize(
                bounds.outWidth,
                bounds.outHeight,
                targetSize * 2,
            )
        }
        val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        val rotated = if (rotationDegrees != 0) {
            val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                if (it !== raw) raw.recycle()
            }
        } else {
            raw
        }

        val side = min(rotated.width, rotated.height)
        val x = (rotated.width - side) / 2
        val y = (rotated.height - side) / 2
        val cropped = Bitmap.createBitmap(rotated, x, y, side, side).also {
            if (it !== rotated) rotated.recycle()
        }
        return if (side > targetSize) {
            Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true).also {
                if (it !== cropped) cropped.recycle()
            }
        } else {
            cropped
        }
    }

    private fun readExifRotationDegrees(file: File): Int = runCatching {
        when (ExifInterface(file.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    }.getOrDefault(0)
}

/**
 * Editorial circular avatar supporting:
 * - Local file paths (instant preview & cached copy)
 * - Firebase Storage HTTPS URLs
 * - Compact Firestore data:image/jpeg;base64,... URIs
 * - Clean monogram / icon fallback
 */
@Composable
fun ProfileAvatar(
    localPath: String?,
    remoteUrl: String?,
    displayName: String,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier,
) {
    val extended = ReverieThemeDefaults.colors
    val sourceKey = when {
        !localPath.isNullOrBlank() -> "file:$localPath"
        !remoteUrl.isNullOrBlank() -> "url:${remoteUrl.hashCode()}:${remoteUrl.length}"
        else -> null
    }
    var bitmap by remember(sourceKey) {
        mutableStateOf(sourceKey?.let { LocalBitmapCache.get(it) }?.takeUnless { it.isRecycled })
    }

    LaunchedEffect(sourceKey) {
        if (sourceKey == null) {
            bitmap = null
            return@LaunchedEffect
        }
        val cached = LocalBitmapCache.get(sourceKey)?.takeUnless { it.isRecycled }
        if (cached != null) {
            bitmap = cached
            return@LaunchedEffect
        }
        val loaded = withContext(Dispatchers.IO) {
            loadAvatarBitmap(localPath, remoteUrl)?.also { LocalBitmapCache.put(sourceKey, it) }
        }
        bitmap = loaded
    }

    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString()

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(extended.cardBackground)
            .border(1.dp, extended.subtleBorderStrong, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val img = bitmap
        if (img != null && !img.isRecycled) {
            Image(
                bitmap = img.asImageBitmap(),
                contentDescription = "Profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(CircleShape),
            )
        } else if (!initial.isNullOrBlank()) {
            Text(
                text = initial,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Person,
                contentDescription = "Default profile avatar",
                tint = extended.accent,
                modifier = Modifier.size(size * 0.48f),
            )
        }
    }
}

private fun loadAvatarBitmap(localPath: String?, remoteUrl: String?): Bitmap? {
    if (!localPath.isNullOrBlank()) {
        val file = File(localPath)
        if (file.exists()) {
            runCatching { BitmapFactory.decodeFile(localPath) }.getOrNull()?.let { return it }
        }
    }
    if (!remoteUrl.isNullOrBlank()) {
        if (remoteUrl.startsWith("data:image/") && remoteUrl.contains(";base64,")) {
            return runCatching {
                val base64 = remoteUrl.substringAfter(";base64,")
                val bytes = Base64.decode(base64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
        if (remoteUrl.startsWith("https://") || remoteUrl.startsWith("http://")) {
            return runCatching {
                val conn = (URL(remoteUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    doInput = true
                }
                try {
                    conn.inputStream.use { BitmapFactory.decodeStream(it) }
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }
    }
    return null
}
