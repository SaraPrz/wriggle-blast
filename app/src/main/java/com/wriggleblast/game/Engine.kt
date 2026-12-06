package com.wriggleblast.game

import kotlin.math.*
import kotlin.random.Random
import java.io.DataInputStream
import java.io.DataOutputStream

const val WIDTH = 1000f
const val HEIGHT = 560f
const val COLS = 11
const val ROWS = 8
const val TILE_RADIUS = 19f
const val PORT = 28571
const val COLORS = 5
const val GRAY = 5
const val FLIGHT_SCALE=1.3f
const val V027_FLIGHT_SCALE=1.404f // controlled historical comparison only
const val G = 557.7f // 330 * 1.3 squared; restore v0.26 arc timing
const val BOAT_SPEED=190f
const val RELOAD_SECONDS = .55f
const val ITEM_RELOAD_SECONDS = .85f
const val UTILITY_COOLDOWN=.35f
const val DISTINCT_ITEM_CAP = 5
const val ITEM_CAP = 10
const val ITEM_TYPES = 14 // Stable IDs; 11 retired
const val DYNAMITE_FUSE=2.15f
const val DYNAMITE_RADIUS=96f
const val METEOR_DAMAGE=14
const val METEOR_RADIUS=48f
const val SHIELD_SECONDS=11f
const val LIGHTNING_LIMIT=12
const val LIGHTNING_REACH=75f
object Captains {
    val names=listOf("Pip","Boo","Mochi","Dizzy","Puck","Luna","Inky","Puddle","Tenta","Pebble")
    val recommended=listOf(1,6,0,4)
    fun saved(id:Int,fallback:Int)=id.takeIf{valid(it)}?:fallback.takeIf{valid(it)}?:recommended.first()
    fun valid(id:Int)=id in names.indices
    fun name(id:Int)=names[id.coerceIn(0,names.lastIndex)]
}
/** Stable wire IDs are the enum order. Metadata is the single UI/engine vocabulary. */
enum class Item(val title:String,val color:Int,val explanation:String,val target:String,val duration:Float,val audioKey:String,val value:Float=0f){
    BOMB("BOMB",0xffedb45f.toInt(),"Blast nearby blocks of any color","Aimed",0f,"bomb_launch",78f),
    TIDE("TIDE",0xff53c8f3.toInt(),"Raise the rival's water","Opponent",0f,"tide_activate",35f),
    HEAL("HEAL",0xff85e89a.toInt(),"Restore up to 30 HP","Self",0f,"heal_activate",30f),
    PUMP("PUMP",0xffaeb9f7.toInt(),"Lower your water by up to 22","Self",0f,"pump_activate",22f),
    SHIELD("SHIELD",0xffffb3d4.toInt(),"Block two hits for 11 seconds","Self",11f,"shield_activate",2f),
    LASER("LASER",0xffa5f2ff.toInt(),"Cut up to six blocks in a line","Aimed",0f,"laser_fire",6f),
    SHOTGUN("SHOTGUN",0xffdba474.toInt(),"Blast up to three nearby blocks","Aimed",0f,"shotgun_fire",3f),
    PIRANHA("PIRANHA",0xfff39384.toInt(),"Send a swimming fish at the rival","Opponent",5f,"piranha_activate",16f),
    MINE("MINE",0xffd5a5ec.toInt(),"Solid mine: touch starts a delayed blast","Opponent",15f,"mine_activate",26f),
    REVERSE("REVERSE",0xfff7dc81.toInt(),"Reverse rival movement and aim for 2.5s","Opponent",2.5f,"reverse_activate",8f),
    FREEZE("FREEZE",0xffabdff8.toInt(),"Freeze the rival boat and cannon for 3s","Opponent",3f,"freeze_activate",8f),
    RETIRED_SNATCH("RETIRED",0xff888888.toInt(),"Retired slot","Retired",0f,"snatch_activate"),
    DYNAMITE("DYNAMITE",0xffff6655.toInt(),"Lob a timed bundle; clears a wider area","Aimed",0f,"dynamite_launch",DYNAMITE_RADIUS),
    METEOR("METEOR SHOWER",0xffffa45c.toInt(),"Mark the rival’s lane. Move between strikes or shelter under blocks.","Opponent",0f,"meteor_warning",METEOR_DAMAGE.toFloat());
    val id get()=ordinal
    val isAimed get()=target=="Aimed"
    val activationVisual get()=id
    val expirationVisual get()=if(duration>0f)id else -1
    companion object{val activeIds get()=values().filter{it!=RETIRED_SNATCH}.map{it.id};fun valid(k:Int)=k in 0 until ITEM_TYPES&&k!=11;fun capacity(k:Int)=if(valid(k))2 else 0;fun aimed(k:Int)=valid(k)&&values()[k].isAimed}
}
const val MINE_FLOAT_SECONDS=15f
const val MINE_FUSE_SECONDS=1.75f
const val MINE_RADIUS=85f
const val MINE_CONTACT=73f // 49-unit visible hull half-width + 24-unit mine silhouette
enum class MinePhase { IDLE, DEPLOYMENT, FALLING, FLOATING, TRIGGERED, EXPLOSION, RESOLVED }
const val CRATE_FLOAT=7f
const val OWN_MISS_RISE=4f
const val BLOCK_RISE=.4f
const val BLOCK_GROUP_CAP=8f
const val HEAVY_RISE=2f
const val TIDE_RISE=35f
const val PUMP_DROP=22f
const val BOMB_RADIUS=78f
internal fun canRepair(state:State,side:Int):Boolean {val b=state.boats[side];return b.active&&b.hp<100}
internal fun canPump(state:State,side:Int):Boolean{val b=state.boats[side];return b.active&&b.water+b.waterSurge<454.9f}
internal fun canTide(state:State,side:Int):Boolean {val b=state.boats[1-side];return b.active&&b.water+b.waterSurge>112.1f}
internal enum class ItemRejection(val message:String){NONE(""),INVALID("Unavailable"),EMPTY("No charges"),WAIT("Wait for the round"),RELOAD("Reloading"),UTILITY("Item cooling down"),AIM_CHANGED("Aim changed · drag again"),FLIGHT("Projectile still in flight"),HEALTH("Health already full"),WATER("Water already low"),RIVAL_WATER("Rival water at limit"),RIVAL("Opponent unavailable"),ACTIVE("Effect already active"),IMMUNE("Opponent temporarily immune"),LAB("Select Freeze in Item Lab"),FROZEN("Frozen · wait for thaw"),CONTROLS_CHANGED("Controls changed · touch again"),NO_THEFT("No eligible rival item"),THEFT_IMMUNE("Rival theft protection")}
internal fun itemRejection(state:State,side:Int,kind:Int):ItemRejection{
    if(!Item.valid(kind))return ItemRejection.INVALID
    val b=state.boats[side];val rival=state.boats[1-side]
    if(b.tricks.freezeTime>0f)return ItemRejection.FROZEN
    if(!canAct(state,side))return ItemRejection.WAIT
    if(b.items(kind)<=0)return ItemRejection.EMPTY
    if(Item.aimed(kind)&&b.reload>0f)return ItemRejection.RELOAD
    if(!Item.aimed(kind)&&b.tricks.utilityCooldown>0f)return ItemRejection.UTILITY
    if(Item.aimed(kind)&&!canFire(state,side))return ItemRejection.FLIGHT
    return when(kind){
        1->if(!rival.active)ItemRejection.RIVAL else if(!canTide(state,side))ItemRejection.RIVAL_WATER else ItemRejection.NONE
        2->if(!canRepair(state,side))ItemRejection.HEALTH else ItemRejection.NONE
        3->if(!canPump(state,side))ItemRejection.WATER else ItemRejection.NONE
        4->if(b.shieldTime>0f)ItemRejection.ACTIVE else ItemRejection.NONE
        7,8,9->if(!rival.active)ItemRejection.RIVAL else if(kind==9&&(rival.tricks.reverseImmune>0f||rival.tricks.freezeImmune>0f||rival.tricks.freezeTime>0f))ItemRejection.IMMUNE else if(when(kind){7->rival.tricks.fishTime>0f;8->rival.tricks.minePhase !in listOf(MinePhase.IDLE,MinePhase.RESOLVED);else->rival.tricks.reverseTime>0f})ItemRejection.ACTIVE else ItemRejection.NONE
        10->if(!rival.active)ItemRejection.RIVAL else if(rival.tricks.freezeTime>0f)ItemRejection.ACTIVE else if(rival.tricks.freezeImmune>0f||rival.tricks.reverseImmune>0f||rival.tricks.reverseTime>0f||rival.invuln>0f)ItemRejection.IMMUNE else ItemRejection.NONE
        13->if(!rival.active)ItemRejection.RIVAL else if(state.meteors.any{it.side==1-side})ItemRejection.ACTIVE else ItemRejection.NONE
        else->ItemRejection.NONE
    }
}
internal fun canUseItem(state:State,side:Int,kind:Int)=itemRejection(state,side,kind)==ItemRejection.NONE

data class Input(val move: Int = 0, val aim: Float = 90f, val charging: Boolean = false, val fire: Int = 0, val power: Float = .5f, val special: Int = 0, val weapon: Int = 0, val releaseAim:Float = -1f, val bombSelected:Boolean=false, val armedBomb:Boolean=false,val lightningSelected:Boolean=false,val armedLightning:Boolean=false,val characterId:Int=-1,val shotgunSelected:Boolean=false,val armedShotgun:Boolean=false,val aimEpoch:Int=0,val controlEpoch:Int=0,val dynamiteSelected:Boolean=false,val armedDynamite:Boolean=false)
data class Boat(var x: Float, var water: Float = 440f, var hp: Int = 100, var ammo: Int = 0, var next: Int = 1, var aim: Float = 90f, var bombs:Int = 0, var charge: Float = 0f, var lives: Int = 2, var invuln: Float = 0f, var tides:Int = 0, var heals:Int = 0, var reload:Float = 0f, var lastPickup:Int = -1, var pickupSerial:Int = 0, var waterSurge:Float=0f, var lastUse:Int=-1, var useSerial:Int=0, var bombSelected:Boolean=false, var seenFire:Int=0, var seenSpecial:Int=0, var impactSerial:Int=0, var impactKind:Int=-1, var matchCount:Int=0, var detachedCount:Int=0, var velocityX:Float=0f, var launchSerial:Int=0,var phase:LifePhase=LifePhase.ALIVE,var lifeTime:Float=0f,var deathCause:Int=0,var deathSerial:Int=0,var respawnSerial:Int=0,var pumps:Int=0,var shields:Int=0,var shieldTime:Float=0f,var lightning:Int=0,var lightningSelected:Boolean=false,var characterId:Int=0,var waterCause:Int=0,var waterNoticeAt:Float=-100f,var waterNoticeRise:Float=0f,var waterNoticeCount:Int=0,var environmentRise:Float=0f,var appliedSurgeRise:Float=0f,var shieldHits:Int=0,var fullKind:Int=-1,var fullAt:Float=-100f,var fullRejections:Int=0,val arcade:ArcadeScore=ArcadeScore(),val tricks:Tricks=Tricks()) {
    val active get()=phase==LifePhase.ALIVE&&lives>0
    val charges get()=(0 until ITEM_TYPES).sumOf{items(it)}
    fun heldKinds()=(0 until ITEM_TYPES).filter{items(it)>0}
    fun items(kind:Int)=when(kind){0->bombs;1->tides;2->heals;3->pumps;4->shields;5->lightning;6->tricks.shotgun;7->tricks.fish;8->tricks.mine;9->tricks.reverse;10->tricks.freeze;12->tricks.dynamite;13->tricks.meteor;else->0}
    fun room(kind:Int)=Item.valid(kind)&&items(kind)<Item.capacity(kind)&&(items(kind)>0||heldKinds().size<DISTINCT_ITEM_CAP)
    fun mysteryRoom()=(0 until ITEM_TYPES).any{room(it)}
    private fun change(kind:Int,n:Int){when(kind){0->bombs+=n;1->tides+=n;2->heals+=n;3->pumps+=n;4->shields+=n;5->lightning+=n;6->tricks.shotgun+=n;7->tricks.fish+=n;8->tricks.mine+=n;9->tricks.reverse+=n;10->tricks.freeze+=n;12->tricks.dynamite+=n;13->tricks.meteor+=n}}
    fun collect(kind:Int):Boolean {if(!receive(kind))return false;lastPickup=kind;pickupSerial++;return true}
    internal fun receive(kind:Int):Boolean{if(!room(kind))return false;change(kind,1);return true}
    fun spend(kind:Int):Boolean {if(items(kind)<=0)return false;change(kind,-1);return true}
    fun clearItems(){for(k in 0 until ITEM_TYPES)while(spend(k)){}}
}
 /** Inventory extensions and active effects, owned by the authoritative boat. */
