package com.memorymap.app.render

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.File
import kotlin.math.max

fun interface PhotoSource {
    fun load(file: String, maxDim: Int): Bitmap?
}

/** Decodes project photos at roughly the size needed and keeps recent ones in memory. */
object PhotoCache {
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 6).toInt().coerceAtLeast(8 * 1024 * 1024)) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun get(file: File, maxDim: Int): Bitmap? {
        if (!file.exists()) return null
        val key = file.path + "@" + maxDim
        cache.get(key)?.let { return it }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeFile(file.path, opts) ?: return null
        cache.put(key, bmp)
        return bmp
    }

    fun clear() = cache.evictAll()
}
