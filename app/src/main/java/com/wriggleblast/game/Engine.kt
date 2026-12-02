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
const val G = 330f
const val BOAT_SPEED=190f
const val RELOAD_SECONDS = .85f
const val ITEM_CAP = 5
const val CRATE_FLOAT=4.5f
const val BOMB_RADIUS=78f
internal fun canRepair(state:State,side:Int):Boolean {val b=state.boats[side];return b.hp<100||(!state.practice&&b.water+b.waterSurge<454.9f)}
internal fun canTide(state:State,side:Int):Boolean {val b=state.boats[1-side];return b.water+b.waterSurge>112.1f}
internal fun canUseItem(state:State,side:Int,kind:Int):Boolean {val b=state.boats[side];return b.lives>0&&b.items(kind)>0&&b.reload<=0f&&when(kind){0->canFire(state,side);1->canTide(state,side);2->canRepair(state,side);else->false}}

data class Input(val move: Int = 0, val aim: Float = 90f, val charging: Boolean = false, val fire: Int = 0, val power: Float = .5f, val special: Int = 0, val weapon: Int = 0, val releaseAim:Float = -1f, val bombSelected:Boolean=false, val armedBomb:Boolean=false)
data class Boat(var x: Float, var water: Float = 440f, var hp: Int = 100, var ammo: Int = 0, var next: Int = 1, var aim: Float = 90f, var bombs:Int = 0, var charge: Float = 0f, var lives: Int = 2, var invuln: Float = 0f, var tides:Int = 0, var heals:Int = 0, var reload:Float = 0f, var lastPickup:Int = -1, var pickupSerial:Int = 0, var waterSurge:Float=0f, var lastUse:Int=-1, var useSerial:Int=0, var bombSelected:Boolean=false, var seenFire:Int=0, var seenSpecial:Int=0, var impactSerial:Int=0, var impactKind:Int=-1, var matchCount:Int=0, var detachedCount:Int=0) {
    val charges get()=bombs+tides+heals
    fun items(kind:Int)=when(kind){0->bombs;1->tides;2->heals;else->0}
    fun collect(kind:Int):Boolean {if(kind !in 0..2||charges>=ITEM_CAP)return false;when(kind){0->bombs++;1->tides++;2->heals++};lastPickup=kind;pickupSerial++;return true}
    fun spend(kind:Int):Boolean {if(items(kind)<=0)return false;when(kind){0->bombs--;1->tides--;2->heals--};return true}
}
data class Cell(val side: Int, val row: Int, val col: Int, var color: Int) {
    val x: Float get() = side * 500 + 50 + col * 37 + (row % 2) * 18.5f
    val y: Float get() = 65 + row * 32f
}
data class Shot(val owner: Int, var x: Float, var y: Float, var vx: Float, var vy: Float, val color: Int, val bomb: Boolean = false, var age: Float = 0f)
data class Debris(val side: Int, var x: Float, var y: Float, var vy: Float, val color: Int, val crate: Boolean = false, var waterAge:Float = -1f, val item:Int = 0)
data class Burst(val x: Float, val y: Float, val color: Int, var ttl: Float = .38f, val kind:Int=0)
data class State(val boats: MutableList<Boat>, val cells: MutableList<Cell>, val shots: MutableList<Shot> = mutableListOf(), val debris: MutableList<Debris> = mutableListOf(), val bursts: MutableList<Burst> = mutableListOf(), var time: Float = 0f, var winner: Int = -1, var round: Int = 1, var p1Wins: Int = 0, var p2Wins: Int = 0, var countdown: Float = 0f, var roundWinner: Int = -1, val practice:Boolean=false) {
    val gateOpen get() = time % 10f >= 5f
}
fun canFire(state:State,side:Int):Boolean = state.boats[side].reload<=0f&&state.boats[side].lives>0&&state.shots.none{it.owner==side}

