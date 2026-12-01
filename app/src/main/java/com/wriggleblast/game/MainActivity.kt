package com.wriggleblast.game

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.content.Context
import android.graphics.*
import android.view.*
import android.widget.*
import kotlin.math.*

class MainActivity:Activity() {
    private var game:GameView?=null
    private var audio:DuelAudio?=null
    override fun onCreate(savedInstanceState:Bundle?) {super.onCreate(savedInstanceState);volumeControlStream=android.media.AudioManager.STREAM_MUSIC;audio=try{DuelAudio(this)}catch(_:Exception){null};immersive();menu()}
    @Suppress("DEPRECATION") private fun immersive(){window.decorView.systemUiVisibility=5894 or 1024 or 512}
    private fun menu(){
        game?.shutdown();game=null;audio?.setMatch(false)
        setContentView(HarborMenu(this,audio,{mode->if(mode=="guest")join()else if(mode=="cpu")chooseDifficulty()else start(mode)},{
            showGameGuide(this)
        }));immersive()
    }
    private fun join(){
        val dialog=AlertDialog.Builder(this).setTitle("Find a local captain").setMessage("Searching the local Wi-Fi network…").setNegativeButton("Cancel",null).setNeutralButton("Enter IP"){_,_->manualJoin()}.create()
        dialog.show()
        Thread({
            val hosts=HarborDiscovery.scan()
            runOnUiThread{
                if(!isFinishing&&!isDestroyed&&dialog.isShowing){
                    dialog.dismiss()
                    if(hosts.isEmpty())AlertDialog.Builder(this).setTitle("No host found").setMessage("Both phones must use the same Wi-Fi or hotspot and run this version. Some networks block discovery; you can still enter the host's address.").setPositiveButton("Enter IP"){_,_->manualJoin()}.setNegativeButton("Cancel",null).show()
                    else AlertDialog.Builder(this).setTitle("Join a local match").setItems(hosts.map{"Captain at "+it}.toTypedArray()){_,i->start("guest",hosts[i])}.setNeutralButton("Enter IP"){_,_->manualJoin()}.setNegativeButton("Cancel",null).show()
                }
            }
        },"find-harbor").start()
    }
    private fun manualJoin(){val ip=EditText(this).apply{hint="192.168.1.10";setSingleLine(true);inputType=1};AlertDialog.Builder(this).setTitle("Host IP address").setView(ip).setNegativeButton("Cancel",null).setPositiveButton("Join"){_,_->val a=ip.text.toString().trim();if(a.isNotEmpty())start("guest",a)}.show()}
    private fun chooseDifficulty(){
        AlertDialog.Builder(this).setTitle("Choose your rival").setItems(arrayOf("Easy — relaxed duel","Normal — tactical rival","Hard — competitive captain")){_,i->start("cpu",difficulty=BotDifficulty.values()[i])}.setNegativeButton("Cancel",null).show()
    }
    private fun start(mode:String,address:String="",difficulty:BotDifficulty=BotDifficulty.NORMAL){game?.shutdown();audio?.setMatch(true);game=GameView(this,mode,address,{menu()},{start(mode,address,difficulty)},difficulty,audio);setContentView(game);immersive()}
    override fun onPause(){super.onPause();audio?.pause();game?.pause()}
    override fun onResume(){super.onResume();audio?.resume();game?.resume();immersive()}
    override fun onDestroy(){game?.shutdown();audio?.release();audio=null;super.onDestroy()}
    @Deprecated("Deprecated in Android") override fun onBackPressed(){if(game!=null)game?.back()else super.onBackPressed()}
}


