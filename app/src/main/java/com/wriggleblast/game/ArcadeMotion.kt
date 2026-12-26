package com.wriggleblast.game

import kotlin.math.*

/** Shared symmetric environment settings, serialized by stable enum ordinal. */
enum class MatchPacing(val start:Float,val initial:Float,val maximum:Float,val ramp:Float,val water:Float){
    DUEL(24f,1.8f,3.8f,130f,.72f),
    EASY(30f,1.5f,3.2f,150f,.40f),
    NORMAL(24f,1.8f,3.8f,130f,.72f),
    HARD(18f,2.3f,4.5f,110f,.90f);
    companion object{
        fun cpu(level:BotDifficulty)=when(level){BotDifficulty.EASY->EASY;BotDifficulty.NORMAL->NORMAL;BotDifficulty.HARD->HARD}
    }
}

/** Symmetric deterministic rotations. Every starting board exposes all six types. */
internal object Supplies {
    private val rotation=intArrayOf(5,2,0,4,1,3)
    fun kind(index:Int)=rotation[Math.floorMod(index,rotation.size)]
    fun incoming(row:Int,col:Int,anchor:Int,round:Int):Int{
        val pair=-anchor/2
        if(row!=anchor+1||col!=1+Math.floorMod(pair*3+round,9))return -1
        return 0
    }
    fun mark(cells:MutableList<Cell>,side:Int,kind:Int):Boolean{
        // Prefer visible bottom edges: reachable directly without clearing a roof.
        val exposed=cells.filter{it.side==side&&it.y in 65f..295f&&it.supply<0}.filter{c->cells.none{it.side==side&&it.y>c.y&&abs(it.x-c.x)<30f&&it.y-c.y<40f}}
        val choice=exposed.sortedWith(compareByDescending<Cell>{it.y}.thenBy{abs(it.col-(2+kind))}.thenBy{it.col}).firstOrNull()?:return false
        cells[cells.indexOf(choice)]=choice.copy(supply=0);return true
    }
}

