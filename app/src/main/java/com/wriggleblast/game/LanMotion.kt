package com.wriggleblast.game

import kotlin.math.abs

/** Render-only interpolation. Snapshots used for rules, input and forecasts remain untouched. */
internal class LanMotion {
    private var target:State?=null
    private var startAt=0L
    private val fromX=FloatArray(2)
    private val fromWater=FloatArray(2)
    private val fromLifeTime=FloatArray(2)
    private val fromShotX=FloatArray(2)
    private val fromShotY=FloatArray(2)
    private val smoothShot=BooleanArray(2)
    private data class DebrisPose(val x:Float,val y:Float,val angle:Float)
    private var fromDebris=HashMap<Int,DebrisPose>()
    private var nextDebris=HashMap<Int,DebrisPose>()
    private val oldDebris=HashMap<Int,Debris>()
    private var fromHazards=HashMap<Int,DebrisPose>()
    private var nextHazards=HashMap<Int,DebrisPose>()
    private val oldHazards=HashMap<Int,Hazard>()
    private fun fraction(now:Long)=((now-startAt)/40_000_000f).coerceIn(0f,1f)
    private fun mix(a:Float,b:Float,t:Float)=a+(b-a)*t
    fun observe(next:State,now:Long){
        val old=target
        for(s in 0..1){
            val b=next.boats[s];val before=old?.boats?.get(s)
            val continuous=old!=null&&old.round==next.round&&before!=null&&before.lives==b.lives&&before.phase==b.phase&&before.respawnSerial==b.respawnSerial
            fromX[s]=if(continuous&&abs(before!!.x-b.x)<65f)boatX(s,old!!,now)else b.x
            fromWater[s]=if(continuous&&abs(before!!.water-b.water)<65f)water(s,old!!,now)else b.water
            fromLifeTime[s]=if(continuous&&before!!.deathSerial==b.deathSerial)lifeTime(s,old!!,now)else b.lifeTime
            val shot=next.shots.firstOrNull{it.owner==s}
            val prior=old?.shots?.firstOrNull{it.owner==s}
            smoothShot[s]=continuous&&shot!=null&&prior!=null&&shot.id==prior.id&&shot.dividerHits==prior.dividerHits&&shot.age>=prior.age&&shot.color==prior.color&&shot.bomb==prior.bomb&&abs(shot.x-prior.x)<85f&&abs(shot.y-prior.y)<85f&&MovingGate.canBlendShot(prior.x,shot.x)
            if(shot!=null){
                // Use previous presentation before replacing its target.
                fromShotX[s]=if(smoothShot[s])mix(fromShotX[s],prior!!.x,fraction(now))else shot.x
                fromShotY[s]=if(smoothShot[s])mix(fromShotY[s],prior!!.y,fraction(now))else shot.y
                smoothShot[s]=smoothShot[s]&&MovingGate.canBlendShot(fromShotX[s],shot.x)
            }
        }
        oldDebris.clear();if(old!=null&&old.round==next.round)for(d in old.debris)if(d.id!=0)oldDebris[d.id]=d
        nextDebris.clear()
        for(d in next.debris){val prior=oldDebris[d.id]?:continue
            if(prior.contactResolved==d.contactResolved&&kotlin.math.abs(prior.x-d.x)<60f&&kotlin.math.abs(prior.y-d.y)<60f)nextDebris[d.id]=DebrisPose(debrisX(prior,now),debrisY(prior,now),debrisAngle(prior,now))}
        val tmp=fromDebris;fromDebris=nextDebris;nextDebris=tmp
        oldHazards.clear();if(old!=null&&old.round==next.round)for(h in old.hazards)oldHazards[h.id]=h
        nextHazards.clear()
        for(h in next.hazards){val prior=oldHazards[h.id]?:continue;if(abs(prior.y-h.y)<70f)nextHazards[h.id]=DebrisPose(h.x,hazardY(prior,now),hazardAngle(prior,now))}
        val tmpHazards=fromHazards;fromHazards=nextHazards;nextHazards=tmpHazards
        target=next;startAt=now
    }
    fun boatX(side:Int,state:State,now:Long):Float{val b=state.boats[side];if(target!==state)return b.x;return MineObstacle.resolve(b.tricks,b.x,mix(fromX[side],b.x,fraction(now)),side*500f+30f,side*500f+470f)}
    fun water(side:Int,state:State,now:Long)=if(target!==state)state.boats[side].water else mix(fromWater[side],state.boats[side].water,fraction(now))
    fun lifeTime(side:Int,state:State,now:Long)=if(target!==state)state.boats[side].lifeTime else mix(fromLifeTime[side],state.boats[side].lifeTime,fraction(now))
    fun debrisX(d:Debris,now:Long)=fromDebris[d.id]?.let{mix(it.x,d.x,fraction(now))}?:d.x
    fun debrisY(d:Debris,now:Long)=fromDebris[d.id]?.let{mix(it.y,d.y,fraction(now))}?:d.y
    fun debrisAngle(d:Debris,now:Long)=fromDebris[d.id]?.let{mix(it.angle,d.angle,fraction(now))}?:d.angle
    fun hazardY(h:Hazard,now:Long)=fromHazards[h.id]?.let{mix(it.y,h.y,fraction(now))}?:h.y
    fun hazardAngle(h:Hazard,now:Long)=fromHazards[h.id]?.let{mix(it.angle,h.angle,fraction(now))}?:h.angle
    fun shotX(shot:Shot,now:Long)=if(smoothShot[shot.owner])mix(fromShotX[shot.owner],shot.x,fraction(now))else shot.x
    fun shotY(shot:Shot,now:Long)=if(smoothShot[shot.owner])mix(fromShotY[shot.owner],shot.y,fraction(now))else shot.y
}
