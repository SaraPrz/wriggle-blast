package com.wriggleblast.game

/** One pointer owns each independent role per captain. Android event IDs are stable,
 * unlike pointer indices. No release from a canceled or unrelated finger can fire. */
internal class TouchRoles {
    data class Claim(val side:Int,val role:String,var direction:Int=0)
    private val claims=linkedMapOf<Int,Claim>()
    fun claim(id:Int,side:Int,role:String,direction:Int=0):Boolean {
        if(id in claims||side !in 0..1||claims.values.any{it.side==side&&(it.role==role||(it.role.startsWith("item")&&role.startsWith("item")))})return false
        claims[id]=Claim(side,role,direction);return true
    }
    fun get(id:Int)=claims[id]
    fun owns(side:Int,role:String)=claims.values.any{it.side==side&&it.role==role}
    fun move(id:Int,direction:Int):Boolean {val p=claims[id]?:return false;if(p.role!="move")return false;p.direction=direction.coerceIn(-1,1);return true}
    fun direction(side:Int)=claims.values.firstOrNull{it.side==side&&it.role=="move"}?.direction?:0
    fun release(id:Int)=claims.remove(id)
    fun clearSide(side:Int){claims.entries.removeAll{it.value.side==side}}
    fun clear(){claims.clear()}
}

/** Keep all state on the UI thread. Cap catch-up after a stall without a runaway loop. */
internal class FixedClock(private val step:Float=1f/60f,private val maxSteps:Int=4){
    private var last=0L
    private var remainder=0.0
    val fraction:Float get()=(remainder/step).toFloat().coerceIn(0f,1f)
    fun reset(){last=0L;remainder=0.0}
    fun advance(now:Long,run:(Float)->Unit):Int{
        if(last==0L){last=now;return 0}
        val elapsed=(now-last).coerceAtLeast(0L)/1e9
        last=now;remainder=(remainder+elapsed).coerceAtMost(step.toDouble()*maxSteps)
        var count=0
        while(remainder+1e-9>=step&&count<maxSteps){run(step);remainder=(remainder-step).coerceAtLeast(0.0);count++}
        return count
    }
}

/** The v0.19 dock's 60-unit hit width, extended to six direct slots.
 * No part of the touch rectangle crosses into the movement/aim deck. */
internal object CompactDock {
    const val TOP=428f
    const val BOTTOM=474f
    const val SLOT=60f
    const val WIDTH=360f
    private val order=intArrayOf(0,1,2,3,4,5)
    fun start(split:Boolean,side:Int)=if(split)side*500f+130f else 320f
    fun beltStart(split:Boolean,side:Int,count:Int)=start(split,side)+(WIDTH-count*SLOT)*.5f
    fun heldItem(split:Boolean,side:Int,x:Float,y:Float,aiming:Boolean,held:List<Int>):Int{
        if(side !in 0..1||y<TOP||y>=BOTTOM||!x.isFinite()||!y.isFinite()||held.size>DISTINCT_ITEM_CAP)return -1
        val offset=x-beltStart(split,side,held.size);val kind=if(offset<0f||offset>=held.size*SLOT)-1 else held[(offset/SLOT).toInt()];return if(aiming&&Item.aimed(kind))-1 else kind
    }
    fun item(split:Boolean,side:Int,x:Float,y:Float,aiming:Boolean):Int{
        if(aiming||side !in 0..1||y<TOP||y>=BOTTOM||!x.isFinite()||!y.isFinite())return -1
        val relative=x-start(split,side)
        if(relative<0f||relative>=WIDTH)return -1
        return order[(relative/SLOT).toInt()]
    }
}
internal enum class AudioDelivery(val fallback:Boolean){PLAYED(false),THROTTLED(false),MUTED(false),MISSING(true),NOT_READY(true),FAILED(true)}
internal object PackAudioRules {
    private val legacyMusicIds=listOf("pirate","faster_does_it","carefree","little_captains","no_good_layabout","hot_swing","music_02_arcade_duel","music_04_floating_adventure","music_05_island_trouble")
    val musicIds=legacyMusicIds.filter{it!="carefree"}
    fun musicIndex(id:String?,legacy:Int)=musicIds.indexOf(id?:legacyMusicIds.getOrNull(legacy)).takeIf{it>=0}?:1
    fun musicResource(id:String):String=if(id in legacyMusicIds.take(6))"harbor_theme_"+legacyMusicIds.indexOf(id) else "original_pack_"+id
    fun legacyMusicIndex(id:String)=legacyMusicIds.indexOf(id).coerceAtLeast(0)
    fun delivery(result:Int)=when{result>0->AudioDelivery.PLAYED;result==-1->AudioDelivery.THROTTLED;result==-2->AudioDelivery.MUTED;result==-3->AudioDelivery.MISSING;result==-4->AudioDelivery.NOT_READY;else->AudioDelivery.FAILED}
    val curatedPackEvents=setOf("gate_open","gate_close","gate_relocate","lightning_launch","lightning_chain","shield_activate","shield_absorb","shield_break","shield_expire","small_splash","block_water_impact","supply_splash","large_splash","block_match_large","cannon_fire")

    val species=listOf("fox","ghost","cat","dino","penguin","witch")
    fun priority(manifestPriority:Int)=6-manifestPriority.coerceIn(1,5)
    fun variant(count:Int,previous:Int,draw:Int):Int{
        if(count<=1)return 0
        if(previous !in 0 until count)return Math.floorMod(draw,count)
        val n=Math.floorMod(draw,count-1);return if(n>=previous)n+1 else n
    }
    val sinkOffsets=floatArrayOf(0f,.25f,.32f,1f,1.10f,1.92f)
    fun dueSinkLayers(age:Float,mask:Int):Int{
        var due=0
        for(i in sinkOffsets.indices)if(age>=sinkOffsets[i]&&mask and (1 shl i)==0)due=due or (1 shl i)
        return due
    }
    fun matchEvent(count:Int)=when{count>=7->"block_match_large";count>=4->"block_match_medium";else->"block_match_small"}
}

internal object GateAudioRules {
    fun event(previous:Int,phase:Int):String?=if(previous<0||phase==previous) null else when(phase){1->"gate_close";2->"gate_relocate";3->"gate_open";else->null}
}
