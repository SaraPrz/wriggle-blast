package com.wriggleblast.game

import kotlin.math.abs

/** Render-only interpolation. Snapshots used for rules, input and forecasts remain untouched. */
internal class LanMotion {
    private var target:State?=null
    private var startAt=0L
    private val fromX=FloatArray(2)
    private val fromWater=FloatArray(2)
    private val fromShotX=FloatArray(2)
    private val fromShotY=FloatArray(2)
    private val smoothShot=BooleanArray(2)
    private fun fraction(now:Long)=((now-startAt)/40_000_000f).coerceIn(0f,1f)
    private fun mix(a:Float,b:Float,t:Float)=a+(b-a)*t
    fun observe(next:State,now:Long){
        val old=target
        for(s in 0..1){
            val b=next.boats[s];val before=old?.boats?.get(s)
            val continuous=old!=null&&old.round==next.round&&before!=null&&before.lives==b.lives
            fromX[s]=if(continuous&&abs(before!!.x-b.x)<65f)boatX(s,old!!,now)else b.x
            fromWater[s]=if(continuous&&abs(before!!.water-b.water)<65f)water(s,old!!,now)else b.water
            val shot=next.shots.firstOrNull{it.owner==s}
            val prior=old?.shots?.firstOrNull{it.owner==s}
            smoothShot[s]=continuous&&shot!=null&&prior!=null&&shot.age>=prior.age&&shot.color==prior.color&&shot.bomb==prior.bomb&&abs(shot.x-prior.x)<85f&&abs(shot.y-prior.y)<85f
            if(shot!=null){
                // Use previous presentation before replacing its target.
                fromShotX[s]=if(smoothShot[s])mix(fromShotX[s],prior!!.x,fraction(now))else shot.x
                fromShotY[s]=if(smoothShot[s])mix(fromShotY[s],prior!!.y,fraction(now))else shot.y
            }
        }
        target=next;startAt=now
    }
    fun boatX(side:Int,state:State,now:Long)=if(target!==state)state.boats[side].x else mix(fromX[side],state.boats[side].x,fraction(now))
    fun water(side:Int,state:State,now:Long)=if(target!==state)state.boats[side].water else mix(fromWater[side],state.boats[side].water,fraction(now))
    fun shotX(shot:Shot,now:Long)=if(smoothShot[shot.owner])mix(fromShotX[shot.owner],shot.x,fraction(now))else shot.x
    fun shotY(shot:Shot,now:Long)=if(smoothShot[shot.owner])mix(fromShotY[shot.owner],shot.y,fraction(now))else shot.y
}
