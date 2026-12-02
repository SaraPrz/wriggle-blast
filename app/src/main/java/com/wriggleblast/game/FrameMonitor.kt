package com.wriggleblast.game

import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import android.util.Log
import kotlin.math.*

/** Window timing (including actual rendering), distinct from onDraw's CPU measurement. */
internal class FrameMonitor(private val window:Window):AutoCloseable {
    @Volatile var active=false
    private val thread=HandlerThread("wriggle-frame-metrics").apply{start()}
    private val times=LongArray(600)
    private var count=0
    private var missed=0
    private var dropped=0
    private var started=0L
    private val listener=Window.OnFrameMetricsAvailableListener{_,metrics,lost->
        if(!active){count=0;missed=0;dropped=0;started=0L}
        else {
            val now=System.nanoTime()
            if(started==0L)started=now
            val duration=metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            if(duration>=0){
                if(count<times.size){times[count++]=duration;if(duration>16_666_667L)missed++}
                dropped+=lost
            }
            if(count>0&&(now-started>=5_000_000_000L||count>=times.size)){
                val sorted=times.copyOf(count).apply{sort()}
                val elapsed=(now-started)/1e9
                Log.i("WriggleFrame","frames=$count windowSeconds=$elapsed p50Ms=${sorted[(count-1)/2]/1e6} p95Ms=${sorted[((count-1)*.95).toInt()]/1e6} maxMs=${sorted.last()/1e6} over16ms=$missed droppedCallbacks=$dropped")
                count=0;missed=0;dropped=0;started=now
            }
        }
    }
    init{window.addOnFrameMetricsAvailableListener(listener,Handler(thread.looper))}
    override fun close(){active=false;window.removeOnFrameMetricsAvailableListener(listener);thread.quitSafely()}
}
