package com.wriggleblast.game

import kotlin.math.*

/** Single flight integrator for the authoritative game and the visual/AI forecast. */
internal object FlightPhysics {
    fun create(owner:Int,x:Float,water:Float,aim:Float,power:Float,color:Int,bomb:Boolean=false):Shot{
        val a=aim*PI.toFloat()/180f;val v=190f+430f*(if(power.isFinite())power.coerceIn(0f,1f)else .5f)
        return Shot(owner,x+cos(a)*32f,water-24f-sin(a)*32f,cos(a)*v,-sin(a)*v,color,bomb)
    }
    fun advance(p:Shot,dt:Float,gateOpen:Boolean){
        val old=p.x;p.age+=dt;p.vy+=G*dt;p.x+=p.vx*dt;p.y+=p.vy*dt
        if(p.x<5f||p.x>995f){p.x=p.x.coerceIn(5f,995f);p.vx*= -.75f}
        if(((old<500f&&p.x>=500f)||(old>500f&&p.x<=500f))&&p.y>40f&&!(gateOpen&&p.y in 190f..365f)){
            p.x=if(old<500f)497f else 503f;p.vx*= -.8f
        }
    }
    fun hitCell(p:Shot,cells:List<Cell>):Cell?{
        val rr=(TILE_RADIUS+6f)*(TILE_RADIUS+6f)
        // Reject distant columns/rows before doing any distance calculations.
        for(i in cells.indices){val c=cells[i];val dy=c.y-p.y;if(abs(dy)>=25f)continue;val dx=c.x-p.x;if(dx*dx+dy*dy<rr)return c}
        return null
    }
    fun hitBoat(p:Shot,x:Float,water:Float)=p.age>.18f&&abs(p.x-x)<28f&&abs(p.y-(water-17f))<23f
    fun expired(p:Shot)=p.age>6f||p.y< -700f
}

/** Independent touch roles. Drag starts from current angle, not a guessed target. */
internal object ManualAim {
    fun drag(initial:Float,dx:Float,width:Float):Float{
        val adjusted=if(abs(dx)<=3f)0f else dx-kotlin.math.sign(dx)*3f
        return (initial-adjusted*(156f/width.coerceAtLeast(280f))).coerceIn(12f,168f)
    }
    fun direct(x:Float,y:Float,boatX:Float,water:Float,previous:Float):Float{
        val dx=x-boatX;val dy=water-24f-y
        if(hypot(dx,dy)<20f)return previous
        return (atan2(dy,dx)*180f/PI.toFloat()).coerceIn(12f,168f)
    }
    fun charge(seconds:Float)= (.68f+seconds.coerceAtLeast(0f)*.32f).coerceAtMost(1f)
}
