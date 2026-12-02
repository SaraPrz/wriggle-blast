package com.wriggleblast.game

import kotlin.math.*

/** Single flight integrator for the authoritative game and the visual/AI forecast. */
internal object FlightPhysics {
    fun create(owner:Int,x:Float,water:Float,aim:Float,power:Float,color:Int,bomb:Boolean=false,id:Int=0,launchTime:Float=0f):Shot{
        val a=aim*PI.toFloat()/180f;val v=launchSpeed(power)
        return Shot(owner,x+cos(a)*MUZZLE,water-PIVOT-sin(a)*MUZZLE,cos(a)*v,-sin(a)*v,color,bomb,launchX=x,id=id,launchTime=launchTime)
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
        val dx=p.x-ox;val dy=p.y-oy
        val left=MovingGate.X-MovingGate.CONTACT;val right=MovingGate.X+MovingGate.CONTACT
        if(abs(dx)>.00001f){
            val u=(left-ox)/dx;val v=(right-ox)/dx
            val enter=max(0f,min(u,v));val exit=min(1f,max(u,v))
            if(enter<=exit){
                // Sample the overlapping swept interval, including both moving edges.
                for(k in 0..4){
                    val q=enter+(exit-enter)*k/4f
                    if(!MovingGate.passes(oy+dy*q,time-dt*(1f-q))){
                        val fromLeft=ox<MovingGate.X||(ox==MovingGate.X&&dx>0f)
                        p.vx=if(fromLeft)-abs(p.vx)*.8f else abs(p.vx)*.8f
                        p.x=(if(fromLeft)left else right)+p.vx*dt*(1f-q)
                        p.dividerHits++;break
                    }
                }
            }
        }else if(ox in left..right&&!MovingGate.passes(p.y,time)){
            p.x=if(ox<MovingGate.X)left else right;p.dividerHits++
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
    fun collision(p:Shot,cells:List<Cell>,x0:Float,x1:Float,w0:Float,w1:Float,descent:Float?=null,alive0:Boolean=true,alive1:Boolean=true):HitKind? {
        if(p.x< -MovingGate.RADIUS||p.x>WIDTH+MovingGate.RADIUS)return HitKind.ESCAPED
        if(hitCell(p,cells,descent)!=null)return HitKind.CELL
        val right=p.x>=500f;val x=if(right)x1 else x0;val water=if(right)w1 else w0
        return when{(if(right)alive1 else alive0)&&hitBoat(p,x,water)->HitKind.BOAT;p.y>=water->HitKind.WATER;expired(p)->HitKind.LOST;else->null}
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
