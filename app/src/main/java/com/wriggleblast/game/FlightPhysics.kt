package com.wriggleblast.game

import kotlin.math.*

/** Single flight integrator for the authoritative game and the visual/AI forecast. */
internal data class GateContact(val owner:Int,val time:Float,val x:Float,val y:Float,val top:Float,val bottom:Float,val blocked:Boolean)
internal object FlightPhysics {
    fun create(owner:Int,x:Float,water:Float,aim:Float,power:Float,color:Int,bomb:Boolean=false,id:Int=0,launchTime:Float=0f,scale:Float=FLIGHT_SCALE):Shot{
        val a=aim*PI.toFloat()/180f;val v=launchSpeed(power,scale)
        return Shot(owner,x+cos(a)*MUZZLE,water-PIVOT-sin(a)*MUZZLE,cos(a)*v,-sin(a)*v,color,bomb,launchX=x,id=id,launchTime=launchTime)
    }
    const val MUZZLE=35f
    const val PIVOT=24f
    const val DT=1f/60f
    fun launchSpeed(power:Float,scale:Float=FLIGHT_SCALE):Float {val q=if(power.isFinite())power.coerceIn(0f,1f)else .5f;return (160f+440f*q)*scale}
    fun waterAfter(water:Float,time:Float,dt:Float,practice:Boolean,pacing:MatchPacing=MatchPacing.DUEL)=water // Standard and Practice modes: only explicit events move water.
    fun surgeStep(remaining:Float,dt:Float):Float = if(abs(remaining)<.05f)remaining else remaining*(1f-exp(-dt*5f))
    fun gateOpen(time:Float,w0:Float=455f,w1:Float=455f)=MovingGate.open(time,w0,w1)
    fun gravity(scale:Float)=if(scale==1.3f)557.7f else 330f*scale*scale
    fun advance(p:Shot,dt:Float,time:Float,scale:Float=FLIGHT_SCALE,w0:Float=455f,w1:Float=455f,gateObserver:((GateContact)->Unit)?=null){
        val ox=p.x;val oy=p.y;p.age+=dt;p.vy+=gravity(scale)*dt;p.x+=p.vx*dt;p.y+=p.vy*dt
        val dx=p.x-ox;val dy=p.y-oy
        val left=MovingGate.X-MovingGate.CONTACT;val right=MovingGate.X+MovingGate.CONTACT
        if(abs(dx)>.00001f){
            val u=(left-ox)/dx;val v=(right-ox)/dx
            val enter=max(0f,min(u,v));val exit=min(1f,max(u,v))
            if(enter<=exit){
                // Sample the overlapping swept interval, including both moving edges.
                for(k in 0..4){
                    val q=enter+(exit-enter)*k/4f
                    val crossingTime=time-dt*(1f-q);val crossingY=oy+dy*q;val allowed=MovingGate.passes(crossingY,crossingTime,w0,w1)
                    gateObserver?.invoke(GateContact(p.owner,crossingTime,ox+dx*q,crossingY,MovingGate.top(crossingTime,w0,w1),MovingGate.bottom(crossingTime,w0,w1),!allowed))
                    if(!allowed){
                        val fromLeft=ox<MovingGate.X||(ox==MovingGate.X&&dx>0f)
                        p.vx=if(fromLeft)-abs(p.vx)*.8f else abs(p.vx)*.8f
                        p.x=(if(fromLeft)left else right)+p.vx*dt*(1f-q)
                        p.dividerHits++;break
                    }
                }
            }
        }else if(ox in left..right&&!MovingGate.passes(p.y,time,w0,w1)){
            p.x=if(ox<MovingGate.X)left else right;p.dividerHits++
        }
    }
    fun hitCell(p:Shot,cells:List<Cell>,descent:Float?=null,descentBySide:FloatArray?=null):Cell?{
        val rr=(TILE_RADIUS+6f)*(TILE_RADIUS+6f)
        // Reject distant columns/rows before doing any distance calculations.
        for(i in cells.indices){val c=cells[i];val y=if(descentBySide!=null)65f+c.row*32f+descentBySide[c.side] else if(descent==null)c.y else 65f+c.row*32f+descent;if(y>=Ceiling.BOTTOM||p.y<43f)continue;val dy=y-p.y;if(abs(dy)>=25f)continue;val dx=c.x-p.x;if(dx*dx+dy*dy<rr)return c}
        return null
    }
    fun hitBoat(p:Shot,x:Float,water:Float)=p.age>.18f&&abs(p.x-x)<28f&&abs(p.y-(water-17f))<23f
    fun expired(p:Shot,scale:Float=FLIGHT_SCALE)=p.age>=6f/scale||p.y< -700f
    /** Check every short substep, including after a gate bounce. Prediction and host
     * use the same substep count and clock; the outer game tick remains 60 Hz. */
    fun advanceCollision(p:Shot,dt:Float,time:Float,cells:List<Cell>,x0:Float,x1:Float,w0:Float,w1:Float,alive0:Boolean=true,alive1:Boolean=true,descentBySide:FloatArray?=null,scale:Float=FLIGHT_SCALE):HitKind?{
        val n=ceil((hypot(p.vx,p.vy)+gravity(scale)*dt)*dt/5f).toInt().coerceIn(1,32);val sub=dt/n
        for(k in 1..n){advance(p,sub,time-dt+sub*k,scale,w0,w1);val hit=collision(p,cells,x0,x1,w0,w1,alive0=alive0,alive1=alive1,descentBySide=descentBySide,scale=scale);if(hit!=null)return hit}
        return null
    }
    fun collision(p:Shot,cells:List<Cell>,x0:Float,x1:Float,w0:Float,w1:Float,descent:Float?=null,alive0:Boolean=true,alive1:Boolean=true,descentBySide:FloatArray?=null,scale:Float=FLIGHT_SCALE):HitKind? {
        if(p.x< -MovingGate.RADIUS||p.x>WIDTH+MovingGate.RADIUS)return HitKind.ESCAPED
        if(hitCell(p,cells,descent,descentBySide)!=null)return HitKind.CELL
        val right=p.x>=500f;val x=if(right)x1 else x0;val water=if(right)w1 else w0
        return when{(if(right)alive1 else alive0)&&hitBoat(p,x,water)->HitKind.BOAT;p.y>=water->HitKind.WATER;expired(p,scale)->HitKind.LOST;else->null}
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

/** Bounded instantaneous straight weapons, shared by preview and host.
 * No tunnelling: samples at 3 units. Gate material is never penetrated.
 * Laser can cut six cells in one arena, but cannot damage a boat through blocks. */
internal object StraightAttack {
    fun trace(state:State,owner:Int,aim:Float,power:Float,laser:Boolean,points:MutableList<FlightPoint>?=null):Forecast{
        val b=state.boats[owner];val a=aim*PI.toFloat()/180f;val dx=cos(a);val dy=-sin(a)
        val x=b.x+dx*FlightPhysics.MUZZLE;val y=b.water-FlightPhysics.PIVOT+dy*FlightPhysics.MUZZLE
        val range=(if(laser)420f+260f*power else 270f+230f*power).coerceAtLeast(0f)
        val hits=linkedSetOf<Cell>();var endX=x;var endY=y;var kind=HitKind.LOST;var side=owner
        points?.add(FlightPoint(x,y))
        for(k in 1..ceil(range/3f).toInt()){
            val distance=min(range,k*3f);endX=x+dx*distance;endY=y+dy*distance;side=if(endX<500f)0 else 1
            if(endX in MovingGate.X-MovingGate.CONTACT..MovingGate.X+MovingGate.CONTACT&&!MovingGate.passes(endY,state.time,state.boats[0].water,state.boats[1].water))break
            if(endX< -MovingGate.RADIUS||endX>WIDTH+MovingGate.RADIUS){kind=HitKind.ESCAPED;break}
            if(hits.isNotEmpty()&&side!=hits.first().side)break
            if(endY>=43f){val target=state.cells.firstOrNull{it.side==side&&it.y<Ceiling.BOTTOM&&it !in hits&&hypot(it.x-endX,it.y-endY)<TILE_RADIUS+4f}
                if(target!=null){hits.add(target);kind=HitKind.CELL;if(!laser||hits.size>=6)break}}
            val rival=state.boats[side]
            if(distance>45f&&rival.active&&abs(endX-rival.x)<28f&&abs(endY-(rival.water-17f))<23f){if(hits.isEmpty())kind=HitKind.BOAT;break}
            if(endY>=rival.water){if(hits.isEmpty())kind=HitKind.WATER;break}
            if(endY< -60f)break
            if(k%4==0)points?.add(FlightPoint(endX,endY))
        }
        points?.add(FlightPoint(endX,endY))
        val first=hits.firstOrNull();return Forecast(if(first!=null)HitKind.CELL else kind,first?.side?:side,endX,endY,0f,first,hits.toList())
    }
}
