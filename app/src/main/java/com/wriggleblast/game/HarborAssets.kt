package com.wriggleblast.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Process
import android.util.Log
import android.util.LruCache
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Read-only loader and bounded cache for the optional painted art pack in assets/art.
 * Rendering-only: never mutates game state, never touches gameplay RNG, and never throws
 * when an optional asset is absent or malformed; callers keep their original art fallback.
 */
internal class HarborAssets(context: Context) {
    private val assets = context.applicationContext.assets
    // Drawing scratch belongs to one view; decoded bitmaps are shared by the whole process.
    private val src = Rect()
    private val dst = RectF()
    private val sliceSrcX = IntArray(4)
    private val sliceSrcY = IntArray(4)
    private val sliceDstX = FloatArray(4)
    private val sliceDstY = FloatArray(4)

    /**
     * Decodes the rest of the pack once per process, away from the UI thread. Call it after a
     * first frame has been drawn: starting earlier makes launch wait on this low-priority thread.
     * A frame that needs an asset sooner still decodes it itself, so nothing pops in.
     * [then] runs afterwards on the same background thread.
     */
    fun preload(then: () -> Unit = {}) {
        if (!preloadStarted.compareAndSet(false, true)) return
        Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            for (folder in PRELOAD_ORDER) {
                val names = try { assets.list("art/$folder") } catch (e: Exception) { null } ?: continue
                for (name in names) if (name.endsWith(".png")) get("$folder/$name")
            }
            try { then() } catch (e: Exception) { Log.w(TAG, "Warm-up skipped", e) } catch (e: OutOfMemoryError) { Log.w(TAG, "Warm-up skipped: memory") }
        }, "harbor-art-preload").start()
    }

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
            bitmap.prepareToDraw()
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
        val sw = bitmap.width
        val sh = bitmap.height
        val sl = insetsPx[0].coerceIn(0, sw / 2)
        val st = insetsPx[1].coerceIn(0, sh / 2)
        val sr = insetsPx[2].coerceIn(0, sw - sl)
        val sb = insetsPx[3].coerceIn(0, sh - st)
        val dl = (sl * 0.5f).coerceAtMost(w * 0.5f)
        val dt = (st * 0.5f).coerceAtMost(h * 0.5f)
        val dr = (sr * 0.5f).coerceAtMost(w - dl)
        val db = (sb * 0.5f).coerceAtMost(h - dt)
        val xs = sliceSrcX; xs[0] = 0; xs[1] = sl; xs[2] = sw - sr; xs[3] = sw
        val ys = sliceSrcY; ys[0] = 0; ys[1] = st; ys[2] = sh - sb; ys[3] = sh
        val xd = sliceDstX; xd[0] = left; xd[1] = left + dl; xd[2] = right - dr; xd[3] = right
        val yd = sliceDstY; yd[0] = top; yd[1] = top + dt; yd[2] = bottom - db; yd[3] = bottom
        val oldAlpha = paint.alpha
        paint.alpha = alpha
        for (ix in 0..2) for (iy in 0..2) {
            if (xs[ix + 1] <= xs[ix] || ys[iy + 1] <= ys[iy]) continue
            src.set(xs[ix], ys[iy], xs[ix + 1], ys[iy + 1])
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
        } catch (e: OutOfMemoryError) {
            null
        }
    }

    private companion object {
        val cache = object : LruCache<String, Bitmap>(CACHE_BYTES) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
        }
        val lock = Any()
        val missing = HashSet<String>()
        val preloadStarted = AtomicBoolean(false)
        // First-frame needs first: menu backdrop and widgets, then the match, then effects.
        val PRELOAD_ORDER = arrayOf("arena", "water", "ui", "characters", "boats", "weapons", "blocks", "gate", "fx")
        const val TAG = "HarborAssets"
        const val CACHE_BYTES = 28 * 1024 * 1024
    }
}
