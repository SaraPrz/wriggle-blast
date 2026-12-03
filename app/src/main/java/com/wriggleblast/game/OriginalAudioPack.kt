package com.wriggleblast.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import kotlin.math.*
import kotlin.random.Random

/** Pack catalog generated from the exact supplied archive. No network or synthesis at runtime.
 * One-shots only in this pool. Music continues through DuelAudio's streaming MediaPlayer.
 * Voices are loaded for at most two active captains, plus a temporary preview selection. */
internal class OriginalAudioPack(private val context:Context) {
    private data class Entry(val names:List<String>,val gain:Float,val priority:Int,val duration:Float,val stereo:Boolean,val loop:Boolean)
    private val catalog=linkedMapOf<String,Entry>()
    private val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    private var pool:SoundPool?=null
    private val loaded=mutableMapOf<String,IntArray>()
    private val ready=mutableSetOf<Int>()
    private val failedSamples=mutableSetOf<Int>()
    private val lastVariant=mutableMapOf<String,Int>()
    private val lastTime=mutableMapOf<String,Long>()
    private val voiceAt=LongArray(2)
    private val voiceStream=IntArray(2)
    private val sinkSerial=IntArray(2)
    private val sinkMask=IntArray(2)
    private val sinkStreams=Array(2){mutableListOf<Int>()}
    private val previewStreams=mutableListOf<Int>()
    private val handler=Handler(Looper.getMainLooper())
    private var current=intArrayOf(-1,-1)
    private var preview=-1
    private var enabled=false
    private var frozen=false
    private var decodedBudget=0L
    private var inMatch=false
    private var environmentVolume=0f
    private var ambient:MediaPlayer?=null
    private var ambientReady=false
    private var cue:MediaPlayer?=null
    private var cueReady=false
    private var cueVolume=0f
    var onDuck:(()->Unit)?=null
    var onPlayed:((String,String)->Unit)?=null
    val ducking get()=cueReady&&cue!=null&&!frozen
    private val maxBytes=16L*1024*1024
    private val core=listOf("cannon_fire","cannon_reload","projectile_bounce","projectile_miss","direct_hit","bomb_launch","bomb_explosion","lightning_launch","lightning_chain","lightning_impact","block_hit","block_recolor","block_match_small","block_match_medium","block_match_large","block_chain","block_detach","block_water_impact","supply_release","supply_splash","item_pickup","item_select","item_armed","item_unavailable","heal_activate","pump_activate","tide_activate","shield_activate","shield_absorb","shield_break","shield_expire","falling_warning","anvil_fall","anvil_impact","safe_fall","safe_impact","tire_bounce","rubber_duck_squeak","heavy_object_splash","small_splash","medium_splash","large_splash","water_rising","water_lowering","gate_open","gate_close","gate_relocate","ceiling_warning","round_countdown","round_start","button_tap","button_back","menu_open","character_select","match_start","victory_jingle","defeat_jingle","draw_jingle","round_complete","sink_layer_creak","sink_layer_splash","sink_layer_bubbles","sink_layer_disappear")
    init {
        try{context.assets.open("original_audio/catalog.tsv").bufferedReader().useLines{lines->lines.forEach{line->
            val p=line.split('\t');if(p.size==7)catalog[p[0]]=Entry(p[6].split(','),p[1].toFloat(),PackAudioRules.priority(p[2].toInt()),p[3].toFloat(),p[4]=="stereo",p[5].startsWith("yes"))
        }}}catch(ex:Exception){android.util.Log.e("WriggleAudio","Original pack catalog unavailable",ex)}
    }
    fun revised(value:Boolean){
        val was=enabled;if(was)enabled(false)
        catalog.keys.filter{it.startsWith("revised_")}.toList().forEach{catalog.remove(it)}
        if(value)context.assets.open("revised_audio/catalog.tsv").bufferedReader().useLines{lines->lines.forEach{line->val p=line.split('\t');catalog["revised_"+p[0]]=Entry(p[6].split(','),p[1].toFloat(),3,1f,false,false)}}
        if(was)enabled(true)
    }
    private fun bytes(e:Entry)=ceil(e.duration*44100*2*(if(e.stereo)2 else 1)).toLong()*e.names.size
    private fun load(key:String){
        val p=pool?:return;val e=catalog[key]?:return
        if(key in loaded||e.loop||e.duration>4.8f||decodedBudget+bytes(e)>maxBytes)return
        val ids=e.names.map{n->val res=context.resources.getIdentifier(n,"raw",context.packageName);if(res==0)0 else try{p.load(context,res,1)}catch(ex:Exception){android.util.Log.e("WriggleAudio","Cannot load "+n,ex);0}}.toIntArray()
        decodedBudget+=bytes(e);loaded[key]=ids
    }
    private fun unload(key:String){
        val ids=loaded.remove(key)?:return
        ids.forEach{if(it!=0){ready.remove(it);pool?.unload(it)}}
        catalog[key]?.let{decodedBudget=(decodedBudget-bytes(it)).coerceAtLeast(0)}
        lastVariant.remove(key)
    }
    private fun voiceKeys(id:Int):List<String>{
        val name=PackAudioRules.species.getOrNull(id)?:return emptyList()
        return catalog.keys.filter{it.startsWith(name+"_")||it=="sink_vox_surprise_"+name||it=="sink_vox_struggle_"+name}
    }
    fun enabled(value:Boolean){
        if(enabled==value)return
        enabled=value
        if(!value){releasePool();return}
        val p=SoundPool.Builder().setMaxStreams(8).setAudioAttributes(attributes).build();pool=p
        p.setOnLoadCompleteListener{sp,id,status->if(pool===sp&&status==0&&loaded.values.any{it.contains(id)})ready.add(id)else if(status!=0){failedSamples.add(id);android.util.Log.w("WriggleAudio","Original pack sample load failed: "+id)}}
        catalog.keys.filter{it.startsWith("revised_gate_")}.forEach(::load);catalog.keys.filter{it.startsWith("revised_")}.forEach(::load);core.forEach(::load)
        current.filter{it>=0}.distinct().forEach{voiceKeys(it).forEach(::load)}
        syncEnvironment()
    }
    fun captains(a:Int,b:Int){
        if(current[0]==a&&current[1]==b)return
        val old=current.toSet();current=intArrayOf(a,b)
        if(!enabled)return
        for(id in old)if(id !in current&&id!=preview)voiceKeys(id).forEach(::unload)
        current.distinct().forEach{voiceKeys(it).forEach(::load)}
    }
    private fun selectPreview(id:Int){
        if(preview!=id){if(preview>=0&&preview !in current)voiceKeys(preview).forEach(::unload);preview=id}
        voiceKeys(id).forEach(::load)
    }
    private fun stream(key:String,volume:Float,pan:Float,throttle:Boolean=true,previewing:Boolean=false):Int{
        if(volume<=0||(frozen&&!previewing))return -2
        if(!enabled)return -3
        val p=pool?:return -3;val e=catalog[key]?:return -3
        load(key);val ids=loaded[key]?:return -4
        if(ids.all{it==0})return -3
        val choices=ids.filter{it in ready};if(choices.isEmpty())return if(ids.filter{it!=0}.all{it in failedSamples})0 else -4
        val now=SystemClock.elapsedRealtime();val category=if(key.startsWith("revised_block_"))"revised_blocks" else if(key.startsWith("revised_reward_"))"revised_rewards" else key;val gap=when{key.contains("splash")||key.contains("impact")->180L;key.startsWith("block_")||key.startsWith("revised_block_")->230L;key.endsWith("item_pickup")||key.startsWith("revised_reward_")->240L;else->65L}
        if(throttle&&now-(lastTime[category]?:-10000L)<gap)return -1
        val previous=lastVariant[key]?:0
        val previousIndex=choices.indexOf(previous)
        val id=choices[PackAudioRules.variant(choices.size,previousIndex,Random.nextInt())]
        lastVariant[key]=id
        val v=(volume*e.gain).coerceIn(0f,.9f)
        val side=pan.coerceIn(-1f,1f)
        val result=p.play(id,v*(1f-max(0f,side)*.45f),v*(1f-max(0f,-side)*.45f),e.priority,0,1f);if(result>0){lastTime[category]=now;if(!previewing)e.names.getOrNull(ids.indexOf(id))?.let{onPlayed?.invoke(key,it)}};return result
    }
    fun delivery(key:String,volume:Float,pan:Float,previewing:Boolean=false):AudioDelivery{
        val id=stream(key,volume,pan,!previewing,previewing);if(previewing&&id>0)previewStreams.add(id)
        val delivery=PackAudioRules.delivery(id);if(key.contains("gate_"))android.util.Log.i("WriggleAudio","Gate $key $delivery stream=$id gain=$volume")
        return delivery
    }
    fun play(key:String,volume:Float,pan:Float,previewing:Boolean=false)=!delivery(key,volume,pan,previewing).fallback
    fun voice(side:Int,id:Int,reaction:String,volume:Float,pan:Float){
        if(side !in 0..1||!enabled||frozen||volume<=0)return
        val name=PackAudioRules.species.getOrNull(id)?:return
        val now=SystemClock.elapsedRealtime();if(now-voiceAt[side]<1500L)return
        val result=stream(name+"_"+reaction,volume*.75f,pan)
        if(result>0){if(voiceStream[side]!=0)pool?.stop(voiceStream[side]);voiceStream[side]=result;voiceAt[side]=now}
    }
    private fun sinkKeys(id:Int):List<String>{
        val name=PackAudioRules.species.getOrNull(id)
        return listOf(name?.let{"sink_vox_surprise_"+it}?:"","sink_layer_creak",name?.let{"sink_vox_struggle_"+it}?:"","sink_layer_splash","sink_layer_bubbles","sink_layer_disappear")
    }
    fun sink(side:Int,id:Int,serial:Int,age:Float,sfx:Float,voice:Float,pan:Float){
        if(!enabled||frozen||side !in 0..1)return
        val keys=sinkKeys(id);if(keys.size!=6)return
        if(sinkSerial[side]!=serial){sinkStreams[side].forEach{pool?.stop(it)};sinkStreams[side].clear();sinkSerial[side]=serial;sinkMask[side]=0;pool?.stop(voiceStream[side])}
        val due=PackAudioRules.dueSinkLayers(age,sinkMask[side]);sinkMask[side]=sinkMask[side] or due
        for(i in keys.indices)if(due and (1 shl i)!=0&&age-PackAudioRules.sinkOffsets[i]<.45f){
            val result=stream(keys[i],if(i==0||i==2)voice else sfx,pan,false)
            if(result>0)sinkStreams[side].add(result)
        }
    }
    fun previewVoice(id:Int,volume:Float){if(!enabled)return;cancelPreview();selectPreview(id);handler.postDelayed({val key=PackAudioRules.species.getOrNull(id)?.plus("_happy")?:return@postDelayed;val stream=stream(key,volume,0f,false,true);if(stream>0)previewStreams.add(stream)},350L)}
    fun previewSink(id:Int,sfx:Float,voice:Float){
        if(!enabled)return;cancelPreview();selectPreview(id)
        for((i,key) in sinkKeys(id).withIndex())handler.postDelayed({val stream=stream(key,if(i==0||i==2)voice else sfx,0f,false,true);if(stream>0)previewStreams.add(stream)},350L+(PackAudioRules.sinkOffsets[i]*1000).toLong())
    }
    fun cancelPreview(){handler.removeCallbacksAndMessages(null);previewStreams.forEach{pool?.stop(it)};previewStreams.clear();if(preview>=0&&preview !in current)voiceKeys(preview).forEach(::unload);preview=-1}
    private fun player(key:String,loop:Boolean,onReady:(MediaPlayer)->Unit,onError:(MediaPlayer)->Unit):MediaPlayer?{
        val entry=catalog[key]?:return null;val name=entry.names.firstOrNull()?:return null
        val res=context.resources.getIdentifier(name,"raw",context.packageName);if(res==0)return null
        val mp=MediaPlayer()
        try{
            mp.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(if(loop)AudioAttributes.CONTENT_TYPE_SONIFICATION else AudioAttributes.CONTENT_TYPE_MUSIC).build())
            // CI enforces uncompressed raw resources for the exact pack.
            val fd=context.resources.openRawResourceFd(res)?:throw java.io.IOException("Missing raw descriptor")
            fd.use{mp.setDataSource(it.fileDescriptor,it.startOffset,it.length)};mp.isLooping=loop
            mp.setOnPreparedListener{onReady(it)};mp.setOnErrorListener{m,what,extra->android.util.Log.e("WriggleAudio","Original pack streaming $key: $what/$extra");onError(m);true}
            mp.prepareAsync();return mp
        }catch(ex:Exception){android.util.Log.e("WriggleAudio","Original pack streaming $key",ex);mp.release();return null}
    }
    fun environment(match:Boolean,volume:Float){inMatch=match;environmentVolume=volume.coerceIn(0f,1f);syncEnvironment()}
    private fun syncEnvironment(){
        if(!enabled||!inMatch||environmentVolume<=0f){ambient?.release();ambient=null;ambientReady=false;return}
        if(ambient==null){ambient=player("gentle_water_ambience",true,{mp->if(ambient===mp){ambientReady=true;syncEnvironment()}},{mp->if(ambient===mp){ambient=null;ambientReady=false;mp.release()}});return}
        val mp=ambient?:return;if(!ambientReady)return
        try{val gain=environmentVolume*.16f;mp.setVolume(gain,gain);if(frozen&&mp.isPlaying)mp.pause()else if(!frozen&&!mp.isPlaying)mp.start()}catch(ex:Exception){android.util.Log.e("WriggleAudio","Ambience playback",ex);mp.release();ambient=null;ambientReady=false}
    }
    fun playCue(key:String,volume:Float):Boolean{
        if(!enabled||frozen||volume<=0f||key !in catalog)return false
        stopCue();cueVolume=volume* (catalog[key]?.gain?:1f)
        cue=player(key,false,{mp->if(cue===mp){cueReady=true;mp.setOnCompletionListener{if(cue===it)stopCue()};syncCue();onDuck?.invoke()}},{mp->if(cue===mp)stopCue()})
        return cue!=null
    }
    private fun syncCue(){val mp=cue?:return;if(!cueReady)return;try{mp.setVolume(cueVolume,cueVolume);if(frozen&&mp.isPlaying)mp.pause()else if(!frozen&&!mp.isPlaying)mp.start()}catch(ex:Exception){android.util.Log.e("WriggleAudio","Cue playback",ex);stopCue()}}
    private fun stopCue(){val had=cue!=null;cue?.release();cue=null;cueReady=false;if(had)onDuck?.invoke()}
    fun paused(value:Boolean){if(frozen==value)return;frozen=value;if(value){cancelPreview();pool?.autoPause()}else pool?.autoResume();syncEnvironment();syncCue();onDuck?.invoke()}
    fun reset(){cancelPreview();stopCue();sinkStreams.forEach{list->list.forEach{pool?.stop(it)};list.clear()};voiceStream.forEach{pool?.stop(it)};voiceStream.fill(0);voiceAt.fill(0);sinkSerial.fill(0);sinkMask.fill(0);lastTime.clear()}
    private fun releasePool(){reset();ambient?.release();ambient=null;ambientReady=false;pool?.release();pool=null;loaded.clear();ready.clear();failedSamples.clear();lastVariant.clear();decodedBudget=0}
    fun release(){enabled=false;releasePool()}
}