/** One shared, deterministic ceiling schedule. Logical rows never teleport. */
internal object Ceiling {
    // Let descending cells threaten a boat at its baseline waterline before release.
    // The descent speed is unchanged; 390 permits a short physical danger window.
    const val BOTTOM=390f
    fun distance(time:Float,practice:Boolean,pacing:MatchPacing=MatchPacing.DUEL):Float{
        if(practice)return 0f
        val t=(time-pacing.start).coerceAtLeast(0f);val ramp=min(t,pacing.ramp);val delta=pacing.maximum-pacing.initial
        return pacing.initial*t+delta*ramp*ramp/(2f*pacing.ramp)+delta*(t-ramp)
    }
    fun anchor(distance:Float)=-2*ceil(distance/64f).toInt()
    fun warning(time:Float,practice:Boolean,pacing:MatchPacing=MatchPacing.DUEL)=!practice&&time in (pacing.start-5f)..pacing.start
    // New rows enter behind the ceiling rail, not inside the visible board.
    fun pair(cells:MutableList<Cell>,anchor:Int,offset:Float,round:Int,onlySide:Int=-1){
        for(s in if(onlySide in 0..1)onlySide..onlySide else 0..1)for(row in anchor..anchor+1)for(col in 0 until COLS){
            val pair=-anchor/2;val phase=Math.floorMod(pair+round,8);val band=when(phase){0->(col+row-anchor)/2;1->abs(col-5)/2;2->(col+(row-anchor)*2)/3;3->(if(col<5)col else 10-col)/2;4->(col+pair%3)/3;5->(col*col/7+row-anchor);6->(col/2+(if(col%4<2)0 else row-anchor));else->(abs(col-((pair*3)%11))/3+row-anchor)};val palette=listOf(0,4,3,2,1);val color=palette[Math.floorMod(band+pair/2+round,COLORS)]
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
    // Swept relative contact against a rounded captain envelope plus the visible hull.
    // These are common, conservative gameplay shapes; visual springs remain cosmetic.
    private data class Contact(val time:Float,val x:Float,val y:Float,val nx:Float,val ny:Float)
    fun rebound(d:Debris,oldX:Float,oldY:Float,boatOldX:Float,oldWater:Float,boatX:Float,water:Float,boatV:Float):Boolean{
        val ax=oldX-boatOldX;val ay=oldY-oldWater;val bx=d.x-boatX;val by=d.y-water
        // Captain head is centered about 54 units above water, with 28/31 radii,
        // expanded by the 17-unit falling tile. Hull half-width is 49+17.
        fun head():Contact?{
            val rx=45f;val ry=48f;val cy=-54f
            val x=ax/rx;val y=(ay-cy)/ry;val dx=(bx-ax)/rx;val dy=(by-ay)/ry
            val a=dx*dx+dy*dy;val b=2f*(x*dx+y*dy);val c=x*x+y*y-1f
            val time=if(c<=0f)0f else {if(a<1e-8f)return null;val det=b*b-4f*a*c;if(det<0f)return null;(-b-sqrt(det))/(2f*a)}
            if(time !in 0f..1f)return null
            var u=x+dx*time;var v=y+dy*time;val len=hypot(u,v)
            if(len<.0001f){u=0f;v=-1f}else{u/=len;v/=len}
            val nx=u/rx;val ny=v/ry;val nl=hypot(nx,ny)
            return Contact(time,u*rx,cy+v*ry,nx/nl,ny/nl)
        }
        fun hull():Contact?{
            val left=-66f;val right=66f;val top=-33f;val bottom=8f
            var enter=0f;var exit=1f;var face=0
            fun axis(a:Float,b:Float,lo:Float,hi:Float,lowFace:Int,highFace:Int):Boolean{val delta=b-a;if(abs(delta)<.00001f)return a in lo..hi;val u=(lo-a)/delta;val v=(hi-a)/delta;val start=min(u,v);if(start>enter){enter=start;face=if(delta>0f)lowFace else highFace};exit=min(exit,max(u,v));return enter<=exit&&exit>=0f&&enter<=1f}
            if(!axis(ax,bx,left,right,1,2)||!axis(ay,by,top,bottom,3,4))return null
            if(face==0){if(ax !in left..right||ay !in top..bottom)return null;face=if(ay<0f)3 else if(ax<0f)1 else 2}
            val x=ax+(bx-ax)*enter;val y=ay+(by-ay)*enter
            return when(face){1->Contact(enter,left,y,-1f,0f);2->Contact(enter,right,y,1f,0f);3->Contact(enter,x,top,0f,-1f);else->Contact(enter,x,bottom,0f,1f)}
        }
        val a=head();val h=hull();val contact=if(a!=null&&(h==null||a.time<=h.time))a else h?:return false
        // Resolve position to the actual entry surface. A shallow follow-up deflection
        // sends already-resolved debris away instead of continually launching it upward.
        val lo=d.side*500f+22f;val hi=d.side*500f+478f
        var direction=when{d.contactResolved&&abs(boatV)>20f->-sign(boatV);contact.nx<-.10f->-1f;contact.nx>.10f->1f;abs(boatV)>20f->-sign(boatV);d.vx<0f->-1f;else->1f}
        if(boatX+direction*70f !in lo..hi)direction=-direction
        d.x=boatX+contact.x+contact.nx*.35f;d.y=water+contact.y+contact.ny*.35f
        if(d.x !in lo..hi){d.x=d.x.coerceIn(lo,hi);d.y=min(d.y,water-102.35f)}
        val relX=d.vx-boatV;val dot=relX*contact.nx+d.vy*contact.ny
        val reflectedY=d.vy-(if(dot<0f)1.48f*dot*contact.ny else 0f)
        val speed=max(if(d.contactResolved)150f else 105f,abs(relX)*.55f+65f).coerceAtMost(200f)
        d.vy=if(contact.ny>.5f)max(35f,reflectedY) else -min(if(d.contactResolved)48f else 155f,max(if(d.contactResolved)28f else 65f,abs(reflectedY)))
        d.vx=direction*speed;d.spin=(direction*(95f+speed*.65f)).coerceIn(-240f,240f);return true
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
    fun trigger(kind:Int){pose=kind;eventLeft=when(kind){3->.24f;4->.48f;5->.7f;6->.65f;7->SinkingMotion.DURATION;8->1.2f;9->.6f;else->.15f};reaction=1f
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

/** Deterministic aperture; crossing tests and artwork share these bounds. */
internal object MovingGate {
    const val X=500f
    const val TOP=43f
    const val BOTTOM=474f
    const val RADIUS=6f
    const val WALL_HALF=8f
    const val CONTACT=RADIUS+WALL_HALF
    const val OPEN_SECONDS=10f
    const val CLOSING=.4f
    const val RELOCATING=1f
    const val OPENING=.4f
    const val CYCLE=OPEN_SECONDS+CLOSING+RELOCATING+OPENING
    private val positions=floatArrayOf(258f,178f,338f)
    private fun index(time:Float)=floor(time.coerceAtLeast(0f)/CYCLE).toInt()%positions.size
    private fun elapsed(time:Float)=time.coerceAtLeast(0f)%CYCLE
    private fun ease(x:Float):Float{val t=x.coerceIn(0f,1f);return t*t*(3f-2f*t)}
    fun phase(time:Float):Int{
        val t=elapsed(time)
        return when{t<OPEN_SECONDS->0;t<OPEN_SECONDS+CLOSING->1;t<OPEN_SECONDS+CLOSING+RELOCATING->2;else->3}
    }
    const val FULL_HALF=58f
    // Include decorative wave crests (up to 6.7 units) and the edge trim.
    const val DRY_CLEARANCE=12f
    private fun dryBottom(w0:Float,w1:Float)=min(BOTTOM,min(w0,w1)-DRY_CLEARANCE).coerceAtLeast(TOP)
    private fun room(w0:Float,w1:Float)=dryBottom(w0,w1)-TOP-2f*FULL_HALF
    fun center(time:Float,w0:Float=455f,w1:Float=455f):Float{
        val n=index(time);val old=positions[n];val next=positions[(n+1)%positions.size]
        val desired=old+(next-old)*ease((elapsed(time)-OPEN_SECONDS-CLOSING)/RELOCATING)
        val bottom=dryBottom(w0,w1)
        if(room(w0,w1)<=0f)return (TOP+bottom)*.5f
        return desired.coerceIn(TOP+FULL_HALF,bottom-FULL_HALF)
    }
    fun half(time:Float,w0:Float=455f,w1:Float=455f):Float{
        val t=elapsed(time)
        val scheduled=when(phase(time)){0->FULL_HALF;1->FULL_HALF*(1f-ease((t-OPEN_SECONDS)/CLOSING));2->0f;else->FULL_HALF*ease((t-OPEN_SECONDS-CLOSING-RELOCATING)/OPENING)}
        // Fully shut if a complete aperture cannot fit; gradually narrow before
        // reaching that limit so water movement does not teleport shutter edges.
        return scheduled*ease(room(w0,w1)/12f)
    }
    fun top(time:Float,w0:Float=455f,w1:Float=455f)=center(time,w0,w1)-half(time,w0,w1)
    fun bottom(time:Float,w0:Float=455f,w1:Float=455f)=center(time,w0,w1)+half(time,w0,w1)
    fun open(time:Float,w0:Float=455f,w1:Float=455f)=phase(time)==0&&half(time,w0,w1)>=RADIUS
    // Signed geometric clearance; positive means the whole projectile is in dry aperture or above the wall.
    fun clearance(y:Float,time:Float,w0:Float=455f,w1:Float=455f):Float{
        val center=center(time,w0,w1);val half=half(time,w0,w1)
        return max(TOP-RADIUS-y,half-RADIUS-abs(y-center))
    }
    fun passes(y:Float,time:Float,w0:Float=455f,w1:Float=455f)=y+RADIUS<TOP||(half(time,w0,w1)>=RADIUS&&clearance(y,time,w0,w1)>=0f)
}

enum class LifePhase { ALIVE, SINKING, SUBMERGED, ELIMINATED }
internal object SinkingMotion {
    const val SUBMERGE=1.95f
    const val DURATION=2.55f
    fun depth(age:Float):Float{
        val t=(age/SUBMERGE).coerceIn(0f,1f)
        return 106f*t*t*(2f-t)
    }
    fun tilt(age:Float,cause:Int):Float{
        val t=(age/SUBMERGE).coerceIn(0f,1f)
        return (if(cause==2)-1f else 1f)*(32f*t+sin(t*PI.toFloat()*3f)*5f*(1f-t))
    }
}

internal object MineObstacle {
    fun resolve(q:Tricks,old:Float,next:Float,lo:Float,hi:Float):Float{
        if(q.minePhase!=MinePhase.FLOATING&&q.minePhase!=MinePhase.TRIGGERED)return next
        val left=q.mineX-MINE_CONTACT;val right=q.mineX+MINE_CONTACT
        return (if(old<=q.mineX)min(next,left)else max(next,right)).coerceIn(lo,hi)
    }
}
internal enum class FallAudioStage { DESCENT, BOAT, WATER, BOUNCE, SETTLE, REBOUND }
data class FallAudioEvent(val id:Int,val source:Int,val side:Int,val kind:Int,val stage:Int,val at:Float,val outcome:Int=0)
enum class HazardKind(val gravity:Float,val terminal:Float,val radius:Float,val damage:Int,val floatTime:Float,val spin:Float,val title:String,val cue:String){
    ANVIL(1000f,420f,25f,22,0f,75f,"Anvil","anvil"),
    SAFE(850f,380f,26f,18,0f,42f,"Safe","safe"),
    TIRE(650f,300f,21f,0,4f,115f,"Tire","tire"),
    DUCK(520f,240f,19f,0,5f,28f,"Rubber duck","duck"),
    PIANO(940f,410f,28f,22,0f,42f,"Piano","piano"),
    GUITAR(570f,260f,23f,0,3f,108f,"Guitar","guitar"),
    DRUM_KIT(850f,380f,26f,18,0f,55f,"Drum kit","drums");
    val waterRise get()=if(damage>0)2f else 0f
    val descentCue get()=cue+"_fall"
    val impactCue get()=cue+"_impact"
    companion object {
        // 18/24 heavy, same as the prior 9/12 cycle. Stable IDs; no new spawn clock.
        private val cycle=listOf(DUCK,ANVIL,SAFE,PIANO,TIRE,ANVIL,DRUM_KIT,SAFE,DUCK,ANVIL,PIANO,SAFE,GUITAR,ANVIL,DRUM_KIT,PIANO,DUCK,SAFE,ANVIL,DRUM_KIT,GUITAR,PIANO,SAFE,ANVIL)
        fun punishment(index:Int)=cycle[Math.floorMod(index,cycle.size)]
    }
}
internal object FallAudioRules {
    fun key(event:FallAudioEvent):String?{val stage=FallAudioStage.values().getOrNull(event.stage)?:return null;if(event.kind==-1)return when(stage){FallAudioStage.REBOUND->"block_rebound";FallAudioStage.WATER->"block_rebound_water";else->null};val kind=HazardKind.values().getOrNull(event.kind)?:return null;return when(stage){FallAudioStage.DESCENT->kind.descentCue;FallAudioStage.BOAT->kind.impactCue;FallAudioStage.WATER,FallAudioStage.BOUNCE->kind.cue+"_water";FallAudioStage.SETTLE->if(kind.damage>0)"hazard_settle"else "hazard_settle_light";else->null}}
}
data class Hazard(val id:Int,val side:Int,val kind:HazardKind,val x:Float,var y:Float=25f,var vy:Float=0f,var angle:Float=0f,var spin:Float=0f,var warning:Float=0f,var waterAge:Float=-1f,var contacted:Boolean=false,var bounced:Boolean=false,val shotId:Int=0,val escapedAt:Float=-1f,var elapsed:Float=0f,var descentSent:Boolean=false)
internal object HazardMotion {
    fun step(h:Hazard,water:Float,dt:Float){
        h.elapsed+=dt
        if(h.warning>0f){h.warning=(h.warning-dt).coerceAtLeast(0f);if(h.shotId==0)return}
        // Punishment warnings overlap visible motion. At high water the approach slows
        // until a minimum dodge window has elapsed, then normal gravity resumes.
        if(h.waterAge<0f){
            h.vy=(h.vy+h.kind.gravity*dt).coerceAtMost(h.kind.terminal)
            val next=h.y+h.vy*dt
            val approach=if(h.shotId!=0&&h.elapsed<.65f&&h.kind.damage>0)min(next,water-56f)else next
            h.y=max(h.y,approach);h.angle+=h.spin*dt
            if(h.y>=water){
                h.y=water
                if(h.kind in listOf(HazardKind.TIRE,HazardKind.GUITAR)&&!h.bounced){h.bounced=true;h.vy=-65f;h.spin*=.6f}
                else {h.waterAge=0f;h.vy=0f;h.spin*=.25f}
            }
        }else{
            h.waterAge+=dt
            if(h.waterAge<h.kind.floatTime){
                h.vy+=(water-5f-h.y)*35f*dt;h.vy*=exp(-dt*7f);h.y+=h.vy*dt
                h.spin+=-h.angle*12f*dt;h.spin*=exp(-dt*4f);h.angle+=h.spin*dt
            }else{h.y=water+(h.waterAge-h.kind.floatTime)*55f;h.spin*=exp(-dt*4f);h.angle+=h.spin*dt}
        }
    }
    fun punishment(id:Int,shot:Shot,kind:HazardKind,time:Float)=Hazard(id,shot.owner,kind,shot.launchX,y=25f,vy=if(kind.damage>0)160f else 100f,spin=kind.spin,warning=.48f,shotId=shot.id,escapedAt=time)
    fun warning(kind:HazardKind,pacing:MatchPacing)=if(kind.damage==0).3f else if(pacing==MatchPacing.EASY)1.3f else .95f
    // Relative swept segment against boat bounds, including the boat's movement during the tick.
    fun intersectsBoat(h:Hazard,oldY:Float,oldX:Float,oldWater:Float,x:Float,water:Float):Boolean{
        var enter=0f;var exit=1f
        fun axis(a:Float,b:Float,lo:Float,hi:Float):Boolean{
            val d=b-a
            if(abs(d)<.00001f)return a in lo..hi
            val u=(lo-a)/d;val v=(hi-a)/d
            enter=max(enter,min(u,v));exit=min(exit,max(u,v));return enter<=exit
        }
        val w=h.kind.radius+24f
        return axis(h.x-oldX,h.x-x,-w,w)&&axis(oldY-oldWater,h.y-water,-40f,12f)
    }
    fun expired(h:Hazard)=h.waterAge>=h.kind.floatTime+1.25f||h.y>HEIGHT+40f
}

/** Read-only Meteor presentation helper. Mirrors Engine.advanceMeteors' sweep with the
 * shared constants, excludes cells already passed by the falling meteor, and predicts the
 * currently expected collision surface. It never mutates state and is not a safety guarantee. */
internal object MeteorTelegraph {
    /** Ticks until the engine's next descending step reaches [target] from [y]. */
    private fun ticksToReach(y:Float,target:Float):Int{
        val step=METEOR_FALL_SPEED*FlightPhysics.DT
        var at=y;var ticks=0
        while(at<target&&ticks<1024){at+=step;ticks++}
        return ticks.coerceAtLeast(1)
    }
    fun impactedCell(cells:List<Cell>,side:Int,x:Float,meteorY:Float,water:Float):Cell?{
        var next:Cell?=null
        for(c in cells)if(c.side==side&&abs(c.x-x)<=METEOR_LANE_HALF&&c.y-METEOR_CELL_OFFSET>=meteorY-METEOR_SWEEP_SLACK&&(next==null||c.y<next.y))next=c
        val hit=next?:return null
        // Compare the first tick each surface enters the engine's sweep, including the
        // water check's shared tick and the engine's cell-before-water priority.
        val cellTick=ticksToReach(meteorY,hit.y-METEOR_CELL_OFFSET-METEOR_SWEEP_SLACK)
        val waterTick=ticksToReach(meteorY,water-METEOR_WATER_OFFSET)
        return hit.takeIf{cellTick<=waterTick}
    }
    fun impactY(cells:List<Cell>,side:Int,x:Float,meteorY:Float,water:Float):Float=impactedCell(cells,side,x,meteorY,water)?.y?:(water-METEOR_WATER_OFFSET)
}

/** Authored color islands, top-supported hanging formations and intentional gaps.
 * Both sides use exactly the same local geometry. */
internal object BoardLayouts {
    private val sourceNames=arrayOf("Coral arch","Tidal islands","Candy bridge","Seashell","Lagoon","Hanging lanterns","Garden","Ribbon","Twin coves","Wave crest","Festival","Pearl necklace","Diamond rain","Twin arches","Crown","Zigzag","Ladder","Kite tails","Comet","Honeycomb","Harbor bridge","Chevron","Towers","Cascade","Sunburst","Jewel drops","Lantern bridge","Crescent","Twin diamonds","Star crown","Coral fingers","Moon gate","Kelp cascade","Woven ribbon","Turtle shell","Crystal cave","Fireflies","Harbor steps","Ribbon tails","Treasure vault","Octopus","Rainbow waterfall","Sailcloth","Island chain","Jigsaw reef","Double helix")
    private val sourcePatterns=arrayOf(
        arrayOf("00111222333","011...22233","11.....22..","1.......2..","........22."),
        arrayOf("000.111.222","000.111.222",".00..1..22.",".....1....."),
        arrayOf("00112233444",".011223344.","..1122334..","...12233...","....223...."),
        arrayOf("..0011122..",".000111222.","..0011122..","...01122..."),
        arrayOf("33344400011","333...00011","33.....00.1","3.........1"),
        arrayOf("00011122233",".00.1.22.33",".00.1.22.33","....1...33."),
        arrayOf("000.111.222","000.111.222",".03.141.202","..33.44.00.","...3.4..0.."),
        arrayOf("..0011122..",".000111222.","..0033322..","...34443...","....444...."),
        arrayOf("00011.22333","00011.22333",".001...233.","..0.....3.."),
        arrayOf("00011122233","00111222333","..11122..33","...11....3."),
        arrayOf("00112233444","0.112.334.4","00.122.344.","0...2...4..","....22....."),
        arrayOf("00011122233",".00.1.22.33","..0.1..2.3.","....1......"),
        arrayOf("00112233444",".011.233.44","..1...3...4",".11..33..44","..1...3...4"),
        arrayOf("00011122233","00...1.2233","0...11..233","00..1...33."),
        arrayOf("0.111.222.3","00111222333",".001.2233..","..0...2...."),
        arrayOf("01222333144",".011.33344.","..1122..4..","...122.....","....2......"),
        arrayOf("000..111222","00...11.222","000..11.22.","..0..11.2..","..0..1..2.."),
        arrayOf("..0011122..",".000.12222.","..0...2....","..00..22...","...0...2..."),
        arrayOf("00011122233","..011222333","...1122333.","....1233...",".....23...."),
        arrayOf("00112233444","001.223.444",".11223344..",".1.2.3.4..."),
        arrayOf("00011122233","00.11122.33","00..1.2..33","000.1.2.333","0.........3"),
        arrayOf("00112233444",".0011223344","..001122334","...00112233"),
        arrayOf("000.111.222","000.111.222","00..111..22","00...1...22","0....1....2"),
        arrayOf("00011122233","00011222.33",".001122...3","..0112.....","...01......"),
        arrayOf("..0123210..",".011232110.","00112223311",".00.2.3.11.","....222...."),
        arrayOf("00011122233",".0..1..2..3",".00.11.22.3","..0..1..2..",".....11...."),
        arrayOf("00111222333","0.1.2.3.4.0","00112233440","..1.2.3.4..","..11...44.."),
        arrayOf("01233443210","0.2.....2.0","00.......00",".11.....11.","..2222222.."),
        arrayOf("0011...2233",".011...233.","..111.333..","...1...3..."),
        arrayOf("0.1.2.3.4.0","00112233440",".011223344.","..1122334..","...1.2.3..."),
        arrayOf("00011122233","0.0.1.2.3.3","0.0.1.2.3.3","0...1...3..","....11....."),
        arrayOf("..0011122..",".00.....22.","00.......22","00.......22",".00.....22."),
        arrayOf("00112233444","0..1..2..44","00.11.22..4",".00.11.22..","..0..1..2.."),
        arrayOf("01234012340",".123401234.","..2340123..","...34012...","....4.1...."),
        arrayOf("...00111...","..0011222..",".001122333.","00112233444",".0.1.2.3.4."),
        arrayOf("00011122233","00..11...33","0....1....3","00...1...33",".00..1..33."),
        arrayOf("000.111.222",".00.11.22..","..0.1.2....","..333444...","...33.44..."),
        arrayOf("00112233444","001122334..","0011223....","00112......","001........"),
        arrayOf("00111222333",".001.2233..","..0.1.2.3..","...11.22...","....1.2...."),
        arrayOf("00011122233","00.11122.33","00.1...2.33","00.11122.33","..00...33.."),
        arrayOf("..0011122..",".000111222.","00112233444","0.1.2.3.4.4","0...2...4.."),
        arrayOf("01234012340","00112233440","..112233...","..1..3.....","..1..33...."),
        arrayOf("00112233444","0.1.2.3.4..","..112233...","...1.3.....","....33....."),
        arrayOf("00.111.222.","00111222333","00.1.2.333.","0..1...3...","...11..33.."),
        arrayOf("00112233444","00.112.344.","0.1112233..","..11.223...","....22....."),
        arrayOf("00112233444",".011...344.","..112233...","...12.33...","...1...3...")
    )
    private val sourceFamilies=listOf("Arches","Islands","Bridges","Jewels","Islands","Jewels","Mosaics","Waves","Arches","Waves","Mosaics","Jewels","Jewels","Arches","Jewels","Waves","Bridges","Jewels","Waves","Mosaics","Bridges","Waves","Islands","Waves","Jewels","Jewels","Bridges","Arches","Jewels","Jewels","Islands","Arches","Waves","Mosaics","Islands","Arches","Islands","Waves","Waves","Bridges","Islands","Mosaics","Bridges","Islands","Mosaics","Waves")
    // Retire repetitive striped wedges, ladders and near-identical tails.
    private val selected=listOf(0,1,3,4,6,7,8,13,16,19,20,22,24,26,27,28,30,31,34,35,39,40,43,45)
    val names=selected.map{sourceNames[it]}.toTypedArray()
    // Candy Glass: authored local color islands and support bridges, 24 stable gallery IDs.
    val patterns=arrayOf(
        arrayOf("00111222333","0011...2333","00.......33","0.........3","11.......22"),
        arrayOf("000.111.222","000.111.222",".00.111.22.","..0..1..2..",".....11...."),
        arrayOf("..0011122..",".000111222.","..0033322..","...33333...","....444...."),
        arrayOf("33344400011","3334...0011","33.......11",".3.......1.","..44....00."),
        arrayOf("000.111.222","000.111.222",".00.141.22.","..33.4.00..","...3...0..."),
        arrayOf("..0011122..",".000111222.","..0033322..","...34443...","....444....",".....4....."),
        arrayOf("00011.22333","00011.22333",".001...233.","..11...22..","...1...2..."),
        arrayOf("00011122233","00..11...33","0....1....3","00...1...33",".00..1..33."),
        arrayOf("000..111222","00...111222","000...11.22","..00...1.2.","...0...1.2."),
        arrayOf("00112233444","001.223.444",".11223344..",".11.2.34...","..1...3...."),
        arrayOf("00011122233","00.11122.33","00..1.2..33","000.1.2.333","0.........3"),
        arrayOf("000.111.222","000.111.222","00..111..22","00...1...22","0....1....2"),
        arrayOf("..0011122..",".001111222.","00113332211",".00.333.11.","....333....",".....3....."),
        arrayOf("00111222333","00..1.2..33","00111.22233","..1.....2..","..11...22.."),
        arrayOf("00111222333","00.......33","00.......33",".11.....22.","..1112222..","....444...."),
        arrayOf("0011...2233",".011...233.","..111.333..","...11133...","....443...."),
        arrayOf("00011122233","000.1.2.333",".00.1.2.33.","..0.1.2.3..","....112...."),
        arrayOf("..0011122..",".000...222.","00.......22","00.......22",".00.....22.","..111.333.."),
        arrayOf("...00111...","..0001112..",".000112222.","00112233444",".00.22.44.."),
        arrayOf("00011122233","00..11...33","0....1....3","00...1...33",".00..1..33.","..00...33.."),
        arrayOf("00011122233","00.11122.33","00.1...2.33","00.11122.33","..00...33.."),
        arrayOf("..0011122..",".000111222.","00112233444","00..2.3..44","0...2......"),
        arrayOf("00.111.222.","00111222333","00.1.2.333.","0..1...3...","...11..33.."),
        arrayOf("00112233444",".011...344.","..112233...","...12.33...","...11.33...","....4.4....")
    )
    private val families=selected.map{sourceFamilies[it]}
    fun family(index:Int)=families[index]
    fun cells(index:Int,side:Int,anchor:Int=0,offset:Float=0f,round:Int=1,variation:Int=0):List<Cell>{
        val rows=patterns[index];val out=mutableListOf<Cell>();val random=kotlin.random.Random(variation xor (index*7919));val palette=listOf(listOf(0,4,3,2,1),listOf(3,1,2,0,4),listOf(4,0,2,1,3),listOf(2,0,4,3,1))[Math.floorMod(index+variation/4,4)]
        for((r,line) in rows.withIndex())for((c,ch) in line.withIndex())if(ch!='.')out+=Cell(side,anchor+r,c,palette[ch.digitToInt()],offset)
        // Seeded pruning changes the silhouette, never authoritative collision geometry.
        // Both arenas use the identical local seed; supply placement follows support validation.
        if(variation!=0){
            val notch=1+random.nextInt(9)
            out.removeAll{it.row>anchor+1&&abs(it.col-notch)<=if(variation%3==0)1 else 0}
        }
        // Keep only connected cells under the exact engine distance threshold.
        val seen=out.filter{it.row==anchor}.toMutableSet()
        var changed=true
        while(changed){changed=false;for(c in out)if(c !in seen&&seen.any{(it.x-c.x).pow(2)+(it.y-c.y).pow(2)<1600f}){seen.add(c);changed=true}}
        out.retainAll(seen)
        val exposed=out.filter{c->out.none{it.y>c.y&&abs(it.x-c.x)<30f&&it.y-c.y<40f}}.sortedBy{it.col}
        val pool=(exposed+out.sortedByDescending{it.row}).distinct();val candidates=mutableListOf<Cell>()
        val columns=if(variation==0)listOf(5,2,8,0,10,4)else listOf(5,2,8,0,10,4).shuffled(random)
        for(col in columns){val target=(exposed.filter{it !in candidates}.ifEmpty{pool.filter{it !in candidates}}).minWithOrNull(compareBy<Cell>{abs(it.col-col)}.thenByDescending{it.row})?:break;candidates+=target}
        for(k in candidates.indices){val target=candidates[k];val i=out.indexOf(target);out[i]=target.copy(supply=0)}
        return out
    }
}

internal class BoardBag(seed:Int,previous:Int=-1){
    private val rng=kotlin.random.Random(seed)
    private val remaining=mutableListOf<Int>()
    private var last=previous.takeIf{it in BoardLayouts.patterns.indices}?:-1
    fun next():Int{
        if(remaining.isEmpty())remaining.addAll(BoardLayouts.patterns.indices.shuffled(rng))
        val index=remaining.indexOfFirst{it!=last&&(last<0||BoardLayouts.family(it)!=BoardLayouts.family(last))}
        last=remaining.removeAt(if(index>=0)index else 0);return last
    }
    fun variation()=rng.nextInt(1,100000)
}

/** Stable per-event candidate IDs; persisted by resource name rather than UI index. */
internal object CueChoices {
    val options=linkedMapOf(
        "cannon_fire" to listOf("wb31_cannon_fire","fx_0"),
        "cannon_reload" to listOf("wb31_cannon_reload","fx_10"),
        "bomb_launch" to listOf("wb31_bomb_launch","fx_18"),
        "bomb_explosion" to listOf("wb31_bomb_explosion","fx_4"),
        "dynamite_launch" to listOf("wb31_dynamite_launch","wb30_dynamite_launch"),
        "dynamite_fuse" to listOf("wb31_dynamite_fuse","wb30_dynamite_fuse"),
        "dynamite_explosion" to listOf("wb31_dynamite_explosion","wb30_dynamite_explosion"),
        "meteor_warning" to listOf("wb31_meteor_warning","wb30_meteor_warning"),
        "meteor_descent" to listOf("wb31_meteor_descent","wb30_meteor_descent"),
        "meteor_impact" to listOf("wb31_meteor_impact","wb30_meteor_impact"),
        "mine_activate" to listOf("wb31_mine_activate","wb27_mine_activate"),
        "mine_splash" to listOf("wb31_mine_splash","wb28_mine_splash"),
        "mine_fuse" to listOf("wb31_mine_fuse","wb28_mine_fuse"),
        "fish_armed" to listOf("wb31_fish_armed","wb27_fish_armed"),
        "block_recolor" to listOf("wb31_block_recolor","fx_17"),
        "projectile_bounce" to listOf("wb31_projectile_bounce","fx_1"),
        "direct_hit" to listOf("wb31_direct_hit","fx_1"),
        "small_splash" to listOf("wb31_small_splash","fx_2"),
        "block_water_impact" to listOf("wb31_block_water_impact","fx_2"),
        "button_tap" to listOf("wb31_button_tap","fx_6"),
        "victory_jingle" to listOf("wb31_victory_jingle","fx_5"),
        "defeat_jingle" to listOf("wb31_defeat_jingle","fx_9"),
        "snatch_rejected" to listOf("wb30_snatch_rejected","fx_6"),
        "snatch_transfer" to listOf("wb30_snatch_transfer","alt_3"),
        "snatch_activate" to listOf("wb30_snatch_activate","fx_10"),
        "mystery_open" to listOf("wb31_mystery_open","wb30_mystery_open","fx_14"),
        "mystery_collection" to listOf("wb31_mystery_collection","wb30_mystery_collection","alt_3"),
        "gate_open" to listOf("wb31_gate_open","wb30_gate_open","wb29_gate_open","wb29_gate_open_b"),
        "gate_close" to listOf("wb31_gate_close","wb30_gate_close","wb29_gate_close","wb29_gate_close_b"),
        "gate_relocate" to listOf("wb31_gate_relocate","wb30_gate_relocate","wb29_gate_relocate","wb29_gate_relocate_b"),
        "mine_explosion" to listOf("wb31_mine_explosion","wb29_mine_explosion","wb29_mine_explosion_b"),
        "piranha_activate" to listOf("wb31_piranha_activate","wb30_piranha_activate","wb29_piranha_activate","wb29_piranha_activate_b"),
        "fish_contact" to listOf("wb31_fish_contact","wb30_fish_contact","wb29_fish_contact","wb29_fish_contact_b"),
        "freeze_activate" to listOf("wb31_freeze_activate","wb30_freeze_activate","wb29_freeze_activate","wb29_freeze_activate_b"),
        "freeze_expire" to listOf("wb31_freeze_expire","wb30_freeze_expire","wb29_freeze_expire","wb29_freeze_expire_b"),
        "turbo_activate" to listOf("wb28_turbo_activate_a","wb27_turbo_activate"),
        "turbo_expire" to listOf("wb28_turbo_expire_a","wb27_turbo_expire"),
        "shield_activate" to listOf("wb31_shield_activate","wb30_shield_activate","wb28_shield_activate_a","wb27_shield_activate"),
        "shield_absorb" to listOf("wb31_shield_absorb","wb28_shield_absorb_a","wb27_shield_absorb"),
        "shield_break" to listOf("wb31_shield_break","wb28_shield_break_a","wb27_shield_break"),
        "laser_fire" to listOf("wb31_laser_fire","wb29_laser_fire","wb29_laser_fire_b"),
        "laser_cut" to listOf("wb31_laser_cut","wb29_laser_cut","wb29_laser_cut_b"),
        "shotgun_fire" to listOf("wb31_shotgun_fire","wb28_shotgun_fire_a","wb27_shotgun_fire"),
        "shotgun_hit" to listOf("wb31_shotgun_hit","wb28_shotgun_hit_a","wb27_shotgun_hit"),
        "block_match_small" to listOf("wb31_block_match_small","wb28_block_match_small_a","wb27_block_match_small"),
        "block_match_medium" to listOf("wb31_block_match_medium","wb28_block_match_medium_a","wb27_block_match_medium"),
        "block_match_large" to listOf("wb31_block_match_large","wb28_block_match_large_a","wb27_block_match_large"),
        "reverse_activate" to listOf("wb31_reverse_activate","wb30_reverse_activate","wb28_reverse_activate_a","wb27_reverse_activate"),
        "reverse_expire" to listOf("wb31_reverse_expire","wb28_reverse_expire_a","wb27_reverse_expire"),
        "heal_activate" to listOf("wb31_heal_activate","wb30_heal_activate","wb28_heal_activate_a","wb27_heal_activate"),
        "mystery_reveal" to listOf("wb31_mystery_reveal","wb30_mystery_reveal","wb29_mystery_reveal","wb29_mystery_reveal_b")
    )
    fun candidates(event:String)=options[event]?:emptyList()
    fun rejected(saved:String?)=saved=="reject_both"
    fun selected(event:String,saved:String?,fallback:String):String{val choices=candidates(event);return if(choices.isEmpty())fallback else saved?.takeIf{it in choices}?:choices.first()}
}


internal object ItemAudioRules {
    fun key(ev:ItemEvent):String?{val kind=ev.kind;if(!Item.valid(kind))return null;val stage=ItemStage.values().getOrNull(ev.stage)?:return null
        return when(stage){
            ItemStage.ACTIVATED->Item.values().getOrNull(kind)?.audioKey
            ItemStage.ARMED->when(kind){7->"fish_armed";8->"mine_armed";13->"meteor_descent";else->null}
            ItemStage.HIT->if(kind==7)"fish_contact"else null
            ItemStage.SHIELDED->if(kind==4){if(ev.amount<=0f)"shield_break"else "shield_absorb"}else null
            ItemStage.PROTECTED->if(kind==8)null else "item_protected"
            ItemStage.WATER_ENTRY->if(kind==8)"mine_splash"else null
            ItemStage.TRIGGERED->when(kind){8->"mine_fuse";12->"dynamite_fuse";else->null}
            ItemStage.EXPLODED->when(kind){8->"mine_explosion";12->"dynamite_explosion";13->"meteor_impact";else->null}
            ItemStage.MISSED->null
            ItemStage.TRANSFERRED->null
            ItemStage.EXPIRED->when(kind){4->"shield_expire";7->"fish_expire";8->"mine_expire";9->"reverse_expire";10->"freeze_expire";else->null}
        }
    }
}