class Engine(seed: Int = Random.nextInt(), private val bestOf:Int=1, private val practice:Boolean=false) {
    private val rng = Random(seed)
    val state = State(mutableListOf(Boat(250f), Boat(750f)), mutableListOf(),practice=practice)
    internal val lastImpact=arrayOfNulls<Forecast>(2)
    internal val lastPrediction=arrayOfNulls<Forecast>(2)
    internal var flightObserver:((Shot)->Unit)?=null
    private val lastFire = IntArray(2)
    private val lastSpecial = IntArray(2)
    private val velocity = FloatArray(2)
    private var nextPressure = 19f
    private val bot = TacticalBot(Random(seed xor 0x4C414E))
    private var nextRoundIn=0f
    private val targetWins=(bestOf.coerceIn(1,5)+1)/2
    init { for (s in 0..1) { populate(s); state.boats[s].ammo = rng.nextInt(COLORS); state.boats[s].next = rng.nextInt(COLORS) }; if(bestOf>1&&!practice)state.countdown=3f; if(practice){val b=state.boats[0];b.bombs=1;b.tides=1;b.heals=1;b.hp=65;state.debris+=Debris(0,345f,260f,0f,0,true,item=0);state.debris+=Debris(0,120f,290f,0f,0,true,item=2)} }
    private fun populate(side: Int) {
        for (r in 0..3) for(c in 0 until COLS) if (!(r == 3 && rng.nextFloat() < .18f)) {
            state.cells += Cell(side,r,c, (c / 2 + r / 2 + side + rng.nextInt(2)) % COLORS)
        }
    }
    // Consume pending edge-triggered actions without advancing a paused simulation.
    private fun acknowledge(s:Int,i:Input){lastFire[s]=i.fire;lastSpecial[s]=i.special;state.boats[s].seenFire=i.fire;state.boats[s].seenSpecial=i.special}
    internal fun discardInputs(inputs:List<Input>){
        for(s in 0..1){acknowledge(s,inputs[s]);velocity[s]=0f;state.boats[s].charge=0f}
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
        // Launch from the last completed authoritative snapshot, before moving boats/water.
        for(s in 0..1){val b=state.boats[s];val i=inputs[s]
            if(i.fire!=lastFire[s]){lastFire[s]=i.fire;b.seenFire=i.fire;if(canFire(state,s)&&i.power.isFinite()&&i.power in 0f..1f&&i.aim.isFinite()&&(!i.bombSelected||b.spend(0))){launch(s,i.power,i.bombSelected,if(i.releaseAim in 12f..168f)i.releaseAim else i.aim.coerceIn(12f,168f));if(i.bombSelected){b.lastUse=0;b.useSerial++};b.reload=RELOAD_SECONDS+t}}
        }
        state.time += t
        for (s in 0..1) {
            val b = state.boats[s]; val i = inputs[s]
            b.reload = (b.reload-t).coerceAtLeast(0f); b.invuln = (b.invuln-t).coerceAtLeast(0f)
            val desired=i.move.coerceIn(-1,1)*BOAT_SPEED
            val acceleration=if(i.move==0||desired*velocity[s]<0f)3500f else 2400f
            velocity[s]+=(desired-velocity[s]).coerceIn(-acceleration*t,acceleration*t)
            val lo=s*500+30f;val hi=s*500+470f
            b.x=(b.x+velocity[s]*t).coerceIn(lo,hi)
            if((b.x==lo&&velocity[s]<0f)||(b.x==hi&&velocity[s]>0f))velocity[s]=0f
            b.aim = if (i.aim.isFinite()) i.aim.coerceIn(12f,168f) else 90f
            b.charge=if(i.charging&&canFire(state,s)) (if(i.power.isFinite())i.power.coerceIn(0f,1f)else .68f) else 0f
            b.bombSelected=i.armedBomb&&b.bombs>0&&canFire(state,s)
            b.water=FlightPhysics.waterAfter(b.water,state.time,t,practice)
            val shift=FlightPhysics.surgeStep(b.waterSurge,t);b.water=(b.water+shift).coerceIn(112f,455f);b.waterSurge-=shift
            if(!practice&&state.cells.none { it.side==s }) populate(s)
            if(state.cells.any { it.side==s && abs(it.x-b.x)<TILE_RADIUS+20 && abs(it.y-(b.water-14))<TILE_RADIUS+24 }) damage(s,20)
            if(b.water<=135) damage(s,12)
        }
        for(s in 0..1){val b=state.boats[s];val i=inputs[s]
            if(i.special!=lastSpecial[s]){
                lastSpecial[s]=i.special;b.seenSpecial=i.special
                if(i.weapon in 1..2&&canUseItem(state,s,i.weapon)&&b.spend(i.weapon)){
                    b.lastUse=i.weapon;b.useSerial++;b.reload=RELOAD_SECONDS
                    if(i.weapon==1){val rival=state.boats[1-s];rival.waterSurge=(rival.water+rival.waterSurge-35f).coerceAtLeast(112f)-rival.water;burst(rival.x,rival.water,3,4)}
                    else{b.hp=(b.hp+30).coerceAtMost(100);if(!practice)b.waterSurge=(b.water+b.waterSurge+22f).coerceAtMost(455f)-b.water;burst(b.x,b.water-20,1,5)}
                }
            }
        }
        // Periodic ceiling pressure creates a tactical clock independent of missed shots.
        if(!practice&&state.time>=nextPressure) {
            nextPressure += (19f-state.time/70f).coerceAtLeast(9f)
            for(s in 0..1) {
                val old=state.cells.filter {it.side==s};state.cells.removeAll(old.toSet())
                // Shift by two staggered rows to preserve adjacency; the two new rows anchor the grid.
                old.forEach { if(it.row+2<ROWS) state.cells+=it.copy(row=it.row+2) else state.debris+=Debris(s,it.x,it.y,0f,it.color) }
                for(row in 0..1) for(col in 0 until COLS) state.cells+=Cell(s,row,col,(col/2+row+s+rng.nextInt(2))%COLORS)
            }
        }
        val shotIter=state.shots.iterator()
        while(shotIter.hasNext()) {
            val p=shotIter.next()
            FlightPhysics.advance(p,t,state.gateOpen)
            val side=if(p.x<500)0 else 1
            flightObserver?.invoke(p)
            val b=state.boats[side];val collision=FlightPhysics.collision(p,state.cells,state.boats[0].x,state.boats[1].x,state.boats[0].water,state.boats[1].water)
            if(collision!=null){
                val hit=if(collision==HitKind.CELL)FlightPhysics.hitCell(p,state.cells)else null
                lastImpact[p.owner]=Forecast(collision,hit?.side?:side,p.x,p.y,p.age,hit?.copy())
                when(collision){
                    HitKind.CELL->impact(p,checkNotNull(hit))
                    HitKind.BOAT->{recordImpact(p.owner,4);damage(side,if(p.bomb)42 else 26);burst(p.x,p.y,p.color,if(p.bomb)2 else 0)}
                    HitKind.WATER->{recordImpact(p.owner,3);if(!practice)b.water=(b.water-if(side==p.owner)4f else 8f).coerceAtLeast(112f);burst(p.x,b.water,4,3)}
                    HitKind.LOST->recordImpact(p.owner,3)
                };shotIter.remove()
            }
        }

        val di=state.debris.iterator()
        while(di.hasNext()) {
            val d=di.next();val b=state.boats[d.side]
            if(d.waterAge<0f){
                // Falling objects have their own slower gravity; projectiles are unchanged.
                d.vy=(d.vy+(if(d.crate)72f else 155f)*t).coerceAtMost(if(d.crate)105f else 190f)
                d.y+=d.vy*t
                if(abs(d.x-b.x)<34&&abs(d.y-(b.water-15))<23&&b.lives>0){
                    if(!d.crate){damage(d.side,16);di.remove();continue}
                    if(b.collect(d.item)){burst(d.x,d.y,d.item,6);di.remove();continue}
                }
                if(d.y>=b.water){
                    d.waterAge=0f;d.y=b.water;d.vy=0f
                    if(!practice&&!d.crate)b.water=(b.water-1.8f).coerceAtLeast(112f)
                    burst(d.x,b.water,4,3)
                }
            }else{
                d.waterAge+=t
                // Wooden supply crates float for a few seconds, then gradually sink.
                if(d.crate&&d.waterAge<CRATE_FLOAT){
                    d.y=b.water-3f+sin(d.waterAge*5f)*2f
                    if(abs(d.x-b.x)<40&&b.lives>0&&b.collect(d.item)){burst(d.x,d.y,d.item,6);di.remove()}
                }else{
                    val age=d.waterAge-(if(d.crate)CRATE_FLOAT else 0f)
                    d.y=b.water+age*(if(d.crate)30f else 48f)
                    if(age>=1.15f||d.y>HEIGHT+20f)di.remove()
                }
            }
        }
        state.bursts.forEach { it.ttl-=t }; state.bursts.removeAll { it.ttl<=0 }
        val result=if(state.boats.all { it.lives<=0 })2 else if(state.boats[0].lives<=0)1 else if(state.boats[1].lives<=0)0 else -1
        if(result!=-1){
            if(result==0)state.p1Wins++ else if(result==1)state.p2Wins++
            if(bestOf==1||state.p1Wins>=targetWins||state.p2Wins>=targetWins)state.winner=result
            else { state.roundWinner=result; nextRoundIn=2.2f }
        }
    }
    private fun resetRound(){
        state.round++;state.roundWinner=-1;state.time=0f;state.countdown=3f;nextPressure=19f
        state.cells.clear();state.shots.clear();state.debris.clear();state.bursts.clear()
        for(s in 0..1){state.boats[s]=Boat(s*500+250f,ammo=rng.nextInt(COLORS),next=rng.nextInt(COLORS),seenFire=lastFire[s],seenSpecial=lastSpecial[s]);populate(s);velocity[s]=0f}
    }
    private fun launch(side:Int,power:Float,bomb:Boolean,aim:Float=state.boats[side].aim) {
        val b=state.boats[side]
        if(practice){lastPrediction[side]=Ballistics.trace(state,side,aim,power,bomb=bomb);lastImpact[side]=null}
        state.shots+=FlightPhysics.create(side,b.x,b.water,aim,power,if(bomb)GRAY else b.ammo,bomb)
        if(!bomb) { b.ammo=b.next; val available=state.cells.filter{it.side==side&&it.color!=GRAY}.map{it.color}.distinct(); b.next=if(available.isEmpty())rng.nextInt(COLORS)else available[rng.nextInt(available.size)] }
    }
    private fun damage(side:Int,amount:Int) {
        val b=state.boats[side]; if(practice||b.invuln>0 || b.lives<=0) return
        b.hp=(b.hp-amount).coerceAtLeast(0); b.invuln=.8f; burst(b.x,b.water-15,0)
        if(b.hp==0) { b.lives--; if(b.lives>0) { b.hp=100; b.water=440f; b.waterSurge=0f; b.x=side*500+250f; b.invuln=2f } }
    }
    private fun burst(x:Float,y:Float,c:Int,kind:Int=0) { state.bursts+=Burst(x,y,c,if(kind==2).55f else if(kind in 4..6).7f else .38f,kind) }
    private fun neighbors(c:Cell):List<Cell> = state.cells.filter { it.side==c.side && it!==c && (it.x-c.x).pow(2)+(it.y-c.y).pow(2)<40f.pow(2) }
    private fun flood(start:List<Cell>, allowed:(Cell)->Boolean):Set<Cell> {
        val found=linkedSetOf<Cell>(); val q=ArrayDeque<Cell>(); start.forEach { if(allowed(it) && found.add(it)) q.add(it) }
        while(q.isNotEmpty()) for(n in neighbors(q.removeFirst())) if(allowed(n)&&found.add(n)) q.add(n)
        return found
    }
    private fun recordImpact(side:Int,kind:Int,matched:Int=0,detached:Int=0){val b=state.boats[side];b.impactSerial++;b.impactKind=kind;b.matchCount=matched;b.detachedCount=detached}
    internal fun impact(p:Shot,hit:Cell) {
        burst(hit.x,hit.y,p.color,if(p.bomb)2 else if(hit.color==p.color&&hit.color!=GRAY)0 else 1)
        val area=state.cells.filter { it.side==hit.side && (it.x-hit.x).pow(2)+(it.y-hit.y).pow(2)<(if(p.bomb) BOMB_RADIUS else 44f).pow(2) }
        if(p.bomb || (hit.color==p.color && hit.color!=GRAY)) {
            val removed=if(p.bomb) area.toSet() else flood(listOf(hit)){it.color==p.color}
            removed.forEach { burst(it.x,it.y,it.color) }
            // One readable reward for a substantial clear, not a random shower of tiny crates.
            if(state.debris.count{it.crate&&it.side==hit.side}<3&&(removed.size>=4||rng.nextFloat()<.24f)){
                val supply=removed.maxByOrNull{it.y}?:hit
                state.debris+=Debris(supply.side,supply.x,supply.y,0f,supply.color,true,item=rng.nextInt(3))
            }
            state.cells.removeAll(removed)
            val attached=flood(state.cells.filter { it.side==hit.side && it.row==0 }){true}
            val loose=state.cells.filter { it.side==hit.side && it !in attached }
            loose.forEach { state.debris+=Debris(it.side,it.x,it.y,0f,it.color) }; state.cells.removeAll(loose.toSet());recordImpact(p.owner,if(p.bomb)2 else 0,removed.size,loose.size)
        } else {area.forEach { val color=if(hit.side!=p.owner) GRAY else p.color;if(it.color!=color){it.color=color;burst(it.x,it.y,color,1)} };recordImpact(p.owner,1)}
    }
    fun cpu(dt:Float, difficulty:BotDifficulty=BotDifficulty.NORMAL):Input = if(state.countdown>0f||state.roundWinner!=-1||state.winner!=-1)bot.idle() else bot.update(state,dt,difficulty)
}

