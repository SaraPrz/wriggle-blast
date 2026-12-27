package com.wriggleblast.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.Log
import android.util.LruCache

/**
 * Read-only loader and bounded cache for the optional painted art pack in assets/art.
 * Rendering-only: never mutates game state, never touches gameplay RNG, and never throws
 * when an optional asset is absent or malformed; callers keep their original art fallback.
 */
internal class HarborAssets(context: Context) {
    private val assets = context.applicationContext.assets
    private val cache = object : LruCache<String, Bitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val lock = Any()
    private val missing = HashSet<String>()
    private val src = Rect()
    private val dst = RectF()

    /** Returns a cached bitmap or null (logging once) when absent or undecodable. */
    fun get(path: String): Bitmap? {
        cache.get(path)?.let { return it }
        synchronized(lock) {
            cache.get(path)?.let { return it }
            if (missing.contains(path)) return null
            val bitmap = decode(path)
            if (bitmap == null) {
                missing.add(path)
                Log.w(TAG, "Art asset unavailable: $path; keeping original fallback")
                return null
            }
            cache.put(path, bitmap)
            return bitmap
        }
    }

    /**
     * Same as [get], but rejects assets whose decoded dimensions differ from the contract.
     * Malformed files are treated as missing so a category falls back cleanly.
     */
    fun getSized(path: String, width: Int, height: Int): Bitmap? {
        val bitmap = get(path) ?: return null
        if (bitmap.width == width && bitmap.height == height) return bitmap
        synchronized(lock) {
            if (missing.add(path)) {
                cache.remove(path)
                Log.w(TAG, "Art asset ignored: $path has ${bitmap.width}x${bitmap.height}, expected ${width}x$height")
            }
        }
        return null
    }

    fun has(path: String): Boolean = get(path) != null

    fun hasSized(path: String, width: Int, height: Int): Boolean = getSized(path, width, height) != null

    fun all(vararg paths: String): Boolean {
        for (path in paths) if (!has(path)) return false
        return true
    }

    /** Draws one horizontal sheet frame into the destination rectangle, in DU. */
    fun drawFrame(c: Canvas, bitmap: Bitmap, frame: Int, frameW: Int, frameH: Int, left: Float, top: Float, right: Float, bottom: Float, paint: Paint, alpha: Int = 255) {
        if (frameW <= 0 || frameH <= 0 || bitmap.width < frameW || bitmap.height < frameH) return
        val count = (bitmap.width / frameW).coerceAtLeast(1)
        val index = frame.coerceIn(0, count - 1)
        src.set(index * frameW, 0, (index + 1) * frameW, frameH)
        dst.set(left, top, right, bottom)
        val oldAlpha = paint.alpha
        paint.alpha = alpha
        c.drawBitmap(bitmap, src, dst, paint)
        paint.alpha = oldAlpha
    }

    /**
     * Draws a plain-PNG nine-slice. Insets are source pixels at the pack's 2 px/DU scale.
     * Dest insets clamp symmetrically for very small widgets so corners never invert.
     */
    fun drawNineSlice(c: Canvas, bitmap: Bitmap, left: Float, top: Float, right: Float, bottom: Float, insetsPx: IntArray, paint: Paint, alpha: Int = 255) {
        val w = right - left
        val h = bottom - top
        if (w <= 0f || h <= 0f || insetsPx.size != 4) return
        val sw = bitmap.width.toFloat()
        val sh = bitmap.height.toFloat()
        val sl = insetsPx[0].toFloat().coerceIn(0f, sw * 0.5f)
        val st = insetsPx[1].toFloat().coerceIn(0f, sh * 0.5f)
        val sr = insetsPx[2].toFloat().coerceIn(0f, sw - sl)
        val sb = insetsPx[3].toFloat().coerceIn(0f, sh - st)
        val dl = (sl * 0.5f).coerceAtMost(w * 0.5f)
        val dt = (st * 0.5f).coerceAtMost(h * 0.5f)
        val dr = (sr * 0.5f).coerceAtMost(w - dl)
        val db = (sb * 0.5f).coerceAtMost(h - dt)
        val xs = floatArrayOf(0f, sl, sw - sr, sw)
        val ys = floatArrayOf(0f, st, sh - sb, sh)
        val xd = floatArrayOf(left, left + dl, right - dr, right)
        val yd = floatArrayOf(top, top + dt, bottom - db, bottom)
        val oldAlpha = paint.alpha
        paint.alpha = alpha
        for (ix in 0..2) for (iy in 0..2) {
            val x0 = xs[ix]; val x1 = xs[ix + 1]
            val y0 = ys[iy]; val y1 = ys[iy + 1]
            if (x1 <= x0 || y1 <= y0) continue
            src.set(x0.toInt(), y0.toInt(), x1.toInt(), y1.toInt())
            dst.set(xd[ix], yd[iy], xd[ix + 1], yd[iy + 1])
            c.drawBitmap(bitmap, src, dst, paint)
        }
        paint.alpha = oldAlpha
    }

    private fun decode(path: String): Bitmap? {
        return try {
            val options = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            assets.open("art/$path").use { input -> BitmapFactory.decodeStream(input, null, options) }
        } catch (e: Exception) {
            null
        }
    }

    private companion object {
        const val TAG = "HarborAssets"
        const val CACHE_BYTES = 28 * 1024 * 1024
    }
}
