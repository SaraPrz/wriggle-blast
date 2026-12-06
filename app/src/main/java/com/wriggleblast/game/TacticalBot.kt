package com.wriggleblast.game

import kotlin.math.*
import kotlin.random.Random

enum class BotDifficulty(val pause:Float,val aimRate:Float,val error:Float,val greed:Float) {
    EASY(2.4f,65f,10f,.25f), NORMAL(.65f,110f,5f,.8f), HARD(.32f,145f,4.1f,1.25f)
}
internal enum class HitKind { CELL, BOAT, WATER, LOST, ESCAPED, DETONATED }
internal data class Forecast(val kind:HitKind,val side:Int,val x:Float,val y:Float,val seconds:Float,val cell:Cell?=null,val lightningPath:List<Cell> = emptyList())
internal data class FlightPoint(val x:Float,val y:Float)
internal data class ShotPlan(val aim:Float,val power:Float,val score:Float,val hit:Forecast)

/** Forecast uses the same discrete gravity, wall and gate rules as the authoritative engine. */
internal object Ballistics {
    fun trace(state:State,owner:Int,aim:Float,power:Float,delay:Float=0f,origin:Float=state.boats[owner].x,points:MutableList<FlightPoint>?=null,pointStride:Int=1,bomb:Boolean=false,lightning:Boolean=false,shotgun:Boolean=false,dynamite:Boolean=false):Forecast {
        if(lightning||shotgun)return StraightAttack.trace(state,owner,aim,power,lightning,points,time=state.time+delay,origin=origin)
        val b=state.boats[owner]
        val p=FlightPhysics.create(owner,origin,b.water,aim,power,if(bomb)GRAY else b.ammo,bomb,launchTime=state.time+delay,scale=state.flightScale,w0=state.boats[0].water,w1=state.boats[1].water).copy(dynamite=dynamite)
        val dt=FlightPhysics.DT
        var time=state.time+delay
        val anchors=IntArray(2){Ceiling.anchor(state.ceilingFor(it))};var forecastCells:List<Cell> = state.cells
        val offsets=FloatArray(2)
        var expanded:MutableList<Cell>?=null
        var w0=state.boats[0].water;var w1=state.boats[1].water
        var surge0=state.boats[0].waterSurge;var surge1=state.boats[1].waterSurge
        val x0=if(owner==0)origin else state.boats[0].x
        val x1=if(owner==1)origin else state.boats[1].x
        points?.add(FlightPoint(p.x,p.y))
        for(i in 1..361){
            time+=dt
            val oldW0=w0;val oldW1=w1
            w0=FlightPhysics.waterAfter(w0,time,dt,state.practice,state.pacing);w1=FlightPhysics.waterAfter(w1,time,dt,state.practice,state.pacing)
            surge0=(w0+surge0).coerceIn(112f,455f)-w0;surge1=(w1+surge1).coerceIn(112f,455f)-w1
            val d0=FlightPhysics.surgeStep(surge0,dt);val d1=FlightPhysics.surgeStep(surge1,dt);w0=(w0+d0).coerceIn(112f,455f);w1=(w1+d1).coerceIn(112f,455f);surge0-=d0;surge1-=d1
            for(side in 0..1){offsets[side]=state.ceilingFor(side,time);val nextAnchor=Ceiling.anchor(offsets[side])
                if(nextAnchor<anchors[side]){val list=expanded?:state.cells.toMutableList().also{expanded=it;forecastCells=it};while(anchors[side]>nextAnchor){anchors[side]-=2;Ceiling.pair(list,anchors[side],offsets[side],state.round,side)}}}
            val kind=FlightPhysics.advanceCollision(p,dt,time,forecastCells,x0,x1,w0,w1,state.boats[0].active,state.boats[1].active,offsets,scale=state.flightScale,startW0=oldW0,startW1=oldW1)
            if(i%pointStride.coerceAtLeast(1)==0||kind!=null)points?.add(FlightPoint(p.x,p.y))
            if(kind!=null){
                val cell=if(kind==HitKind.CELL)FlightPhysics.hitCell(p,forecastCells,descentBySide=offsets)else null
                val hit=cell?.copy(descent=offsets[cell.side])
                return Forecast(kind,cell?.side?:if(p.x<500f)0 else 1,p.x,p.y,p.age,hit)
            }
        }
        return Forecast(HitKind.LOST,owner,p.x,p.y,p.age)
    }
}
internal class TacticalBot(private val rng:Random) {
    internal class Stats{val opportunities=HashSet<Int>();var attempts=0;var abandoned=0;var supplyPlans=0}
    val stats=Stats()
    private var easyRound=-1
    private var easyNext=6f
    private var easyMoveUntil=0f
    private var aim=90f
    private var fire=0
    private var special=0
    private var weapon=0
    private var plan:ShotPlan?=null
    private var charge=0f
    private var pause=.65f
    private var aimWait=0f
    private var move=0
    private var moveClock=0f
    private var difficulty=BotDifficulty.NORMAL
    private var lastLife=2
    private var committedMove=0f
    private var plannedX=750f
    private var searchIndex=0
    private var searchBest:ShotPlan?=null
    private var searchGroups:Map<Cell,Int> = emptyMap()
    private var searchAmmo=-1
    private var searchX=0f
    private var searchState:State?=null
    private val searchPowers=floatArrayOf(.15f,.35f,.55f,.78f,1f)
    private fun resetSearch(){searchIndex=0;searchBest=null;searchGroups=emptyMap();searchAmmo=-1;searchState=null}
    // Spread the 65 forecasts over simulation ticks instead of blocking the UI for all of them.
    private fun incrementalChoice(state:State,level:BotDifficulty):ShotPlan?{
        val b=state.boats[1]
        if(searchIndex==0||searchAmmo!=b.ammo||abs(b.x-searchX)>100f){resetSearch();searchAmmo=b.ammo;searchX=b.x;searchState=State(state.boats.map{it.copy(tricks=it.tricks.copy())}.toMutableList(),state.cells.map{it.copy()}.toMutableList(),time=state.time,round=state.round,practice=state.practice,pacing=state.pacing,labCeiling=state.labCeiling);val snapshot=checkNotNull(searchState);searchGroups=snapshot.cells.filter{it.side==1&&it.color==b.ammo}.associateWith{group(it,snapshot.cells)}}
        val snapshot=checkNotNull(searchState)
        repeat(4){
            if(searchIndex<65){
                val a=(18+12*(searchIndex/5)).toFloat();val power=searchPowers[searchIndex%5];searchIndex++
                val f=Ballistics.trace(snapshot,1,a,power,delay=.36f+abs(a-aim)/level.aimRate)
                val s=score(snapshot,1,f,searchGroups,false)-abs(a-aim)*.023f+rng.nextFloat()*(if(level==BotDifficulty.EASY)8f else 2.4f)
                if(searchBest==null||s>searchBest!!.score)searchBest=ShotPlan(a,power,s,f)
            }
        }
        if(searchIndex<65)return null
        val result=searchBest;resetSearch();return result?.let{it.copy(hit=Ballistics.trace(state,1,it.aim,it.power,delay=.36f+abs(it.aim-aim)/level.aimRate))}
    }
    private fun group(c:Cell,cells:List<Cell>):Int{
        val queue=ArrayDeque<Cell>();val seen=HashSet<Cell>();queue.add(c);seen.add(c)
        while(queue.isNotEmpty()){val a=queue.removeFirst();for(b in cells)if(b.side==a.side&&b.color==a.color&&b !in seen){
            val dx=a.x-b.x;val dy=a.y-b.y;if(dx*dx+dy*dy<1600f){seen.add(b);queue.add(b)}
        }}
        return seen.size
    }
    private fun score(state:State,side:Int,f:Forecast,groups:Map<Cell,Int>,bomb:Boolean):Float{
        val b=state.boats[side];val rival=state.boats[1-side]
        return when(f.kind){
            HitKind.BOAT -> if(f.side==side)-48f else if(rival.invuln>f.seconds)2f else 38f*difficulty.greed+(100-rival.hp)*(if(difficulty==BotDifficulty.HARD).24f else .12f)
            HitKind.WATER -> if(f.side==side)-16f else -8f
            HitKind.LOST, HitKind.ESCAPED -> -20f
            HitKind.DETONATED -> if(f.side==side)12f else -5f
            HitKind.CELL -> {
                val c=f.cell!!;val n=groups.entries.firstOrNull{it.key.side==c.side&&it.key.row==c.row&&it.key.col==c.col}?.value?:1
                val nearby=state.cells.count{it.side==c.side&&abs(it.x-c.x)<55f&&abs(it.y-c.y)<55f}
                val pressure=((c.y+65f-b.water)*.15f).coerceIn(0f,16f)
                when{
                    c.side==side && bomb -> 8f+nearby*2.6f+pressure
                    c.side==side && c.color==b.ammo -> 11f+n*3.1f+pressure+(if(c.row<=Ceiling.anchor(state.ceilingFor(side))+1)4f else 0f)+(if(difficulty==BotDifficulty.HARD){val under=state.cells.count{it.side==side&&it.row>c.row&&abs(it.x-c.x)<55f};min(under,6)*1.8f+(if(Item.valid(c.supply)&&b.mysteryRoom())9f else 0f)}else 0f)
                    c.side==side -> 1.5f+nearby*.8f+if(c.color==GRAY)2f else 0f
                    bomb || c.color==b.ammo -> -4f // usually helps the rival clear their ceiling
                    else -> (7f+nearby*1.1f)*difficulty.greed
                }
            }
        }-f.seconds*.9f
    }
    internal fun choose(state:State,side:Int=1,level:BotDifficulty=BotDifficulty.NORMAL):ShotPlan{
        difficulty=level
        val b=state.boats[side];val groups=state.cells.filter{it.side==side&&it.color==b.ammo}.associateWith{group(it,state.cells)}
        val powers=floatArrayOf(.15f,.35f,.55f,.78f,1f)
        var best:ShotPlan?=null
        for(a in 18..162 step 12)for(p in powers){
            val af=a.toFloat()
            val f=Ballistics.trace(state,side,af,p,delay=.36f+abs(af-aim)/level.aimRate)
            val s=score(state,side,f,groups,false)-abs(af-aim)*.023f+rng.nextFloat()*(if(level==BotDifficulty.EASY)8f else 2.4f)
            if(best==null||s>best.score)best=ShotPlan(af,p,s,f)
        }
        return checkNotNull(best)
    }
    private fun interceptTime(y:Float,vy:Float,water:Float,gravity:Float=FallingMotion.BLOCK_GRAVITY):Float{
        val d=(water-17f-y).coerceAtLeast(0f)
        return ((-vy+sqrt(vy*vy+2*gravity*d))/gravity).coerceAtLeast(0f)
    }
    internal fun safeMove(state:State,side:Int=1,previous:Int=0,perceiveShots:Boolean=true):Int {
        val b=state.boats[side];val lo=side*500f+35f;val hi=side*500f+465f
        // Evaluate positions reachable in about half a second, not teleports.
        var best=0;var bestValue=Float.NEGATIVE_INFINITY
        for(dir in -1..1){
            val speed=b.tricks.speed();val actualDir=b.tricks.movement(dir);val x=MineObstacle.resolve(b.tricks,b.x,(b.x+actualDir*speed*.495f).coerceIn(lo,hi),lo,hi);var value=if(dir==0)3f else -2f
            if(dir==previous&&dir!=0)value+=2f
            if(dir!=0&&previous!=0&&dir!=previous)value-=4f
            for(d in state.debris){if(d.side!=side||d.waterAge>=0f&&(!d.crate||d.waterAge>=CRATE_FLOAT))continue
                val t=if(d.waterAge>=0f).4f else interceptTime(d.y,d.vy,b.water,FallingMotion.gravity(d.crate));if(t>1.6f)continue
                val at=MineObstacle.resolve(b.tricks,b.x,(b.x+actualDir*speed*t).coerceIn(lo,hi),lo,hi);val distance=abs(at-d.x)
                if(d.crate&&b.mysteryRoom()){
                    val toward=(d.x-b.x)*actualDir>0f
                    val reachable=if(toward)(abs(d.x-b.x)-speed*t).coerceAtLeast(0f)else distance
                    value+=(38f-reachable*.24f).coerceAtLeast(0f)/(1f+t)*(if(difficulty==BotDifficulty.HARD)1.3f else 1f)
                }
                else if(!d.crate&&distance<46f){value-=55f/(.25f+t)}
            }
            for(h in state.hazards)if(h.side==side&&h.kind.damage>0&&h.waterAge<0f&&h.warning<.8f&&h.y>b.water-180f&&abs(x-h.x)<h.kind.radius+30f)value-=45f
            for(m in state.meteors)if(m.side==side&&m.wait<.9f&&abs(x-m.x)<METEOR_RADIUS+14f&&MeteorStrike.impactY(state,m)>=b.water-8f)value-=56f
            if(perceiveShots)for(s in state.shots){if(s.owner==side||s.age<(if(difficulty==BotDifficulty.HARD).22f else .45f))continue
                for(k in 1..(if(difficulty==BotDifficulty.HARD)6 else 4)){val t=k*.075f;val xx=s.x+s.vx*t;val yy=s.y+s.vy*t+.5f*FlightPhysics.gravity(state.flightScale)*t*t;val at=(b.x+actualDir*speed*t).coerceIn(lo,hi)
                    if(abs(xx-at)<38f&&abs(yy-(b.water-17f))<35f){value-=40f;break}
                }
            }
            val q=b.tricks;if(q.fishTime in .001f..4.2f&&abs(x-q.fishX)<50f)value-=32f;if(q.minePhase==MinePhase.FLOATING&&abs(x-q.mineX)<MINE_CONTACT+8f)value-=45f;if(q.minePhase==MinePhase.TRIGGERED&&abs(x-q.mineX)<MINE_RADIUS+12f)value-=90f
            for(c in state.cells)if(c.side==side&&c.y+65f>b.water&&abs(c.x-x)<48f)value-=12f
            value-=abs(x-(side*500f+250f))*.012f
            if(value>bestValue){bestValue=value;best=dir}
        }
        return best
    }
    private fun exposedMeteorLane(state:State,target:Int):Boolean {
        val boat=state.boats[target]
        return MeteorStrike.lanes(target,boat.x).any { x ->
            val m=Meteor(0,target,x,0,0f)
            MeteorStrike.impactY(state,m)>=boat.water-8f && abs(x-boat.x)<METEOR_RADIUS
        }
    }
    fun idle():Input {easyCrateId=0;easyCollectUntil=0f;resetSearch();plan=null;charge=0f;pause=.45f;move=0;committedMove=0f;return Input(0,aim,false,fire,.5f,special,weapon)}
    private var easyPickupSeen=0
    private var easyCrateId=0
    private var easyCollectUntil=0f
    private var easyNextCollect=0f
    private var easyBomb=false
    private var easyOffenseAt=14f
    private fun easyChoice(state:State):ShotPlan? {
        val b=state.boats[1];var best:ShotPlan?=null
        val attack=state.time>=easyOffenseAt && rng.nextFloat()<.55f && state.boats[0].hp>45
        for(angle in (if(attack)floatArrayOf(24f,46f,68f,90f,112f,124f,134f,145f,156f,166f)else floatArrayOf(24f,46f,68f,90f,112f,134f,156f)))for(power in floatArrayOf(.42f,.62f,.80f,.98f)){
            val f=Ballistics.trace(state,1,angle,power,delay=.65f+abs(angle-aim)/82f)
            val c=f.cell
            val value=when{
                f.side==1&&c!=null&&c.color==b.ammo->12f+state.cells.count{it.side==1&&it.color==c.color&&abs(it.x-c.x)<55f&&abs(it.y-c.y)<55f}*1.1f+(if(c.supply>=0&&b.mysteryRoom())7f else 0f)
                f.side==1&&c!=null->4f
                attack&&f.side==0&&f.kind==HitKind.BOAT&&state.boats[0].invuln<=f.seconds->34f
                attack&&f.side==0&&c!=null&&c.color!=b.ammo->16f
                else->-20f
            }+rng.nextFloat()*5f-f.seconds
            if(value>0f&&(best==null||value>best.score))best=ShotPlan(angle,power,value,f)
        }
        if(Item.valid(best?.hit?.cell?.supply?:-1))stats.supplyPlans++
        if(best?.hit?.side==0)easyOffenseAt=state.time+8f+rng.nextFloat()*6f
        return best
    }
    private fun easyUpdate(state:State,dt:Float):Input{
        val b=state.boats[1]
        if(easyRound!=state.round){easyRound=state.round;easyNext=3.5f;easyOffenseAt=14f;plan=null;move=0;charge=0f;easyMoveUntil=0f;easyBomb=false;easyCrateId=0;easyNextCollect=3.5f}
        if(state.time<3.5f)return Input(0,aim,false,fire,.5f,special,weapon)
        // Only adapt to the new physical obstacle; keep accepted Easy policy otherwise.
        if(b.tricks.minePhase==MinePhase.TRIGGERED&&abs(b.x-b.tricks.mineX)<MINE_RADIUS+20f){val away=if(b.x<b.tricks.mineX)-1 else 1;return Input(b.tricks.movement(away),aim,false,fire,.5f,special,weapon)}
        if(canUseItem(state,1,4)&&state.hazards.any{it.side==1&&it.kind.damage>0&&it.waterAge<0f&&abs(it.x-b.x)<52f&&it.y>b.water-155f}){special++;weapon=4;easyNext=max(easyNext,state.time+1f);return Input(0,aim,false,fire,.5f,special,weapon)}
        moveClock-=dt
        if(moveClock<=0f){
            moveClock=.32f
            val danger=state.hazards.firstOrNull{it.side==1&&it.kind.damage>0&&it.waterAge<0f&&abs(it.x-b.x)<60f&&it.warning<.65f&&it.y>b.water-155f}
            val debris=state.debris.firstOrNull{it.side==1&&!it.crate&&it.waterAge<0f&&abs(it.x-b.x)<47f&&it.y>b.water-115f}
            if(danger!=null||debris!=null){if(easyCrateId!=0)stats.abandoned++;easyCrateId=0;val xx=danger?.x?:debris!!.x;move=if(b.x<xx)-1 else 1;if(b.x<550f)move=1;if(b.x>950f)move=-1;easyMoveUntil=state.time+.36f;plan=null;charge=0f;easyNext=max(easyNext,state.time+.35f)}
        }
        if(state.time>=easyMoveUntil)move=0
        if(move!=0)return Input(move,aim,false,fire,.5f,special,weapon)
        // Collection decisions run even while a projectile is in flight.
        fun useful(d:Debris)=d.crate&&b.mysteryRoom()
        fun safe(d:Debris)=state.hazards.none{it.side==1&&it.kind.damage>0&&it.waterAge<0f&&it.warning<.7f&&abs(it.x-d.x)<60f&&it.y>b.water-260f}
        for(d in state.debris)if(d.id!=0&&d.side==1&&d.crate&&d.waterAge<CRATE_FLOAT&&abs(d.x-b.x)<230f&&useful(d)&&safe(d))stats.opportunities.add(d.id)
        if(easyCrateId==0&&state.time>=easyNextCollect){
            easyNextCollect=state.time+ .65f+rng.nextFloat()*.45f
            val candidate=state.debris.filter{it.id!=0&&it.side==1&&it.crate&&it.waterAge<CRATE_FLOAT&&abs(it.x-b.x)<230f&&useful(it)&&safe(it)&&it.y>b.water-210f}.minByOrNull{abs(it.x-b.x)}
            if(candidate!=null&&rng.nextFloat()<.82f){
                stats.attempts++;easyPickupSeen=b.pickupSerial;easyCrateId=candidate.id;easyCollectUntil=state.time+4.8f;plan=null;charge=0f
            }
        }
        if(easyCrateId!=0){
            val d=state.debris.firstOrNull{it.id==easyCrateId}
            if(d==null||d.waterAge>=CRATE_FLOAT||!safe(d)||!useful(d)||state.time>=easyCollectUntil){
                if(b.pickupSerial==easyPickupSeen)stats.abandoned++
                easyCrateId=0;easyNextCollect=state.time+1.1f;easyNext=max(easyNext,state.time+.15f)
            }else{
                val target=(d.x+d.vx*.35f).coerceIn(530f,970f)
                val dir=if(abs(target-b.x)<19f)0 else if(target>b.x)1 else -1
                return Input(dir,aim,false,fire,.5f,special,weapon)
            }
        }
        if(plan==null&&state.time>=easyNext&&canFire(state,1)){
            val enemy=state.boats[0]
            if(b.hp<=45&&canUseItem(state,1,2)&&rng.nextFloat()<.65f){special++;weapon=2;easyNext=state.time+2.8f;return Input(0,aim,false,fire,.5f,special,weapon)}
            if(b.water<275f&&canUseItem(state,1,3)){special++;weapon=3;easyNext=state.time+2.4f;return Input(0,aim,false,fire,.5f,special,weapon)}
            if(canUseItem(state,1,4)&&state.hazards.any{it.side==1&&it.kind.damage>0&&it.waterAge<0f&&abs(it.x-b.x)<65f&&it.y>b.water-200f}){special++;weapon=4;easyNext=state.time+1.6f;return Input(0,aim,false,fire,.5f,special,weapon)}
            if(enemy.water in 320f..425f&&canUseItem(state,1,1)&&state.time>=easyOffenseAt&&rng.nextFloat()<.58f){special++;weapon=1;easyOffenseAt=state.time+10f;easyNext=state.time+2f;return Input(0,aim,false,fire,.5f,special,weapon)}
            val utility=when{canUseItem(state,1,10)&&state.time>=easyOffenseAt&&rng.nextFloat()<.12f->10;canUseItem(state,1,13)&&state.time>=easyOffenseAt&&rng.nextFloat()<.22f&&!exposedMeteorLane(state,0)->13;state.time>=easyOffenseAt&&rng.nextFloat()<.12f->listOf(7,8,9).firstOrNull{canUseItem(state,1,it)}?:-1;else->-1}
            if(utility>=0){special++;weapon=utility;easyNext=state.time+2.5f;easyOffenseAt=state.time+12f;return Input(0,aim,false,fire,.5f,special,weapon)}
            if(rng.nextFloat()<.08f){easyNext=state.time+.8f;return Input(0,aim,false,fire,.5f,special,weapon)}
            plan=easyChoice(state);aimWait=.22f+rng.nextFloat()*.32f;charge=0f
            easyBomb=plan?.let{it.hit.side==1&&state.cells.count{c->abs(c.x-it.hit.x)<60f&&abs(c.y-it.hit.y)<60f}>=3&&canUseItem(state,1,0)&&rng.nextFloat()<.64f}?:false
            if(plan==null)easyNext=state.time+.85f
        }
        val q=plan?:return Input(0,aim,false,fire,.5f,special,weapon)
        val delta=q.aim-aim;aim+=delta.coerceIn(-82f*dt,82f*dt);aimWait-=dt
        if(abs(delta)<2.5f&&aimWait<=0f)charge+=dt
        if(charge>=.25f+q.power*.55f&&canFire(state,1)){
            val angle=(q.aim+(rng.nextFloat()*2f-1f)*6.5f).coerceIn(12f,168f);val power=(q.power+(rng.nextFloat()*2f-1f)*.055f).coerceIn(0f,1f)
            val bomb=easyBomb&&b.bombs>0
            val zap=!bomb&&canUseItem(state,1,5)&&StraightAttack.trace(state,1,angle,power,true).lightningPath.size>=2
            val shotgun=!bomb&&!zap&&canUseItem(state,1,6)&&StraightAttack.trace(state,1,angle,power,false).let{it.kind==HitKind.CELL&&it.side==1}
            val dynamite=!bomb&&!zap&&!shotgun&&canUseItem(state,1,12)&&Ballistics.trace(state,1,angle,power,dynamite=true).let{h->h.kind==HitKind.DETONATED&&h.side==1&&state.cells.count{it.side==1&&hypot(it.x-h.x,it.y-h.y)<=DYNAMITE_RADIUS}>=3&&abs(h.y-b.water)>45f}
            plan=null;charge=0f;easyNext=state.time+1.25f+rng.nextFloat()*1.1f
            fire++;return Input(0,angle,false,fire,power,special,weapon,angle,bomb,lightningSelected=zap,shotgunSelected=shotgun,dynamiteSelected=dynamite)
        }
        return Input(0,aim,abs(delta)<4f&&aimWait<=0f,fire,q.power,special,weapon,armedBomb=easyBomb)
    }
    fun update(state:State,dt:Float,level:BotDifficulty):Input{
        if(level==BotDifficulty.EASY)return easyUpdate(state,dt)
        difficulty=level;val b=state.boats[1];val enemy=state.boats[0]
        if(b.lives!=lastLife){resetSearch();lastLife=b.lives;plan=null;charge=0f;pause=.55f}
        pause-=dt;moveClock-=dt;committedMove=(committedMove-dt).coerceAtLeast(0f)
        val meteorThreat=state.meteors.any{it.side==1&&it.wait<.25f&&abs(it.x-b.x)<=METEOR_RADIUS&&MeteorStrike.impactY(state,it)>=b.water-8f}
        val imminent=meteorThreat||b.tricks.minePhase==MinePhase.TRIGGERED&&abs(b.tricks.mineX-b.x)<MINE_RADIUS+20f||state.debris.any{!it.crate&&it.side==1&&it.waterAge<0f&&abs(it.x-b.x)<48f&&interceptTime(it.y,it.vy,b.water)<.45f}||state.hazards.any{it.side==1&&it.kind.damage>0&&it.waterAge<0f&&it.warning<.2f&&it.y>b.water-110f&&abs(it.x-b.x)<(it.kind.radius+30f)}
        val steady=level==BotDifficulty.NORMAL&&!imminent&&(plan!=null||state.shots.any{it.owner==1}||pause in 0f..0.55f)
        if(steady){move=0;committedMove=0f}
        else if(imminent&&level==BotDifficulty.NORMAL&&plan!=null){plan=null;charge=0f;resetSearch();pause=.45f;moveClock=0f;committedMove=0f}
        if(moveClock<=0f&&!steady){
            moveClock=if(level==BotDifficulty.HARD).28f else .35f+rng.nextFloat()*.20f
            val wanted=safeMove(state,previous=move,perceiveShots=level==BotDifficulty.HARD||plan==null&&rng.nextFloat()<.18f)
            val urgent=meteorThreat||b.tricks.minePhase==MinePhase.TRIGGERED&&abs(b.tricks.mineX-b.x)<MINE_RADIUS+20f||state.debris.any{!it.crate&&it.waterAge<0f&&it.side==1&&abs(it.x-b.x)<53f&&interceptTime(it.y,it.vy,b.water)<.65f}
            if(committedMove<=0f||wanted==move||urgent&&level==BotDifficulty.HARD){
                if(wanted!=move)committedMove=if(level==BotDifficulty.HARD).36f else .65f+rng.nextFloat()*.28f
                move=wanted
            }
        }
        // Don't release a plan calculated from a position the boat has already left.
        if(plan!=null&&abs(b.x-plannedX)>52f&&charge<.14f){plan=null;charge=0f;pause=max(pause,.12f)}
        if(plan==null&&pause<=0f){
            if(!canFire(state,1))return Input(move,aim,false,fire,.5f,special,weapon)
            // Powers have exactly the same inventory and cooldown constraints as a human.
            if(canUseItem(state,1,2)&&b.hp<=60){special++;weapon=2;pause=.46f;return Input(move,aim,false,fire,.5f,special,weapon)}
            if(canUseItem(state,1,3)&&b.water<280f){special++;weapon=3;pause=.46f;return Input(move,aim,false,fire,.5f,special,weapon)}
            if(canUseItem(state,1,4)&&state.hazards.any{it.side==1&&it.kind.damage>0&&it.waterAge<0f&&abs(it.x-b.x)<70f}){special++;weapon=4;pause=.5f;return Input(move,aim,false,fire,.5f,special,weapon)}
            if(canUseItem(state,1,1)&&enemy.water<(if(level==BotDifficulty.NORMAL)265f else 310f)&&b.water>enemy.water+20f){special++;weapon=1;pause=.5f;return Input(move,aim,false,fire,.5f,special,weapon)}
            val utility=when{canUseItem(state,1,10)&&(enemy.tricks.minePhase==MinePhase.TRIGGERED||enemy.velocityX!=0f&&rng.nextFloat()<(if(level==BotDifficulty.HARD).45f else .20f))->10;canUseItem(state,1,13)&&rng.nextFloat()<(if(level==BotDifficulty.HARD).45f else .22f)&&exposedMeteorLane(state,0)->13;canUseItem(state,1,7)&&rng.nextFloat()<(if(level==BotDifficulty.HARD).45f else .25f)->7;canUseItem(state,1,8)&&rng.nextFloat()<(if(level==BotDifficulty.HARD).40f else .25f)->8;canUseItem(state,1,9)&&rng.nextFloat()<(if(level==BotDifficulty.HARD).38f else .20f)->9;else->-1}
            if(utility>=0){special++;weapon=utility;pause=.65f;return Input(move,aim,false,fire,.5f,special,weapon)}
            val candidate=incrementalChoice(state,level)?:return Input(move,aim,false,fire,.5f,special,weapon)
            if(candidate.score<8f&&move==0){
                val target=state.cells.filter{it.side==1&&it.color==b.ammo&&abs(it.x-b.x)>48f}.minByOrNull{abs(it.x-b.x)}
                if(target!=null){move=if(target.x>b.x)1 else -1;moveClock=.34f;pause=.34f;return Input(move,aim,false,fire,.5f,special,weapon)}
            }
            plan=candidate;if(level==BotDifficulty.NORMAL)move=0;plannedX=b.x;charge=0f;aimWait=.13f+rng.nextFloat()*.18f
        }
        val p=plan
        if(p==null)return Input(move,aim,false,fire,.5f,special,weapon)
        // The cannon visibly turns, then charges, then fires. It never snaps to a perfect angle.
        val delta=p.aim-aim;val turn=min(level.aimRate,max(18f,abs(delta)*7f))*dt;aim+=delta.coerceIn(-turn,turn)
        aimWait-=dt
        if(abs(delta)<2.5f&&aimWait<=0f)charge+=dt
        if(charge>=p.power*ManualAim.CHARGE_SECONDS+.10f&&canFire(state,1)){
            val error=(rng.nextFloat()*2f-1f)*level.error
            val shotAim=(aim+error).coerceIn(12f,168f)
            val power=(p.power+(rng.nextFloat()*2f-1f)*level.error*.007f).coerceIn(0f,1f)
            val bomb=if(b.bombs>0&&p.hit.kind==HitKind.CELL&&p.hit.side==1&&p.hit.cell?.color!=b.ammo){
                val hit=Ballistics.trace(state,1,shotAim,power,bomb=true)
                hit.kind==HitKind.CELL&&hit.side==1&&score(state,1,hit,emptyMap(),true)>p.score+5f
            }else false
            val laser=!bomb&&canUseItem(state,1,5)&&StraightAttack.trace(state,1,shotAim,power,true).lightningPath.size>=2
            val shotgun=!bomb&&!laser&&canUseItem(state,1,6)&&StraightAttack.trace(state,1,shotAim,power,false).kind in listOf(HitKind.CELL,HitKind.BOAT)
            val dynamite=!bomb&&!laser&&!shotgun&&canUseItem(state,1,12)&&Ballistics.trace(state,1,shotAim,power,dynamite=true).let{h->h.kind==HitKind.DETONATED&&h.side==1&&state.cells.count{it.side==1&&hypot(it.x-h.x,it.y-h.y)<=DYNAMITE_RADIUS}>=3&&abs(h.y-b.water)>45f}
            fire++
            plan=null;charge=0f;pause=level.pause+rng.nextFloat()*.28f
            return Input(move,shotAim,false,fire,power,special,weapon,shotAim,bomb,lightningSelected=laser,shotgunSelected=shotgun,dynamiteSelected=dynamite)
        }
        return Input(move,aim,abs(delta)<4f&&aimWait<=0f,fire,ManualAim.charge(charge),special,weapon)
    }
}
