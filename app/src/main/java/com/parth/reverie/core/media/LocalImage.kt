package com.parth.reverie.core.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Memory-safe LRU bitmap cache sized to 1/8th of JVM max heap (capped at 48 MB).
 */
object LocalBitmapCache {
    private val maxKb: Int = ((Runtime.getRuntime().maxMemory() / 1024L) / 8L)
        .toInt()
        .coerceIn(4 * 1024, 48 * 1024)

    private val cache = object : LruCache<String, Bitmap>(maxKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun get(key: String): Bitmap? = cache.get(key)

    fun put(key: String, bitmap: Bitmap) {
        if (!bitmap.isRecycled) {
            cache.put(key, bitmap)
        }
    }

    fun clear() {
        cache.evictAll()
    }
}

@Composable
fun LocalVisionImage(
    path: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    maxEdgePx: Int = 960,
    placeholder: @Composable () -> Unit = { DefaultVisionPlaceholder(modifier) },
) {
    val cacheKey = if (path.isNullOrBlank()) null else "$path@$maxEdgePx"
    var bitmap by remember(cacheKey) {
        mutableStateOf(cacheKey?.let { LocalBitmapCache.get(it) }?.takeUnless { it.isRecycled })
    }

    LaunchedEffect(cacheKey) {
        if (path.isNullOrBlank() || cacheKey == null) {
            bitmap = null
            return@LaunchedEffect
        }
        val cached = LocalBitmapCache.get(cacheKey)?.takeUnless { it.isRecycled }
        if (cached != null) {
            bitmap = cached
            return@LaunchedEffect
        }
        val decoded = withContext(Dispatchers.IO) {
            decodeLocalBitmap(path, maxEdgePx)?.also { LocalBitmapCache.put(cacheKey, it) }
        }
        bitmap = decoded
    }

    val loaded = bitmap
    if (loaded != null && !loaded.isRecycled) {
        Image(
            bitmap = loaded.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
    } else {
        placeholder()
    }
}

@Composable
private fun DefaultVisionPlaceholder(modifier: Modifier = Modifier) {
    val extended = ReverieThemeDefaults.colors
    Box(
        modifier = modifier.background(extended.cardBackground),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.Image,
            contentDescription = null,
            tint = extended.accent.copy(alpha = 0.65f),
        )
    }
}

private fun decodeLocalBitmap(path: String, maxEdgePx: Int): Bitmap? = runCatching {
    val file = File(path)
    if (!file.exists()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    val opts = BitmapFactory.Options().apply {
        inSampleSize = BitmapSampleCalculator.calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxEdgePx)
        inPreferredConfig = Bitmap.Config.RGB_565
    }
    BitmapFactory.decodeFile(path, opts)
}.getOrNull()
