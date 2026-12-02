package com.wriggleblast.game

import kotlin.math.*

/** Single flight integrator for the authoritative game and the visual/AI forecast. */
internal object FlightPhysics {
    fun create(owner:Int,x:Float,water:Float,aim:Float,power:Float,color:Int,bomb:Boolean=false):Shot{
        val a=aim*PI.toFloat()/180f;val v=launchSpeed(power)
        return Shot(owner,x+cos(a)*MUZZLE,water-PIVOT-sin(a)*MUZZLE,cos(a)*v,-sin(a)*v,color,bomb)
    }
    const val MUZZLE=35f
    const val PIVOT=24f
    const val DT=1f/60f
    fun launchSpeed(power:Float):Float {val q=if(power.isFinite())power.coerceIn(0f,1f)else .5f;return 160f+440f*q}
    fun waterAfter(water:Float,time:Float,dt:Float,practice:Boolean,pacing:MatchPacing=MatchPacing.DUEL)=if(practice)water else (water-dt*(.32f+time/90f)*pacing.water).coerceAtLeast(112f)
    fun surgeStep(remaining:Float,dt:Float):Float = if(abs(remaining)<.05f)remaining else remaining*(1f-exp(-dt*5f))
    fun gateOpen(time:Float)=MovingGate.open(time)
    fun advance(p:Shot,dt:Float,time:Float){
        val ox=p.x;val oy=p.y;p.age+=dt;p.vy+=G*dt;p.x+=p.vx*dt;p.y+=p.vy*dt
        val right=p.vx>0f
        val edge=if(right)MovingGate.X-MovingGate.RADIUS else MovingGate.X+MovingGate.RADIUS
        if(abs(p.vx)>.001f&&((right&&ox<=edge&&p.x>=edge)||(!right&&ox>=edge&&p.x<=edge))){
            val u=((edge-ox)/(p.x-ox)).coerceIn(0f,1f)
            val crossingY=oy+(p.y-oy)*u;val crossingTime=time-dt*(1f-u)
            if(!MovingGate.passes(crossingY,crossingTime)){
                p.vx*=-.8f;p.x=edge+p.vx*dt*(1f-u);p.dividerHits++
            }
        }
        // A closing/moving aperture may touch a projectile while it traverses the divider.
        if(abs(p.x-MovingGate.X)<MovingGate.RADIUS&&!MovingGate.passes(p.y,time)){
            p.x=if(ox<MovingGate.X)MovingGate.X-MovingGate.RADIUS else MovingGate.X+MovingGate.RADIUS
            p.vx=if(ox<MovingGate.X)-abs(p.vx)*.8f else abs(p.vx)*.8f;p.dividerHits++
        }
    }
    fun hitCell(p:Shot,cells:List<Cell>,descent:Float?=null):Cell?{
        val rr=(TILE_RADIUS+6f)*(TILE_RADIUS+6f)
        // Reject distant columns/rows before doing any distance calculations.
        for(i in cells.indices){val c=cells[i];val y=if(descent==null)c.y else 65f+c.row*32f+descent;if(y>=Ceiling.BOTTOM||p.y<43f)continue;val dy=y-p.y;if(abs(dy)>=25f)continue;val dx=c.x-p.x;if(dx*dx+dy*dy<rr)return c}
        return null
    }
    fun hitBoat(p:Shot,x:Float,water:Float)=p.age>.18f&&abs(p.x-x)<28f&&abs(p.y-(water-17f))<23f
    fun expired(p:Shot)=p.age>=6f||p.y< -700f
    fun collision(p:Shot,cells:List<Cell>,x0:Float,x1:Float,w0:Float,w1:Float,descent:Float?=null):HitKind? {
        if(p.x< -MovingGate.RADIUS||p.x>WIDTH+MovingGate.RADIUS)return HitKind.ESCAPED
        if(hitCell(p,cells,descent)!=null)return HitKind.CELL
        val right=p.x>=500f;val x=if(right)x1 else x0;val water=if(right)w1 else w0
        return when{hitBoat(p,x,water)->HitKind.BOAT;p.y>=water->HitKind.WATER;expired(p)->HitKind.LOST;else->null}
    }
}

/** Independent touch roles. Drag starts from current angle, not a guessed target. */
internal object ManualAim {
    fun drag(initial:Float,dx:Float,width:Float):Float{
        val adjusted=if(abs(dx)<=3f)0f else dx-sign(dx)*3f
        return (initial-adjusted*(120f/width.coerceAtLeast(100f))).coerceIn(12f,168f)
    }
    fun direct(x:Float,y:Float,boatX:Float,water:Float,previous:Float):Float{
        val dx=x-boatX;val dy=water-24f-y
        if(hypot(dx,dy)<20f)return previous
        return (atan2(dy,dx)*180f/PI.toFloat()).coerceIn(12f,168f)
    }
    const val CHARGE_SECONDS=1.35f
    fun charge(seconds:Float)=(seconds/CHARGE_SECONDS).coerceIn(0f,1f)
    fun aimAt(fraction:Float)=(168f-156f*fraction.coerceIn(0f,1f))
}
