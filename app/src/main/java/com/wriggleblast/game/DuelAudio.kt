package com.wriggleblast.game

import android.app.AlertDialog
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.widget.*
import kotlin.math.*

/** Licensed, bundled recordings. No runtime synthesis, downloads, or network dependency. */
internal class DuelAudio(private val context:Context) {
    companion object {
        const val SHOT=0; const val HIT=1; const val SPLASH=2; const val PICKUP=3
        const val BLAST=4; const val WIN=5; const val TAP=6; const val COUNT=7
        const val GO=8; const val LOSE=9; const val POWER=10; const val GEM=11
        const val GATE=12; const val HURT=13; const val CHARGE=14; const val SURGE=15
        const val REPAIR=16; const val RECOLOR=17; const val BOMB_LAUNCH=18; const val DROP=19; const val BOING=20; const val SURPRISE=21; const val THUD=22; const val SINK_START=23; const val SINK_END=24; const val PUMP=25; const val SHIELD=26
    }
    private val prefs=context.getSharedPreferences("harbor",Context.MODE_PRIVATE)
    private var sfx=prefs.getInt("sfxVolume",if(prefs.getBoolean("sound",true))70 else 0)
    private var musicVolume=prefs.getInt("musicVolume",if(prefs.getBoolean("music",true))35 else 0)
    private val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    private val pool=SoundPool.Builder().setMaxStreams(5).setAudioAttributes(attributes).build()
    private val ids=IntArray(27)
    private val alternate=IntArray(27)
    private val original=IntArray(27)
    private val assetPack=IntArray(27)
    private var preset=prefs.getInt("sfxPresetV19",1).coerceIn(0,2)
    private val musicIds=arrayOf("pirate","faster_does_it","carefree","little_captains","no_good_layabout","hot_swing")
    private val musicResources=arrayOf("harbor_theme_0","harbor_theme_1","harbor_theme_2","harbor_theme_3","harbor_theme_4","harbor_theme_5")
    private var track=musicIds.indexOf(prefs.getString("musicTrackId",null)).takeIf{it>=0}?:prefs.getInt("musicTrackV19",0).coerceIn(0,5)
    private var playingTrack=-1
    private var musicStatus="Preparing music"
    private var statusView:TextView?=null
    private var cachedTrack:java.io.File?=null
    private var musicGeneration=0
    private val musicNames=arrayOf("Pirate Ship Theme — nautical","Faster Does It — lively jazz","Carefree — relaxed","Little Captains — original","No Good Layabout — jazz","Hot Swing — swing")
    private val ready=java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    private var music:MediaPlayer?=null
    private var released=false
    private var paused=false
    private var musicReady=false
    private var inMatch=false
    private var previewDialog:AlertDialog?=null
    private val previewHandler=android.os.Handler(android.os.Looper.getMainLooper())
    private val lastPlayed=LongArray(27)
    private val playCounts=IntArray(27)
    init {
        pool.setOnLoadCompleteListener{_,id,status->if(status==0)ready.add(id)}
        for(kind in ids.indices){
            val res=context.resources.getIdentifier("fx_"+kind,"raw",context.packageName)
            if(res!=0)ids[kind]=pool.load(context,res,1)
            val alt=context.resources.getIdentifier("alt_"+kind,"raw",context.packageName)
            if(alt!=0)alternate[kind]=pool.load(context,alt,1)
            val fresh=context.resources.getIdentifier("original_"+kind,"raw",context.packageName);if(fresh!=0)original[kind]=pool.load(context,fresh,1)
            val custom=context.resources.getIdentifier("pack_fx_"+kind,"raw",context.packageName);if(custom!=0)assetPack[kind]=pool.load(context,custom,1)
        }
        loadMusic()
    }
    private fun status(message:String){musicStatus=message;statusView?.text=message;android.util.Log.i("WriggleAudio",message)}
    private fun loadMusic(index:Int=track, fallback:Boolean=false){
        val generation=++musicGeneration
        musicReady=false;music?.release();music=null;cachedTrack?.delete();cachedTrack=null;playingTrack=-1
        status("Loading "+musicNames[index])
        fun failed(reason:String){
            if(released||generation!=musicGeneration)return
            android.util.Log.e("WriggleAudio",musicIds[index]+": "+reason)
            if(!fallback&&index!=1){loadMusic(1,true);return}
            if(!fallback&&index==1){loadMusic(0,true);return}
            musicReady=false;music?.release();music=null;playingTrack=-1;status("Music unavailable: "+reason)
        }
        try {
            val res=context.resources.getIdentifier(musicResources[index],"raw",context.packageName)
            if(res==0){failed("Missing "+musicResources[index]);return}
            val mp=MediaPlayer();music=mp
            mp.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            try{val fd=context.resources.openRawResourceFd(res)?:throw java.io.IOException("Compressed resource");fd.use{mp.setDataSource(it.fileDescriptor,it.startOffset,it.length)}}catch(ex:Exception){
                val file=java.io.File.createTempFile("music_",".ogg",context.cacheDir);cachedTrack=file
                context.resources.openRawResource(res).use{input->file.outputStream().use{output->input.copyTo(output)}};mp.reset()
                mp.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());mp.setDataSource(file.absolutePath)
            }
            mp.isLooping=true
            mp.setOnPreparedListener{if(!released&&music===mp&&generation==musicGeneration){if(mp.duration<=0){failed("Empty track");return@setOnPreparedListener};musicReady=true;playingTrack=index;status((if(fallback)"Fallback: "else "Ready: ")+musicNames[index]);syncMusic()}}
            mp.setOnErrorListener{player,what,extra->if(music===player)failed("Android media error "+what+"/"+extra);true}
            mp.prepareAsync()
        }catch(ex:Exception){failed(ex.javaClass.simpleName)}
    }
    fun setMatch(value:Boolean){inMatch=value;syncMusic()}
    fun refresh(){sfx=prefs.getInt("sfxVolume",if(prefs.getBoolean("sound",true))70 else 0);musicVolume=prefs.getInt("musicVolume",if(prefs.getBoolean("music",true))35 else 0);if(sfx==0)pool.autoPause()else if(!paused)pool.autoResume();syncMusic()}
    private fun syncMusic(){
        val mp=music?:return
        if(released||!musicReady)return
        try{
            val volume=musicVolume/100f*(if(inMatch).48f else .65f)
            mp.setVolume(volume,volume)
            if(!paused&&musicVolume>0&&!mp.isPlaying){mp.start();status((if(playingTrack!=track)"Fallback: "else "Playing: ")+musicNames[playingTrack])}else if((paused||musicVolume==0)&&mp.isPlaying){mp.pause();status("Music paused")}
        }catch(ex:Exception){android.util.Log.e("WriggleAudio","Playback failed",ex);musicReady=false;status("Playback error: "+ex.javaClass.simpleName);if(playingTrack!=1)loadMusic(1,true)}
    }
    fun play(kind:Int,volume:Float=.6f,rate:Float=1f,pan:Float=0f){
        if(released||paused||sfx==0||kind !in ids.indices)return
        val id=if(ready.contains(assetPack[kind]))assetPack[kind]else if((kind==SINK_START||kind==SINK_END)&&ready.contains(original[kind]))original[kind]else if(preset==2&&ready.contains(original[kind]))original[kind]else if(preset==1&&alternate[kind]!=0&&ready.contains(alternate[kind]))alternate[kind]else ids[kind]
        if(!ready.contains(id))return
        val now=android.os.SystemClock.elapsedRealtime()
        val sinking=kind==SINK_START||kind==SINK_END
        val gap=when(kind){SINK_START,SINK_END->0L;SPLASH,DROP,HIT,THUD,BOING,SURPRISE->180L;GEM,RECOLOR->100L;else->65L}
        if(lastPlayed[kind]!=0L&&now-lastPlayed[kind]<gap)return
        lastPlayed[kind]=now
        val gain=when(kind){BLAST,THUD,HURT->.52f;HIT,RECOLOR,GEM->.66f;SPLASH,DROP->.70f;else->.88f}
        val p=pan.coerceIn(-1f,1f);val v=(volume*sfx/100f*gain).coerceIn(0f,.85f)
        val varied=if(kind in listOf(SHOT,BOMB_LAUNCH,GEM,THUD,BLAST,PICKUP,SHIELD,DROP))rate*(.97f+(playCounts[kind]++%4)*.02f)else rate
        pool.play(id,v*(1f-max(0f,p)*.45f),v*(1f-max(0f,-p)*.45f),if(sinking)5 else if(kind==WIN||kind==LOSE)3 else 1,0,varied.coerceIn(.86f,1.14f))
    }
    private fun previewSequence(vararg cues:Pair<Long,Int>){
        previewHandler.removeCallbacksAndMessages(null)
        for((delay,kind) in cues)previewHandler.postDelayed({if(!released&&previewDialog?.isShowing==true)play(kind,.68f)},delay)
    }
    fun settings(ctx:Context){
        if(released)return
        previewDialog?.dismiss()
        val body=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(24,12,24,16)}
        fun slider(title:String,initial:Int,key:String){
            val label=TextView(ctx).apply{textSize=16f}
            label.text=title+"  "+initial+"%";body.addView(label)
            val bar=SeekBar(ctx).apply{max=100;progress=initial}
            bar.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(view:SeekBar?,value:Int,fromUser:Boolean){
                    label.text=title+"  "+value+"%";prefs.edit().putInt(key,value).apply();refresh()
                }
                override fun onStartTrackingTouch(view:SeekBar?){}
                override fun onStopTrackingTouch(view:SeekBar?){if(key=="sfxVolume")play(GEM,.7f)}
            });body.addView(bar)
        }
        slider("Sound effects",sfx,"sfxVolume");slider("Music",musicVolume,"musicVolume")
        fun choices(title:String,options:Array<String>,selected:Int,change:(Int)->Unit){
            body.addView(TextView(ctx).apply{text=title;textSize=16f})
            val spinner=Spinner(ctx)
            spinner.adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,options)
            spinner.setSelection(selected)
            spinner.onItemSelectedListener=object:android.widget.AdapterView.OnItemSelectedListener{
                override fun onItemSelected(parent:android.widget.AdapterView<*>?,view:android.view.View?,position:Int,id:Long){change(position)}
                override fun onNothingSelected(parent:android.widget.AdapterView<*>?){}
            }
            body.addView(spinner)
        }
        choices("Sound style",arrayOf("Harbor — natural","Cartoon — softer and playful","Little Captains — original"),preset){i->if(i!=preset){preset=i;prefs.edit().putInt("sfxPresetV19",i).apply();play(GEM,.65f)}}
        statusView=TextView(ctx).apply{text=musicStatus;textSize=14f};body.addView(statusView)
        choices("Music (live preview)",musicNames,track){i->if(i!=track){track=i;prefs.edit().putString("musicTrackId",musicIds[i]).putInt("musicTrackV19",i).apply();loadMusic()}}
        body.addView(Button(ctx).apply{text="Retry selected music";setOnClickListener{loadMusic()}})
        body.addView(Button(ctx).apply{text="Preview shot → match";setOnClickListener{previewSequence(0L to SHOT,720L to GEM)}})
        body.addView(Button(ctx).apply{text="Preview falling object → splash";setOnClickListener{previewSequence(0L to THUD,220L to SPLASH)}})
        body.addView(Button(ctx).apply{text="Preview sinking → defeat";setOnClickListener{previewSequence(0L to SINK_START,1950L to SINK_END,2550L to LOSE)}})
        val names=arrayOf("Cannon" to SHOT,"Match" to GEM,"Bomb" to BLAST,"Water" to SPLASH,"Supply" to PICKUP,"Repair" to REPAIR)
        for(row in names.toList().chunked(3)){
            val line=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL}
            for((name,id)in row)line.addView(Button(ctx).apply{text=name;setOnClickListener{play(id,.75f)}},LinearLayout.LayoutParams(0,-2,1f))
            body.addView(line)
        }
        val scroll=ScrollView(ctx).apply{addView(body)}
        previewDialog=AlertDialog.Builder(ctx).setTitle("Audio").setView(scroll).setPositiveButton("Done",null).create()
        previewDialog?.setOnDismissListener{previewHandler.removeCallbacksAndMessages(null);statusView=null}
        previewDialog?.show()
    }
    fun credits(ctx:Context){
        AlertDialog.Builder(ctx).setTitle("Audio credits").setMessage("Battle at sea — Thimras (OpenGameArt.org), CC0.\nKenney Impact Sounds, RPG Audio, UI Audio and Music Jingles — CC0.\nPirate Ship Theme Loop — beardalaxy, CC0.\nFaster Does It and Carefree — Kevin MacLeod (incompetech.com), CC BY 4.0.\nNo Good Layabout and Hot Swing — Kevin MacLeod (incompetech.com), CC BY 3.0; normalized and transcoded. https://creativecommons.org/licenses/by/3.0/\nBOING! — Aeva, CC0. Silly Sound Effects — EZduzziteh, CC0.\nhttps://creativecommons.org/licenses/by/4.0/\nLittle Captains music and effects: original procedural composition for Wriggle Blast.\nAudio trimmed, normalized and transcoded for the game. Full sources: repository docs/audio-credits.md.").setPositiveButton("Done",null).show()
    }
    fun pause(){if(!released){previewHandler.removeCallbacksAndMessages(null);paused=true;pool.autoPause();syncMusic()}}
    fun resume(){if(!released){paused=false;refresh()}}
    fun release(){if(!released){previewHandler.removeCallbacksAndMessages(null);previewDialog?.dismiss();released=true;pool.release();music?.release();music=null;cachedTrack?.delete();cachedTrack=null}}
}