data class Tricks(var shotgun:Int=0,var fish:Int=0,var mine:Int=0,var reverse:Int=0,var freeze:Int=0,var snatch:Int=0,
    var armedShotgun:Boolean=false,var fishTime:Float=0f,var fishX:Float=0f,var fishDir:Int=1,var mineTime:Float=0f,var mineX:Float=0f,
    var reverseTime:Float=0f,var reverseImmune:Float=0f,var freezeTime:Float=0f,var freezeDebt:Float=0f,var snatchImmune:Float=0f,var rejectionSerial:Int=0,var rejectionCode:Int=0,var lastAmount:Float=0f,var utilityCooldown:Float=0f,var aimEpoch:Int=0,
    var freezeImmune:Float=0f,var controlEpoch:Int=0,var minePhase:MinePhase=MinePhase.IDLE,var mineY:Float=45f,var mineVelocity:Float=0f,var mineAge:Float=0f,var dynamite:Int=0,var meteor:Int=0,var armedDynamite:Boolean=false) {
    fun effectiveAim(raw:Float):Float{val angle=if(raw.isFinite())raw.coerceIn(12f,168f)else 90f;return if(reverseTime>0f)180f-angle else angle}
    fun clearEffects(){if(reverseTime>0f||freezeTime>0f)aimEpoch++;if(freezeTime>0f)controlEpoch++;utilityCooldown=0f;armedShotgun=false;armedDynamite=false;fishTime=0f;mineTime=0f;minePhase=MinePhase.IDLE;mineY=45f;mineVelocity=0f;mineAge=0f;reverseTime=0f;reverseImmune=0f;freezeTime=0f;freezeImmune=0f;freezeDebt=0f;snatchImmune=0f}
    fun movement(input:Int)=if(freezeTime>0f)0 else input.coerceIn(-1,1)*(if(reverseTime>0f)-1 else 1)
    fun speed()=BOAT_SPEED
}
/** Only the host draws a mystery item, after contact and capacity checks. Neither
 * board marks, snapshots nor bot decisions contain the eventual item. */
internal class MysteryPool(seed:Int){
    private val random=Random(seed)
    private val weights=intArrayOf(18,9,7,6,7,13,13,10,9,8,7,0,13,10)
    private val drought=IntArray(ITEM_TYPES)
    fun draw(boat:Boat,practice:Boolean=false):Int{
        val available=(0 until ITEM_TYPES).filter{boat.room(it)&&(it!=10||!practice)}
        if(available.isEmpty())return -1
        val candidates=available.map{weights[it]+min(30,drought[it]*2)}
        var roll=random.nextInt(candidates.sum())
        val index=candidates.indexOfFirst{roll-=it;roll<0}
        val kind=available[index]
        for(k in drought.indices)drought[k]=if(k==kind)0 else (drought[k]+1).coerceAtMost(15)
        return kind
    }
}

data class ArcadeScore(var round:Int=0,var total:Int=0,var successful:Int=0,var destroyed:Int=0,var detached:Int=0,var largest:Int=0,var combo:Int=0,var bestCombo:Int=0,var rewards:Int=0,var rewardSerial:Int=0,var lastReward:Int=0,var rewardAt:Float=-100f,var stars:Int=0,var earned:Int=0,var bonusKind:Int=-1,var bonusAt:Float=-100f){
    val multiplier get()=combo.coerceIn(1,3)
    fun impact(matched:Int,loose:Int){if(matched<=0){combo=0;return};successful++;destroyed+=matched;detached+=loose;largest=max(largest,matched);combo++;bestCombo=max(bestCombo,combo);add((matched*10+loose*5)*multiplier)}
    fun add(points:Int){round+=points;total+=points}
    fun collect(kind:Int,time:Float){stars=(stars+1).coerceAtMost(5);rewards++;rewardSerial++;lastReward=1;rewardAt=time}
    fun redeem(boat:Boat,time:Float):Int {
        if(stars<5||!boat.active)return -1
        val order=if(boat.hp<=70)listOf(2,0,5,4,3,1)else if(boat.water<380f)listOf(3,0,5,4,1,2)else listOf(0,5,4,1,2,3)
        val kind=order.firstOrNull{boat.room(it)}?:return -1
        check(boat.collect(kind));stars-=5;earned++;bonusKind=kind;bonusAt=time;return kind
    }
    fun nextRound()=copy(round=0,combo=0,rewardAt=-100f,bonusAt=-100f)
}
data class Reward(val id:Int,val owner:Int,val kind:Int,var x:Float,var y:Float,var vx:Float=0f,var vy:Float=0f,var age:Float=0f,var floating:Float=-1f)
/** Pure shared directional selection for actual impact and predictive HUD. */
internal object LightningPath {
    fun plan(cells:List<Cell>,hit:Cell,vx:Float,vy:Float):LinkedHashMap<Cell,Cell?>{
        val found=linkedMapOf<Cell,Cell?>();found[hit]=null
        val length=hypot(vx,vy);val dx=if(length>.01f)vx/length else 0f;val dy=if(length>.01f)vy/length else -1f
        var from=hit
        while(found.size<LIGHTNING_LIMIT){
            val next=cells.filter{c->val x=c.x-from.x;val y=c.y-from.y
                c.side==hit.side&&c !in found&&x*x+y*y<=LIGHTNING_REACH*LIGHTNING_REACH&&x*dx+y*dy>=-10f&&abs((c.x-hit.x)*dy-(c.y-hit.y)*dx)<=42f
            }.minWithOrNull(compareBy<Cell>{abs((it.x-hit.x)*dy-(it.y-hit.y)*dx)*2f+hypot(it.x-from.x,it.y-from.y)}.thenBy{it.row}.thenBy{it.col})?:break
            found[next]=from;from=next
        }
        return found
    }
}
data class LightningArc(val id:Int,val x:Float,val y:Float,val toX:Float,val toY:Float,var age:Float,val beam:Int=0)
data class Cell(val side: Int, val row: Int, val col: Int, var color: Int, var descent:Float=0f,val supply:Int=-1) {
    val x: Float get() = side * 500 + 50 + col * 37 + Math.floorMod(row,2) * 18.5f
    val y: Float get() = 65 + row * 32f+descent
}
data class Shot(val owner: Int, var x: Float, var y: Float, var vx: Float, var vy: Float, val color: Int, val bomb: Boolean = false, var age: Float = 0f,var dividerHits:Int=0,val launchX:Float=x,val id:Int=0,val launchTime:Float=0f,val lightning:Boolean=false,val dynamite:Boolean=false,var resting:Boolean=false,var restEntrySide:Int=owner)
data class Meteor(val id:Int,val side:Int,val x:Float,val group:Int,var wait:Float,var y:Float=-24f)
data class Debris(val side: Int, var x: Float, var y: Float, var vy: Float, val color: Int, val crate: Boolean = false, var waterAge:Float = -1f, val item:Int = 0, var vx:Float=0f, var angle:Float=0f, var spin:Float=0f,var id:Int=0,val groupId:Int=0,val responsible:Int=-1,var contactResolved:Boolean=false)
data class Burst(val x: Float, val y: Float, val color: Int, var ttl: Float = .38f, val kind:Int=0,val id:Int=0)
data class WaterNotice(val side:Int,val cause:Int,val responsible:Int,val rise:Float,val at:Float,val count:Int=1,val groupId:Int=0)
/** Host-authored item lifecycle messages retained briefly for LAN delivery. */
internal enum class ItemStage { ACTIVATED, ARMED, HIT, SHIELDED, PROTECTED, EXPIRED, WATER_ENTRY, TRIGGERED, EXPLODED, MISSED, TRANSFERRED }
data class ItemEvent(val id:Int,val actor:Int,val target:Int,val kind:Int,val stage:Int,val amount:Float,val at:Float)
internal fun sweptContact(before:Float,after:Float,radius:Float)=min(before,after)<=radius&&max(before,after)>=-radius

data class State(val boats: MutableList<Boat>, val cells: MutableList<Cell>, val shots: MutableList<Shot> = mutableListOf(), val debris: MutableList<Debris> = mutableListOf(), val bursts: MutableList<Burst> = mutableListOf(), var time: Float = 0f, var winner: Int = -1, var round: Int = 1, var p1Wins: Int = 0, var p2Wins: Int = 0, var countdown: Float = 0f, var roundWinner: Int = -1, val practice:Boolean=false,val pacing:MatchPacing=MatchPacing.DUEL,val hazards:MutableList<Hazard> = mutableListOf(),val pendingPunishments:MutableList<Hazard> = mutableListOf(),val waterNotices:MutableList<WaterNotice> = mutableListOf(),val rewards:MutableList<Reward> = mutableListOf(),val lightningArcs:MutableList<LightningArc> = mutableListOf(),var labCeiling:Boolean=false,val itemEvents:MutableList<ItemEvent> = mutableListOf(),val flightScale:Float=FLIGHT_SCALE,val fallEvents:MutableList<FallAudioEvent> = mutableListOf(),val meteors:MutableList<Meteor> = mutableListOf()) {
    val ceiling get()=ceilingFor(0)
    fun ceilingFor(side:Int,at:Float=time):Float=if(practice&&labCeiling)at.coerceAtLeast(0f)*3.2f else Ceiling.distance(at.coerceAtLeast(0f),practice,pacing)
    val gateOpen get() = FlightPhysics.gateOpen(time,boats[0].water,boats[1].water)
    val finalizing get()=!practice&&boats.any{it.lives<=0}
}
internal fun canAct(state:State,side:Int)=state.boats[side].active&&state.boats[side].tricks.freezeTime<=0f&&!state.finalizing&&state.winner==-1&&state.roundWinner==-1&&state.countdown<=0f
fun canFire(state:State,side:Int):Boolean = canAct(state,side)&&state.boats[side].reload<=0f&&state.shots.none{it.owner==side}&&state.pendingPunishments.count{it.side==side}<4

