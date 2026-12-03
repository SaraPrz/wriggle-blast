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
    private val gatePool=SoundPool.Builder().setMaxStreams(3).setAudioAttributes(attributes).build()
    private val oldPolishKeys=listOf("laser_fire","laser_cut","shotgun_fire","shotgun_hit","piranha_activate","mine_activate","reverse_activate","freeze_activate","turbo_activate","shield_activate","shield_absorb","shield_break","shield_expire","block_match_small","block_match_medium","block_match_large","sink_creak","sink_splash","sink_bubbles")
    private val polishKeys=listOf("laser_fire","laser_cut","shotgun_fire","shotgun_hit","piranha_activate","fish_armed","fish_contact","fish_expire","mine_activate","mine_armed","mine_contact","mine_expire","reverse_activate","reverse_expire","freeze_activate","freeze_expire","turbo_activate","turbo_expire","shield_activate","shield_absorb","shield_break","shield_expire","item_protected","heal_activate","pump_activate","tide_activate","bomb_launch","bomb_explosion","block_match_small","block_match_medium","block_match_large","sink_creak","sink_splash","sink_bubbles","button_tap","falling_warning","anvil_impact","safe_impact")
    private val newMineKeys=setOf("mine_splash","mine_fuse","mine_explosion","mystery_reveal","mystery_collection","mystery_open","snatch_activate","snatch_transfer","snatch_rejected")
    private val importantKeys=newMineKeys+setOf("laser_fire","laser_cut","shotgun_fire","shotgun_hit","piranha_activate","fish_armed","fish_contact","fish_expire","mine_activate","mine_armed","mine_contact","mine_expire","reverse_activate","reverse_expire","freeze_activate","freeze_expire","turbo_activate","turbo_expire","shield_activate","shield_absorb","shield_break","shield_expire","item_protected","heal_activate","pump_activate","tide_activate","bomb_launch","bomb_explosion")
    private val itemPool=SoundPool.Builder().setMaxStreams(8).setAudioAttributes(attributes).build()
    private val fallPool=SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attributes).build()
    private val customPool=SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attributes).build()
    private val customIds=linkedMapOf<String,Int>()
    private val customReady=java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    private val customStreams=mutableListOf<Int>()
    private fun stopCustom(){customStreams.forEach{customPool.stop(it)};customStreams.clear()}
    private fun loadCustom(asset:String):Int{customIds[asset]?.let{return it};val res=context.resources.getIdentifier(asset,"raw",context.packageName);if(res==0)return 0;while(customIds.size>=32){val entry=customIds.entries.first();customPool.unload(entry.value);customReady.remove(entry.value);customIds.remove(entry.key)};return customPool.load(context,res,1).also{if(it>0)customIds[asset]=it}}
    private fun overridePlay(key:String,volume:Float,pan:Float):Boolean{
        val asset=prefs.getString("studio030.selection."+key,null)?:return false
        if(released||paused||gamePaused||studio!=null||!focusGranted||sfx==0)return true
        if(asset=="disabled"&&StudioRules.safeDisable(key))return true
        val id=loadCustom(asset);if(id==0||id !in customReady){reportHistory("$key $asset override not ready; normal route fallback");return false}
        val gain=(volume*sfx/100f*duck).coerceIn(0f,.95f);val v=pan.coerceIn(-1f,1f)
        val stream=customPool.play(id,gain*(1f-max(0f,v)*.35f),gain*(1f-max(0f,-v)*.35f),if(key in importantKeys||key.startsWith("gate_"))12 else 6,0,1f)
        if(stream<=0){reportHistory("$key $asset override failed; normal route fallback");return false}
        noteDelivery(key,asset);customStreams.add(stream);if(customStreams.size>6)customStreams.removeAt(0);reportHistory("$key $asset PLAYED override stream=$stream gain=$gain");prefs.edit().putString("studio030.review."+key+"."+asset+".live","Dispatched in gameplay").apply();return true
    }
    private fun setStudioSelection(key:String,asset:String){if(asset in CueChoices.candidates(key)){prefs.edit().remove("studio030.selection."+key).putString("cue28_"+key,asset).apply()}else{prefs.edit().putString("studio030.selection."+key,asset).apply();if(asset!="disabled")loadCustom(asset)}}
    private fun clearStudioSelection(key:String){prefs.edit().remove("studio030.selection."+key).remove("cue28_"+key).apply()}
    private val fallReady=java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    private val fallIds=mutableMapOf<String,Int>()
    private val fallStreams=mutableListOf<Int>()
    private val fallKeys=HazardKind.values().flatMap{listOf(it.descentCue,it.impactCue,it.cue+"_water")}+listOf("hazard_settle","hazard_settle_light","block_rebound","block_rebound_water")
    private val diagnosticHistory=ArrayDeque<String>()
    private val lastDelivered=mutableMapOf<String,String>()
    private fun noteDelivery(key:String,asset:String){lastDelivered[key]=asset;lastDelivered[key.removePrefix("revised_")]=asset}
    private fun reportHistory(message:String){val line="${android.os.SystemClock.elapsedRealtime()}ms focus=$focusGranted pause=$paused gamePause=$gamePaused volume=$sfx duck=$duck | $message";diagnosticHistory.addLast(line);while(diagnosticHistory.size>120)diagnosticHistory.removeFirst()}
    private fun stopFalling(){fallStreams.forEach{fallPool.stop(it)};fallStreams.clear()}
    fun audioHistory(ctx:Context,onClose:()->Unit={}){val report=styleName()+"\n"+diagnosticHistory.joinToString("\n");AlertDialog.Builder(ctx).setTitle("Audio event history · last 120").setMessage(report).setNeutralButton("Copy report"){_,_->val clipboard=ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager;clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Wriggle audio trace",report))}.setPositiveButton("Done",null).setOnDismissListener{onClose()}.show()}
    private val itemReady=java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    private val itemIds=mutableMapOf<String,Int>()
    private val cueSequence=mutableMapOf<String,Int>()
    private var cueEpoch=0
    private val itemStreams=mutableListOf<Int>()
    private fun stopItems(){cueEpoch++;itemStreams.forEach{itemPool.stop(it)};itemStreams.clear();cueSequence.clear();stopFalling();stopCustom()}
    var itemDiagnostic="No item cue yet";private set
    private val polishIds=mutableMapOf<String,Int>()
    private val polishLast=mutableMapOf<String,Long>()
    private val gateSamples=mutableMapOf<String,Int>()
    private val gateReady=java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    private var gateStream=0
    private val gateStreams=mutableListOf<Int>()
    private var gateSequence=0
    var gateDiagnostic="No gate event yet";private set
    private var diagnosticView:TextView?=null
    private val ids=IntArray(27)
    private val alternate=IntArray(27)
    private val original=IntArray(27)
    private val assetPack=IntArray(27)
    private var preset=prefs.getInt("sfxPresetV19",5).coerceIn(0,5)
    private var voiceVolume=prefs.getInt("voiceVolume",55).coerceIn(0,100)
    private val pack=OriginalAudioPack(context)
    private var gamePaused=false
    private var voicesEnabled=false // v0.30: rejected voices are reference-only by default
    private var studio:SoundStudio?=null
    private var studioIsolated=false
    private val curatedSerial=IntArray(2)
    private val curatedMask=IntArray(2)
    private var lastRewardAt=0L
    private val musicIds=PackAudioRules.musicIds.toTypedArray()
    private val musicResources=Array(musicIds.size){PackAudioRules.musicResource(musicIds[it])}
    private var track=PackAudioRules.musicIndex(prefs.getString("musicTrackId",null),prefs.getInt("musicTrackV19",1))
    private var playingTrack=-1
    private var playingFallback=false
    private var musicStatus="Preparing music"
    private var statusView:TextView?=null
    private var cachedTrack:java.io.File?=null
    private var musicGeneration=0
    private val musicNames=arrayOf("Pirate Ship Theme — nautical","Faster Does It — lively jazz","Little Captains — original","No Good Layabout — jazz","Hot Swing — swing","Arcade Duel","Floating Adventure","Island Trouble")
    private val ready=java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    private var music:MediaPlayer?=null
    private var released=false
    private var paused=false
    private var musicReady=false
    private var musicPreviewPaused=false
    private var musicDialog:android.app.Dialog?=null
    private var inMatch=false
    private var previewDialog:AlertDialog?=null
    private val previewHandler=android.os.Handler(android.os.Looper.getMainLooper())
    private val lastPlayed=LongArray(27)
    private val playCounts=IntArray(27)
    private val audioManager=context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
    private var focusGranted=false
    private var focusHeld=false
    private var duck=1f
    private val focusListener=android.media.AudioManager.OnAudioFocusChangeListener{change->
        if(!released&&!paused){
            when(change){
                android.media.AudioManager.AUDIOFOCUS_GAIN->{focusGranted=true;duck=1f;pack.paused(gamePaused);if(sfx>0){pool.autoResume()}}
                android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK->{duck=.25f;focusGranted=true}
                else->{focusGranted=false;studio?.stop();stopGate();stopItems();pack.paused(true);pool.autoPause();if(change==android.media.AudioManager.AUDIOFOCUS_LOSS)focusHeld=false}
            };syncMusic()
        }
    }
    private var focusRequest:android.media.AudioFocusRequest?=null
    private fun requestFocus(){
        if(focusHeld||released||paused)return
        val result=if(android.os.Build.VERSION.SDK_INT>=26){
            val req=android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attributes).setOnAudioFocusChangeListener(focusListener,previewHandler).build();focusRequest=req;audioManager.requestAudioFocus(req)
        }else audioManager.requestAudioFocus(focusListener,android.media.AudioManager.STREAM_MUSIC,android.media.AudioManager.AUDIOFOCUS_GAIN)
        focusHeld=result==android.media.AudioManager.AUDIOFOCUS_REQUEST_GRANTED;focusGranted=focusHeld;duck=1f;pack.paused(gamePaused||!focusGranted)
    }
    private fun abandonFocus(){
        if(android.os.Build.VERSION.SDK_INT>=26)focusRequest?.let{audioManager.abandonAudioFocusRequest(it)}else audioManager.abandonAudioFocus(focusListener)
        focusRequest=null;focusHeld=false;focusGranted=false
    }
    init {
        customPool.setOnLoadCompleteListener{_,id,status->if(status==0)customReady.add(id)}
        prefs.all.filterKeys{it.startsWith("studio030.selection.")}.values.filterIsInstance<String>().filter{it!="disabled"}.distinct().take(32).forEach{loadCustom(it)}
        gatePool.setOnLoadCompleteListener{_,id,status->if(status==0)gateReady.add(id)}
        for(key in listOf("gate_open","gate_close","gate_relocate"))for(name in resourceCandidates(key,"wb27_"+key)){val res=context.resources.getIdentifier(name,"raw",context.packageName);if(res!=0)gateSamples[name]=gatePool.load(context,res,1)}
        fallPool.setOnLoadCompleteListener{_,id,status->if(status==0)fallReady.add(id)else reportHistory("FALL sample=$id loadFailed=$status")}
        for(key in fallKeys){val res=context.resources.getIdentifier("wb29_"+key,"raw",context.packageName);if(res!=0)fallIds[key]=fallPool.load(context,res,1)}
        itemPool.setOnLoadCompleteListener{_,id,status->if(status==0)itemReady.add(id)}
        for(key in importantKeys)for(name in resourceCandidates(key,itemResource(key))){val res=context.resources.getIdentifier(name,"raw",context.packageName);if(res!=0)itemIds[name]=itemPool.load(context,res,1)}
        pool.setOnLoadCompleteListener{_,id,status->if(status==0)ready.add(id)}
        for(key in polishKeys.filter{it !in importantKeys})for(name in resourceCandidates(key,"wb27_"+key)){val res=context.resources.getIdentifier(name,"raw",context.packageName);if(res!=0)polishIds[name]=pool.load(context,res,1)}
        for(kind in ids.indices){
            val res=context.resources.getIdentifier("fx_"+kind,"raw",context.packageName)
            if(res!=0)ids[kind]=pool.load(context,res,1)
            val alt=context.resources.getIdentifier("alt_"+kind,"raw",context.packageName)
            if(alt!=0)alternate[kind]=pool.load(context,alt,1)
            val fresh=context.resources.getIdentifier("original_"+kind,"raw",context.packageName);if(fresh!=0)original[kind]=pool.load(context,fresh,1)
            val custom=context.resources.getIdentifier("pack_fx_"+kind,"raw",context.packageName);if(custom!=0)assetPack[kind]=pool.load(context,custom,1)
        }
        if(!prefs.getBoolean("recommended027",false)){preset=5;voicesEnabled=false;prefs.edit().putBoolean("revised024",true).putBoolean("recommended027",true).putInt("sfxPresetV19",5).putBoolean("voicesEnabled",false).apply()};if(!prefs.getBoolean("voiceMigration030",false))prefs.edit().putBoolean("voicesEnabled",false).putBoolean("voiceMigration030",true).apply();pack.revised(preset==5);pack.onDuck={syncMusic()};pack.onPlayed={key,asset->noteDelivery(key,asset)};pack.enabled(preset>=3);prefs.edit().putString("musicTrackId",musicIds[track]).apply();requestFocus();loadMusic()
    }
    private var radioHeader:TextView?=null
    private fun status(message:String){musicStatus=message;statusView?.text=message;radioHeader?.text="Saved track: "+musicNames[track]+" · Now: "+(musicNames.getOrNull(playingTrack)?:message);android.util.Log.i("WriggleAudio",message)}
    private fun loadMusic(index:Int=track, fallback:Boolean=false){
        val generation=++musicGeneration
        musicReady=false;music?.release();music=null;cachedTrack?.delete();cachedTrack=null;playingTrack=-1;playingFallback=fallback
        status("Loading "+musicNames[index])
        fun failed(reason:String){
            if(released||generation!=musicGeneration)return
            android.util.Log.e("WriggleAudio",musicIds[index]+": "+reason)
            if(musicDialog?.isShowing==true){musicReady=false;music?.release();music=null;playingTrack=-1;status("Preview unavailable: "+reason);return}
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
    fun setMatch(value:Boolean){inMatch=value;gamePaused=false;resetRoundAudio();if(!value)pack.captains(-1,-1);pack.paused(paused||!focusGranted);pack.environment(value,sfx/100f);syncMusic()}
    fun setGamePaused(value:Boolean){if(gamePaused!=value){gamePaused=value;pack.paused(paused||value||!focusGranted);if(value){stopGate();stopItems();pool.autoPause()}else if(!paused&&focusGranted&&sfx>0)pool.autoResume()}}
    private fun voiceAllowed(captain:Int)=captain in PackAudioRules.species.indices&&prefs.getBoolean(StudioRules.voicePreference(captain),false)
    fun captains(a:Int,b:Int){if(preset>=3)pack.captains(if(voiceAllowed(a))a else -1,if(voiceAllowed(b))b else -1)}
    fun resetRoundAudio(){stopGate();stopItems();polishLast.clear();pack.reset();curatedSerial.fill(0);curatedMask.fill(0);lastRewardAt=0L}
    fun outcome(result:Int,local:Int,split:Boolean,final:Boolean){
        val win=result==local||split||result==2
        if(overridePlay(if(result==2)"draw_jingle"else if(!final)"round_complete"else if(win)"victory_jingle"else "defeat_jingle",.78f,0f))return
        if(preset==3&&final&&result!=2&&pack.playCue(if(win)"cue_victory"else "cue_defeat",sfx/100f*.85f))return
        event(if(result==2)"draw_jingle"else if(!final)"round_complete"else if(win)"victory_jingle"else "defeat_jingle",if(win)WIN else LOSE,.78f)
    }
    fun packEvent(name:String,volume:Float=.6f,pan:Float=0f){
        if(overridePlay(name,volume,pan))return
        if(preset==5){event(name,when{ name.contains("splash")->SPLASH;name.startsWith("block_")->GEM;name.startsWith("shield_")->SHIELD;else->THUD},volume,pan);return}
        if(preset>=3&&!paused&&!gamePaused&&focusGranted&&sfx>0&&(preset==3||name in PackAudioRules.curatedPackEvents))pack.play(name,volume*sfx/100f,pan)
    }
    fun voice(side:Int,captain:Int,reaction:String,pan:Float){if(preset>=3&&voiceAllowed(captain)&&studio==null&&focusGranted&&!paused&&!gamePaused&&(preset<4||reaction=="victory"||reaction=="combo_celebrate"))pack.voice(side,captain,reaction,voiceVolume/100f*(if(preset==4).35f else .65f),pan)}
    fun sink(side:Int,captain:Int,serial:Int,age:Float,pan:Float){if(paused||gamePaused||!focusGranted)return;if(preset==3){pack.sink(side,captain,serial,age,sfx/100f,if(voiceAllowed(captain))voiceVolume/100f else 0f,pan);return};if(preset!=4&&preset!=5)return
        if(curatedSerial[side]!=serial){curatedSerial[side]=serial;curatedMask[side]=0}
        val offsets=floatArrayOf(.25f,SinkingMotion.SUBMERGE,2.1f)
        for(i in offsets.indices)if(age>=offsets[i]&&curatedMask[side] and (1 shl i)==0){curatedMask[side]=curatedMask[side] or (1 shl i);if(age-offsets[i]<.35f){when(i){0->if(preset==5)revisedSinkLayer(0,pan)else legacy(THUD,.32f,.92f,pan);1->if(preset==5)revisedSinkLayer(1,pan)else legacy(SPLASH,.60f,1f,pan);2->if(preset==5)revisedSinkLayer(2,pan)else pack.play("sink_layer_bubbles",sfx/100f*.22f,pan)}}}
    }
    private fun revisedSinkLayer(i:Int,pan:Float){
        val keys=arrayOf("sink_creak","sink_splash","sink_bubbles")
        event(keys[i],if(i==0)THUD else SPLASH,floatArrayOf(.32f,.60f,.22f)[i],pan)
    }
    private fun previewRevisedSink(){
        previewHandler.removeCallbacksAndMessages(null);pack.cancelPreview()
        for((i,at) in floatArrayOf(.25f,SinkingMotion.SUBMERGE,2.1f).withIndex())previewHandler.postDelayed({if(previewDialog?.isShowing==true)revisedSinkLayer(i,0f)},(at*1000).toLong())
    }
    fun legacySink(start:Boolean,pan:Float){if(preset<3)legacy(if(start)THUD else SPLASH,if(start).45f else .60f,1f,pan)}
    fun selectedTrackName()=musicNames[track]
    private val styleNames=arrayOf("Harbor — natural","Cartoon — softer and playful","Little Captains — original","Original","Curated arcade","Harbor Arcade · recommended")
    fun styleName()=styleNames[preset]
    private fun gateReport(message:String){reportHistory(message);gateDiagnostic=message;diagnosticView?.text=styleName()+"\n"+message;android.util.Log.i("WriggleAudio",message)}
    private fun stopGate(){gateSequence++;gateStreams.forEach{gatePool.stop(it)};gateStreams.clear();gateStream=0}
    private fun resourceCandidates(key:String,fallback:String)=CueChoices.candidates(key).ifEmpty{listOf(fallback)}
    private fun chosenResource(key:String,fallback:String)=CueChoices.selected(key,prefs.getString("cue28_"+key,null),fallback)
    private fun studioChosen(key:String,fallback:String):String=prefs.getString("studio030.selection."+key,null)?:if(key in fallKeys)"wb29_"+key else if(key.startsWith("gate_"))chosenResource(key,"wb27_"+key) else if(key in importantKeys)chosenResource(key,itemResource(key)) else if(CueChoices.candidates(key).isNotEmpty()&&(preset==5||prefs.contains("cue28_"+key)))chosenResource(key,fallback) else lastDelivered[key]?.let{"Last delivered: "+it}?:("Style-dependent · "+styleName())
    fun gateEvent(name:String){
        if(overridePlay(name,.95f,0f))return
        val sequence=++gateSequence
        val preview=previewDialog?.isShowing==true
        fun attempt(retry:Boolean){
            if(sequence!=gateSequence||released)return
            if(paused||!focusGranted||sfx==0||(gamePaused&&!preview)){gateReport("$name MUTED focus=$focusGranted pause=$paused gamePause=$gamePaused volume=$sfx");return}
            val gain=(sfx/100f*.95f*duck).coerceIn(0f,.95f)
            val resource=chosenResource(name,"wb27_"+name);val gateSample=gateSamples[resource]?:0;val loaded=gateSample in gateReady
            if(!loaded&&gateSample>0&&!retry){gateReport("$name $resource NOT_READY; retry 120ms");previewHandler.postDelayed({attempt(true)},120L);return}
            val rate=1f
            gateStream=if(loaded)gatePool.play(gateSample,gain,gain,10,0,rate)else 0
            if(gateStream>0){noteDelivery(name,resource);val stream=gateStream;gateStreams.add(stream);if(gateStreams.size>3)gateStreams.removeAt(0);gateReport("$name $resource PLAYED stream=$stream gain=%.2f".format(java.util.Locale.US,gain)+" priority=10 ready=$loaded rate=$rate");previewHandler.postDelayed({if(sequence==gateSequence&&!released)android.util.Log.i("WriggleAudio","Gate $name stream=$stream expected sample window ended (not physical output proof)")},((if(name=="gate_relocate")1100 else 480)/rate).toLong());return}
            val fallback=legacy(when(name){"gate_close"->HIT;"gate_relocate"->CHARGE;else->TAP},.95f,1f,0f)
            gateReport("$name $resource FAILED ready=$loaded; non-creak fallback=$fallback gain=%.2f".format(java.util.Locale.US,gain))
        }
        attempt(false)
    }
    private fun itemReport(message:String){reportHistory(message);itemDiagnostic=message;diagnosticView?.text=styleName()+"\n"+gateDiagnostic+"\n"+message;android.util.Log.i("WriggleAudio",message)}
    private fun itemResource(name:String)=(if(name in newMineKeys)"wb28_"else "wb27_")+name
    private fun important(name:String,fallback:Int,pan:Float,volume:Float,contextId:String=""):Boolean{
        if(overridePlay(name,.95f,pan))return true
        if(name !in importantKeys)return false
        val slot=name+":"+pan.coerceIn(-1f,1f).times(2f).roundToInt();val uniqueSlot=if(contextId.isEmpty())slot else contextId;val sequence=(cueSequence[uniqueSlot]?:0)+1;cueSequence[uniqueSlot]=sequence;if(cueSequence.size>256)cueSequence.keys.firstOrNull{it!=uniqueSlot}?.let{cueSequence.remove(it)};val epoch=cueEpoch;val preview=previewDialog?.isShowing==true
        fun attempt(retry:Boolean){
            if(released||epoch!=cueEpoch||cueSequence[uniqueSlot]!=sequence)return
            if(paused||!focusGranted||sfx==0||gamePaused&&!preview){itemReport("$contextId $name MUTED focus=$focusGranted pause=$paused gamePause=$gamePaused");return}
            val resource=chosenResource(name,itemResource(name));val id=itemIds[resource]?:0;val loaded=id in itemReady
            if(id>0&&!loaded&&!retry){itemReport("$contextId $name $resource NOT_READY; retry 120ms");previewHandler.postDelayed({attempt(true)},120L);return}
            val now=android.os.SystemClock.elapsedRealtime();if(contextId.isEmpty()&&now-(polishLast[slot]?:-10000L)<80L){itemReport("$name THROTTLED");return}
            val critical=name in setOf("mine_explosion","laser_fire","freeze_activate","freeze_expire","mystery_reveal");val priority=if(critical)12 else if(name=="item_protected")5 else 8
            val gain=((if(critical).95f else .84f)*sfx/100f*duck).coerceIn(0f,.95f);val side=pan.coerceIn(-1f,1f)
            val stream=if(loaded)itemPool.play(id,gain*(1f-max(0f,side)*.35f),gain*(1f-max(0f,-side)*.35f),priority,0,1f)else 0
            if(stream>0){noteDelivery(name,resource);itemStreams.add(stream);if(itemStreams.size>8)itemStreams.removeAt(0);polishLast[slot]=now;itemReport("$contextId $name $resource PLAYED stream=$stream requested=$volume gain=$gain priority=$priority ready=$loaded duck=$duck pan=$side");return}
            val result=legacy(when{ name=="mystery_reveal"->PICKUP;name=="mine_explosion"->BLAST;name=="mine_splash"->SPLASH;name=="mine_fuse"->CHARGE;name.startsWith("mine")->THUD;name.startsWith("fish")||name.startsWith("piranha")->SPLASH;name.startsWith("turbo")||name.startsWith("tide")->SURGE;name.startsWith("reverse")->BOING;name.startsWith("freeze")->GEM;name.startsWith("shield")->SHIELD;name.startsWith("heal")->REPAIR;name.startsWith("pump")->PUMP;name.startsWith("laser")->CHARGE;name.startsWith("shotgun")->SHOT;name.startsWith("bomb")->BOMB_LAUNCH;else->fallback},.80f,1f,pan);itemReport("$contextId $name $resource "+(if(id==0)"MISSING"else if(!loaded)"NOT_READY"else "FAILED")+" fallback=$result gain=$gain")
        }
        attempt(false);return true
    }
    fun itemLifecycle(ev:ItemEvent,pan:Float){
        val kind=ev.kind;val stage=ItemStage.values().getOrNull(ev.stage)?:return
        val key=ItemAudioRules.key(ev)
        if(kind==11&&key!=null){event(key,if(stage==ItemStage.TRANSFERRED)PICKUP else POWER,.78f,pan);return}
        val id="item#${ev.id} P${ev.actor+1}->P${ev.target+1} ${stage.name} at=${ev.at}"
        reportHistory("$id key=$key")
        if(key==null)return
        val fallback=when(kind){0->BOMB_LAUNCH;1->SURGE;2->REPAIR;3->PUMP;4->SHIELD;5->CHARGE;6->SHOT;7->SPLASH;8->BLAST;9->BOING;10->GEM;else->SURGE}
        if(!important(key,fallback,pan,.78f,id))event(key,fallback,.78f,pan)
    }
    fun fallLifecycle(ev:FallAudioEvent){val key=FallAudioRules.key(ev)?:return;val id="fall#${ev.id} source=${ev.source} P${ev.side+1} ${FallAudioStage.values()[ev.stage]} outcome=${ev.outcome} at=${ev.at}";reportHistory("$id key=$key");playFalling(key,if(ev.side==0)-.5f else .5f,id)}
    private fun playFalling(key:String,pan:Float=0f,contextId:String="preview"){
        if(overridePlay(key,.9f,pan))return
        val epoch=cueEpoch;val preview=previewDialog?.isShowing==true
        fun attempt(retry:Boolean){
            if(released||epoch!=cueEpoch)return
            if(paused||!focusGranted||sfx==0||gamePaused&&!preview){itemReport("$contextId $key MUTED");return}
            val id=fallIds[key]?:0;val loaded=id in fallReady
            if(id>0&&!loaded&&!retry){itemReport("$contextId $key NOT_READY retry=120ms");previewHandler.postDelayed({attempt(true)},120L);return}
            val volume=if(key.endsWith("_fall")) .82f else .9f
            val gain=(volume*sfx/100f*duck).coerceIn(0f,.9f)
            val priority=if(key.endsWith("_fall"))5 else 6
            val stream=if(loaded)fallPool.play(id,gain*(1f-max(0f,pan)*.3f),gain*(1f-max(0f,-pan)*.3f),priority,0,1f)else 0
            if(stream>0){noteDelivery(key,"wb29_"+key);fallStreams.add(stream);if(fallStreams.size>4)fallStreams.removeAt(0);itemReport("$contextId $key wb29_$key PLAYED stream=$stream requested=$volume gain=$gain priority=$priority ready=$loaded")}
            else{val fallback=if(key.endsWith("_water")||key.startsWith("hazard_settle"))SPLASH else if(key.endsWith("_fall"))DROP else THUD;itemReport("$contextId $key wb29_$key FAILED ready=$loaded fallback="+legacy(fallback,.65f,1f,pan))}
        }
        attempt(false)
    }
    fun mysteryReveal(pan:Float,serial:String=""){if(!important("mystery_reveal",PICKUP,pan,.72f,serial))event("mystery_reveal",PICKUP,.72f,pan)}
    fun trick(kind:Int,pan:Float){val cue=when(kind){7->SURPRISE;8->THUD;9->BOING;10->GEM;11->POWER;else->TAP};legacy(cue,.48f,1f,pan)}
    fun event(name:String,fallback:Int,volume:Float=.6f,pan:Float=0f){if(overridePlay(name,volume,pan))return;if(name.startsWith("gate_")){gateEvent(name);return};if(name in fallKeys){playFalling(name,pan);return};if(important(name,fallback,pan,volume))return;if(released||paused||(gamePaused&&previewDialog?.isShowing!=true)||!focusGranted||sfx==0)return;if(targeted(name,pan))return;if(preset==5&&pack.play("revised_"+name,volume*sfx/100f,pan,previewDialog?.isShowing==true))return;if((preset==3||preset>=4&&name in PackAudioRules.curatedPackEvents)&&pack.play(name,volume*sfx/100f,pan))return;val delivery=legacy(fallback,volume,when(name){"gate_open"->1.12f;"gate_close"->.9f;"gate_relocate"->1f;else->1f},pan);if(name.startsWith("gate_"))android.util.Log.i("WriggleAudio","Gate legacy $name $delivery")}
    // Existing licensed material cues, selected separately from the rejected generic reuse.
    private fun targeted(name:String,pan:Float):Boolean{
        if((preset==5||prefs.contains("cue28_"+name)||previewDialog?.isShowing==true&&CueChoices.candidates(name).isNotEmpty())&&name in polishKeys){val resource=chosenResource(name,"wb27_"+name);val id=polishIds[resource]?:0;if(id>0&&ready.contains(id)){val now=android.os.SystemClock.elapsedRealtime();val group=if(name.startsWith("block_match"))"block_match"else name;val gap=if(group=="block_match")180L else 90L;if(now-(polishLast[group]?:-10000L)<gap)return true;val relative=when(name){"shotgun_fire"->.85f;"sink_creak"->.50f;"sink_splash"->.72f;"sink_bubbles"->.36f;"block_match_small"->.62f;"block_match_medium"->.72f;"block_match_large"->.82f;else->.72f};val gain=(relative*sfx/100f*duck).coerceIn(0f,.9f);val p=pan.coerceIn(-1f,1f);val stream=pool.play(id,gain*(1f-max(0f,p)*.45f),gain*(1f-max(0f,-p)*.45f),3,0,1f);if(stream>0){polishLast[group]=now;itemReport("$name $resource PLAYED stream=$stream gain=$gain priority=3 ready=true duck=$duck");return true}else itemReport("$name $resource FAILED gain=$gain")}}
        val cue=when(name){
            "laser_fire"->Triple(CHARGE,.60f,1.12f)
            "laser_cut"->Triple(GEM,.56f,1.12f)
            "shotgun_fire"->Triple(SHOT,.82f,.86f)
            "shotgun_hit"->Triple(THUD,.65f,.92f)
            "piranha_activate"->Triple(SURPRISE,.50f,1.12f)
            "mine_activate"->Triple(POWER,.62f,.86f)
            "reverse_activate"->Triple(BOING,.54f,.90f)
            "freeze_activate"->Triple(GEM,.55f,.86f)
            "turbo_activate"->Triple(SURGE,.52f,1.12f)
            "fish_contact"->Triple(HURT,.60f,1f)
            "mine_contact"->Triple(BLAST,.65f,.90f)
            "shield_activate"->Triple(REPAIR,.65f,1.12f)
            "shield_absorb"->Triple(GEM,.65f,.86f)
            "shield_break"->Triple(RECOLOR,.65f,.86f)
            "shield_expire"->Triple(POWER,.48f,1.10f)
            "block_match_small"->Triple(GEM,.65f,1.04f)
            "block_match_medium"->Triple(GEM,.77f,.94f)
            "block_match_large"->Triple(GEM,.87f,.86f)
            "button_tap"->Triple(TAP,.65f,1f)
            "anvil_impact","safe_impact"->Triple(THUD,.70f,.86f)
            else->return false
        }
        if(preset!=5&&name in listOf("shield_activate","shield_absorb","shield_break","shield_expire","block_match_small","block_match_medium","block_match_large","button_tap","anvil_impact","safe_impact"))return false
        val result=legacy(cue.first,cue.second,cue.third,pan)
        android.util.Log.d("WriggleAudio","$name legacy "+cue.first+" gain="+cue.second+" result="+result)
        return !result.fallback
    }
    fun reward(star:Boolean,pan:Float){val now=android.os.SystemClock.elapsedRealtime();if(now-lastRewardAt<220L)return;lastRewardAt=now;if(preset==5){event("reward_pickup",PICKUP,.45f,pan);return};legacy(if(star)WIN else PICKUP,if(star).42f else .31f,if(star)1f else 1.12f,pan)}
    fun refresh(){voiceVolume=prefs.getInt("voiceVolume",55).coerceIn(0,100);sfx=prefs.getInt("sfxVolume",if(prefs.getBoolean("sound",true))70 else 0);musicVolume=prefs.getInt("musicVolume",if(prefs.getBoolean("music",true))35 else 0);if(sfx==0){stopGate();stopItems();pool.autoPause()}else if(!paused&&focusGranted&&studio==null)pool.autoResume();pack.environment(inMatch,sfx/100f);syncMusic()}
    private fun syncMusic(){
        val mp=music?:return
        if(released||!musicReady)return
        try{
            val volume=musicVolume/100f*(if(inMatch).48f else .65f)*(if(pack.ducking).58f else 1f)*duck
            mp.setVolume(volume,volume)
            if(!paused&&!musicPreviewPaused&&!studioIsolated&&focusGranted&&musicVolume>0&&!mp.isPlaying){mp.start();status((if(playingFallback)"Fallback: "else "Playing: ")+musicNames[playingTrack])}else if((paused||musicPreviewPaused||studioIsolated||!focusGranted||musicVolume==0)&&mp.isPlaying){mp.pause();status(if(!focusGranted)"Music paused: audio focus"else "Music paused")}
        }catch(ex:Exception){android.util.Log.e("WriggleAudio","Playback failed",ex);musicReady=false;status("Playback error: "+ex.javaClass.simpleName);if(musicDialog?.isShowing!=true&&playingTrack!=1)loadMusic(1,true)}
    }
    private val packEvents=arrayOf("cannon_fire","direct_hit","small_splash","item_pickup","bomb_explosion","victory_jingle","button_tap","round_countdown","round_start","defeat_jingle","cannon_reload","block_match_small","gate_open","direct_hit","","water_rising","heal_activate","block_recolor","bomb_launch","falling_warning","tire_bounce","falling_warning","anvil_impact","","","pump_activate","shield_activate")
    fun play(kind:Int,volume:Float=.6f,rate:Float=1f,pan:Float=0f){
        if(released||paused||!focusGranted||sfx==0||kind !in packEvents.indices)return
        if(packEvents[kind].isNotEmpty()&&overridePlay(packEvents[kind],volume,pan))return
        if(preset==5){if(packEvents[kind].isNotEmpty())event(packEvents[kind],kind,volume,pan);return};if(preset>=3){val name=packEvents[kind];if(name.isEmpty())return;if((preset==3||name in PackAudioRules.curatedPackEvents)&&pack.play(name,volume*sfx/100f,pan,previewDialog?.isShowing==true))return}
        legacy(kind,volume,rate,pan)
    }
    private fun legacy(kind:Int,volume:Float,rate:Float,pan:Float):AudioDelivery{
        if(released||paused||!focusGranted||sfx==0)return AudioDelivery.MUTED
        if(kind !in ids.indices)return AudioDelivery.MISSING
        val id=if(kind==PICKUP&&ready.contains(alternate[PICKUP]))alternate[PICKUP]else if(preset==4&&kind in listOf(TAP,GEM,PICKUP,RECOLOR,THUD,BLAST,SHIELD)&&ready.contains(alternate[kind]))alternate[kind]else if(preset==4&&kind==COUNT&&ready.contains(original[kind]))original[kind]else if(preset==2&&ready.contains(assetPack[kind]))assetPack[kind]else if((kind==SINK_START||kind==SINK_END)&&ready.contains(original[kind]))original[kind]else if(preset==2&&ready.contains(original[kind]))original[kind]else if(preset==1&&alternate[kind]!=0&&ready.contains(alternate[kind]))alternate[kind]else ids[kind]
        if(!ready.contains(id))return if(id==0)AudioDelivery.MISSING else AudioDelivery.NOT_READY
        val now=android.os.SystemClock.elapsedRealtime()
        val sinking=kind==SINK_START||kind==SINK_END
        val gap=when(kind){SINK_START,SINK_END->0L;SPLASH,DROP,HIT,THUD,BOING,SURPRISE->180L;GEM,RECOLOR->230L;PICKUP->240L;TAP->100L;else->65L}
        if(lastPlayed[kind]!=0L&&now-lastPlayed[kind]<gap)return AudioDelivery.THROTTLED
        val gain=when(kind){BLAST,THUD,HURT->.52f;HIT,RECOLOR,GEM->.66f;SPLASH,DROP->.70f;else->.88f}
        val p=pan.coerceIn(-1f,1f);val v=(volume*sfx/100f*gain*duck).coerceIn(0f,.85f)
        val varied=if(kind in listOf(SHOT,BOMB_LAUNCH,GEM,THUD,BLAST,PICKUP,SHIELD,DROP))rate*(.97f+(playCounts[kind]++%4)*.02f)else rate
        val stream=pool.play(id,v*(1f-max(0f,p)*.45f),v*(1f-max(0f,-p)*.45f),if(sinking)5 else if(kind==WIN||kind==LOSE||kind==GATE)3 else 1,0,varied.coerceIn(.86f,1.14f));if(stream>0){lastPlayed[kind]=now;val key=packEvents[kind];if(key.isNotBlank()){val asset=when(id){alternate[kind]->"alt_"+kind;original[kind]->"original_"+kind;assetPack[kind]->"pack_fx_"+kind;else->"fx_"+kind};noteDelivery(key,asset)}};return PackAudioRules.delivery(stream)
    }
    private fun previewSequence(vararg cues:Pair<Long,Int>){
        previewHandler.removeCallbacksAndMessages(null)
        for((delay,kind) in cues)previewHandler.postDelayed({if(!released&&previewDialog?.isShowing==true)play(kind,.68f)},delay)
    }
    fun musicScreen(ctx:Context){
        if(released)return
        previewDialog?.dismiss();musicDialog?.dismiss()
        val dialog=android.app.Dialog(ctx,android.R.style.Theme_Material_NoActionBar_Fullscreen);musicDialog=dialog
        var previewIndex=track
        val root=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16);setBackgroundColor(0xff183646.toInt())}
        val header=TextView(ctx).apply{text="HARBOR RADIO";textSize=26f;setTextColor(0xffffd893.toInt())};root.addView(header)
        val chosen=TextView(ctx).apply{textSize=16f;setTextColor(android.graphics.Color.WHITE)};root.addView(chosen);radioHeader=chosen
        val content=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL};root.addView(content,LinearLayout.LayoutParams(-1,0,1f))
        val list=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL};val scroll=ScrollView(ctx).apply{addView(list)};content.addView(scroll,LinearLayout.LayoutParams(0,-1,1f))
        val panel=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(16,8,8,8)};content.addView(panel,LinearLayout.LayoutParams(0,-1,1f))
        val previewTitle=TextView(ctx).apply{textSize=22f;setTextColor(0xffffd893.toInt())};panel.addView(previewTitle)
        val play=Button(ctx).apply{text="Pause preview"};val select=Button(ctx).apply{text="Use this track in game"}
        val buttons=mutableListOf<Button>()
        fun redraw(){chosen.text="Saved track: "+musicNames[track]+" · Now: "+(musicNames.getOrNull(playingTrack)?:"Loading");previewTitle.text="Preview: "+musicNames[previewIndex];for(i in buttons.indices)buttons[i].text=(if(i==track)"✓ "else "")+(if(i==previewIndex)"▶ "else "")+musicNames[i];select.isEnabled=previewIndex!=track;select.text=if(previewIndex==track)"✓ Saved for gameplay"else "Use this track in game";play.text=if(musicPreviewPaused)"Play preview"else "Pause preview"}
        for(i in musicNames.indices){val button=Button(ctx).apply{isAllCaps=false;setOnClickListener{previewIndex=i;musicPreviewPaused=false;requestFocus();loadMusic(i);redraw()}};buttons+=button;list.addView(button)}
        statusView=TextView(ctx).apply{text=musicStatus;textSize=14f;setTextColor(0xffd5e7db.toInt())};panel.addView(statusView)
        play.setOnClickListener{musicPreviewPaused=!musicPreviewPaused;if(!musicPreviewPaused){requestFocus();if(!musicReady)loadMusic(previewIndex)};syncMusic();redraw()};panel.addView(play)
        panel.addView(Button(ctx).apply{text="Replay from start";setOnClickListener{musicPreviewPaused=false;requestFocus();loadMusic(previewIndex);redraw()}})
        select.setOnClickListener{track=previewIndex;prefs.edit().putString("musicTrackId",musicIds[track]).putInt("musicTrackV19",PackAudioRules.legacyMusicIndex(musicIds[track])).apply();redraw()};panel.addView(select)
        val vol=TextView(ctx).apply{text="Music volume "+musicVolume+"%";setTextColor(android.graphics.Color.WHITE)};panel.addView(vol)
        val slider=SeekBar(ctx).apply{max=100;progress=musicVolume};slider.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(view:SeekBar?,value:Int,fromUser:Boolean){vol.text="Music volume "+value+"%";prefs.edit().putInt("musicVolume",value).apply();refresh()};override fun onStartTrackingTouch(view:SeekBar?){};override fun onStopTrackingTouch(view:SeekBar?){}});panel.addView(slider)
        root.addView(Button(ctx).apply{text="Done · return to game / menu";setOnClickListener{dialog.dismiss()}})
        dialog.setContentView(root);dialog.setOnDismissListener{musicDialog=null;statusView=null;radioHeader=null;musicPreviewPaused=false;if(!released)loadMusic(track)};dialog.show();dialog.window?.setLayout(-1,-1);redraw()
    }
    fun openStudio(ctx:Context,initialCategory:String="All sounds",onClose:()->Unit={}){
        if(released)return
        previewDialog?.dismiss();musicDialog?.dismiss();studio?.close();stopGate();stopItems();pool.autoPause();pack.paused(true)
        val instance=SoundStudio(ctx,prefs,styleName(),musicIds.toList().zip(musicResources.toList()).toMap(),musicNames.toList(),importantKeys,fallKeys,polishKeys,packEvents.toList(),{key,default->studioChosen(key,default)},{isolate->studioIsolated=isolate;syncMusic()},{requestFocus();focusGranted&&!paused},{key,asset->setStudioSelection(key,asset)},{key->clearStudioSelection(key)},{id->val next=musicIds.indexOf(id);if(next>=0){track=next;prefs.edit().putString("musicTrackId",id).putInt("musicTrackV19",PackAudioRules.legacyMusicIndex(id)).apply();loadMusic(track)}},{styleName()+" | music="+musicVolume+"% | SFX="+sfx+"% | voice="+voiceVolume+"%\n"+diagnosticHistory.joinToString("\n")},{studio=null;studioIsolated=false;pack.paused(paused||gamePaused||!focusGranted);if(!paused&&!gamePaused&&focusGranted&&sfx>0)pool.autoResume();syncMusic();onClose()},initialCategory)
        studio=instance;instance.show()
    }
    fun settings(ctx:Context){
        val body=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(24,12,24,12)}
        fun slider(label:String,key:String,initial:Int){val txt=TextView(ctx).apply{text="$label $initial%"};body.addView(txt);body.addView(SeekBar(ctx).apply{max=100;progress=initial;setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(view:SeekBar?,value:Int,fromUser:Boolean){txt.text="$label $value%";prefs.edit().putInt(key,value).apply();refresh()};override fun onStartTrackingTouch(view:SeekBar?){};override fun onStopTrackingTouch(view:SeekBar?){}})})}
        slider("Sound effects","sfxVolume",sfx);slider("Music","musicVolume",musicVolume);slider("Reference voice volume","voiceVolume",voiceVolume)
        body.addView(TextView(ctx).apply{text="Character voices are muted in gameplay. Original samples are available in Sound Studio.";textSize=14f})
        val styles=Spinner(ctx).apply{adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,styleNames);setSelection(preset)}
        styles.onItemSelectedListener=object:android.widget.AdapterView.OnItemSelectedListener{override fun onItemSelected(parent:android.widget.AdapterView<*>?,view:android.view.View?,position:Int,id:Long){if(position!=preset){preset=position;voicesEnabled=false;pack.revised(preset==5);pack.enabled(preset>=3);pack.environment(inMatch,sfx/100f);prefs.edit().putInt("sfxPresetV19",preset).apply()}};override fun onNothingSelected(parent:android.widget.AdapterView<*>?){}}
        body.addView(styles)
        body.addView(Button(ctx).apply{text="Sound Studio";setOnClickListener{previewDialog?.dismiss();openStudio(ctx)}})
        body.addView(Button(ctx).apply{text="Harbor Radio";setOnClickListener{previewDialog?.dismiss();musicScreen(ctx)}})
        body.addView(Button(ctx).apply{text="Audio history";setOnClickListener{audioHistory(ctx)}})
        previewDialog=AlertDialog.Builder(ctx).setTitle("Audio settings").setView(body).setPositiveButton("Done",null).create();previewDialog?.show()
    }
    fun credits(ctx:Context){
        AlertDialog.Builder(ctx).setTitle("Audio credits").setMessage("Battle at sea — Thimras (OpenGameArt.org), CC0.\nKenney Impact Sounds, RPG Audio, UI Audio and Music Jingles — CC0.\nPirate Ship Theme Loop — beardalaxy, CC0.\nFaster Does It and Carefree — Kevin MacLeod (incompetech.com), CC BY 4.0.\nNo Good Layabout and Hot Swing — Kevin MacLeod (incompetech.com), CC BY 3.0; normalized and transcoded. https://creativecommons.org/licenses/by/3.0/\nBOING! — Aeva, CC0. Silly Sound Effects — EZduzziteh, CC0.\nhttps://creativecommons.org/licenses/by/4.0/\nLittle Captains music and effects: original procedural composition for Wriggle Blast.\nOriginal v0.1: original synthesized prototype, supplied for Wriggle Blast; free to use/modify/ship per manifest. No third-party audio in that pack.\nAudio trimmed, normalized and transcoded for the game. Full sources: repository docs/audio-credits.md.").setPositiveButton("Done",null).show()
    }
    fun pause(){if(!released){studio?.stop();previewHandler.removeCallbacksAndMessages(null);paused=true;stopGate();stopItems();pack.paused(true);pool.autoPause();abandonFocus();syncMusic()}}
    fun resume(){if(!released){paused=false;requestFocus();pack.paused(gamePaused||!focusGranted||studio!=null);if(!musicReady&&!musicStatus.startsWith("Loading")&&musicDialog==null)loadMusic(track);refresh()}}
    fun release(){if(!released){previewHandler.removeCallbacksAndMessages(null);released=true;studio?.close();previewDialog?.dismiss();musicDialog?.dismiss();abandonFocus();pack.release();stopGate();stopItems();gatePool.release();itemPool.release();fallPool.release();customPool.release();pool.release();music?.release();music=null;cachedTrack?.delete();cachedTrack=null}}
}
