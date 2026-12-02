package com.wriggleblast.game

import kotlin.math.*

/** Shared symmetric environment settings, serialized by stable enum ordinal. */
enum class MatchPacing(val start:Float,val initial:Float,val maximum:Float,val ramp:Float,val water:Float){
    DUEL(24f,1.8f,3.8f,130f,.72f),
    EASY(30f,1.2f,2.5f,150f,.40f),
    NORMAL(24f,1.8f,3.8f,130f,.72f),
    HARD(18f,2.3f,4.5f,110f,.90f);
    companion object{
        fun cpu(level:BotDifficulty)=when(level){BotDifficulty.EASY->EASY;BotDifficulty.NORMAL->NORMAL;BotDifficulty.HARD->HARD}
    }
}

/** Fixed deterministic supply placement: three distinct items initially, one
 * incoming pair reward every other pair. A mark survives repainting. */
internal object Supplies {
    fun initial(cells:MutableList<Cell>,side:Int,anchor:Int,round:Int){
        for(kind in 0..2){
            val row=anchor+kind
            val wanted=2+kind*3
            val c=cells.firstOrNull{it.side==side&&it.row==row&&it.col==wanted}?:continue
            val i=cells.indexOf(c);cells[i]=c.copy(supply=Math.floorMod(kind+round-1,3))
        }
    }
    fun incoming(row:Int,col:Int,anchor:Int,round:Int):Int{
        val pair=-anchor/2
        if(pair%2!=1||row!=anchor+1||col!=1+Math.floorMod(pair*3+round,9))return -1
        return Math.floorMod(pair/2+round-1,3)
    }
}

/** One shared, deterministic ceiling schedule. Logical rows never teleport. */
internal object Ceiling {
    const val BOTTOM=321f
    fun distance(time:Float,practice:Boolean,pacing:MatchPacing=MatchPacing.DUEL):Float{
        if(practice)return 0f
        val t=(time-pacing.start).coerceAtLeast(0f);val ramp=min(t,pacing.ramp);val delta=pacing.maximum-pacing.initial
        return pacing.initial*t+delta*ramp*ramp/(2f*pacing.ramp)+delta*(t-ramp)
    }
    fun anchor(distance:Float)=-2*ceil(distance/64f).toInt()
    fun warning(time:Float,practice:Boolean,pacing:MatchPacing=MatchPacing.DUEL)=!practice&&time in (pacing.start-5f)..pacing.start
    // New rows enter behind the ceiling rail, not inside the visible board.
    fun pair(cells:MutableList<Cell>,anchor:Int,offset:Float,round:Int){
        for(s in 0..1)for(row in anchor..anchor+1)for(col in 0 until COLS){
            val color=Math.floorMod(col/2+row+s+round+(col*13+row*7+round*3).ushr(1)%2,COLORS)
            cells.add(Cell(s,row,col,color,offset,Supplies.incoming(row,col,anchor,round)))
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