private class HarborMenu(context:Context,private val audio:DuelAudio?,private val choose:(String)->Unit,private val help:()->Unit):View(context){
    private val art=HarborArt(context);private var scale=1f;private var ox=0f;private var oy=0f;private val started=System.nanoTime()
    private val prefs=context.getSharedPreferences("harbor",Context.MODE_PRIVATE)
    private val buttons=listOf("VS CPU" to "cpu","LOCAL 2P" to "split","HOST LAN" to "host","JOIN LAN" to "guest")
    private val colors=intArrayOf(0xff288dc5.toInt(),0xff9b58c7.toInt(),0xff51a657.toInt(),0xff28a9a7.toInt())
    override fun onDraw(c:Canvas){
        val t=((System.nanoTime()-started)/1e9).toFloat();scale=min(width/WIDTH,height/HEIGHT);ox=(width-WIDTH*scale)/2;oy=(height-HEIGHT*scale)/2
        c.drawColor(0xff142b3c.toInt());c.save();c.translate(ox,oy);c.scale(scale,scale);art.background(c);art.water(c,0f,1000f,390f,t)
        art.title(c,326f,94f,1.58f)
        art.label(c,"A DUEL ON THE RISING TIDE",326f,204f,16f,0xffffe8b5.toInt(),true,true)
        art.wake(c,190f,390f,t,.35f);art.wake(c,466f,390f,t,-.35f)
        art.character(c,0,190f,385f+sin(t*3)*3,48f,0,t,2.1f);art.character(c,1,466f,384f+sin(t*3+1)*3,135f,3,t,2.1f)
        art.panel(c,97f,433f,186f,42f);art.label(c,"COCO",190f,460f,23f,0xffffdf9b.toInt(),true,true);art.panel(c,373f,433f,186f,42f);art.label(c,"FINLEY",466f,460f,23f,0xffffdf9b.toInt(),true,true)
        art.panel(c,648f,78f,319f,402f,22f);art.label(c,"CHOOSE A DUEL",807f,113f,24f,0xffffe8bb.toInt(),true,true)
        for(i in buttons.indices)art.button(c,672f,132f+i*77,270f,60f,buttons[i].first,colors[i])
        art.button(c,48f,506f,178f,40f,"HOW TO PLAY",0xff347e9f.toInt());art.button(c,236f,506f,176f,40f,if(prefs.getBoolean("sound",true))"SFX ON" else "SFX OFF",0xff347e9f.toInt());art.button(c,422f,506f,180f,40f,if(prefs.getBoolean("music",true))"MUSIC ON" else "MUSIC OFF",0xff347e9f.toInt());art.label(c,"HARBOR SHOWDOWN  •  0.8",808f,532f,18f,0xffe6f5eb.toInt(),true,true)
        c.restore();postInvalidateOnAnimation()
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(e.actionMasked==MotionEvent.ACTION_UP){val x=(e.x-ox)/scale;val y=(e.y-oy)/scale
            if(x in 672f..942f){for(i in buttons.indices){val top=132f+i*77;if(y in top..(top+60)){audio?.play(DuelAudio.TAP);choose(buttons[i].second);performClick();return true}}}
            if(y in 506f..546f){
                if(x in 48f..226f){audio?.play(DuelAudio.TAP);help()}
                else if(x in 236f..412f){prefs.edit().putBoolean("sound",!prefs.getBoolean("sound",true)).apply();audio?.refresh();audio?.play(DuelAudio.TAP)}
                else if(x in 422f..602f){prefs.edit().putBoolean("music",!prefs.getBoolean("music",true)).apply();audio?.refresh();audio?.play(DuelAudio.TAP)}
            }
            performClick()
        };return true
    }
    override fun performClick():Boolean{super.performClick();return true}
}

