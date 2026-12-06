package com.wriggleblast.game

import kotlin.math.*

/** Single flight integrator for the authoritative game and the visual/AI forecast. */
internal data class GateContact(val owner:Int,val time:Float,val x:Float,val y:Float,val top:Float,val bottom:Float,val blocked:Boolean,val incomingSide:Int=-1,val water0:Float=Float.NaN,val water1:Float=Float.NaN)
internal data class LaunchGeometry(val owner:Int,val pivotX:Float,val pivotY:Float,val nominalX:Float,val nominalY:Float,val x:Float,val y:Float,val contact:GateContact?){
    val length get()=hypot(x-pivotX,y-pivotY)
}
internal data class GateSweep(val fraction:Float,val contact:GateContact)
internal class GateTrace {
    var enabled = false
    private val lines = ArrayDeque<String>()
    fun record(line: String) {
        if (lines.size == 160) lines.removeFirst()
        lines.addLast(line)
    }
    fun last(): String? = lines.lastOrNull()
    fun export(): String = lines.joinToString("\n")
}
internal object FlightPhysics {
    /** Validate the barrel segment before creating any shot; owner is the authoritative origin. */
    fun launchGeometry(owner:Int,x:Float,water:Float,aim:Float,time:Float,w0:Float,w1:Float):LaunchGeometry{
        val a=aim*PI.toFloat()/180f;val py=water-PIVOT
        val mx=x+cos(a)*MUZZLE;val my=py-sin(a)*MUZZLE
        val hit=sweepGate(owner,x,py,mx,my,time,time,w0,w1,w0,w1)
        if(hit==null)return LaunchGeometry(owner,x,py,mx,my,mx,my,null)
        val q=(hit.fraction-.02f/MUZZLE).coerceIn(0f,1f)
        return LaunchGeometry(owner,x,py,mx,my,x+(mx-x)*q,py+(my-py)*q,hit.contact.copy(incomingSide=owner))
    }
    fun create(owner:Int,x:Float,water:Float,aim:Float,power:Float,color:Int,bomb:Boolean=false,id:Int=0,launchTime:Float=0f,scale:Float=FLIGHT_SCALE,w0:Float=if(owner==0)water else 455f,w1:Float=if(owner==1)water else 455f,launchObserver:((LaunchGeometry)->Unit)?=null):Shot{
        val a=aim*PI.toFloat()/180f;val v=launchSpeed(power,scale)
        val g=launchGeometry(owner,x,water,aim,launchTime,w0,w1);launchObserver?.invoke(g)
        val vx=cos(a)*v;val blocked=g.contact!=null
        return Shot(owner,g.x,g.y,if(blocked)(if(owner==0)-abs(vx) else abs(vx))*.8f else vx,-sin(a)*v,color,bomb,dividerHits=if(blocked)1 else 0,launchX=x,id=id,launchTime=launchTime)
    }
    const val MUZZLE=35f
    const val PIVOT=24f
    const val DT=1f/60f
    fun launchSpeed(power:Float,scale:Float=FLIGHT_SCALE):Float {val q=if(power.isFinite())power.coerceIn(0f,1f)else .5f;return (160f+440f*q)*scale}
    fun waterAfter(water:Float,time:Float,dt:Float,practice:Boolean,pacing:MatchPacing=MatchPacing.DUEL)=water // Standard and Practice modes: only explicit events move water.
    fun surgeStep(remaining:Float,dt:Float):Float = if(abs(remaining)<.05f)remaining else remaining*(1f-exp(-dt*5f))
    fun gateOpen(time:Float,w0:Float=455f,w1:Float=455f)=MovingGate.open(time,w0,w1)
    fun gravity(scale:Float)=if(scale==1.3f)557.7f else 330f*scale*scale
    /** Sweep the full projectile envelope across the wall, including the time-dependent
     * shutter edges. Aperture clearance is continuous within a tick. The derivative
     * bound includes projectile Y, scheduled motion and water-clamped aperture motion.
     * Subdivide only intervals that cannot be certified clear, then conservatively
     * reject unresolved tangency at sub-0.001-unit tolerance. */
    fun sweepGate(owner:Int,x0:Float,y0:Float,x1:Float,y1:Float,t0:Float,t1:Float,w0:Float,w1:Float,endW0:Float=w0,endW1:Float=w1):GateSweep?{
        val dx=x1-x0;val dy=y1-y0
        val left=MovingGate.X-MovingGate.CONTACT;val right=MovingGate.X+MovingGate.CONTACT
        if((x0<=left&&dx<=0f)||(x0>=right&&dx>=0f))return null
        val enter:Float;val exit:Float
        if(abs(dx)<.00001f){if(x0 !in left..right)return null;enter=0f;exit=1f}
        else {val a=(left-x0)/dx;val b=(right-x0)/dx;enter=max(0f,min(a,b));exit=min(1f,max(a,b));if(enter>exit)return null}
        fun at(q:Float)=t0+(t1-t0)*q
        fun waterA(q:Float)=w0+(endW0-w0)*q
        fun waterB(q:Float)=w1+(endW1-w1)*q
        fun clearance(q:Float)=MovingGate.clearance(y0+dy*q,at(q),waterA(q),waterB(q))
        val bound=abs(dy)+500f*abs(t1-t0)+9f*max(abs(endW0-w0),abs(endW1-w1))
        fun first(a:Float,b:Float,fa:Float,fb:Float,depth:Int):Float?{
            if(fa<=0f)return a
            if(min(fa,fb)>bound*(b-a)*.5f+.0001f)return null
            if(depth>=18||b-a<.0000038f)return if(min(fa,fb)<=.001f)a else null
            val m=(a+b)*.5f;val fm=clearance(m)
            return first(a,m,fa,fm,depth+1)?:first(m,b,fm,fb,depth+1)
        }
        val q=first(enter,exit,clearance(enter),clearance(exit),0)?:return null
        val time=at(q);val a=waterA(q);val b=waterB(q)
        // If a shot is caught inside a narrowing passage, return it to its entry side,
        // not whichever half of the wall its center happens to occupy.
        val incoming=when{ x0<=left->0; x0>=right->1; dx>.00001f->0; dx<-.00001f->1;else->owner }
        return GateSweep(q,GateContact(owner,time,x0+dx*q,y0+dy*q,MovingGate.top(time,a,b),MovingGate.bottom(time,a,b),true,incoming,a,b))
    }
    fun advance(p:Shot,dt:Float,time:Float,scale:Float=FLIGHT_SCALE,w0:Float=455f,w1:Float=455f,gateObserver:((GateContact)->Unit)?=null,startW0:Float=w0,startW1:Float=w1){
        val ox=p.x;val oy=p.y;p.age+=dt;p.vy+=gravity(scale)*dt;p.x+=p.vx*dt;p.y+=p.vy*dt
        val hit=sweepGate(p.owner,ox,oy,p.x,p.y,time-dt,time,startW0,startW1,w0,w1)
        if(hit!=null){
            gateObserver?.invoke(hit.contact)
            val left=MovingGate.X-MovingGate.CONTACT;val right=MovingGate.X+MovingGate.CONTACT
            val fromLeft=hit.contact.incomingSide==0
            p.vx=if(fromLeft)-abs(p.vx)*.8f else abs(p.vx)*.8f
            p.x=(if(fromLeft)left-.02f else right+.02f)+p.vx*dt*(1f-hit.fraction)
            p.dividerHits++
        }else if(gateObserver!=null&&(ox<MovingGate.X)!=(p.x<MovingGate.X)){
            val q=if(abs(p.x-ox)>.00001f)((MovingGate.X-ox)/(p.x-ox)).coerceIn(0f,1f)else 0f
            val at=time-dt*(1f-q);val a=startW0+(w0-startW0)*q;val b=startW1+(w1-startW1)*q
            gateObserver(GateContact(p.owner,at,ox+(p.x-ox)*q,oy+(p.y-oy)*q,MovingGate.top(at,a,b),MovingGate.bottom(at,a,b),false,if(p.vx>=0f)0 else 1,a,b))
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
    fun advanceCollision(p:Shot,dt:Float,time:Float,cells:List<Cell>,x0:Float,x1:Float,w0:Float,w1:Float,alive0:Boolean=true,alive1:Boolean=true,descentBySide:FloatArray?=null,scale:Float=FLIGHT_SCALE,startW0:Float=w0,startW1:Float=w1,gateObserver:((GateContact)->Unit)?=null):HitKind?{
        if(p.dynamite&&p.resting){
            p.age+=dt;p.y=min(p.y,(if(p.x<500f)w0 else w1)-4f)
            val gate=sweepGate(p.owner,p.x,p.y,p.x,p.y,time-dt,time,startW0,startW1,w0,w1)
            if(gate!=null){
                gateObserver?.invoke(gate.contact.copy(incomingSide=p.restEntrySide))
                p.x=if(p.restEntrySide==0)MovingGate.X-MovingGate.CONTACT-.02f else MovingGate.X+MovingGate.CONTACT+.02f
                p.dividerHits++
            }
            return if(p.age>=DYNAMITE_FUSE)HitKind.DETONATED else null
        }
        val n=ceil((hypot(p.vx,p.vy)+gravity(scale)*dt)*dt/5f).toInt().coerceIn(1,32);val sub=dt/n
        for(k in 1..n){
            val a=(k-1f)/n;val b=k.toFloat()/n
            advance(p,sub,time-dt+sub*k,scale,startW0+(w0-startW0)*b,startW1+(w1-startW1)*b,gateObserver,startW0=startW0+(w0-startW0)*a,startW1=startW1+(w1-startW1)*a)
            val hit=collision(p,cells,x0,x1,w0,w1,alive0=alive0,alive1=alive1,descentBySide=descentBySide,scale=scale)
            if(!p.dynamite){if(hit!=null)return hit;continue}
            if(hit==HitKind.ESCAPED||hit==HitKind.LOST)return hit
            if(p.age>=DYNAMITE_FUSE)return HitKind.DETONATED
            if(hit!=null){
                p.resting=true
                p.restEntrySide=when {
                    p.x<=MovingGate.X-MovingGate.CONTACT -> 0
                    p.x>=MovingGate.X+MovingGate.CONTACT -> 1
                    p.vx>0f -> 0
                    p.vx<0f -> 1
                    else -> p.owner
                }
                p.vx=0f;p.vy=0f
                if(hit==HitKind.WATER)p.y=(if(p.x<500f)w0 else w1)-4f
                return null
            }
        }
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
    fun trace(state:State,owner:Int,aim:Float,power:Float,laser:Boolean,points:MutableList<FlightPoint>?=null,time:Float=state.time,origin:Float=state.boats[owner].x,gateObserver:((GateContact)->Unit)?=null):Forecast{
        val b=state.boats[owner];val a=aim*PI.toFloat()/180f;val dx=cos(a);val dy=-sin(a)
        val w0=state.boats[0].water;val w1=state.boats[1].water
        val g=FlightPhysics.launchGeometry(owner,origin,b.water,aim,time,w0,w1)
        if(g.contact!=null){gateObserver?.invoke(g.contact);points?.add(FlightPoint(g.pivotX,g.pivotY));points?.add(FlightPoint(g.x,g.y));return Forecast(HitKind.LOST,owner,g.x,g.y,0f)}
        val x=g.x;val y=g.y
        val range=(if(laser)420f+260f*power else 270f+230f*power).coerceAtLeast(0f)
        val hits=linkedSetOf<Cell>();var endX=x;var endY=y;var kind=HitKind.LOST;var side=owner
        points?.add(FlightPoint(x,y))
        for(k in 1..ceil(range/3f).toInt()){
            val distance=min(range,k*3f);val prevX=endX;val prevY=endY;endX=x+dx*distance;endY=y+dy*distance
            val gate=FlightPhysics.sweepGate(owner,prevX,prevY,endX,endY,time,time,w0,w1)
            if(gate!=null){gateObserver?.invoke(gate.contact);endX=gate.contact.x;endY=gate.contact.y;side=gate.contact.incomingSide;break}
            if(gateObserver!=null&&(prevX<MovingGate.X)!=(endX<MovingGate.X)){
                val q=(MovingGate.X-prevX)/(endX-prevX)
                gateObserver(GateContact(owner,time,MovingGate.X,prevY+q*(endY-prevY),MovingGate.top(time,w0,w1),MovingGate.bottom(time,w0,w1),false,if(dx>0f)0 else 1,w0,w1))
            }
            side=if(endX<500f)0 else 1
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