object Wire {
    fun input(out:DataOutputStream,i:Input) { out.writeInt(i.move);out.writeFloat(i.aim);out.writeBoolean(i.charging);out.writeInt(i.fire);out.writeFloat(i.power);out.writeInt(i.special);out.writeInt(i.weapon);out.writeFloat(i.releaseAim);out.writeBoolean(i.bombSelected);out.writeBoolean(i.armedBomb) }
    fun input(i:DataInputStream)=Input(i.readInt(),i.readFloat(),i.readBoolean(),i.readInt(),i.readFloat(),i.readInt(),i.readInt(),i.readFloat(),i.readBoolean(),i.readBoolean())
    fun state(o:DataOutputStream,s:State) {
        o.writeFloat(s.time);o.writeInt(s.winner);o.writeInt(s.round);o.writeInt(s.p1Wins);o.writeInt(s.p2Wins);o.writeFloat(s.countdown);o.writeInt(s.roundWinner)
        s.boats.forEach { b-> o.writeFloat(b.x);o.writeFloat(b.water);o.writeInt(b.hp);o.writeInt(b.ammo);o.writeInt(b.next);o.writeFloat(b.aim);o.writeInt(b.bombs);o.writeFloat(b.charge);o.writeInt(b.lives);o.writeFloat(b.invuln);o.writeInt(b.tides);o.writeInt(b.heals);o.writeFloat(b.reload);o.writeInt(b.lastPickup);o.writeInt(b.pickupSerial);o.writeFloat(b.waterSurge);o.writeInt(b.lastUse);o.writeInt(b.useSerial);o.writeBoolean(b.bombSelected);o.writeInt(b.seenFire);o.writeInt(b.seenSpecial);o.writeInt(b.impactSerial);o.writeInt(b.impactKind);o.writeInt(b.matchCount);o.writeInt(b.detachedCount) }
        o.writeInt(s.cells.size);s.cells.forEach { o.writeInt(it.side);o.writeInt(it.row);o.writeInt(it.col);o.writeInt(it.color) }
        o.writeInt(s.shots.size);s.shots.forEach { o.writeInt(it.owner);o.writeFloat(it.x);o.writeFloat(it.y);o.writeFloat(it.vx);o.writeFloat(it.vy);o.writeInt(it.color);o.writeBoolean(it.bomb);o.writeFloat(it.age) }
        o.writeInt(s.debris.size);s.debris.forEach { o.writeInt(it.side);o.writeFloat(it.x);o.writeFloat(it.y);o.writeFloat(it.vy);o.writeInt(it.color);o.writeBoolean(it.crate);o.writeFloat(it.waterAge);o.writeInt(it.item) }
        o.writeInt(s.bursts.size);s.bursts.forEach { o.writeFloat(it.x);o.writeFloat(it.y);o.writeInt(it.color);o.writeFloat(it.ttl);o.writeInt(it.kind) }
    }
    private fun count(i:DataInputStream):Int = i.readInt().also { require(it in 0..4096) }
    fun state(i:DataInputStream):State {
        val time=i.readFloat();val winner=i.readInt();val round=i.readInt();val p1=i.readInt();val p2=i.readInt();val countdown=i.readFloat();val roundWinner=i.readInt()
        val b=MutableList(2){Boat(i.readFloat(),i.readFloat(),i.readInt(),i.readInt(),i.readInt(),i.readFloat(),i.readInt(),i.readFloat(),i.readInt(),i.readFloat(),i.readInt(),i.readInt(),i.readFloat(),i.readInt(),i.readInt(),i.readFloat(),i.readInt(),i.readInt(),i.readBoolean(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readInt(),i.readInt())}
        val cells=MutableList(count(i)){Cell(i.readInt(),i.readInt(),i.readInt(),i.readInt())}
        val shots=MutableList(count(i)){Shot(i.readInt(),i.readFloat(),i.readFloat(),i.readFloat(),i.readFloat(),i.readInt(),i.readBoolean(),i.readFloat())}
        val debris=MutableList(count(i)){Debris(i.readInt(),i.readFloat(),i.readFloat(),i.readFloat(),i.readInt(),i.readBoolean(),i.readFloat(),i.readInt())}
        val bursts=MutableList(count(i)){Burst(i.readFloat(),i.readFloat(),i.readInt(),i.readFloat(),i.readInt())}
        return State(b,cells,shots,debris,bursts,time,winner,round,p1,p2,countdown,roundWinner)
    }
}