enum class FallCause { PRACTICE_SUPPLY, PRACTICE_VISITOR, ESCAPED_SHOT, CEILING, MATCH_SUPPLY, DETACHED_CLUSTER }
data class FallTrace(val id:Int,val cause:FallCause,val side:Int,val responsible:Int?,val source:String,val x:Float,val created:Float,var activated:Float?=null,var impact:Float?=null,var damage:Int=0,var waterRise:Float=0f)
enum class WaterCause { ENVIRONMENT, OWN_SHOT, TIDE, BLOCK, HEAVY_OBJECT, PUMP, RESET }
data class WaterTrace(val id:Int,val cause:WaterCause,val side:Int,val responsible:Int?,val sourceId:Int?,val time:Float,val requestedRise:Float,val acceptedRise:Float,val targetBefore:Float,val targetAfter:Float,val entityId:Int?=null,val groupId:Int=0)
class Engine(seed: Int = Random.nextInt(), private val bestOf:Int=1, private val practice:Boolean=false,pacing:MatchPacing=MatchPacing.DUEL,characters:List<Int> = listOf(0,1),private val practiceBoard:Int?=null,avoidBoard:Int=-1,flightScale:Float=FLIGHT_SCALE) {
    private val rng = Random(seed)
    private val mineRng=Random(seed xor 0x4d494e45)
    private val mysteryPools=Array(2){MysteryPool(seed xor 0x4d595354)}
    private val lastMysteryRelease=FloatArray(2){-100f}
    private val groupWater=mutableMapOf<Int,Float>()
    internal var labKind=-1
    private var labDirection=1
    private val boardBag=BoardBag(seed xor 0x424F4152,avoidBoard)
    internal var layoutIndex=practiceBoard?.let{Math.floorMod(it,BoardLayouts.patterns.size)}?:boardBag.next()
    private var boardVariation=practiceBoard?.let{it/BoardLayouts.patterns.size}?:boardBag.variation()
    private val lastBonusAt=FloatArray(2){-100f}
    private val lastStarAt=FloatArray(2){-100f}
    private val lastFullAt=Array(2){FloatArray(ITEM_TYPES+1){-100f}}
    private var nextSupplyAt=18f
    private val supplyRotation=IntArray(2)
    internal val releases=Array(2){IntArray(ITEM_TYPES)}
    internal val expirations=Array(2){IntArray(ITEM_TYPES)}
    internal val firstRelease=Array(2){FloatArray(ITEM_TYPES){-1f}}
    internal val lastRelease=Array(2){FloatArray(ITEM_TYPES){-1f}}
    internal val longestReleaseGap=Array(2){FloatArray(ITEM_TYPES)}
    internal val marked=Array(2){IntArray(ITEM_TYPES)}
    internal val deaths=IntArray(5)
    internal val roundDurations=mutableListOf<Float>()
    internal val totalLaunches=IntArray(2)
    private fun startingAmmo(){val available=state.cells.filter{it.side==0}.map{it.color}.distinct();val a=available[rng.nextInt(available.size)];val n=available[rng.nextInt(available.size)];for(b in state.boats){b.ammo=a;b.next=n}}
    private var nextEventId=1
    internal val fallHistory=ArrayDeque<FallTrace>()
    internal val waterHistory=ArrayDeque<WaterTrace>()
    private fun traceFall(event:FallTrace){fallHistory.addLast(event);if(fallHistory.size>128)fallHistory.removeFirst()}
    private fun trace(id:Int)=fallHistory.lastOrNull{it.id==id}
    private fun practiceCrate(x:Float,y:Float,item:Int):Debris {
        val id=nextEventId++;traceFall(FallTrace(id,FallCause.PRACTICE_SUPPLY,0,null,"practice",x,state.time,state.time))
        return Debris(0,x,y,0f,0,true,item=item,id=id)
    }
    private val lastPunished=IntArray(2)
    internal val waterTotals=Array(2){FloatArray(6)}
    internal val pickups=Array(2){IntArray(ITEM_TYPES)}
    internal val itemUses=Array(2){IntArray(ITEM_TYPES)}
    internal val botStats get()=bot.stats
    private var nextArenaEvent=38f
    internal var arenaEventsEnabled=true
    private var eventSide=0
    private var hazardSequence=0
    private val lastHazard=FloatArray(2){-100f}
    val state = State(mutableListOf(Boat(250f,characterId=characters.getOrElse(0){0}.takeIf(Captains::valid)?:0), Boat(750f,characterId=characters.getOrElse(1){1}.takeIf(Captains::valid)?:1)), mutableListOf(),practice=practice,pacing=pacing,flightScale=flightScale)
    internal val lastImpact=arrayOfNulls<Forecast>(2)
    internal val lastPrediction=arrayOfNulls<Forecast>(2)
    internal val gateTrace = GateTrace()
    private fun gateObserver(shotId: Int): ((GateContact) -> Unit)? =
        if (!gateTrace.enabled) null else { event ->
            val decision = if (event.blocked) "BLOCK" else if (event.y + MovingGate.RADIUS < MovingGate.TOP) "ABOVE" else "APERTURE"
            gateTrace.record("shot=$shotId $decision owner=${event.owner} entry=${event.incomingSide} t=${event.time} x=${event.x} y=${event.y} aperture=${event.top}..${event.bottom} water=${event.water0}/${event.water1}")
        }
    internal var flightObserver:((Shot)->Unit)?=null
    private val lastFire = IntArray(2)
    private val lastSpecial = IntArray(2)
    private val velocity = FloatArray(2)
    private val previousX=FloatArray(2)
    private val previousWater=FloatArray(2)
    private val ceilingAnchors=IntArray(2)
    private val bot = TacticalBot(Random(seed xor 0x4C414E))
    private var nextRoundIn=0f
    private val targetWins=(bestOf.coerceIn(1,5)+1)/2
    init { for (s in 0..1) populate(s);startingAmmo(); if(bestOf>1&&!practice)state.countdown=3f; if(practice){val b=state.boats[0];b.bombs=1;b.tides=1;b.heals=1;b.pumps=1;b.shields=1;b.hp=65;state.debris+=practiceCrate(345f,260f,0);state.debris+=practiceCrate(120f,290f,2); if(practiceBoard==null)setupPractice();state.debris+=practiceCrate(250f,250f,5);nextArenaEvent=4f} }
    private fun setupPractice(){
        // A visible bridge of matching gems supporting a different-colored cluster.
        state.cells.removeAll{it.side==0}
        for(col in 3..7)state.cells+=Cell(0,0,col,0,supply=if(col==3)0 else -1)
        for(col in 3..7)state.cells+=Cell(0,1,col,0)
        for(col in 4..6)for(row in 2..3)state.cells+=Cell(0,row,col,3,supply=if(col==4&&row==3)0 else -1)
        state.cells+=Cell(0,0,9,2);state.cells+=Cell(0,1,9,1,supply=0)
        state.boats[0].ammo=0;state.boats[0].next=3
    }
    private fun populate(side: Int) {
        val cells=BoardLayouts.cells(layoutIndex,side,ceilingAnchors[side],state.ceilingFor(side),state.round,boardVariation);state.cells.addAll(cells);for(c in cells)if(Item.valid(c.supply))marked[side][c.supply]++
    }
    internal fun equipPractice(kind:Int):Boolean=Item.valid(kind)&&resetLab(kind)
    internal fun startGateLab():Boolean=resetLab(-1)
    /** Reproduce the original illegal muzzle crossing in the live Practice engine. */
    internal fun startGateLaunchLab():Boolean{
        if(!resetLab(122))return false
        state.time=10.6f
        state.cells.clear()
        for(s in 0..1){val b=state.boats[s];b.x=if(s==0)470f else 530f;b.aim=if(s==0)12f else 168f;b.clearItems();for(k in listOf(0,5,6,12))check(b.collect(k))}
        return true
    }
    internal fun startGateClosureLab():Boolean{
        if(!resetLab(123))return false
        state.time=10.19f
        state.cells.clear()
        for(side in 0..1){
            val b=state.boats[side]
            b.x=if(side==0)430f else 570f
            b.water=343f
            b.aim=if(side==0)46f else 134f
        }
        gateTrace.enabled=true
        return true
    }
    internal fun startHazardLab(kind:HazardKind):Boolean{if(!resetLab(100+kind.ordinal))return false;val b=state.boats[0];val h=Hazard(nextEventId++,0,kind,b.x,warning=HazardMotion.warning(kind,state.pacing),spin=kind.spin);state.hazards+=h;traceFall(FallTrace(h.id,FallCause.PRACTICE_VISITOR,0,null,"lab",h.x,state.time,state.time));return true}
    internal fun startReboundLab():Boolean{if(!resetLab(120))return false;val b=state.boats[0];state.debris+=Debris(0,b.x,b.water-150f,100f,0,id=nextEventId++);return true}
    internal fun startCrateLab():Boolean{if(!resetLab(121))return false;val b=state.boats[0];state.debris+=practiceCrate(b.x,b.water-110f,0);return true}
    private fun resetLab(kind:Int):Boolean{
        if(!practice||!state.boats[0].active)return false
        val b=state.boats[0];labKind=kind;labDirection=1;state.labCeiling=kind==10;state.time=0f;lastImpact.fill(null);lastPrediction.fill(null);state.shots.clear();state.debris.clear();state.hazards.clear();state.pendingPunishments.clear();state.meteors.clear();state.bursts.clear();state.lightningArcs.clear();state.waterNotices.clear();state.itemEvents.clear();state.fallEvents.clear();fallHistory.clear();waterHistory.clear();groupWater.clear();ceilingAnchors.fill(0);state.cells.clear();for(s in 0..1)populate(s);for(s in 0..1){val q=state.boats[s];q.x=s*500f+250f;q.hp=100;q.water=440f;q.waterSurge=0f;q.invuln=0f;q.reload=0f;q.tricks.clearEffects();q.tricks.freezeDebt=0f;q.velocityX=0f;velocity[s]=0f};b.clearItems();if(Item.valid(kind))b.collect(kind);for(q in state.boats){q.shieldTime=0f;q.shieldHits=0};arenaEventsEnabled=false
        if(kind==0||kind==5||kind==6||kind==12){state.cells.removeAll{it.side==0};for(row in 0..3)for(col in 3..7)state.cells+=Cell(0,row,col,if(kind==0)row%COLORS else (row+col)%COLORS)}
        // Shield test objects are launched only after accepted activation.
        if(kind==2)b.hp=60
        if(kind==3){b.water=390f;b.waterSurge=0f}
        if(kind==1){state.boats[1].water=440f;state.boats[1].waterSurge=0f}
        return true
    }
    private fun replenishSupplies(){
        if(practice||state.time<nextSupplyAt)return
        nextSupplyAt+=12f
        for(side in 0..1){
            val visible=state.cells.count{it.side==side&&it.y in 44f..Ceiling.BOTTOM&&Item.valid(it.supply)}
            val crates=state.debris.count{it.side==side&&it.crate&&it.waterAge<CRATE_FLOAT}
            if(visible+crates>=6)continue
            val k=Supplies.kind(supplyRotation[side]++)
            if(Supplies.mark(state.cells,side,k))marked[side][k]++
        }
    }
    // Consume pending edge-triggered actions without advancing a paused simulation.
    private fun acknowledge(s:Int,i:Input){lastFire[s]=i.fire;lastSpecial[s]=i.special;state.boats[s].seenFire=i.fire;state.boats[s].seenSpecial=i.special}
    internal fun selectCaptain(side:Int,id:Int){if(side in 0..1&&Captains.valid(id))state.boats[side].characterId=id}
    internal fun discardInputs(inputs:List<Input>){
        for(s in 0..1){acknowledge(s,inputs[s]);velocity[s]=0f;state.boats[s].velocityX=0f;state.boats[s].charge=0f}
    }
    fun step(dt: Float, inputs: List<Input>) {
        if (state.winner != -1) return
        val t = dt.coerceIn(0f,.05f)
        if(nextRoundIn>0f){
            for(s in 0..1)acknowledge(s,inputs[s])
            nextRoundIn=(nextRoundIn-t).coerceAtLeast(0f)
            if(nextRoundIn==0f)resetRound()
            return
        }
        if(state.countdown>0f){
            state.countdown=(state.countdown-t).coerceAtLeast(0f)
            for(s in 0..1)acknowledge(s,inputs[s])
            return
        }
        // Once the fatal tick has resolved, freeze combat but keep the life-cycle clock running.
        if(state.finalizing){
            discardInputs(inputs);advanceLife(t,true);ageBursts(t);finishRoundIfReady();return
        }
        for(s in 0..1){previousX[s]=state.boats[s].x;previousWater[s]=state.boats[s].water}
        // Launch from the last completed authoritative snapshot, before moving boats/water.
        for(s in 0..1){val b=state.boats[s];val i=inputs[s]
            if(i.fire!=lastFire[s]){
                lastFire[s]=i.fire;b.seenFire=i.fire
                val selected=listOf(0 to i.bombSelected,5 to i.lightningSelected,6 to i.shotgunSelected,12 to i.dynamiteSelected).filter{it.second}
                val kind=selected.firstOrNull()?.first?:-1
                if(i.controlEpoch==b.tricks.controlEpoch&&i.aimEpoch==b.tricks.aimEpoch&&canFire(state,s)&&i.power.isFinite()&&i.power in 0f..1f&&i.aim.isFinite()&&selected.size<=1&&(kind<0||b.spend(kind))){
                    if(kind>=0){b.lastUse=kind;b.useSerial++;b.tricks.lastAmount=0f;itemUses[s][kind]++}
                    launch(s,i.power,kind==0,b.tricks.effectiveAim(if(i.releaseAim in 12f..168f)i.releaseAim else i.aim),kind==5,kind==6,kind==12)
                    if(kind>=0)itemEvent(s,s,kind,ItemStage.ACTIVATED)
                    b.reload=(if(kind>=0)ITEM_RELOAD_SECONDS else RELOAD_SECONDS)+t
                }else if(b.tricks.freezeTime>0f){reject(b,ItemRejection.FROZEN)}else if(i.controlEpoch!=b.tricks.controlEpoch){reject(b,ItemRejection.CONTROLS_CHANGED)}else if(i.aimEpoch!=b.tricks.aimEpoch){reject(b,ItemRejection.AIM_CHANGED)}else if(kind>=0){reject(b,itemRejection(state,s,kind).let{if(it==ItemRejection.NONE)ItemRejection.INVALID else it})}
            }
        }
        if(practice&&labKind==123&&state.time==10.19f&&state.shots.isEmpty())return
        state.time += t
        for(s in 0..1){val b=state.boats[s];val q=b.tricks;q.utilityCooldown=(q.utilityCooldown-t).coerceAtLeast(0f);val frozen=q.freezeTime;q.freezeTime=(q.freezeTime-t).coerceAtLeast(0f);q.freezeImmune=(q.freezeImmune-t).coerceAtLeast(0f);val old=q.reverseTime;q.reverseTime=(old-t).coerceAtLeast(0f);q.reverseImmune=(q.reverseImmune-t).coerceAtLeast(0f);if(old>0f&&q.reverseTime==0f){q.reverseImmune=8f;q.aimEpoch++;itemEvent(1-s,s,9,ItemStage.EXPIRED)};if(frozen>0f&&q.freezeTime==0f){q.freezeImmune=Item.FREEZE.value;q.aimEpoch++;q.controlEpoch++;itemEvent(1-s,s,10,ItemStage.EXPIRED)}}
        state.itemEvents.removeAll{state.time-it.at>4f}
        advanceCeiling();replenishSupplies();state.waterNotices.removeAll{state.time-it.at>7f}
        for (s in 0..1) {
            val b = state.boats[s]; val i = inputs[s]
            if(!b.active){acknowledge(s,i);velocity[s]=0f;b.velocityX=0f;b.charge=0f;b.bombSelected=false;b.lightningSelected=false;b.tricks.armedShotgun=false;b.tricks.armedDynamite=false;advanceWater(s,b,t);continue}
            val shieldBefore=b.shieldTime;b.shieldTime=(b.shieldTime-t).coerceAtLeast(0f);if(shieldBefore>0f&&b.shieldTime==0f){b.shieldHits=0;burst(b.x,b.water-20,4,21);itemEvent(s,s,4,ItemStage.EXPIRED)};b.reload = (b.reload-t).coerceAtLeast(0f); b.invuln = (b.invuln-t).coerceAtLeast(0f)
            val labMotion=practice&&s==1&&(labKind==9||labKind==10||labKind==8)
            val fresh=i.controlEpoch==b.tricks.controlEpoch
            val controlled=b.tricks.freezeTime<=0f&&(fresh||labMotion)
            val demoMove=if(practice&&s==1&&(labKind==9||labKind==10)){if(b.x>880f)labDirection=-1 else if(b.x<620f)labDirection=1;labDirection}else if(practice&&s==1&&labKind==8&&b.tricks.minePhase==MinePhase.FLOATING){if(abs(b.tricks.mineX-b.x)<12f)0 else if(b.tricks.mineX>b.x)1 else -1}else i.move
            val desired=if(controlled)b.tricks.movement(demoMove)*b.tricks.speed() else 0f
            val acceleration=if(demoMove==0||desired*velocity[s]<0f)3500f else 2400f
            if(!controlled)velocity[s]=0f else velocity[s]+=(desired-velocity[s]).coerceIn(-acceleration*t,acceleration*t)
            val lo=s*500+30f;val hi=s*500+470f
            val requested=(b.x+velocity[s]*t).coerceIn(lo,hi)
            b.x=MineObstacle.resolve(b.tricks,b.x,requested,lo,hi)
            if(abs(b.x-requested)>.0001f)velocity[s]=0f
            if((b.x==lo&&velocity[s]<0f)||(b.x==hi&&velocity[s]>0f))velocity[s]=0f
            b.velocityX=velocity[s]
            if(controlled)b.aim=b.tricks.effectiveAim(i.aim)
            b.charge=if(fresh&&i.aimEpoch==b.tricks.aimEpoch&&i.charging&&canFire(state,s)) (if(i.power.isFinite())i.power.coerceIn(0f,1f)else .68f) else 0f
            b.bombSelected=fresh&&i.armedBomb&&!i.armedLightning&&!i.armedShotgun&&!i.armedDynamite&&b.bombs>0&&canFire(state,s)
            b.lightningSelected=fresh&&i.armedLightning&&!i.armedBomb&&!i.armedShotgun&&!i.armedDynamite&&b.lightning>0&&canFire(state,s)
            b.tricks.armedShotgun=fresh&&i.armedShotgun&&!i.armedBomb&&!i.armedLightning&&!i.armedDynamite&&b.items(6)>0&&canFire(state,s)
            b.tricks.armedDynamite=fresh&&i.armedDynamite&&!i.armedBomb&&!i.armedLightning&&!i.armedShotgun&&b.items(12)>0&&canFire(state,s)
            advanceWater(s,b,t)
            if(!practice&&state.cells.none { it.side==s }) populate(s)
            if(state.cells.any { it.side==s && abs(it.x-b.x)<TILE_RADIUS+20 && abs(it.y-(b.water-14))<TILE_RADIUS+24 }) damage(s,20,4)
            if(b.water<=135) damage(s,12,2)
        }
        for(s in 0..1){val b=state.boats[s];val i=inputs[s]
            if(i.special!=lastSpecial[s]){
                lastSpecial[s]=i.special;b.seenSpecial=i.special
                if(i.controlEpoch==b.tricks.controlEpoch&&Item.valid(i.weapon)&&!Item.aimed(i.weapon)&&canUseItem(state,s,i.weapon)&&b.spend(i.weapon)){
                    b.lastUse=i.weapon;b.useSerial++;b.tricks.lastAmount=0f;itemUses[s][i.weapon]++;b.tricks.utilityCooldown=UTILITY_COOLDOWN
                    if(i.weapon==1){val rival=state.boats[1-s];b.tricks.lastAmount=waterChange(1-s,-TIDE_RISE,2,s);burst(rival.x,rival.water,3,4)}
                    else when(i.weapon){
                        2->{val old=b.hp;b.hp=(b.hp+Item.HEAL.value.toInt()).coerceAtMost(100);b.tricks.lastAmount=(b.hp-old).toFloat();burst(b.x,b.water-20,2,5)}
                        3->{b.tricks.lastAmount=-waterChange(s,PUMP_DROP,5,s);burst(b.x,b.water-20,3,12)}
                        4->{b.shieldTime=SHIELD_SECONDS;b.shieldHits=2;burst(b.x,b.water-20,4,13);if(practice&&labKind==4)for(k in 0..2)state.debris+=Debris(s,b.x,b.water-100f-k*230f,60f,0,id=nextEventId++)}
                        7->{val rival=state.boats[1-s];val q=rival.tricks;val left=(1-s)*500f+35f;val right=left+430f;q.fishX=if(rival.x-left>right-rival.x)left else right;q.fishDir=if(q.fishX==left)1 else -1;q.fishTime=5f}
                        8->{val rival=state.boats[1-s];val q=rival.tricks;val edge=(1-s)*500;val choices=(edge+120..edge+380).filter{abs(it-rival.x)>=85f};q.mineX=choices[mineRng.nextInt(choices.size)].toFloat();q.minePhase=MinePhase.DEPLOYMENT;q.mineTime=.15f;q.mineY=45f;q.mineVelocity=0f;q.mineAge=0f}
                        9->{val q=state.boats[1-s].tricks;q.reverseTime=Item.REVERSE.duration;q.aimEpoch++;state.boats[1-s].charge=0f}
                        10->{val target=1-s;val rival=state.boats[target];val q=rival.tricks;q.freezeTime=Item.FREEZE.duration;q.aimEpoch++;q.controlEpoch++;rival.charge=0f;rival.bombSelected=false;rival.lightningSelected=false;q.armedShotgun=false;q.armedDynamite=false;rival.velocityX=0f;velocity[target]=0f}
                        13->{
                            val target=1-s
                            val group=nextEventId++
                            for((index,x) in MeteorStrike.lanes(target,state.boats[target].x).withIndex()){
                                state.meteors+=Meteor(nextEventId++,target,x,group,MeteorStrike.WARNING+index*MeteorStrike.INTERVAL)
                            }
                        }
                    }
                    itemEvent(s,if(Item.values()[i.weapon].target=="Opponent")1-s else s,i.weapon,ItemStage.ACTIVATED,b.tricks.lastAmount)
                }else if(Item.valid(i.weapon)&&!Item.aimed(i.weapon))reject(b,if(b.tricks.freezeTime>0f)ItemRejection.FROZEN else if(i.controlEpoch!=b.tricks.controlEpoch)ItemRejection.CONTROLS_CHANGED else itemRejection(state,s,i.weapon))
            }
        }
        val shotIter=state.shots.iterator()
        while(shotIter.hasNext()) {
            val p=shotIter.next()
            val priorHits=p.dividerHits;val restingBefore=p.resting
            val collision=FlightPhysics.advanceCollision(p,t,state.time,state.cells,state.boats[0].x,state.boats[1].x,state.boats[0].water,state.boats[1].water,alive0=state.boats[0].active,alive1=state.boats[1].active,scale=state.flightScale,startW0=previousWater[0],startW1=previousWater[1],gateObserver=gateObserver(p.id))
            if(p.dividerHits!=priorHits)burst(500f,p.y,p.color,8)
            if(p.dynamite&&!restingBefore&&p.resting){val target=if(p.x<500f)0 else 1;itemEvent(p.owner,target,12,ItemStage.TRIGGERED);if(!practice&&target==p.owner&&p.y>=state.boats[target].water-4.1f)waterChange(target,-OWN_MISS_RISE,1,p.owner,p.id)}
            val side=if(p.x<500)0 else 1
            flightObserver?.invoke(p)
            val b=state.boats[side]
            if(collision!=null){
                val hit=if(collision==HitKind.CELL)FlightPhysics.hitCell(p,state.cells)else null
                lastImpact[p.owner]=Forecast(collision,hit?.side?:side,p.x,p.y,p.age,hit?.copy())
                if(gateTrace.enabled)gateTrace.record("shot=${p.id} END owner=${p.owner} t=${state.time} x=${p.x} y=${p.y} hit=$collision rebounds=${p.dividerHits}")
                when(collision){
                    HitKind.DETONATED->detonate(p)
                    HitKind.CELL->impact(p,checkNotNull(hit))
                    HitKind.BOAT->{recordImpact(p.owner,4);damage(side,if(p.bomb)42 else 26);burst(p.x,p.y,p.color,if(p.bomb)2 else 0)}
                    HitKind.WATER->{recordImpact(p.owner,3);if(!practice&&side==p.owner)waterChange(side,-OWN_MISS_RISE,1,p.owner,p.id);burst(p.x,b.water,4,3)}
                    HitKind.LOST->recordImpact(p.owner,3)
                    HitKind.ESCAPED->{recordImpact(p.owner,5);punish(p)}
                };shotIter.remove()
            }
        }

        val di=state.debris.iterator()
        while(di.hasNext()) {
            val d=di.next();if(d.id==0)d.id=nextEventId++;val b=state.boats[d.side]
            if(d.waterAge<0f){
                val oldX=d.x;val oldY=d.y
                FallingMotion.fall(d,t)
                if(!d.crate&&b.active&&FallingMotion.rebound(d,oldX,oldY,previousX[d.side],previousWater[d.side],b.x,b.water,b.velocityX)){
                    if(!d.contactResolved){d.contactResolved=true;val result=damage(d.side,16);trace(d.id)?.apply{impact=state.time;damage=result.coerceAtLeast(0)}
                        fallEvent(d.id,d.side,-1,FallAudioStage.REBOUND,result);burst(d.x,d.y,d.color,25)}
                }else if(d.crate&&abs(d.x-b.x)<34&&abs(d.y-(b.water-15))<23&&b.active){
                    if(collectCrate(d,b)){di.remove();continue}
                }
                if(d.y>=b.water){
                    FallingMotion.land(d,b.water)
                    trace(d.id)?.impact=state.time
                    if(!practice&&!d.crate&&!d.contactResolved){val group=d.groupId;val allowed=if(group==0)BLOCK_RISE else min(BLOCK_RISE,(BLOCK_GROUP_CAP-(groupWater[group]?:0f)).coerceAtLeast(0f));val rise=waterChange(d.side,-allowed,3,d.responsible.takeIf{it>=0}?:trace(d.id)?.responsible,if(group>0)group else d.id,requestedRise=BLOCK_RISE,noticeGroupId=group,entityId=d.id);if(group>0)groupWater[group]=(groupWater[group]?:0f)+rise;trace(d.id)?.waterRise=rise}
                    if(d.contactResolved&&!d.crate){if(!practice)waterChange(d.side,0f,3,d.responsible.takeIf{it>=0},if(d.groupId>0)d.groupId else d.id,requestedRise=0f,noticeGroupId=d.groupId,entityId=d.id);fallEvent(d.id,d.side,-1,FallAudioStage.WATER);burst(d.x,b.water,4,26)}else burst(d.x,b.water,4,3)
                }
            }else{
                FallingMotion.float(d,b.water,t)
                if(d.crate&&d.waterAge<CRATE_FLOAT){
                    if(abs(d.x-b.x)<50&&b.active){if(collectCrate(d,b))di.remove()}
                }else{
                    val age=d.waterAge-(if(d.crate)CRATE_FLOAT else 0f)
                    if(age>=1.15f||d.y>HEIGHT+20f){if(d.crate)expirations[d.side][if(Item.valid(d.item))d.item else 0]++;di.remove()}
                }
            }
        }
        if(groupWater.isNotEmpty())groupWater.keys.retainAll((state.debris.filter{!it.crate&&it.waterAge<0f&&it.groupId>0}.map{it.groupId}+state.meteors.map{it.group}).toSet())
        advanceInterference(t);advanceMeteors(t);updateHazards(t)
        // All damage sources in this tick are resolved before committing the result.
        if(state.finalizing){state.shots.clear();state.meteors.clear()}
        advanceLife(t,state.finalizing);ageBursts(t);finishRoundIfReady()
    }
    private fun reject(b:Boat,reason:ItemRejection){if(reason!=ItemRejection.NONE){b.tricks.rejectionCode=reason.ordinal;b.tricks.rejectionSerial++}}
    private fun full(side:Int,b:Boat,kind:Int){val index=if(Item.valid(kind))kind else ITEM_TYPES;if(state.time-lastFullAt[side][index]>=1.2f){lastFullAt[side][index]=state.time;b.fullKind=kind;b.fullAt=state.time;b.fullRejections++}}
    private fun collectCrate(d:Debris,b:Boat):Boolean{
        val kind=if(d.item>=0)d.item else mysteryPools[d.side].draw(b,practice)
        if(!Item.valid(kind)||!b.collect(kind)){full(d.side,b,d.item);return false}
        trace(d.id)?.impact=state.time;pickups[d.side][kind]++;burst(d.x,d.y,kind,6);return true
    }
    private fun fallEvent(source:Int,side:Int,kind:Int,stage:FallAudioStage,outcome:Int=0){state.fallEvents+=FallAudioEvent(nextEventId++,source,side,kind,stage.ordinal,state.time,outcome);if(state.fallEvents.size>64)state.fallEvents.removeAt(0)}
    private fun itemEvent(actor:Int,target:Int,kind:Int,stage:ItemStage,amount:Float=0f){
        state.itemEvents+=ItemEvent(nextEventId++,actor,target,kind,stage.ordinal,amount,state.time)
        if(state.itemEvents.size>64)state.itemEvents.removeAt(0)
    }
    private fun contactEvent(side:Int,kind:Int,result:Int){
        itemEvent(1-side,side,kind,when{result>0->ItemStage.HIT;result==-1->ItemStage.SHIELDED;else->ItemStage.PROTECTED},result.coerceAtLeast(0).toFloat())
    }
    private fun advanceInterference(dt:Float){
        for(s in 0..1){val b=state.boats[s];val q=b.tricks
            if(!b.active){q.clearEffects();continue}
            if(q.fishTime>0f){
                val old=q.fishTime;val oldX=q.fishX;q.fishTime=(old-dt).coerceAtLeast(0f)
                if(old>4.2f&&q.fishTime<=4.2f)itemEvent(1-s,s,7,ItemStage.ARMED)
                if(q.fishTime in .0001f..4.2f){
                    q.fishX+=q.fishDir*85f*dt
                    if(sweptContact(oldX-(if(old>4.2f)b.x else previousX[s]),q.fishX-b.x,32f)){val result=damage(s,Item.PIRANHA.value.toInt(),1);contactEvent(s,7,result);burst(q.fishX,b.water-4f,7,23);q.fishTime=0f}
                    else if(q.fishX !in s*500f+22f..s*500f+478f)q.fishTime=0f
                }
                if(old>0f&&q.fishTime==0f&&state.itemEvents.none{it.kind==7&&it.target==s&&it.at==state.time}){burst(q.fishX,b.water-4f,7,3);itemEvent(1-s,s,7,ItemStage.EXPIRED)}
            }
            // The mine lives in the target arena; only the host advances its phase.
            if(q.minePhase!=MinePhase.IDLE&&q.minePhase!=MinePhase.RESOLVED)q.mineAge+=dt
            when(q.minePhase){
                MinePhase.IDLE,MinePhase.RESOLVED->Unit
                MinePhase.DEPLOYMENT->{q.mineTime=(q.mineTime-dt).coerceAtLeast(0f);if(q.mineTime==0f){q.minePhase=MinePhase.FALLING;q.mineTime=4f}}
                MinePhase.FALLING->{
                    q.mineVelocity=(q.mineVelocity+640f*dt).coerceAtMost(330f);q.mineY+=q.mineVelocity*dt
                    q.mineTime=(q.mineTime-dt).coerceAtLeast(0f)
                    if(q.mineY>=b.water-3f||q.mineTime==0f){q.mineY=b.water-3f;q.minePhase=MinePhase.FLOATING;q.mineTime=MINE_FLOAT_SECONDS;burst(q.mineX,b.water,3,3);itemEvent(1-s,s,8,ItemStage.WATER_ENTRY);if(abs(b.x-q.mineX)<MINE_CONTACT){b.x=MineObstacle.resolve(q,previousX[s],b.x,s*500f+30f,s*500f+470f);velocity[s]=0f;b.velocityX=0f;q.minePhase=MinePhase.TRIGGERED;q.mineTime=MINE_FUSE_SECONDS;itemEvent(1-s,s,8,ItemStage.TRIGGERED)}}
                }
                MinePhase.FLOATING->{
                    q.mineY=b.water-3f
                    // Swept boat contact takes precedence over expiration on this tick.
                    if(sweptContact(q.mineX-previousX[s],q.mineX-b.x,MINE_CONTACT)){
                        q.minePhase=MinePhase.TRIGGERED;q.mineTime=MINE_FUSE_SECONDS;itemEvent(1-s,s,8,ItemStage.TRIGGERED)
                    }else{q.mineTime=(q.mineTime-dt).coerceAtLeast(0f);if(q.mineTime==0f){q.minePhase=MinePhase.RESOLVED;itemEvent(1-s,s,8,ItemStage.EXPIRED)}}
                }
                MinePhase.TRIGGERED->{
                    q.mineY=b.water-3f;q.mineTime=(q.mineTime-dt).coerceAtLeast(0f)
                    if(q.mineTime==0f){
                        val distance=hypot(q.mineX-b.x,q.mineY-(b.water-17f))
                        q.minePhase=MinePhase.EXPLOSION;q.mineTime=.45f
                        itemEvent(1-s,s,8,ItemStage.EXPLODED,distance);burst(q.mineX,b.water-4f,8,24)
                        if(distance<=MINE_RADIUS)contactEvent(s,8,damage(s,Item.MINE.value.toInt(),1))
                        else itemEvent(1-s,s,8,ItemStage.MISSED,distance)
                    }
                }
                MinePhase.EXPLOSION->{q.mineTime=(q.mineTime-dt).coerceAtLeast(0f);if(q.mineTime==0f)q.minePhase=MinePhase.RESOLVED}
            }
        }
    }
    private fun explosiveClear(source:Shot,x:Float,y:Float,side:Int,radius:Float,limit:Int,group:Int):Int{
        val removed=state.cells.filter{it.side==side&&hypot(it.x-x,it.y-y)<=radius}.sortedBy{hypot(it.x-x,it.y-y)}.take(limit).toSet()
        if(removed.isEmpty())return 0
        for(c in removed){burst(c.x,c.y,c.color,7);releaseCell(c,false,FallCause.MATCH_SUPPLY,source)}
        state.cells.removeAll(removed)
        val attached=flood(state.cells.filter{it.side==side&&it.row==ceilingAnchors[side]}){true}
        val loose=state.cells.filter{it.side==side&&it !in attached};loose.forEach{releaseCell(it,true,FallCause.DETACHED_CLUSTER,source,group)};state.cells.removeAll(loose.toSet())
        return removed.size+loose.size
    }
    private fun detonate(p:Shot){
        val side=if(p.x<500f)0 else 1;val b=state.boats[side]
        val cleared=explosiveClear(p,p.x,p.y,side,DYNAMITE_RADIUS,9,p.id)
        if(hypot(b.x-p.x,b.water-17f-p.y)<=DYNAMITE_RADIUS)damage(side,30)
        burst(p.x,p.y,0,27);recordImpact(p.owner,8,cleared)
        itemEvent(p.owner,side,12,ItemStage.EXPLODED,cleared.toFloat())
    }
    private fun advanceMeteors(dt:Float){
        val it=state.meteors.iterator()
        while(it.hasNext()){
            val m=it.next();val b=state.boats[m.side]
            if(!b.active){it.remove();continue}
            if(m.wait>0f){m.wait=(m.wait-dt).coerceAtLeast(0f);if(m.wait==0f)itemEvent(1-m.side,m.side,13,ItemStage.ARMED);continue}
            val cell=MeteorStrike.cover(state,m)
            val water=b.water-8f
            val roof=cell?.let(MeteorStrike::contactY)
            val y=min(water,roof?:water)
            m.y+=MeteorStrike.speed(m.y)*dt
            if(m.y<y)continue
            val waterImpact=roof==null||water<roof
            val actor=1-m.side
            val source=Shot(actor,m.x,y,0f,0f,GRAY,id=m.id,launchTime=state.time)
            val blastY=if(waterImpact)y else requireNotNull(cell).y
            explosiveClear(source,m.x,blastY,m.side,52f,3,m.group)
            if(waterImpact&&abs(b.x-m.x)<=METEOR_RADIUS){
                contactEvent(m.side,13,damage(m.side,METEOR_DAMAGE))
            }
            burst(m.x,y,0,28);itemEvent(actor,m.side,13,ItemStage.EXPLODED);it.remove()
        }
    }
    private fun rewardMatch(p:Shot,hit:Cell,removed:Set<Cell>,loose:Int){
        if(p.owner!=hit.side||removed.isEmpty()||p.bomb||p.lightning)return
        val side=p.owner
        // Destruction grants physical crates, never currency or free item redemption.
        val count=state.debris.count{it.side==side&&it.crate&&it.waterAge<CRATE_FLOAT}
        val drought=state.time-lastMysteryRelease[side]>=12f
        if(count<4&&(removed.size+loose>=7||drought&&removed.size>=2)&&state.time-lastBonusAt[side]>=5f){
            val bonus=removed.sortedWith(compareBy<Cell>{it.row}.thenBy{it.col}).lastOrNull{!Item.valid(it.supply)}?:return
            releaseCell(bonus.copy(supply=0),false,FallCause.MATCH_SUPPLY,p);lastBonusAt[side]=state.time
        }
    }
    private fun waterChange(side:Int,delta:Float,cause:Int,responsible:Int?=null,sourceId:Int?=null,requestedRise:Float=-delta,noticeGroupId:Int=0,entityId:Int?=null):Float{
        val b=state.boats[side];val old=b.waterSurge
        b.waterSurge=(b.water+old+delta).coerceIn(112f,455f)-b.water
        val rise=old-b.waterSurge;waterTotals[side][cause]+=rise
        waterHistory.addLast(WaterTrace(nextEventId++,WaterCause.values()[cause],side,responsible,sourceId,state.time,requestedRise,rise,b.water+old,b.water+b.waterSurge,entityId,noticeGroupId));if(waterHistory.size>128)waterHistory.removeFirst()
        if(abs(rise)>.01f){val grouped=cause==3&&b.waterCause==cause&&state.time-b.waterNoticeAt<.8f;b.waterNoticeRise=if(grouped)b.waterNoticeRise+rise else rise;b.waterNoticeCount=if(grouped)b.waterNoticeCount+1 else 1;b.waterCause=cause;b.waterNoticeAt=state.time;notice(side,cause,responsible?:-1,rise,noticeGroupId)}
        return rise
    }
    private fun notice(side:Int,cause:Int,actor:Int,rise:Float,groupId:Int=0){
        val index=state.waterNotices.indexOfLast{it.side==side&&it.cause==cause&&it.responsible==actor&&it.groupId==groupId&&state.time-it.at<1.2f}
        if(index>=0){val old=state.waterNotices.removeAt(index);state.waterNotices+=old.copy(rise=old.rise+rise,at=state.time,count=old.count+1)}else state.waterNotices+=WaterNotice(side,cause,actor,rise,state.time,groupId=groupId)
        while(state.waterNotices.count{it.side==side}>12)state.waterNotices.removeAt(state.waterNotices.indexOfFirst{it.side==side})
    }
    private fun advanceWater(side:Int,b:Boat,t:Float){
        val before=b.water;b.water=FlightPhysics.waterAfter(b.water,state.time,t,practice,state.pacing);waterTotals[side][0]+=before-b.water;b.environmentRise+=before-b.water
        b.waterSurge=(b.water+b.waterSurge).coerceIn(112f,455f)-b.water
        val shift=FlightPhysics.surgeStep(b.waterSurge,t);val prior=b.water;b.water=(b.water+shift).coerceIn(112f,455f);b.appliedSurgeRise+=prior-b.water;b.waterSurge-=b.water-prior
    }
    private fun ageBursts(t:Float){state.bursts.forEach{it.ttl-=t};state.bursts.removeAll{it.ttl<=0f};state.lightningArcs.forEach{it.age+=t};state.lightningArcs.removeAll{it.age>.42f}}
    private fun beginDeath(side:Int,cause:Int){
        val b=state.boats[side]
        if(!b.active)return
        deaths[cause.coerceIn(0,deaths.lastIndex)]++;b.hp=0;b.shieldTime=0f;b.shieldHits=0;b.arcade.combo=0;b.lives--;b.phase=LifePhase.SINKING;b.lifeTime=0f;b.deathCause=cause;b.deathSerial++
        b.charge=0f;b.bombSelected=false;b.lightningSelected=false;b.tricks.clearEffects();b.velocityX=0f;velocity[side]=0f
    }
    private fun advanceLife(t:Float,ending:Boolean){
        for(s in 0..1){
            val b=state.boats[s]
            if(b.phase!=LifePhase.SINKING&&b.phase!=LifePhase.SUBMERGED)continue
            val before=b.lifeTime;b.lifeTime=(before+t).coerceAtMost(SinkingMotion.DURATION)
            if(before<SinkingMotion.SUBMERGE&&b.lifeTime>=SinkingMotion.SUBMERGE){b.phase=LifePhase.SUBMERGED}
            if(b.lifeTime>=SinkingMotion.DURATION){
                if(b.lives<=0)b.phase=LifePhase.ELIMINATED
                else if(!ending){
                    b.phase=LifePhase.ALIVE;b.lifeTime=0f;b.hp=100;state.waterNotices.removeAll{it.side==s};notice(s,6,s,b.water-440f);b.waterNoticeRise=b.water-440f;b.waterCause=6;b.waterNoticeAt=state.time;b.waterNoticeCount=1;b.water=440f;b.waterSurge=0f;b.environmentRise=0f;b.appliedSurgeRise=0f
                    b.x=s*500+250f;b.velocityX=0f;velocity[s]=0f;b.invuln=2f;b.respawnSerial++
                }
            }
        }
    }
    private fun finishRoundIfReady(){
        if(!state.finalizing||state.winner!=-1||state.roundWinner!=-1||state.boats.any{it.phase==LifePhase.SINKING||(it.phase==LifePhase.SUBMERGED&&it.lifeTime<SinkingMotion.DURATION)})return
        roundDurations+=state.time
        val result=if(state.boats.all{it.lives<=0})2 else if(state.boats[0].lives<=0)1 else 0
        if(result==0)state.p1Wins++ else if(result==1)state.p2Wins++
        if(bestOf==1||state.p1Wins>=targetWins||state.p2Wins>=targetWins)state.winner=result
        else{state.roundWinner=result;nextRoundIn=2.2f}
    }
    internal fun previewSink(final:Boolean):Boolean{
        if(!practice)return false
        val b=state.boats[0]
        if(b.phase==LifePhase.SINKING||b.phase==LifePhase.SUBMERGED)return false
        if(!b.active){b.phase=LifePhase.ALIVE;b.x=250f;b.water=440f;b.waterSurge=0f}
        b.lives=if(final)1 else 2;b.hp=10;b.invuln=0f;beginDeath(0,if(final)2 else 1);return true
    }
    internal fun punish(shot:Shot){
        // One authoritative event per monotonically identified launch. A shot is
        // removed on escape; high arcs and LOST do not enter this path.
        if(shot.id!=0&&shot.id<=lastPunished[shot.owner])return
        if(shot.id!=0)lastPunished[shot.owner]=shot.id
        val kind=HazardKind.punishment(hazardSequence++)
        val h=HazardMotion.punishment(nextEventId++,shot,kind,state.time)
        traceFall(FallTrace(h.id,FallCause.ESCAPED_SHOT,shot.owner,shot.owner,"shot #"+shot.id,shot.launchX,state.time))
        if(state.hazards.size<4){state.hazards+=h;trace(h.id)?.activated=state.time}else state.pendingPunishments+=h
        burst(shot.launchX,state.boats[shot.owner].water-12f,0,11)
    }
    internal fun spawnHazard(side:Int,kind:HazardKind,arena:Boolean=true):Boolean{
        if(state.hazards.size>=2||state.pendingPunishments.isNotEmpty()||state.hazards.any{it.side==side&&it.waterAge<0f}||state.time-lastHazard[side]<(if(practice)0f else 9f))return false
        val b=state.boats[side];val offset=if((hazardSequence++ and 1)==0)65f else -65f
        val x=(b.x+offset).coerceIn(side*500f+45f,side*500f+455f)
        // Spawn above board. The warning guarantees time to move even at high water.
        val warn=HazardMotion.warning(kind,state.pacing)
        val h=Hazard(nextEventId++,side,kind,x,spin=kind.spin*if(offset>0)1f else -1f,warning=warn)
        state.hazards+=h;traceFall(FallTrace(h.id,FallCause.PRACTICE_VISITOR,side,null,"visitor",x,state.time,state.time))
        lastHazard[side]=state.time
        return true
    }
    private fun updateHazards(dt:Float){
        // Preserve unresolved falls; shorten only settled cosmetic visitor/float tails when queued.
        if(state.pendingPunishments.isNotEmpty()&&state.hazards.size>=4){val settled=state.hazards.filter{it.waterAge>=.65f}.maxByOrNull{it.waterAge};if(settled!=null)state.hazards.remove(settled)}
        while(state.pendingPunishments.isNotEmpty()&&state.hazards.size<4){val h=state.pendingPunishments.removeAt(0);state.hazards+=h;trace(h.id)?.activated=state.time}
        if(practice&&arenaEventsEnabled&&state.time>=nextArenaEvent){
            val kind=HazardKind.values()[hazardSequence%HazardKind.values().size]
            spawnHazard(eventSide,kind)
            nextArenaEvent=state.time+10f
        }
        val it=state.hazards.iterator()
        while(it.hasNext()){
            val h=it.next();val b=state.boats[h.side];val oldAge=h.waterAge;val oldBounce=h.bounced;val oldY=h.y
            HazardMotion.step(h,b.water,dt)
            if(h.warning>0f&&h.shotId==0)continue
            if(!h.descentSent&&h.waterAge<0f&&h.y>oldY){h.descentSent=true;fallEvent(h.id,h.side,h.kind.ordinal,FallAudioStage.DESCENT)}
            if(h.shotId!=0&&h.kind.damage>0&&h.elapsed<.65f)continue
            if(b.active&&!h.contacted&&oldAge<0f&&HazardMotion.intersectsBoat(h,oldY,previousX[h.side],previousWater[h.side],b.x,b.water)){
                h.contacted=true
                if(h.kind.damage>0){val result=damage(h.side,h.kind.damage,3);fallEvent(h.id,h.side,h.kind.ordinal,FallAudioStage.BOAT,result);trace(h.id)?.damage=result.coerceAtLeast(0);h.waterAge=0f;h.y=b.water;h.vy=0f}
                else {fallEvent(h.id,h.side,h.kind.ordinal,FallAudioStage.BOAT);burst(h.x,b.water-24f,h.kind.ordinal,9)}
            }
            if((oldAge<0f&&h.waterAge>=0f)||(!oldBounce&&h.bounced)){
                fallEvent(h.id,h.side,h.kind.ordinal,if(!oldBounce&&h.bounced)FallAudioStage.BOUNCE else if(h.contacted||oldBounce)FallAudioStage.SETTLE else FallAudioStage.WATER)
                burst(h.x,b.water,4,26);burst(h.x,b.water,h.kind.ordinal,10)
                if(oldAge<0f&&h.waterAge>=0f){trace(h.id)?.impact=state.time;if(!practice&&h.kind.damage>0){val rise=waterChange(h.side,-h.kind.waterRise,4,trace(h.id)?.responsible,h.id);trace(h.id)?.waterRise=rise}}
                if(!h.contacted&&abs(h.x-b.x)<100f)burst(b.x,b.water-25f,2,9)
            }
            if(HazardMotion.expired(h))it.remove()
        }
    }
    private fun advanceCeiling(){
        if(practice&&!state.labCeiling)return
        for(side in 0..1){
            val offset=state.ceilingFor(side);val anchor=Ceiling.anchor(offset)
            while(ceilingAnchors[side]>anchor){ceilingAnchors[side]-=2;val old=state.cells.size;Ceiling.pair(state.cells,ceilingAnchors[side],offset,state.round,side);for(i in old until state.cells.size){val c=state.cells[i];if(Item.valid(c.supply))marked[side][c.supply]++}}
            val iter=state.cells.iterator()
            while(iter.hasNext()){val c=iter.next();if(c.side!=side)continue;c.descent=offset;if(c.y>=Ceiling.BOTTOM){releaseCell(c,true,FallCause.CEILING);iter.remove()}}
        }
    }
    private fun releaseCell(c:Cell,detached:Boolean,cause:FallCause,shot:Shot?=null,groupId:Int=0){
        val crate=Item.valid(c.supply)&&(practice||cause!=FallCause.CEILING)&&state.debris.count{it.side==c.side&&it.crate&&it.waterAge<CRATE_FLOAT}<4
        if(!crate&&!detached)return
        if(crate){lastMysteryRelease[c.side]=state.time;val k=c.supply;releases[c.side][k]++;if(firstRelease[c.side][k]<0f)firstRelease[c.side][k]=state.time;val old=lastRelease[c.side][k];if(old>=0f)longestReleaseGap[c.side][k]=max(longestReleaseGap[c.side][k],state.time-old);lastRelease[c.side][k]=state.time}
        val direction=if((c.row+c.col)%2==0)1f else -1f
        val id=nextEventId++
        traceFall(FallTrace(id,cause,c.side,shot?.owner,"block ${c.side}:${c.row}:${c.col}"+(shot?.let{" / shot #"+it.id}?:""),c.x,state.time,state.time))
        state.debris+=Debris(c.side,c.x,c.y,0f,c.color,crate,item=if(crate)-1 else 0,vx=direction*(if(crate)12f else 8f),spin=direction*(if(crate)42f else 100f),id=id,groupId=groupId,responsible=shot?.owner?:-1)
    }
    private fun resetRound(){
        fallHistory.clear();waterHistory.clear();groupWater.clear();state.waterNotices.clear();state.itemEvents.clear();state.fallEvents.clear();nextSupplyAt=18f;supplyRotation.fill(0);for(side in 0..1)lastRelease[side].fill(-1f);state.round++;state.roundWinner=-1;state.time=0f;state.countdown=3f;ceilingAnchors.fill(0);lastMysteryRelease.fill(-100f)
        state.cells.clear();state.shots.clear();state.debris.clear();state.bursts.clear();state.rewards.clear();state.lightningArcs.clear();lastBonusAt.fill(-100f);lastStarAt.fill(-100f);lastFullAt.forEach{it.fill(-100f)};if(practiceBoard==null){layoutIndex=boardBag.next();boardVariation=boardBag.variation()};state.hazards.clear();state.pendingPunishments.clear();state.meteors.clear();lastHazard.fill(-100f);nextArenaEvent=38f;eventSide=state.round%2
        for(s in 0..1){state.boats[s]=Boat(s*500+250f,ammo=rng.nextInt(COLORS),next=rng.nextInt(COLORS),seenFire=lastFire[s],seenSpecial=lastSpecial[s],characterId=state.boats[s].characterId,waterCause=6,waterNoticeAt=0f,arcade=state.boats[s].arcade.nextRound(),fullRejections=state.boats[s].fullRejections);populate(s);velocity[s]=0f};startingAmmo()
    }
    private fun launch(side:Int,power:Float,bomb:Boolean,aim:Float=state.boats[side].aim,lightning:Boolean=false,shotgun:Boolean=false,dynamite:Boolean=false) {
        val b=state.boats[side]
        if(practice||gateTrace.enabled){lastPrediction[side]=Ballistics.trace(state,side,aim,power,bomb=bomb,lightning=lightning,shotgun=shotgun,dynamite=dynamite);lastImpact[side]=null}
        b.launchSerial++;totalLaunches[side]++
        val id=nextEventId++
        val observeGate=gateObserver(id)
        val observeLaunch: ((LaunchGeometry) -> Unit)? = if(observeGate==null)null else { g ->
            val weapon=when { lightning -> "Laser"; shotgun -> "Shotgun"; bomb -> "Bomb"; dynamite -> "Dynamite"; else -> "Bazooka" }
            val predicted=lastPrediction[side]
            gateTrace.record("shot=$id LAUNCH owner=$side t=${state.time} angle=$aim power=$power weapon=$weapon pivot=(${g.pivotX},${g.pivotY}) muzzle=(${g.nominalX},${g.nominalY}) spawn=(${g.x},${g.y}) water=${state.boats[0].water}/${state.boats[1].water} prediction=${predicted?.kind}:(${predicted?.x},${predicted?.y})")
        }
        if(lightning||shotgun){fireStraight(side,aim,power,lightning,id,observeLaunch,observeGate);return}
        val shot=FlightPhysics.create(side,b.x,b.water,aim,power,if(bomb)GRAY else b.ammo,bomb,id=id,launchTime=state.time,scale=state.flightScale,w0=state.boats[0].water,w1=state.boats[1].water,launchObserver=if(observeLaunch==null)null else { g -> observeLaunch(g);g.contact?.let { observeGate?.invoke(it) } }).copy(lightning=lightning,dynamite=dynamite)
        state.shots+=shot
        if(shot.dividerHits>0)burst(shot.x,shot.y,shot.color,8)
        if(!bomb&&!lightning&&!dynamite) { b.ammo=b.next; val available=state.cells.filter{it.side==side&&it.color!=GRAY}.map{it.color}.distinct(); b.next=if(available.isEmpty())rng.nextInt(COLORS)else available[rng.nextInt(available.size)] }
    }
    private fun fireStraight(side:Int,aim:Float,power:Float,laser:Boolean,id:Int,observeLaunch:((LaunchGeometry)->Unit)?,observeGate:((GateContact)->Unit)?){
        val b=state.boats[side]
        val g=FlightPhysics.launchGeometry(side,b.x,b.water,aim,state.time,state.boats[0].water,state.boats[1].water)
        observeLaunch?.invoke(g)
        val hit=StraightAttack.trace(state,side,aim,power,laser,gateObserver=observeGate)
        val source=Shot(side,b.x,b.water,0f,0f,b.ammo,launchX=b.x,id=id,launchTime=state.time,lightning=laser)
        if(gateTrace.enabled)gateTrace.record("shot=$id END owner=$side t=${state.time} x=${hit.x} y=${hit.y} hit=${hit.kind}")
        val x=if(g.contact==null)g.x else g.pivotX;val y=if(g.contact==null)g.y else g.pivotY
        state.lightningArcs+=LightningArc(nextEventId++,x,y,hit.x,hit.y,0f,if(laser)1 else 2)
        if(g.contact!=null)burst(g.x,g.y,b.ammo,8)
        lastImpact[side]=hit
        if(hit.lightningPath.isNotEmpty()){
            val targets=hit.lightningPath.toSet();val arena=targets.first().side
            val removed=if(laser)targets else state.cells.filter{it.side==arena&&hypot(it.x-targets.first().x,it.y-targets.first().y)<=38f}.sortedBy{hypot(it.x-targets.first().x,it.y-targets.first().y)}.take(3).toSet()
            for(c in removed){burst(c.x,c.y,c.color,7);releaseCell(c,false,FallCause.MATCH_SUPPLY,source)}
            state.cells.removeAll(removed)
            val attached=flood(state.cells.filter{it.side==arena&&it.row==ceilingAnchors[arena]}){true}
            val loose=state.cells.filter{it.side==arena&&it !in attached};val group=nextEventId++;loose.forEach{releaseCell(it,true,FallCause.DETACHED_CLUSTER,source,group)};state.cells.removeAll(loose.toSet())
            recordImpact(side,if(laser)6 else 7,removed.size,loose.size)
        }else when(hit.kind){
            HitKind.BOAT->{recordImpact(side,4);damage(hit.side,if(laser)23 else 30);burst(hit.x,hit.y,0,0)}
            HitKind.WATER->{recordImpact(side,3);if(!practice&&hit.side==side)waterChange(side,-OWN_MISS_RISE,1,side,source.id);burst(hit.x,hit.y,4,3)}
            HitKind.ESCAPED->{recordImpact(side,5);punish(source)}
            else->recordImpact(side,if(laser)6 else 7)
        }
    }
    /** Positive applied HP, -1 absorbed by Shield, -2 otherwise protected. */
    private fun damage(side:Int,amount:Int,cause:Int=1):Int {
        val b=state.boats[side];if(!b.active||b.invuln>0f)return -2
        if(cause!=2&&b.shieldTime>0f&&b.shieldHits>0){b.shieldHits--;if(b.shieldHits==0)b.shieldTime=0f;b.invuln=.8f;burst(b.x,b.water-20,4,if(b.shieldHits==0)22 else 14);itemEvent(side,side,4,ItemStage.SHIELDED,b.shieldHits.toFloat());return -1}
        val before=b.hp
        if(practice){if(labKind>=0){b.hp=(b.hp-amount).coerceAtLeast(1);b.invuln=.8f;burst(b.x,b.water-15f,0);return before-b.hp};return -2}
        b.hp=(b.hp-amount).coerceAtLeast(0);b.invuln=.8f
        if(b.hp==0)beginDeath(side,cause)else burst(b.x,b.water-15f,0)
        return before-b.hp
    }
    private fun burst(x:Float,y:Float,c:Int,kind:Int=0) { state.bursts+=Burst(x,y,c,if(kind in 15..19)1.3f else if(kind==27).74f else if(kind==28).55f else if(kind==2).55f else if(kind in 4..6||kind in 12..14).7f else if(kind==7).46f+(nextEventId%3)*.022f else .38f,kind,nextEventId++) }
    private fun neighbors(c:Cell):List<Cell> = state.cells.filter { it.side==c.side && it!==c && (it.x-c.x).pow(2)+(it.y-c.y).pow(2)<40f.pow(2) }
    private fun flood(start:List<Cell>, allowed:(Cell)->Boolean):Set<Cell> {
        val found=linkedSetOf<Cell>(); val q=ArrayDeque<Cell>(); start.forEach { if(allowed(it) && found.add(it)) q.add(it) }
        while(q.isNotEmpty()) for(n in neighbors(q.removeFirst())) if(allowed(n)&&found.add(n)) q.add(n)
        return found
    }
    private fun recordImpact(side:Int,kind:Int,matched:Int=0,detached:Int=0){val b=state.boats[side];b.impactSerial++;b.impactKind=kind;b.matchCount=matched;b.detachedCount=detached;b.arcade.impact(matched,detached)}
    internal fun lightningChain(hit:Cell,vx:Float=1f,vy:Float=0f):Set<Cell> = lightningPlan(hit,vx,vy).keys
    private fun lightningPlan(hit:Cell,vx:Float,vy:Float)=LightningPath.plan(state.cells,hit,vx,vy)
    internal fun impact(p:Shot,hit:Cell) {
        burst(hit.x,hit.y,p.color,if(p.lightning)20 else if(p.bomb)2 else if(hit.color==p.color&&hit.color!=GRAY)0 else 1)
        val area=state.cells.filter { it.side==hit.side && (it.x-hit.x).pow(2)+(it.y-hit.y).pow(2)<(if(p.bomb) BOMB_RADIUS else 44f).pow(2) }
        if(p.lightning||p.bomb || (hit.color==p.color && hit.color!=GRAY)) {
            val links=if(p.lightning)lightningPlan(hit,p.vx,p.vy)else null
            val removed=links?.keys?:if(p.bomb)area.toSet()else flood(listOf(hit)){it.color==p.color}
            if(links!=null)for((index,entry) in links.entries.withIndex()){val from=entry.value?:continue;val c=entry.key;state.lightningArcs+=LightningArc(nextEventId++,from.x,from.y,c.x,c.y,-index*.045f)}
            removed.sortedBy{hypot(it.x-hit.x,it.y-hit.y)}.forEachIndexed { index,c->burst(c.x,c.y,c.color,if(p.lightning)20 else 7);if(!p.lightning)state.bursts.last().ttl+=min(.12f,index*.012f) }
            removed.forEach{releaseCell(it,false,FallCause.MATCH_SUPPLY,p)}
            state.cells.removeAll(removed)
            val attached=flood(state.cells.filter { it.side==hit.side && it.row==ceilingAnchors[hit.side] }){true}
            val loose=state.cells.filter { it.side==hit.side && it !in attached }
            val group=nextEventId++;loose.forEach { releaseCell(it,true,FallCause.DETACHED_CLUSTER,p,group) }; state.cells.removeAll(loose.toSet());recordImpact(p.owner,if(p.lightning)6 else if(p.bomb)2 else 0,removed.size,loose.size);rewardMatch(p,hit,removed,loose.size)
        } else {area.forEach { val color=if(hit.side!=p.owner) GRAY else p.color;if(it.color!=color){it.color=color;burst(it.x,it.y,color,1)} };recordImpact(p.owner,1)}
    }
    fun cpu(dt:Float, difficulty:BotDifficulty=BotDifficulty.NORMAL):Input {val q=state.boats[1].tricks;val i=if(!canAct(state,1))bot.idle()else bot.update(state,dt,difficulty);return i.copy(aim=q.effectiveAim(i.aim),releaseAim=if(i.releaseAim in 12f..168f)q.effectiveAim(i.releaseAim)else i.releaseAim,aimEpoch=q.aimEpoch,controlEpoch=q.controlEpoch)}
}

