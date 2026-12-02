package com.wriggleblast.game

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.*
import kotlin.random.Random

/** Original arcade effects and original looped instrumental music. No network or external media. */
internal class DuelAudio(context:Context) {
    companion object {
        const val SHOT=0; const val HIT=1; const val SPLASH=2; const val PICKUP=3
        const val BLAST=4; const val WIN=5; const val TAP=6; const val COUNT=7
        const val GO=8; const val LOSE=9; const val POWER=10; const val GEM=11
        const val GATE=12; const val HURT=13; const val CHARGE=14; const val SURGE=15; const val REPAIR=16; const val RECOLOR=17; const val BOMB_LAUNCH=18; const val DROP=19
    }
    private val prefs=context.getSharedPreferences("harbor",Context.MODE_PRIVATE)
    private val effectsAttributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    private val musicAttributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool=SoundPool.Builder().setMaxStreams(8).setAudioAttributes(effectsAttributes).build()
    private val ids=IntArray(20)
    private val ready=java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    private val main=Handler(Looper.getMainLooper())
    private var released=false
    private var paused=false
    private var inMatch=false
    private var music:MediaPlayer?=null
    private var musicReady=false
    private val folder=File(context.cacheDir,"wriggle-audio-v5")
    init {
        folder.mkdirs()
        pool.setOnLoadCompleteListener{_,id,status->if(status==0)ready.add(id)}
        for(kind in ids.indices){
            val file=File(folder,"fx-$kind.wav")
            if(!file.exists())makeEffect(file,kind)
            ids[kind]=pool.load(file.absolutePath,1)
        }
        // Render the score away from the UI thread, then stream the cached WAV.
        Thread({
            try {
                val file=File(folder,"harbor-theme.wav")
                if(!file.exists())makeMusic(file)
                main.post { if(!released)openMusic(file) }
            }catch(_:Exception){}
        },"wriggle-score").apply{isDaemon=true;start()}
    }
    private fun openMusic(file:File){
        try {
            val mp=MediaPlayer();music=mp
            mp.setAudioAttributes(musicAttributes);mp.setDataSource(file.absolutePath);mp.isLooping=true
            mp.setOnPreparedListener { if(!released&&music===mp){musicReady=true;syncMusic()} }
            mp.setOnErrorListener { _,_,_->musicReady=false;true }
            mp.prepareAsync()
        }catch(_:Exception){music?.release();music=null;musicReady=false}
    }
    fun setMatch(value:Boolean){inMatch=value;syncMusic()}
    fun refresh(){if(!prefs.getBoolean("sound",true))pool.autoPause() else if(!paused)pool.autoResume();syncMusic()}
    private fun syncMusic(){
        val mp=music?:return
        if(released||!musicReady)return
        try{
            val volume=if(inMatch).23f else .38f;mp.setVolume(volume,volume)
            val shouldPlay=!paused&&prefs.getBoolean("music",true)
            if(shouldPlay&&!mp.isPlaying)mp.start() else if(!shouldPlay&&mp.isPlaying)mp.pause()
        }catch(_:Exception){}
    }
    fun play(kind:Int,volume:Float=.6f,rate:Float=1f,pan:Float=0f){
        if(!released&&!paused&&prefs.getBoolean("sound",true)&&kind in ids.indices&&ready.contains(ids[kind])){
            val p=pan.coerceIn(-1f,1f)
            pool.play(ids[kind],volume*(1f-max(0f,p)*.55f),volume*(1f-max(0f,-p)*.55f),1,0,rate.coerceIn(.75f,1.35f))
        }
    }
    fun pause(){if(!released){paused=true;pool.autoPause();syncMusic()}}
    fun resume(){if(!released){paused=false;refresh()}}
    fun release(){if(!released){released=true;pool.release();music?.release();music=null}}
    private fun wave(file:File,sr:Int,n:Int,sample:(Int)->Float){
        val tmp=File.createTempFile("audio-", ".tmp", file.parentFile)
        BufferedOutputStream(FileOutputStream(tmp)).use{out->
            fun ascii(s:String){out.write(s.toByteArray(Charsets.US_ASCII))}
            fun le(v:Int,count:Int){for(i in 0 until count)out.write(v ushr (8*i) and 255)}
            ascii("RIFF");le(36+n*2,4);ascii("WAVEfmt ");le(16,4);le(1,2);le(1,2);le(sr,4);le(sr*2,4);le(2,2);le(16,2);ascii("data");le(n*2,4)
            for(i in 0 until n)le((sample(i).coerceIn(-1f,1f)*28000).toInt(),2)
        }
        if(!tmp.renameTo(file)){tmp.copyTo(file,overwrite=true);tmp.delete()}
    }
    private fun makeEffect(file:File,kind:Int){
        val sr=22050
        val duration=when(kind){SHOT->.24f;HIT->.18f;SPLASH->.38f;PICKUP->.36f;BLAST->.63f;WIN->1.05f;TAP->.085f;COUNT->.16f;GO->.38f;LOSE->.85f;POWER->.44f;GEM->.25f;GATE->.37f;HURT->.28f;SURGE->.72f;REPAIR->.49f;RECOLOR->.21f;BOMB_LAUNCH->.32f;DROP->.38f;else->.18f}
        val n=(sr*duration).toInt();val random=Random(124+kind);var low=0f;var phase=0f
        wave(file,sr,n){i->
            val t=i.toFloat()/sr;val a=t/duration;val noise=random.nextFloat()*2f-1f;low=low*.89f+noise*.11f
            val env=(1f-a).pow(2)*min(1f,t*220f)
            fun osc(f:Float)=sin(2f*PI.toFloat()*f*t)
            fun melody(notes:FloatArray):Float{
                val k=(a*notes.size).toInt().coerceIn(0,notes.lastIndex);val u=a*notes.size-k
                val note=notes[k];val lt=u*duration/notes.size
                val en=min(1f,u*14f)*min(1f,(1f-u)*7f)
                return (sin(2f*PI.toFloat()*note*lt)*.52f+sin(2f*PI.toFloat()*note*2f*lt)*.17f)*en
            }
            when(kind){
                SHOT->{phase+=2f*PI.toFloat()*(160f-95f*a)/sr;val snap=exp(-t*82f);(sin(phase)*.48f+low*.9f+noise*.15f)*env+(osc(1450f)*.10f+noise*.14f)*snap}
                HIT->(osc(170f)*.35f+low*.65f+osc(480f)*.15f)*env
                SPLASH->{val spray=exp(-t*17f)*min(1f,t*160f);val bubble=osc(130f+110f*a)*sin(PI.toFloat()*a)*.12f;low*1.4f*env+noise*.22f*spray+bubble}
                PICKUP->(osc(660f)*.26f*exp(-t*11f)+osc(990f)*.14f*exp(-t*8f)+low*.4f*exp(-t*30f))*min(1f,t*180f)
                BLAST->{phase+=2f*PI.toFloat()*(84f-42f*a)/sr;(low*1.5f+sin(phase)*.53f)*env+noise*.22f*exp(-t*29f)*min(1f,t*240f)}
                WIN->melody(floatArrayOf(523.25f,659.25f,783.99f,1046.5f,1318.5f))
                TAP->(osc(820f)*.38f+osc(1230f)*.12f+noise*.09f)*env
                COUNT->(osc(523.25f)*.45f+osc(1046.5f)*.15f)*env
                GO->melody(floatArrayOf(659.25f,987.77f,1318.5f))
                LOSE->melody(floatArrayOf(392f,349.23f,293.66f,196f))*.78f
                POWER->(osc(310f)*.24f+low*.45f)*env
                GEM->{val chime=(osc(540f)*.22f+osc(810f)*.16f+osc(1082f)*.10f)*exp(-t*9f);(chime+low*.48f*exp(-t*32f))*min(1f,t*170f)}
                GATE->(osc(180f)*.26f+low*.95f+noise*.10f)*env
                HURT->(osc(105f)*.50f+low*1.05f)*env
                SURGE->(low*1.5f+noise*.12f+osc(125f+90f*a)*.12f)*sin(PI.toFloat()*a)
                REPAIR->((osc(330f)+osc(495f)*.55f+osc(660f)*.35f)*.24f*sin(PI.toFloat()*a)+low*.45f*exp(-t*18f))*min(1f,t*120f)
                RECOLOR->(osc(470f+150f*a)*.22f+low*.65f)*env
                BOMB_LAUNCH->{phase+=2f*PI.toFloat()*(114f-58f*a)/sr;(sin(phase)*.56f+low*.9f)*env+noise*.16f*exp(-t*45f)}
                DROP->{val click=exp(-((t%.085f)*65f));(low*.85f+osc(180f)*.16f)*click*(1-a)*min(1f,t*220f)}
                else->{phase+=2f*PI.toFloat()*(360f+420f*a)/sr;sin(phase)*.34f*env}
            }
        }
    }
    private fun makeMusic(file:File){
        // Original light nautical arcade arrangement: plucked melody, bass, offbeat chords and percussion.
        val sr=22050;val beat=60f/116f;val beats=32;val n=(beats*beat*sr).roundToInt()
        val roots=intArrayOf(48,48,53,55,48,57,53,55)
        val melody=intArrayOf(72,76,79,76,74,72,67,69,72,77,81,77,74,79,76,74,72,76,79,84,81,79,76,74,77,81,79,77,74,79,76,71)
        val rnd=Random(4501)
        fun hz(midi:Int)=440f*2f.pow((midi-69)/12f)
        fun pluck(f:Float,t:Float,decay:Float):Float{
            if(t<0f||t>1.3f)return 0f
            val phase=2f*PI.toFloat()*f*t;val envelope=min(1f,t*120f)*exp(-t*decay)
            return (sin(phase)+sin(phase*2f)*.31f+sin(phase*3f)*.13f)*envelope
        }
        wave(file,sr,n){i->
            val pos=i.toFloat()/sr/beat;val b=pos.toInt().coerceIn(0,beats-1);val frac=pos-b;val t=frac*beat
            val root=roots[b/4];val minor=b/4==5;val third=if(minor)15 else 16
            var v=pluck(hz(melody[b]),t,7.5f)*.20f
            if(b%2==0)v+=pluck(hz(melody[b]+12),t,11f)*.045f
            v+=pluck(hz(if(b%2==0)root else root+7),t,5f)*.23f
            val off=t-beat*.5f
            if(off>=0f)v+=(pluck(hz(root+12),off,12f)+pluck(hz(root+third),off,12f)+pluck(hz(root+19),off,12f))*.055f
            val eighth=(pos*2f)%1f*beat*.5f;val noise=rnd.nextFloat()*2f-1f
            v+=noise*exp(-eighth*47f)*min(1f,eighth*250f)*.045f
            if(b%2==0)v+=sin(2f*PI.toFloat()*(63f*t-25f*t*t))*exp(-t*17f)*min(1f,t*180f)*.13f
            else v+=noise*exp(-t*23f)*min(1f,t*200f)*.095f
            val edge=min(1f,min(i.toFloat()/140f,(n-1-i).toFloat()/140f))
            v*edge
        }
    }
}
