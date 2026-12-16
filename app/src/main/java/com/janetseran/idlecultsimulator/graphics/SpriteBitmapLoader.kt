package com.janetseran.idlecultsimulator.graphics

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix

/**
 * Caches and manages sprite bitmaps loaded from assets.
 */
object SpriteBitmapLoader {

    private val cache = mutableMapOf<String, Bitmap>()
    private val flippedCache = mutableMapOf<String, Bitmap>()

    fun getBitmap(context: Context, assetPath: String): Bitmap? {
        if (cache.containsKey(assetPath)) {
            return cache[assetPath]
        }
        return try {
            val bmp = context.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream)
            }
            if (bmp != null) {
                cache[assetPath] = bmp
            }
            bmp
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Returns a horizontally flipped (mirrored) version of the bitmap for left-bound walking.
     */
    fun getFlippedBitmap(context: Context, assetPath: String): Bitmap? {
        if (flippedCache.containsKey(assetPath)) {
            return flippedCache[assetPath]
        }
        val original = getBitmap(context, assetPath) ?: return null
        val matrix = Matrix().apply { preScale(-1.0f, 1.0f) }
        val flipped = Bitmap.createBitmap(original, 0, 0, original.width, original.height, matrix, true)
        flippedCache[assetPath] = flipped
        return flipped
    }

    fun clearCache() {
        cache.values.forEach { if (!it.isRecycled) it.recycle() }
        cache.clear()
        flippedCache.values.forEach { if (!it.isRecycled) it.recycle() }
        flippedCache.clear()
    }
}