object Wire {
    fun input(out:DataOutputStream,i:Input) { out.writeInt(i.move);out.writeFloat(i.aim);out.writeBoolean(i.charging);out.writeInt(i.fire);out.writeFloat(i.power);out.writeInt(i.special);out.writeInt(i.weapon);out.writeFloat(i.releaseAim);out.writeBoolean(i.bombSelected);out.writeBoolean(i.armedBomb);out.writeBoolean(i.lightningSelected);out.writeBoolean(i.armedLightning);out.writeInt(i.characterId);out.writeBoolean(i.shotgunSelected);out.writeBoolean(i.armedShotgun);out.writeInt(i.aimEpoch);out.writeInt(i.controlEpoch);out.writeBoolean(i.dynamiteSelected);out.writeBoolean(i.armedDynamite) }
    fun input(i:DataInputStream)=Input(i.readInt(),i.readFloat(),i.readBoolean(),i.readInt(),i.readFloat(),i.readInt(),i.readInt(),i.readFloat(),i.readBoolean(),i.readBoolean(),i.readBoolean(),i.readBoolean(),i.readInt(),i.readBoolean(),i.readBoolean(),i.readInt(),i.readInt(),i.readBoolean(),i.readBoolean())
    fun state(o:DataOutputStream,s:State) {
        o.writeFloat(s.time);o.writeInt(s.winner);o.writeInt(s.round);o.writeInt(s.p1Wins);o.writeInt(s.p2Wins);o.writeFloat(s.countdown);o.writeInt(s.roundWinner);o.writeBoolean(s.practice);o.writeInt(s.pacing.ordinal)
        s.boats.forEach { b-> o.writeFloat(b.x);o.writeFloat(b.water);o.writeInt(b.hp);o.writeInt(b.ammo);o.writeInt(b.next);o.writeFloat(b.aim);o.writeInt(b.bombs);o.writeFloat(b.charge);o.writeInt(b.lives);o.writeFloat(b.invuln);o.writeInt(b.tides);o.writeInt(b.heals);o.writeFloat(b.reload);o.writeInt(b.lastPickup);o.writeInt(b.pickupSerial);o.writeFloat(b.waterSurge);o.writeInt(b.lastUse);o.writeInt(b.useSerial);o.writeBoolean(b.bombSelected);o.writeInt(b.seenFire);o.writeInt(b.seenSpecial);o.writeInt(b.impactSerial);o.writeInt(b.impactKind);o.writeInt(b.matchCount);o.writeInt(b.detachedCount);o.writeFloat(b.velocityX);o.writeInt(b.launchSerial);o.writeInt(b.phase.ordinal);o.writeFloat(b.lifeTime);o.writeInt(b.deathCause);o.writeInt(b.deathSerial);o.writeInt(b.respawnSerial);o.writeInt(b.pumps);o.writeInt(b.shields);o.writeFloat(b.shieldTime);o.writeInt(b.lightning);o.writeBoolean(b.lightningSelected);o.writeInt(b.characterId);o.writeInt(b.waterCause);o.writeFloat(b.waterNoticeAt);o.writeFloat(b.waterNoticeRise);o.writeInt(b.waterNoticeCount);o.writeFloat(b.environmentRise);o.writeFloat(b.appliedSurgeRise);o.writeInt(b.shieldHits);o.writeInt(b.fullKind);o.writeFloat(b.fullAt);o.writeInt(b.fullRejections);val z=b.arcade;for(n in listOf(z.round,z.total,z.successful,z.destroyed,z.detached,z.largest,z.combo,z.bestCombo,z.rewards,z.rewardSerial,z.lastReward))o.writeInt(n);o.writeFloat(z.rewardAt);o.writeInt(z.stars);o.writeInt(z.earned);o.writeInt(z.bonusKind);o.writeFloat(z.bonusAt);val q=b.tricks;for(n in listOf(q.shotgun,q.fish,q.mine,q.reverse,q.freeze,q.snatch))o.writeInt(n);o.writeBoolean(q.armedShotgun);o.writeFloat(q.fishTime);o.writeFloat(q.fishX);o.writeInt(q.fishDir);for(n in listOf(q.mineTime,q.mineX,q.reverseTime,q.reverseImmune,q.freezeTime,q.freezeDebt,q.snatchImmune))o.writeFloat(n);o.writeInt(q.rejectionSerial);o.writeInt(q.rejectionCode);o.writeFloat(q.lastAmount);o.writeFloat(q.utilityCooldown);o.writeInt(q.aimEpoch);o.writeFloat(q.freezeImmune);o.writeInt(q.controlEpoch);o.writeInt(q.minePhase.ordinal);o.writeFloat(q.mineY);o.writeFloat(q.mineVelocity);o.writeFloat(q.mineAge);o.writeInt(q.dynamite);o.writeInt(q.meteor);o.writeBoolean(q.armedDynamite) }
        o.writeInt(s.cells.size);s.cells.forEach { o.writeInt(it.side);o.writeInt(it.row);o.writeInt(it.col);o.writeInt(it.color);o.writeFloat(it.descent);o.writeInt(it.supply) }
        o.writeInt(s.shots.size);s.shots.forEach { o.writeInt(it.owner);o.writeFloat(it.x);o.writeFloat(it.y);o.writeFloat(it.vx);o.writeFloat(it.vy);o.writeInt(it.color);o.writeBoolean(it.bomb);o.writeFloat(it.age);o.writeInt(it.dividerHits);o.writeFloat(it.launchX);o.writeInt(it.id);o.writeFloat(it.launchTime);o.writeBoolean(it.lightning);o.writeBoolean(it.dynamite);o.writeBoolean(it.resting) }
        o.writeInt(s.debris.size);s.debris.forEach { o.writeInt(it.side);o.writeFloat(it.x);o.writeFloat(it.y);o.writeFloat(it.vy);o.writeInt(it.color);o.writeBoolean(it.crate);o.writeFloat(it.waterAge);o.writeInt(it.item);o.writeFloat(it.vx);o.writeFloat(it.angle);o.writeFloat(it.spin);o.writeInt(it.id);o.writeInt(it.groupId);o.writeInt(it.responsible);o.writeBoolean(it.contactResolved) }
        o.writeInt(s.bursts.size);s.bursts.forEach { o.writeFloat(it.x);o.writeFloat(it.y);o.writeInt(it.color);o.writeFloat(it.ttl);o.writeInt(it.kind);o.writeInt(it.id) }
        for(list in listOf(s.hazards,s.pendingPunishments)){o.writeInt(list.size);list.forEach{h->o.writeInt(h.id);o.writeInt(h.side);o.writeInt(h.kind.ordinal);o.writeFloat(h.x);o.writeFloat(h.y);o.writeFloat(h.vy);o.writeFloat(h.angle);o.writeFloat(h.spin);o.writeFloat(h.warning);o.writeFloat(h.waterAge);o.writeBoolean(h.contacted);o.writeBoolean(h.bounced);o.writeInt(h.shotId);o.writeFloat(h.escapedAt);o.writeFloat(h.elapsed);o.writeBoolean(h.descentSent)}}
        o.writeInt(s.waterNotices.size);s.waterNotices.forEach{n->o.writeInt(n.side);o.writeInt(n.cause);o.writeInt(n.responsible);o.writeFloat(n.rise);o.writeFloat(n.at);o.writeInt(n.count);o.writeInt(n.groupId)}
        o.writeInt(s.rewards.size);s.rewards.forEach{r->o.writeInt(r.id);o.writeInt(r.owner);o.writeInt(r.kind);o.writeFloat(r.x);o.writeFloat(r.y);o.writeFloat(r.vx);o.writeFloat(r.vy);o.writeFloat(r.age);o.writeFloat(r.floating)}
        o.writeInt(s.lightningArcs.size);s.lightningArcs.forEach{a->o.writeInt(a.id);o.writeFloat(a.x);o.writeFloat(a.y);o.writeFloat(a.toX);o.writeFloat(a.toY);o.writeFloat(a.age);o.writeInt(a.beam)};o.writeBoolean(s.labCeiling);o.writeInt(s.itemEvents.size);s.itemEvents.forEach{ev->o.writeInt(ev.id);o.writeInt(ev.actor);o.writeInt(ev.target);o.writeInt(ev.kind);o.writeInt(ev.stage);o.writeFloat(ev.amount);o.writeFloat(ev.at)};o.writeFloat(s.flightScale);o.writeInt(s.fallEvents.size);s.fallEvents.forEach{ev->o.writeInt(ev.id);o.writeInt(ev.source);o.writeInt(ev.side);o.writeInt(ev.kind);o.writeInt(ev.stage);o.writeFloat(ev.at);o.writeInt(ev.outcome)};o.writeInt(s.meteors.size);s.meteors.forEach{m->o.writeInt(m.id);o.writeInt(m.side);o.writeFloat(m.x);o.writeInt(m.group);o.writeFloat(m.wait);o.writeFloat(m.y)}
    }
    private fun count(i:DataInputStream):Int = i.readInt().also { require(it in 0..4096) }
    fun state(i:DataInputStream):State {
        val time=i.readFloat();val winner=i.readInt();val round=i.readInt();val p1=i.readInt();val p2=i.readInt();val countdown=i.readFloat();val roundWinner=i.readInt();val practice=i.readBoolean();val pacing=MatchPacing.values()[i.readInt()]
        val b=MutableList(2){Boat(i.readFloat(),i.readFloat(),i.readInt(),i.readInt(),i.readInt(),i.readFloat(),i.readInt(),i.readFloat(),i.readInt(),i.readFloat(),i.readInt(),i.readInt(),i.readFloat(),i.readInt(),i.readInt(),i.readFloat(),i.readInt(),i.readInt(),i.readBoolean(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readFloat(),i.readInt(),LifePhase.values()[i.readInt()],i.readFloat(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readFloat(),i.readInt(),i.readBoolean(),i.readInt().also{require(Captains.valid(it))},i.readInt(),i.readFloat(),i.readFloat(),i.readInt(),i.readFloat(),i.readFloat(),i.readInt(),i.readInt(),i.readFloat(),i.readInt(),ArcadeScore(i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readFloat(),i.readInt(),i.readInt(),i.readInt(),i.readFloat()),Tricks(i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readBoolean(),i.readFloat(),i.readFloat(),i.readInt(),i.readFloat(),i.readFloat(),i.readFloat(),i.readFloat(),i.readFloat(),i.readFloat(),i.readFloat(),i.readInt(),i.readInt(),i.readFloat(),i.readFloat(),i.readInt(),i.readFloat(),i.readInt(),MinePhase.values()[i.readInt()],i.readFloat(),i.readFloat(),i.readFloat(),i.readInt(),i.readInt(),i.readBoolean()))}
        val cells=MutableList(count(i)){Cell(i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readFloat(),i.readInt())}
        val shots=MutableList(count(i)){Shot(i.readInt(),i.readFloat(),i.readFloat(),i.readFloat(),i.readFloat(),i.readInt(),i.readBoolean(),i.readFloat(),i.readInt(),i.readFloat(),i.readInt(),i.readFloat(),i.readBoolean(),i.readBoolean(),i.readBoolean())}
        val debris=MutableList(count(i)){Debris(i.readInt(),i.readFloat(),i.readFloat(),i.readFloat(),i.readInt(),i.readBoolean(),i.readFloat(),i.readInt(),i.readFloat(),i.readFloat(),i.readFloat(),i.readInt(),i.readInt(),i.readInt(),i.readBoolean())}
        val bursts=MutableList(count(i)){Burst(i.readFloat(),i.readFloat(),i.readInt(),i.readFloat(),i.readInt(),i.readInt())}
        fun hazards()=MutableList(count(i)){Hazard(i.readInt(),i.readInt(),HazardKind.values()[i.readInt()],i.readFloat(),i.readFloat(),i.readFloat(),i.readFloat(),i.readFloat(),i.readFloat(),i.readFloat(),i.readBoolean(),i.readBoolean(),i.readInt(),i.readFloat(),i.readFloat(),i.readBoolean())}
        val active=hazards();val pending=hazards()
        val notices=MutableList(count(i)){WaterNotice(i.readInt(),i.readInt(),i.readInt(),i.readFloat(),i.readFloat(),i.readInt(),i.readInt())};require(notices.size<=24&&notices.all{it.side in 0..1&&it.cause in 1..6&&it.responsible in -1..1&&it.rise.isFinite()&&it.at.isFinite()&&it.count>0})
        val rewards=MutableList(count(i)){Reward(i.readInt(),i.readInt(),i.readInt(),i.readFloat(),i.readFloat(),i.readFloat(),i.readFloat(),i.readFloat(),i.readFloat())};require(rewards.size<=24&&rewards.all{it.owner in 0..1&&it.kind in 0..1&&it.id>0}&&rewards.map{it.id}.distinct().size==rewards.size)
        val arcs=MutableList(count(i)){LightningArc(i.readInt(),i.readFloat(),i.readFloat(),i.readFloat(),i.readFloat(),i.readFloat(),i.readInt())};require(arcs.size<=64)
        val lab=i.readBoolean();val events=MutableList(count(i)){ItemEvent(i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readFloat(),i.readFloat())};require(events.size<=64&&events.all{it.id>0&&it.actor in 0..1&&it.target in 0..1&&Item.valid(it.kind)&&it.stage in ItemStage.values().indices&&it.amount.isFinite()&&it.at.isFinite()})
        val scale=i.readFloat().also{require(it==FLIGHT_SCALE||it==V027_FLIGHT_SCALE)};val falls=MutableList(count(i)){FallAudioEvent(i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readFloat(),i.readInt())};require(falls.size<=64&&falls.all{it.id>0&&it.source>0&&it.side in 0..1&&it.kind in -1 until HazardKind.values().size&&it.stage in FallAudioStage.values().indices&&it.at.isFinite()});val meteors=MutableList(count(i)){Meteor(i.readInt(),i.readInt(),i.readFloat(),i.readInt(),i.readFloat(),i.readFloat())};require(meteors.size<=6&&meteors.all{it.id>0&&it.side in 0..1&&it.x.isFinite()&&it.x in it.side*500f+30f..it.side*500f+470f&&it.wait.isFinite()&&it.wait>=0f&&it.y.isFinite()});return State(b,cells,shots,debris,bursts,time,winner,round,p1,p2,countdown,roundWinner,practice,pacing,active,pending,notices,rewards,arcs,lab,events,scale,falls,meteors)
    }
}
