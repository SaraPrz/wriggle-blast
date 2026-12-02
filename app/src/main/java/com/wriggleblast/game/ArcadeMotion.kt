package com.wriggleblast.game

import kotlin.math.*

/** One shared, deterministic ceiling schedule. Logical rows never teleport. */
internal object Ceiling {
    const val START=12f
    const val BOTTOM=321f
    fun distance(time:Float,practice:Boolean):Float{
        if(practice)return 0f
        val t=(time-START).coerceAtLeast(0f);val ramp=min(t,100f)
        return 2.8f*t+.011f*ramp*ramp+2.2f*(t-ramp)
    }
    fun anchor(distance:Float)=-2*ceil(distance/64f).toInt()
    fun warning(time:Float,practice:Boolean)=!practice&&time in (START-3f)..START
    // New rows enter behind the ceiling rail, not inside the visible board.
    fun pair(cells:MutableList<Cell>,anchor:Int,offset:Float,round:Int){
        for(s in 0..1)for(row in anchor..anchor+1)for(col in 0 until COLS){
            val color=Math.floorMod(col/2+row+s+round+(col*13+row*7+round*3).ushr(1)%2,COLORS)
            cells.add(Cell(s,row,col,color,offset))
        }
    }
}

/** Fixed-step ballistic falling objects with damped angular motion at the surface. */
internal object FallingMotion {
    const val BLOCK_GRAVITY=220f
    const val CRATE_GRAVITY=110f
    fun gravity(crate:Boolean)=if(crate)CRATE_GRAVITY else BLOCK_GRAVITY
    fun fall(d:Debris,dt:Float){
        d.vy=(d.vy+gravity(d.crate)*dt).coerceAtMost(if(d.crate)125f else 265f)
        d.y+=d.vy*dt;d.x+=d.vx*dt
        val lo=d.side*500f+22f;val hi=d.side*500f+478f
        if(d.x<lo||d.x>hi){d.x=d.x.coerceIn(lo,hi);d.vx*=-.35f}
        d.vx*=exp(-dt*.65f);d.angle+=d.spin*dt
    }
    fun land(d:Debris,water:Float){d.waterAge=0f;d.y=water;d.vy=0f;d.spin*=.48f;d.vx*=.3f}
    fun float(d:Debris,water:Float,dt:Float){
        d.waterAge+=dt
        if(d.crate&&d.waterAge<CRATE_FLOAT){
            val target=water-4f
            d.vy+=(target-d.y)*48f*dt;d.vy*=exp(-dt*8f);d.y+=d.vy*dt
            d.x=(d.x+d.vx*dt).coerceIn(d.side*500f+22f,d.side*500f+478f);d.vx*=exp(-dt*2.1f)
            d.spin+=(-d.angle*20f)*dt;d.spin*=exp(-dt*5f);d.angle+=d.spin*dt
        }else{
            val target=water+(d.waterAge-(if(d.crate)CRATE_FLOAT else 0f)).coerceAtLeast(0f)*(if(d.crate)30f else 48f)
            d.y=target;d.spin*=exp(-dt*2.8f);d.angle+=d.spin*dt
        }
    }
}

/** Cosmetic springs never change a collider or the cannon pivot. */
internal class CaptainMotion {
    var tilt=0f;private set
    var heave=0f;private set
    var recoil=0f;private set
    var bodyLean=0f;private set
    var reaction=0f;private set
    var pose=0;private set // idle, move, aim, fire, hurt, repair, cheer
    private var tiltV=0f;private var heaveV=0f;private var previousSpeed=0f
    private var eventLeft=0f
    fun trigger(kind:Int){pose=kind;eventLeft=when(kind){3->.24f;4->.48f;5->.7f;6->.65f;else->.15f};reaction=1f
        if(kind==3){recoil=1f;heaveV+=15f}
        if(kind==4)heaveV+=22f
        if(kind==5||kind==6)heaveV-=13f
    }
    fun step(dt:Float,speed:Float,aiming:Boolean){
        if(dt<=0f)return
        val t=dt.coerceAtMost(.05f)
        val acceleration=((speed-previousSpeed)/t).coerceIn(-12f,12f);previousSpeed=speed
        val target=if(aiming)0f else -speed*4f-acceleration*.26f
        tiltV+=(target-tilt)*100f*t;tiltV*=exp(-t*13f);tilt=(tilt+tiltV*t).coerceIn(-6f,6f)
        heaveV+=(-heave*105f+abs(acceleration)*1.8f)*t;heaveV*=exp(-t*11f);heave=(heave+heaveV*t).coerceIn(-2.2f,2.2f)
        bodyLean+=(-speed*2.6f-bodyLean)*(1f-exp(-t*13f));recoil*=exp(-t*13f);reaction*=exp(-t*4.4f)
        eventLeft=(eventLeft-t).coerceAtLeast(0f)
        if(aiming)pose=2 else if(eventLeft==0f)pose=if(abs(speed)>.12f)1 else 0
    }
}
