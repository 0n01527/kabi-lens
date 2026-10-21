package com.signswipe.app.adapter.image

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Decodes bundled sign photos (assets) off the main thread, downsampled to the size they are shown at,
 * and keeps them in a small memory cache (NFR-01). No network image library is needed (NFR-02).
 */
class AssetImageLoader(
    private val assets: AssetManager,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    maxBytes: Int = 24 * 1024 * 1024,
) {
    private val cache = object : LruCache<String, ImageBitmap>(maxBytes) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    fun cached(path: String, targetWidthPx: Int): ImageBitmap? = cache.get(key(path, targetWidthPx))

    suspend fun load(path: String, targetWidthPx: Int): ImageBitmap? {
        val key = key(path, targetWidthPx)
        cache.get(key)?.let { return it }
        return withContext(io) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= targetWidthPx && targetWidthPx > 0) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                assets.open(path).use { BitmapFactory.decodeStream(it, null, opts) }?.asImageBitmap()
            }.getOrNull()?.also { cache.put(key, it) }
        }
    }

    /** Buckets the width so near-identical sizes share one decode. */
    private fun key(path: String, w: Int) = "$path@${(w.coerceAtLeast(1) + 127) / 128}"
}
