package com.wriggleblast.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.util.Log

/**
 * SoundPool whose play/stop/pause calls run, in order, on one background thread.
 *
 * SoundPool.play() waits for the system audio service. Called from the frame loop it stalled whole
 * frames (153 ms of a 155 ms frame in the 2026-12-28 profile). Sounds, gains and priorities are unchanged.
 *
 * [play] returns a ticket, not Android's stream id; pass it to [stop]. A ticket is always positive, so
 * callers must check that a sample is loaded before playing it (every caller already does). If Android has
 * no free stream of equal or lower priority, the sound is dropped and logged.
 */
internal class GameSoundPool(streams: Int, attributes: AudioAttributes) {
    private val pool = SoundPool.Builder().setMaxStreams(streams).setAudioAttributes(attributes).build()
    private var nextTicket = 0
    // Audio thread only. Finished streams are never reported by SoundPool, so old entries age out.
    private val live = object : LinkedHashMap<Int, Int>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Int>) = size > 32
    }

    fun setOnLoadCompleteListener(listener: (GameSoundPool, Int, Int) -> Unit) =
        pool.setOnLoadCompleteListener { _, id, status -> listener(this, id, status) }

    fun load(context: Context, resource: Int, priority: Int) = pool.load(context, resource, priority)
    fun unload(sample: Int) = post { pool.unload(sample) }

    fun play(sample: Int, left: Float, right: Float, priority: Int, loop: Int, rate: Float): Int {
        val ticket = if (nextTicket == Int.MAX_VALUE) 1 else nextTicket + 1
        nextTicket = ticket
        post {
            val start = SystemClock.elapsedRealtime()
            val stream = pool.play(sample, left, right, priority, loop, rate)
            val took = SystemClock.elapsedRealtime() - start
            if (stream > 0) live[ticket] = stream else Log.i(TAG, "dropped sample=$sample priority=$priority: no free stream")
            if (took >= SLOW_MS) Log.i(TAG, "slow play sample=$sample took=${took}ms off the UI thread")
        }
        return ticket
    }

    fun stop(ticket: Int) = post { live.remove(ticket)?.let(pool::stop) }
    fun autoPause() = post { pool.autoPause() }
    fun autoResume() = post { pool.autoResume() }
    fun release() = post { live.clear(); pool.release() }

    private fun post(action: () -> Unit) { handler.post(action) }

    private companion object {
        const val TAG = "WriggleAudio"
        const val SLOW_MS = 16L
        val handler = Handler(HandlerThread("wriggle-audio", Process.THREAD_PRIORITY_AUDIO).apply { start() }.looper)
    }
}
