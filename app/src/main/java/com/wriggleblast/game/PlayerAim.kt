package com.wriggleblast.game

import kotlin.math.*

internal data class AimSelection(val angle:Float,val forecast:Forecast)
internal object PlayerAim {
    const val DEFAULT_POWER=.68f
    fun power(start:Float,dy:Float):Float = (start-dy*.0038f).coerceIn(.18f,1f)
    fun angle(start:Float,dx:Float):Float = (start-dx*.27f).coerceIn(12f,168f)
    // Select a trajectory at the chosen power using actual collisions, not a straight-line angle.
    // Nearby matching gems receive only a small preference; other intentional targets remain valid.
    fun solve(state:State,side:Int,x:Float,y:Float,power:Float,previous:Float):AimSelection {
        val b=state.boats[side]
        val target=state.cells.minByOrNull{(it.x-x).pow(2)+(it.y-y).pow(2)}?.takeIf{hypot(it.x-x,it.y-y)<=25f}
        val tx=target?.x?:x;val ty=target?.y?:y
        val direct=(atan2(b.water-24f-ty,tx-b.x)*180f/PI).toFloat().coerceIn(12f,168f)
        var best: AimSelection?=null
        var bestScore=Float.POSITIVE_INFINITY
        fun consider(a:Float){
            val angle=a.coerceIn(12f,168f)
            val h=Ballistics.trace(state,side,angle,power)
            val hx=h.cell?.x?:h.x;val hy=h.cell?.y?:h.y
            var cost=hypot(hx-tx,hy-ty)+abs(angle-previous)*.035f
            if(target!=null&&h.cell==target)cost-=18f
            if(h.cell?.side==side&&h.cell.color==b.ammo&&hypot(hx-tx,hy-ty)<24f)cost-=3f
            if(h.kind==HitKind.BOAT&&h.side==side)cost+=95f
            if(h.kind==HitKind.LOST)cost+=90f
            if(cost<bestScore){bestScore=cost;best=AimSelection(angle,h)}
        }
        consider(previous);consider(direct)
        for(a in 12..168 step 6)consider(a.toFloat())
        val center=checkNotNull(best).angle
        for(i in -6..6)consider(center+i*.5f)
        return checkNotNull(best)
    }
}