internal class GameView(context:Context,private val mode:String,address:String,private val exit:()->Unit,private val restart:()->Unit,private val difficulty:BotDifficulty=BotDifficulty.NORMAL,private val sound:DuelAudio?=null):View(context) {
    private val engine=Engine(bestOf=3); private val lan=if(mode=="host"||mode=="guest")Lan(mode=="host",address) else null
    private var state=engine.state; private var active=true;private var paused=false;private var prev=0L;private var accumulator=0f;private var sendClock=0f
    private var menuPaused=false
    private var confirmAction=""
    private var menuTouch=""
    private var wasFrozen=false
    private var lastBotInput=Input()
    private val prefs=context.getSharedPreferences("harbor",Context.MODE_PRIVATE)
    private fun lobby()=lan!=null&&lan.connected&&!lan.bothReady
    private fun frozen()=menuPaused||(lan!=null&&(!lan.bothReady||lan.matchPaused))
    private fun screen():String=when{
        confirmAction.isNotEmpty()->"confirm"
        lan!=null&&!lan.connected->"connect"
        lobby()->"lobby"
        state.winner!=-1->"result"
        frozen()->"pause"
        else->"play"
    }
    private fun clearControls(){
        pointers.clear();fireOrigins.clear();aimOrigins.clear()
        for(i in 0..1){controls[i]=controls[i].copy(move=0,charging=false);holds[i]=0f}
        if(mode=="guest")lan?.local=controls[1]
    }
    private fun requestPause(){
        if(screen()!="play")return
        menuPaused=true;lan?.localPaused=true;clearControls()
        sound?.play(DuelAudio.TAP);invalidate()
    }
    private fun askExit(){
        if(lobby())lan?.localReady=false
        else if(screen()=="pause"){menuPaused=true;lan?.localPaused=true}
        confirmAction="exit";clearControls();invalidate()
    }
    private fun continueMatch(){
        menuPaused=false;lan?.localPaused=false;clearControls();prev=0;accumulator=0f
        sound?.play(DuelAudio.TAP);invalidate()
    }
    fun back(){
        when(screen()){
            "play"->requestPause()
            "confirm"->{confirmAction="";invalidate()}
            "pause"->if(menuPaused)continueMatch()else askExit()
            else->askExit()
        }
    }
    private val controls=Array(2){Input()};private val holds=FloatArray(2);private val pointers=mutableMapOf<Int,Pair<Int,String>>()
    private val art=HarborArt(context)
    private data class FireOrigin(val x:Float,val y:Float,val aim:Float)
    private val fireOrigins=mutableMapOf<Int,FireOrigin>()
    private val aimOrigins=mutableMapOf<Int,FireOrigin>()
    private val dragAxis=IntArray(2)
    private val lastPickupSerial=IntArray(2)
    private val pickupKind=IntArray(2)
    private val previewPoints=Array(2){mutableListOf<FlightPoint>()}
    private val previewHits=arrayOfNulls<Forecast>(2)
    private val previewAt=LongArray(2)
    private val previewAim=FloatArray(2){Float.NaN}
    private val previewPower=FloatArray(2){Float.NaN}
    private val classicAim get()=prefs.getBoolean("classicAim",false)
    private val powerOverride=BooleanArray(2)
    private var visualTime=0f
    private var visualDt=0f
    private var visualPrev=0L
    private var bannerKey=""
    private var bannerAge=0f
    private val sparks=ArrayList<VisualSpark>()
    private val seenBursts=mutableMapOf<String,Float>()
    private data class VisualSpark(var x:Float,var y:Float,var vx:Float,var vy:Float,var life:Float,val total:Float,val color:Int,val size:Float,val water:Boolean)
    private fun updateVisuals(){
        val now=System.nanoTime()
        visualDt=if(visualPrev==0L||paused||frozen())0f else ((now-visualPrev)/1e9).toFloat().coerceIn(0f,.05f)
        visualPrev=now;visualTime+=visualDt
        for(s in 0..1){hitPulse[s]=(hitPulse[s]-visualDt*1.65f).coerceAtLeast(0f);pickupPulse[s]=(pickupPulse[s]-visualDt*1.25f).coerceAtLeast(0f)}
        if(frozen())return
        val iter=sparks.iterator()
        while(iter.hasNext()){val p=iter.next();p.life-=visualDt;if(p.life<=0f){iter.remove();continue};p.vy+=visualDt*if(p.water)180f else 105f;p.x+=p.vx*visualDt;p.y+=p.vy*visualDt;p.vx*=exp(-visualDt*.8f)}
        val current=mutableSetOf<String>()
        for(b in state.bursts.take(24)){
            val key="${b.x.toInt()}:${b.y.toInt()}:${b.color}";current.add(key)
            val previous=seenBursts[key]
            if(previous==null||b.ttl>previous+.07f){
                val water=abs(b.y-state.boats[if(b.x<500f)0 else 1].water)<11f
                for(i in 0..4){if(sparks.size>=96)break
                    val angle=i*PI/4+b.x*.04;val speed=40f+(i%4)*19f
                    val vx=cos(angle).toFloat()*speed;val vy=if(water)-38f-abs(sin(angle).toFloat())*100f else sin(angle).toFloat()*speed-24f
                    val life=.43f+(i%3)*.10f;sparks+=VisualSpark(b.x,b.y,vx,vy,life,life,b.color,2.4f+i%3,water)
                }
            }
            seenBursts[key]=b.ttl
        }
        seenBursts.keys.retainAll(current)
        val key=when{state.winner!=-1->"win:${state.winner}";state.roundWinner!=-1->"round:${state.roundWinner}";state.countdown>0f->"count:${ceil(state.countdown).toInt()}";else->""}
        if(key!=bannerKey){bannerKey=key;bannerAge=0f}else bannerAge+=visualDt
    }
    private var lastSoundAt=0L
    private var lastShotAt=LongArray(2)
    private var lastCharges=IntArray(2)
    private var lastHealth=intArrayOf(100,100)
    private var lastLives=intArrayOf(2,2)
    private var lastWinner=-1
    private var lastRoundWinner=-1
    private var lastRound=1
    private var lastCount=-1
    private var lastGate=false
    private var lastCellCount=0
    private var lastShots=0
    private var lastBursts=0
    private var shake=0f
    private val lastBoatX=floatArrayOf(250f,750f)
    private val visualVelocity=FloatArray(2)
    private val visualRecoil=FloatArray(2)
    private var visualRound=0
    private val hitPulse=FloatArray(2)
    private val pickupPulse=FloatArray(2)
    private val damageAmount=IntArray(2)
    private fun impactSound(){
        if(paused||frozen())return
        val now=System.nanoTime()
        if(lastRound!=state.round){
            lastRound=state.round;lastCount=-1;lastHealth=intArrayOf(100,100);lastLives=intArrayOf(2,2)
            lastCharges=IntArray(2);lastPickupSerial.fill(0);lastCellCount=0;lastShots=0;lastBursts=0;lastGate=false
        }
        val count=ceil(state.countdown).toInt().coerceIn(0,3)
        if(count!=lastCount){
            if(count>0)sound?.play(DuelAudio.COUNT,.58f,1f+(3-count)*.08f)
            else if(lastCount>0)sound?.play(DuelAudio.GO,.72f)
            lastCount=count
        }
        if(state.gateOpen!=lastGate){sound?.play(DuelAudio.GATE,.34f);lastGate=state.gateOpen}
        for(s in 0..1){
            val b=state.boats[s];val pan=if(s==0)-.5f else .5f
            if(state.shots.any{it.owner==s&&it.age<.075f}&&now-lastShotAt[s]>190_000_000L){
                sound?.play(DuelAudio.SHOT,.55f,if(s==0)1.03f else .94f,pan);lastShotAt[s]=now
            }
            if(b.pickupSerial!=lastPickupSerial[s]){lastPickupSerial[s]=b.pickupSerial;pickupKind[s]=b.lastPickup;sound?.play(DuelAudio.PICKUP,.7f,pan=pan);pickupPulse[s]=1f}
            if(b.charges<lastCharges[s]&&state.roundWinner==-1)sound?.play(DuelAudio.POWER,.48f,pan=pan)
            if(b.hp<lastHealth[s]||b.lives<lastLives[s]){sound?.play(DuelAudio.HURT,.68f,pan=pan);shake=max(shake,3.8f);hitPulse[s]=1f;damageAmount[s]=if(b.lives<lastLives[s])lastHealth[s] else lastHealth[s]-b.hp}
            lastCharges[s]=b.charges;lastHealth[s]=b.hp;lastLives[s]=b.lives
        }
        val removed=lastCellCount-state.cells.size
        val bursts=state.bursts.size
        if(removed>0&&state.countdown==0f){
            sound?.play(if(removed>=4)DuelAudio.BLAST else DuelAudio.GEM,.65f)
            shake=max(shake,removed.coerceIn(1,6)*.8f);lastSoundAt=now
        }else if(bursts>lastBursts&&now-lastSoundAt>105_000_000L){
            sound?.play(DuelAudio.HIT,.47f);lastSoundAt=now;shake=max(shake,1.2f)
        }else if(state.shots.size<lastShots&&now-lastSoundAt>105_000_000L){
            sound?.play(DuelAudio.SPLASH,.42f);lastSoundAt=now
        }
        val result=if(state.winner!=-1)state.winner else state.roundWinner
        if((state.winner!=-1&&lastWinner==-1)||(state.roundWinner!=-1&&lastRoundWinner==-1)){
            val local=if(mode=="guest")1 else 0
            sound?.play(if(result==local||mode=="split"||result==2)DuelAudio.WIN else DuelAudio.LOSE,.78f)
        }
        lastWinner=state.winner;lastRoundWinner=state.roundWinner
        lastCellCount=state.cells.size;lastShots=state.shots.size;lastBursts=bursts;shake*=exp(-visualDt*11.9f)
    }
    private var scale=1f;private var ox=0f;private var oy=0f;private val hosts=if(mode=="host")Lan.addresses().joinToString(" / ")else "";private var everConnected=false
    init{isFocusable=true;isFocusableInTouchMode=true;lan?.publish(state);lan?.start()}
    fun shutdown(){if(!active)return;active=false;lan?.close()}
    fun pause(){if(screen()=="play")requestPause();paused=true;clearControls()}
    fun resume(){paused=false;prev=0;visualPrev=0;invalidate()}
    private fun tick(){
        val now=System.nanoTime();val dt=if(prev==0L)0f else ((now-prev)/1e9).toFloat().coerceIn(0f,.08f);prev=now
        if(paused)return
        if(lan?.connected==true)everConnected=true
        if(mode=="guest")lan?.latest?.let{state=it}
        val stop=frozen()
        if(stop&&!wasFrozen)clearControls()
        if(stop||wasFrozen){
            accumulator=0f
            if(mode!="guest")engine.discardInputs(listOf(controls[0],when(mode){"host"->lan!!.remote;"cpu"->lastBotInput;else->controls[1]}))
        }
        wasFrozen=stop
        if(stop){if(mode=="guest")lan?.local=controls[1];return}
        for(s in 0..1)if(controls[s].charging&&!powerOverride[s])holds[s]=(holds[s]+dt*(if(classicAim).48f else .30f)).coerceAtMost(1f)
        if(mode=="guest"){lan?.local=controls[1];return}
        accumulator+=dt
        while(accumulator>=1f/60){val second=when(mode){"cpu"->engine.cpu(1f/60,difficulty).also{lastBotInput=it};"host"->lan!!.remote;else->controls[1]};engine.step(1f/60,listOf(controls[0],second));accumulator-=1f/60}
        sendClock+=dt;if(sendClock>=.04f){lan?.publish(state);sendClock=0f}
    }
    override fun onDraw(canvas:Canvas){super.onDraw(canvas);if(!active)return;tick();impactSound();updateVisuals();scale=min(width/WIDTH,height/HEIGHT);ox=(width-WIDTH*scale)/2;oy=(height-HEIGHT*scale)/2;canvas.drawColor(0xFF142A36.toInt());canvas.save();canvas.translate(ox,oy);canvas.scale(scale,scale);drawArena(canvas);canvas.restore();if(!paused)postInvalidateOnAnimation()}
    private fun drawArena(c:Canvas){
        art.background(c)
        art.arenaAtmosphere(c,visualTime)
        if(visualRound!=state.round){visualRound=state.round;sparks.clear();seenBursts.clear();for(s in 0..1){lastBoatX[s]=state.boats[s].x;visualVelocity[s]=0f;visualRecoil[s]=0f;hitPulse[s]=0f;pickupPulse[s]=0f}}
        for(s in 0..1)art.water(c,s*500f,500f,state.boats[s].water,visualTime)
        for(s in 0..1)art.wood(c,s*500f+5,43f,480f,7f)
        c.save();if(shake>.1f)c.translate(sin(visualTime*91f)*shake,cos(visualTime*79f)*shake*.55f)
        state.cells.forEach{art.liveGem(c,it,visualTime,state.boats[it.side].ammo)}
        art.barrier(c,state.gateOpen,state.time)
        for(s in 0..1){
            val b=state.boats[s];val a=if(owns(s))controls[s].aim else b.aim
            if(b.lives>0){
                if(owns(s)&&screen()=="play")trajectory(c,s,a)
                val v=((b.x-lastBoatX[s])/4f).coerceIn(-1f,1f)
                val blend=1f-exp(-visualDt*9f);visualVelocity[s]+=(v-visualVelocity[s])*blend;lastBoatX[s]=b.x
                val recent=state.shots.filter{it.owner==s&&it.age<.10f}.minByOrNull{it.age};if(recent!=null)visualRecoil[s]=max(visualRecoil[s],1f-recent.age*5f) else visualRecoil[s]*=exp(-visualDt*8.5f)
                art.wake(c,b.x,b.water,visualTime,visualVelocity[s])
                art.character(c,s,b.x,b.water,a,b.ammo,visualTime,hit=b.invuln>0,charge=if(owns(s))holds[s] else b.charge,recoil=visualRecoil[s],lean=visualVelocity[s],hitPulse=hitPulse[s])
                art.boatFeedback(c,b.x,b.water,hitPulse[s],pickupPulse[s],damageAmount[s],pickupKind[s])
            }
        }
        state.shots.forEach{art.projectile(c,it)}
        state.debris.forEach{art.floatingItem(c,it,state.boats[it.side].water,visualTime)}
        state.bursts.take(24).forEach{b->val side=if(b.x<500f)0 else 1;val water=state.boats[side].water;if(abs(b.y-water)<9f)art.waterImpact(c,b.x,water,(1f-b.ttl/.38f).coerceIn(0f,1f))else art.explosion(c,b)}
        for(p in sparks)art.spark(c,p.x,p.y,p.vx,p.vy,p.life/p.total,p.color,p.size,p.water)
        c.restore()
        for(s in 0..1)art.hud(c,s,state.boats[s],s==1&&mode=="cpu")
        art.panel(c,376f,45f,168f,31f,8f)
        art.label(c,"${state.p1Wins}   ROUND ${state.round}   ${state.p2Wins}",460f,65f,15f,0xffffe2a2.toInt(),true,true)
        art.button(c,548f,44f,78f,32f,"Ⅱ",0xff365e83.toInt())
        if(mode=="cpu")art.label(c,difficulty.name,750f,59f,12f,0xffe6f5eb.toInt(),true,true)
        if(mode=="split"){drawControls(c,0,0f,500f);drawControls(c,1,500f,500f)}
        else drawControls(c,if(mode=="guest")1 else 0,0f,1000f)
        when(screen()){
            "confirm"->confirmPanel(c)
            "connect"->connectionPanel(c)
            "lobby"->lobbyPanel(c)
            "pause"->pausePanel(c)
            "result"->resultPanel(c)
        }
        if(screen()=="play"&&(state.roundWinner!=-1||state.countdown>0f)){
            val pop=1f+.12f*sin((bannerAge/.28f).coerceIn(0f,1f)*PI).toFloat();c.save();c.scale(pop,pop,500f,264f)
            art.banner(c,if(state.roundWinner==2)"ROUND DRAW" else if(state.roundWinner==0)"COCO TAKES THE ROUND" else if(state.roundWinner==1)"FINLEY TAKES THE ROUND" else "ROUND ${state.round}",if(state.roundWinner!=-1)"${state.p1Wins}  —  ${state.p2Wins}" else if(state.countdown>.6f)ceil(state.countdown).toInt().toString() else "FIRE!");c.restore()
        }
    }
    private fun trajectory(c:Canvas,s:Int,aim:Float){
        val power=if(controls[s].charging)holds[s] else .68f
        val now=System.nanoTime()
        if(previewHits[s]==null||now-previewAt[s]>45_000_000L||abs(aim-previewAim[s])>1.2f||abs(power-previewPower[s])>.025f){
            previewPoints[s].clear();previewHits[s]=Ballistics.trace(state,s,aim,power,points=previewPoints[s])
            previewAt[s]=now;previewAim[s]=aim;previewPower[s]=power
        }
        val points=previewPoints[s];val hit=previewHits[s]?:return
        for((i,pt) in points.withIndex())if(pt.y in 44f..474f&&i%2==0){
            art.dot(c,pt.x,pt.y,3.8f,0xb0192d40.toInt());art.dot(c,pt.x,pt.y,2.1f,0xf2ffffff.toInt())
        }
        if(hit.kind!=HitKind.LOST&&hit.y in 44f..474f){
            val color=when{hit.kind==HitKind.CELL&&hit.cell?.color==state.boats[s].ammo->0xff94ee89.toInt();hit.kind==HitKind.WATER->0xffff9a96.toInt();else->0xfff9d991.toInt()}
            art.target(c,hit.x,hit.y,color)
        }
    }
    private val boundaries=floatArrayOf(0f,.17f,.34f,.46f,.58f,.70f,1f)
    private val actions=arrayOf("left","right","bomb","tide","repair","fire")
    private val deckTop=474f
    private fun drawControls(c:Canvas,s:Int,x:Float,w:Float){
        art.panel(c,x+3,deckTop,w-6,83f,12f)
        val b=state.boats[s];val i=controls[s]
        for(k in actions.indices){
            val bx=x+w*boundaries[k]+4;val bw=w*(boundaries[k+1]-boundaries[k])-8
            val down=k==0&&i.move<0||k==1&&i.move>0||k==5&&i.charging
            when(k){
                0,1->{
                    art.button(c,bx,479f,bw,65f,if(k==0)"◀"else "▶",0xff477d9f.toInt(),down)
                }
                2,3,4->{
                    val enabled=b.items(k-2)>0
                    val col=if(!enabled)0xff64747c.toInt()else when(k){2->0xffbd7e46.toInt();3->0xff278dab.toInt();else->0xff55996a.toInt()}
                    art.button(c,bx,479f,bw,51f,"",col)
                    art.ability(c,bx+bw*.5f,495f,k-2,enabled)
                    art.label(c,when(k){2->"BOMB";3->"TIDE";else->"HEAL"},bx+bw*.5f,522f,if(w<600f)10.5f else 13f,Color.WHITE,true,true)
                    art.label(c,"×${b.items(k-2)}",bx+bw*.5f,545f,if(w<600f)13f else 16f,0xffffe2a2.toInt(),true,true)
                }
                else->{
                    val ready=canFire(state,s)
                    val color=if(ready)art.gems[b.ammo.coerceIn(0,5)]else 0xff59697a.toInt()
                    art.button(c,bx,479f,bw,65f,"",color,down)
                    art.gem(c,bx+bw*.22f,510f, b.ammo,if(w<600f)12f else 16f)
                    art.label(c,if(i.charging)"RELEASE"else if(!ready)"RELOAD"else "FIRE",bx+bw*.65f,515f,if(w<600f)15f else 22f,Color.WHITE,true,true)
                }
            }
        }
        art.meter(c,x+w*.70f+7,548f,w*.30f-14,if(i.charging)holds[s] else if(!canFire(state,s))(1f-b.reload/RELOAD_SECONDS).coerceIn(0f,1f) else .68f)
    }
    private fun modal(c:Canvas,title:String,sub:String){
        art.rect(c,0f,0f,WIDTH,HEIGHT,0xbc172839.toInt())
        art.panel(c,196f,110f,608f,340f,22f)
        art.label(c,title,500f,159f,34f,0xffffe5a5.toInt(),true,true)
        art.label(c,sub.take(84),500f,188f,15f,Color.WHITE,true,true)
    }
    private fun connectionPanel(c:Canvas){
        modal(c,if(everConnected)"CONNECTION LOST" else if(mode=="host")"HOST A DUEL" else "JOIN A DUEL",if(mode=="host"&&!everConnected)"Waiting for your friend on the same Wi-Fi" else lan?.status.orEmpty())
        art.badgePortrait(c,if(mode=="guest")1 else 0,500f,260f,48f)
        if(mode=="host"&&!everConnected)art.label(c,"IP: "+hosts.take(75),500f,328f,15f,0xffffe1a3.toInt(),true,true)
        art.button(c,365f,372f,270f,49f,"BACK TO HARBOR",0xff497a9f.toInt())
    }
    private fun lobbyPanel(c:Canvas){
        val l=lan?:return
        modal(c,"CAPTAINS READY?","Both players must be ready to start.")
        for(s in 0..1){
            val x=if(s==0)365f else 635f;val ready=if(owns(s))l.localReady else l.remoteReady
            art.badgePortrait(c,s,x,258f,46f)
            art.label(c,if(owns(s))"YOU"else "RIVAL",x,322f,17f,0xffffe3a8.toInt(),true,true)
            art.label(c,if(ready)"READY"else "NOT READY",x,345f,14f,if(ready)0xffb3f294.toInt()else 0xffe6c6a2.toInt(),true,true)
        }
        art.button(c,252f,372f,230f,49f,"LEAVE",0xff61778e.toInt())
        art.button(c,518f,372f,230f,49f,if(l.localReady)"WAITING…"else "READY!",if(l.localReady)0xff627e80.toInt()else 0xff4a9f68.toInt())
    }
    private fun pausePanel(c:Canvas){
        modal(c,"PAUSED",if(lan?.remotePaused==true&&!menuPaused)"Your rival paused the duel."else if(lan!=null)"Both captains must resume to continue."else "Take your time, captain.")
        art.button(c,352f,210f,296f,48f,if(!menuPaused&&lan?.remotePaused==true)"WAITING FOR RIVAL"else "RESUME",if(!menuPaused&&lan?.remotePaused==true)0xff607785.toInt()else 0xff479a65.toInt())
        if(lan==null)art.button(c,352f,270f,296f,48f,"RESTART MATCH",0xff477d9f.toInt())
        else art.label(c,"LAN match stays connected",500f,299f,16f,0xffd5e5e9.toInt())
        art.button(c,352f,330f,296f,48f,"EXIT TO MENU",0xffbf5b49.toInt())
        art.button(c,266f,393f,224f,35f,if(prefs.getBoolean("sound",true))"SFX ON"else "SFX OFF",0xff527b97.toInt())
        art.button(c,510f,393f,224f,35f,if(prefs.getBoolean("music",true))"MUSIC ON"else "MUSIC OFF",0xff527b97.toInt())
        art.button(c,735f,123f,52f,38f,"?",0xff527b97.toInt())
        art.button(c,211f,123f,135f,38f,if(classicAim)"AIM: CLASSIC"else "AIM: MANUAL",0xff527b97.toInt())
    }
    private fun confirmPanel(c:Canvas){
        val re=confirmAction=="restart"
        modal(c,if(re)"RESTART DUEL?"else "LEAVE DUEL?",if(re)"The current match will be lost."else "This ends your current match.")
        art.button(c,250f,318f,238f,53f,"CANCEL",0xff4a7b9b.toInt())
        art.button(c,512f,318f,238f,53f,if(re)"RESTART"else "EXIT",0xffbd5348.toInt())
    }
    private fun resultPanel(c:Canvas){
        val w=state.winner
        modal(c,if(w==2)"A DRAW!"else if(mode=="split")if(w==0)"COCO WINS!"else "FINLEY WINS!" else if(owns(w))"VICTORY!"else "DEFEAT",if(lan!=null)"Local duel complete"else "Best of three complete")
        if(w in 0..1)art.badgePortrait(c,w,500f,261f,51f)
        else {art.badgePortrait(c,0,430f,260f,40f);art.badgePortrait(c,1,570f,260f,40f)}
        art.label(c,"${state.p1Wins}   —   ${state.p2Wins}",500f,345f,27f,0xffffe0a0.toInt(),true,true)
        art.button(c,if(lan==null)250f else 365f,372f,if(lan==null)238f else 270f,49f,"MENU",0xff477d9f.toInt())
        if(lan==null)art.button(c,512f,372f,238f,49f,"REMATCH",0xff4b9d65.toInt())
    }
    private fun handleModal(which:String,x:Float,y:Float){
        sound?.play(DuelAudio.TAP,.5f)
        when(which){
            "confirm"->if(y in 318f..371f){if(x in 250f..488f)confirmAction=""else if(x in 512f..750f){val re=confirmAction=="restart";confirmAction="";if(re)restart()else exit()}}
            "connect"->if(x in 365f..635f&&y in 372f..421f)exit()
            "lobby"->if(y in 372f..421f){if(x in 252f..482f)askExit()else if(x in 518f..748f)lan?.localReady=true}
            "pause"->when{
                x in 735f..787f&&y in 123f..161f->showGameGuide(context)
                x in 211f..346f&&y in 123f..161f->{prefs.edit().putBoolean("classicAim",!classicAim).apply()}
                x in 352f..648f&&y in 210f..258f&&menuPaused->continueMatch()
                x in 352f..648f&&y in 270f..318f&&lan==null->confirmAction="restart"
                x in 352f..648f&&y in 330f..378f->askExit()
                y in 393f..428f&&x in 266f..490f->{prefs.edit().putBoolean("sound",!prefs.getBoolean("sound",true)).apply();sound?.refresh()}
                y in 393f..428f&&x in 510f..734f->{prefs.edit().putBoolean("music",!prefs.getBoolean("music",true)).apply();sound?.refresh()}
            }
            "result"->if(y in 372f..421f){if(lan==null&&x in 512f..750f)restart()else if(x in (if(lan==null)250f..488f else 365f..635f))exit()}
        };invalidate()
    }
    private fun owns(s:Int)=mode=="split"||mode=="guest"&&s==1||mode!="guest"&&s==0
    private fun side(x:Float)=if(mode=="guest")1 else if(mode=="split"&&x>=500)1 else 0
    private fun aim(s:Int,x:Float,y:Float){
        val b=state.boats[s];val dx=x-b.x;val dy=b.water-24f-y
        if(!classicAim){if(hypot(dx,dy)>18f)controls[s]=controls[s].copy(aim=(atan2(dy,dx)*180/PI).toFloat().coerceIn(12f,168f));return}
        val power=if(controls[s].charging)holds[s]else .68f;val v=190f+430f*power;val v2=v*v
        val distance=abs(dx);val disc=v2*v2-G*(G*distance*distance+2f*dy*v2)
        val a=if(distance>5f&&dy>0f&&disc>=0f){val theta=(atan2(v2-sqrt(disc),G*distance)*180/PI).toFloat();if(dx>=0f)theta else 180f-theta}
        else (atan2(dy,dx)*180/PI).toFloat()
        controls[s]=controls[s].copy(aim=a.coerceIn(12f,168f))
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        val idx=e.actionIndex;val x=(e.getX(idx)-ox)/scale;val y=(e.getY(idx)-oy)/scale;val id=e.getPointerId(idx)
        val which=screen()
        if(which!="play"){
            if(e.actionMasked==MotionEvent.ACTION_DOWN)menuTouch=which
            if(e.actionMasked==MotionEvent.ACTION_UP){if(menuTouch==which)handleModal(which,x,y);menuTouch="";performClick()}
            if(e.actionMasked==MotionEvent.ACTION_CANCEL)menuTouch=""
            return true
        }
        if(e.actionMasked==MotionEvent.ACTION_DOWN&&x in 548f..626f&&y in 44f..76f){menuTouch="";requestPause();return true}
        if(menuTouch.isNotEmpty()){if(e.actionMasked==MotionEvent.ACTION_UP||e.actionMasked==MotionEvent.ACTION_CANCEL)menuTouch="";return true}
        if((state.roundWinner!=-1||state.countdown>0f)&&(e.actionMasked==MotionEvent.ACTION_DOWN||e.actionMasked==MotionEvent.ACTION_POINTER_DOWN))return true
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->{
                if(x !in 0f..WIDTH||y !in 0f..HEIGHT)return true
                val s=side(x);if(!owns(s))return true
                val fraction=if(mode=="split")(x-s*500f)/500f else x/1000f
                val zone=actions.indices.firstOrNull{fraction>=boundaries[it]&&fraction<boundaries[it+1]}?:5
                val action=if(y>=deckTop)actions[zone]else "aim"
                if(action=="fire"&&pointers.values.any{it.first==s&&it.second=="fire"})return true
                pointers[id]=s to action;val i=controls[s]
                when(action){
                    "left"->{controls[s]=i.copy(move=-1);sound?.play(DuelAudio.TAP,.24f)}
                    "right"->{controls[s]=i.copy(move=1);sound?.play(DuelAudio.TAP,.24f)}
                    "bomb","tide","repair"->{val kind=when(action){"tide"->1;"repair"->2;else->0};if(state.boats[s].items(kind)>0&&state.boats[s].reload<=0f&&(kind!=0||canFire(state,s))){controls[s]=i.copy(special=i.special+1,weapon=kind)}}
                    "fire"->{if(canFire(state,s)){sound?.play(DuelAudio.CHARGE,.37f);holds[s]=.68f;powerOverride[s]=false;dragAxis[s]=0;fireOrigins[id]=FireOrigin(x,y,i.aim);controls[s]=i.copy(charging=true)}}
                    else->{aim(s,x,y);aimOrigins[id]=FireOrigin(x,y,controls[s].aim)}
                }
            }
            MotionEvent.ACTION_MOVE->{for(k in 0 until e.pointerCount){val p=pointers[e.getPointerId(k)]?:continue;if(p.second=="left"||p.second=="right"){val xx=(e.getX(k)-ox)/scale;val frac=if(mode=="split")(xx-p.first*500f)/500f else xx/1000f;if(frac in 0f..boundaries[2]){val dir=if(frac<boundaries[1])-1 else 1;controls[p.first]=controls[p.first].copy(move=dir);pointers[e.getPointerId(k)]=p.first to if(dir<0)"left"else "right"}}else if(p.second=="aim"){val xx=(e.getX(k)-ox)/scale;val yy=(e.getY(k)-oy)/scale;val origin=aimOrigins[e.getPointerId(k)];if(classicAim||origin==null)aim(p.first,xx,yy)else controls[p.first]=controls[p.first].copy(aim=(origin.aim-(xx-origin.x)*.30f).coerceIn(12f,168f))}else if(p.second=="fire"){val origin=fireOrigins[e.getPointerId(k)];if(origin!=null){val xx=(e.getX(k)-ox)/scale;val yy=(e.getY(k)-oy)/scale;val dx=xx-origin.x;val dy=yy-origin.y;val s=p.first;if(classicAim){controls[s]=controls[s].copy(aim=(origin.aim-dx*.42f).coerceIn(12f,168f));if(abs(dy)>14f){powerOverride[s]=true;holds[s]=(.68f-dy*.004f).coerceIn(.18f,1f)}}else{if(dragAxis[s]==0&&max(abs(dx),abs(dy))>12f)dragAxis[s]=if(abs(dx)>=abs(dy))1 else 2;if(dragAxis[s]==1)controls[s]=controls[s].copy(aim=(origin.aim-dx*.27f).coerceIn(12f,168f));if(dragAxis[s]==2){powerOverride[s]=true;holds[s]=(.68f-dy*.004f).coerceIn(.18f,1f)}}}}}}
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->{fireOrigins.remove(id);aimOrigins.remove(id);val p=pointers.remove(id);if(p!=null){val(s,a)=p;val i=controls[s];when(a){"left","right"->{val other=pointers.values.lastOrNull{it.first==s&&(it.second=="left"||it.second=="right")};controls[s]=i.copy(move=if(other==null)0 else if(other.second=="left")-1 else 1)};"fire"->{if(i.charging){controls[s]=i.copy(charging=false,fire=if(canFire(state,s))i.fire+1 else i.fire,power=holds[s]);holds[s]=0f}}}};performClick()}
            MotionEvent.ACTION_CANCEL->{pointers.clear();fireOrigins.clear();aimOrigins.clear();for(s in 0..1){controls[s]=controls[s].copy(move=0,charging=false);holds[s]=0f}}
        };return true
    }
    override fun performClick():Boolean{super.performClick();return true}
}
