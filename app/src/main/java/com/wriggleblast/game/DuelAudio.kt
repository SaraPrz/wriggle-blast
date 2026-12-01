package com.wriggleblast.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import kotlin.math.*
import kotlin.random.Random

/** Small original synthesized WAV effects, decoded once by SoundPool, no external assets. */
internal class DuelAudio(context:Context) {
    private val pool=SoundPool.Builder().setMaxStreams(5).setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val ids=IntArray(6)
    private val ready=java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    private var released=false
    init {
        pool.setOnLoadCompleteListener{_,id,status->if(status==0)ready.add(id)}
        val folder=File(context.cacheDir,"duel-sounds-v3");folder.mkdirs()
        for(kind in ids.indices){
            val file=File(folder,"effect-$kind.wav")
            if(!file.exists())makeWave(file,kind)
            ids[kind]=pool.load(file.absolutePath,1)
        }
    }
    fun play(kind:Int,volume:Float=.55f,rate:Float=1f){
        if(!released&&kind in ids.indices&&ready.contains(ids[kind]))pool.play(ids[kind],volume,volume,1,0,rate.coerceIn(.75f,1.25f))
    }
    fun pause(){if(!released)pool.autoPause()}
    fun release(){if(!released){released=true;pool.release()}}
    private fun makeWave(file:File,kind:Int){
        val sr=22050;val duration=when(kind){0->.18f;1->.28f;2->.34f;3->.22f;4->.48f;else->.75f}
        val n=(sr*duration).toInt();val random=Random(124+kind)
        FileOutputStream(file).use{out->
            fun ascii(s:String){out.write(s.toByteArray(Charsets.US_ASCII))}
            fun le(v:Int,count:Int){for(i in 0 until count)out.write(v ushr (8*i) and 255)}
            ascii("RIFF");le(36+n*2,4);ascii("WAVEfmt ");le(16,4);le(1,2);le(1,2);le(sr,4);le(sr*2,4);le(2,2);le(16,2);ascii("data");le(n*2,4)
            var low=0f
            for(i in 0 until n){
                val t=i.toFloat()/sr;val a=t/duration;val noise=random.nextFloat()*2f-1f;low=low*.86f+noise*.14f
                val env=(1f-a).pow(2)*min(1f,t*180f)
                fun osc(f:Float)=sin(2f*PI.toFloat()*f*t)
                val v=when(kind){
                    0->(osc(420f-280f*a)*.46f+noise*.36f)*env
                    1->(low*1.6f+osc(88f-40f*a)*.46f+noise*.22f)*env
                    2->(low*1.4f+noise*.22f+osc(650f-400f*a)*.14f)*env
                    3->(osc(if(a<.45f)660f else 880f)*.60f+osc(if(a<.45f)990f else 1320f)*.15f)*env
                    4->(osc(72f)*.62f+low*.7f+noise*.25f)*env
                    else->{val f=when{a<.25f->523f;a<.5f->659f;a<.75f->784f;else->1046f};(osc(f)*.48f+osc(f*2)*.10f)*(.4f+.6f*env)*min(1f,(1-a)*10)}
                }
                le((v.coerceIn(-1f,1f)*22000).toInt(),2)
            }
        }
    }
}
