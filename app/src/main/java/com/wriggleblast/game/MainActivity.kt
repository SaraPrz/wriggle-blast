package com.wriggleblast.game

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.content.Context
import android.graphics.*
import android.view.*
import android.widget.*
import kotlin.math.*

/** Read-only accessibility state; emitted only after the actual canvas has been drawn. */
private fun View.markRendered(description:String){if(contentDescription?.toString()!=description){contentDescription=description;android.util.Log.i("WriggleRuntime",description)}}

class MainActivity:Activity() {
    private var game:GameView?=null
    private var audio:DuelAudio?=null
    private var frameMonitor:FrameMonitor?=null
    override fun onCreate(savedInstanceState:Bundle?) {super.onCreate(savedInstanceState);volumeControlStream=android.media.AudioManager.STREAM_MUSIC;audio=try{DuelAudio(this)}catch(_:Exception){null};immersive();frameMonitor=FrameMonitor(window);menu()}
    @Suppress("DEPRECATION") private fun immersive(){window.decorView.systemUiVisibility=5894 or 1024 or 512}
    private fun menu(){
        game?.shutdown();game=null;frameMonitor?.active=false;audio?.setMatch(false)
        setContentView(HarborMenu(this,audio,{mode->if(mode=="guest")join()else if(mode=="cpu")start(mode,difficulty=BotDifficulty.values()[getSharedPreferences("harbor",Context.MODE_PRIVATE).getInt("cpuDifficulty025",0).coerceIn(0,2)])else if(mode=="multi")multiplayer()else start(mode)},{
            showGameGuide(this)
        },{board->start("practice",board=board)}));immersive()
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
    private fun multiplayer(){
        AlertDialog.Builder(this).setTitle("Play together").setItems(arrayOf("Local duel · one device","Host LAN · start a room","Join LAN · find a captain")){_,i->when(i){0->start("split");1->start("host");else->join()}}.setNegativeButton("Back",null).show()
    }
    private fun start(mode:String,address:String="",difficulty:BotDifficulty=BotDifficulty.NORMAL,board:Int?=null){game?.shutdown();frameMonitor?.active=true;audio?.setMatch(true);game=GameView(this,mode,address,{menu()},{start(mode,address,difficulty,board)},difficulty,audio,frameMonitor,board);setContentView(game);immersive()}
    override fun onPause(){super.onPause();frameMonitor?.active=false;audio?.pause();game?.pause()}
    override fun onResume(){super.onResume();frameMonitor?.active=game!=null;audio?.resume();game?.resume();immersive()}
    override fun onDestroy(){game?.shutdown();frameMonitor?.close();frameMonitor=null;audio?.release();audio=null;super.onDestroy()}
    @Deprecated("Deprecated in Android") override fun onBackPressed(){if(game!=null)game?.back()else super.onBackPressed()}
}


private class HarborMenu(context:Context,private val audio:DuelAudio?,private val choose:(String)->Unit,private val help:()->Unit,private val practiceBoard:(Int)->Unit):View(context){
    private val art=HarborArt(context);private var scale=1f;private var ox=0f;private var oy=0f;private val started=System.nanoTime()
    private val prefs=context.getSharedPreferences("harbor",Context.MODE_PRIVATE)
    private val buttons=listOf("PLAY" to "cpu","LOCAL DUEL" to "split","HOST LAN" to "host","JOIN LAN" to "guest","PRACTICE" to "practice")
    private var roster=false
    // The previewed captain performs: a cosmetic loop of the same reactions the match uses.
    private val stage=CaptainMotion();private var stageAt=0f;private var stageNext=1.2f;private var stageStep=0
    private fun perform(t:Float):CaptainMotion{
        val dt=(t-stageAt).coerceIn(0f,.05f);stageAt=t
        if(t>=stageNext){stage.trigger(STAGE_ACTS[stageStep++%STAGE_ACTS.size]);stageNext=t+2.2f}
        stage.step(dt,0f,false);return stage
    }
    private fun greet(){stage.trigger(6);stageNext=stageAt+2.2f}
    private companion object {
        val STAGE_ACTS=intArrayOf(6,3,9,4)
        // Captain ID order. Display text only: every captain plays the same.
        val MOTTOS=arrayOf("Steal first. Apologise never.","I was here the whole time.","Naps between explosions.","Sneezes fire. Blames others.","Formal wear. Informal aim.","The potion was SUPPOSED to do that.","Nine lives, eight already spent.","Loud. Wrong. Undefeated.","Eight arms, zero plans.","Built like a sandbag. Proud of it.")
    }
    private var legacyRoster=false
    private var editing=0
    private var level=prefs.getInt("cpuDifficulty025",0).coerceIn(0,2)
    private val levelNames=arrayOf("EASY","MEDIUM","HARD")
    private val levelInfo=arrayOf("Relaxed · occasional attacks","Balanced · committed aiming","Tactical · supplies & counterplay")
    private fun rosterIds()=if(legacyRoster)Captains.names.indices.filter{it !in Captains.recommended}else Captains.recommended
    private fun captain(side:Int)=Captains.saved(prefs.getInt("captain"+side,side),side)
    private fun settings(){
        val options=arrayOf("Sound & advanced comparisons","Audio credits",if(prefs.getBoolean("haptics",false))"Turn haptics off" else "Turn haptics on")
        AlertDialog.Builder(context).setTitle("Settings").setItems(options){_,i->
            when(i){0->audio?.settings(context);1->audio?.credits(context);2->{val enabled=!prefs.getBoolean("haptics",false);prefs.edit().putBoolean("haptics",enabled).apply();if(enabled)performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)}}
        }.setNegativeButton("Close",null).show().harborLook()
    }
    override fun onDraw(c:Canvas){
        val t=((System.nanoTime()-started)/1e9).toFloat();scale=min(width/WIDTH,height/HEIGHT);ox=(width-WIDTH*scale)/2;oy=(height-HEIGHT*scale)/2
        c.drawColor(0xff172c38.toInt());c.save();c.translate(ox,oy);c.scale(scale,scale);art.background(c);art.water(c,0f,1000f,410f,t)
        if(roster){drawRoster(c,t);c.restore();markRendered("render menu roster=1 captain0=${captain(0)} captain1=${captain(1)} level=$level editing=$editing");postInvalidateDelayed(33);return}
        art.homeBackdrop(c,t)
        art.title(c,282f,83f,1.52f)
        art.wake(c,295f,396f,t,.35f)
        art.character(c,0,295f,400f+sin(t*3)*2.5f,57f,0,t,2.15f,motion=perform(t),characterId=captain(0))
        art.menuPill(c,144f,435f,302f,47f,Captains.name(captain(0))+"  ·  CHANGE CAPTAIN",0xff3f7180.toInt(),17f)
        art.panel(c,531f,46f,451f,460f,22f)
        art.label(c,"CHOOSE YOUR RIVAL",758f,79f,20f,0xfffff1cb.toInt(),true,true)
        for(i in 0..2)art.menuPill(c,552f+i*137f,93f,128f,47f,levelNames[i],if(i==level)0xffc59146.toInt()else 0xff375c72.toInt(),17f)
        art.label(c,levelInfo[level],758f,163f,16f,0xffd5e7db.toInt(),true,true)
        art.menuPill(c,552f,181f,404f,88f,"PLAY",0xffe6a14a.toInt(),39f)
        art.menuPill(c,552f,287f,195f,63f,"MULTIPLAYER",0xff457e95.toInt(),19f)
        art.menuPill(c,761f,287f,195f,63f,"PRACTICE HARBOR",0xff648d63.toInt(),20f)
        art.menuPill(c,552f,365f,195f,58f,"BOARD GALLERY",0xff3f777b.toInt(),17f)
        art.menuPill(c,761f,365f,195f,58f,"MUSIC  ♫",0xff665c8c.toInt(),19f);art.label(c,audio?.selectedTrackName()?.let{if(it.length>28)it.take(27).trimEnd()+"…"else it}?:"Choose a track",858f,414f,10f,Color.WHITE,true,true)
        art.menuPill(c,552f,436f,404f,43f,"SETTINGS",0xff36566a.toInt(),17f);art.label(c,audio?.styleName()?:"Audio unavailable",758f,494f,11f,Color.WHITE,true,true)
        art.menuPill(c,34f,502f,223f,43f,"ITEM GUIDE",0xff36566a.toInt(),16f)
        art.menuPill(c,270f,502f,240f,43f,"SOUND STUDIO",0xff397e83.toInt(),16f)
        c.restore();markRendered("render menu roster=0 captain0=${captain(0)} captain1=${captain(1)} level=$level");postInvalidateDelayed(33)
    }
    private fun drawRoster(c:Canvas,t:Float){
        art.panel(c,30f,20f,940f,520f,20f);art.label(c,"CHOOSE YOUR CAPTAINS",500f,52f,30f,Color.WHITE,true,true)
        art.button(c,60f,66f,170f,44f,"PLAYER 1",0xff397e83.toInt(),editing==0);art.button(c,240f,66f,170f,44f,"PLAYER 2",0xff397e83.toInt(),editing==1)
        for((index,id) in rosterIds().withIndex()){val x=62f+(index%4)*144f;val y=130f+(index/4)*158f;art.button(c,x,y,134f,145f,"",0xff416571.toInt(),captain(editing)==id);art.badgePortrait(c,id,x+67f,y+58f,38f);art.label(c,Captains.name(id),x+67f,y+120f,17f,Color.WHITE,true,true)}
        val id=captain(editing);art.panel(c,650f,130f,285f,303f,14f);art.label(c,Captains.name(id),792f,161f,26f,Color.WHITE,true,true);art.character(c,0,792f,355f+sin(t*3)*2f,65f,0,t,1.95f,motion=perform(t),characterId=id,afloat=false);art.label(c,"Same rules for every captain",792f,415f,13f,0xffd5e7db.toInt())
        if(!legacyRoster){art.panel(c,62f,292f,566f,141f,14f);art.badgePortrait(c,id,132f,362f,46f);art.label(c,Captains.name(id).uppercase(),204f,343f,26f,0xffffd893.toInt(),false,true);art.label(c,"“"+MOTTOS[id]+"”",204f,381f,21f,Color.WHITE,false,true)}
        art.button(c,62f,458f,285f,48f,if(legacyRoster)"◀  MAIN CREW"else "MORE CAPTAINS  ▶",0xff517a8a.toInt());art.button(c,650f,458f,135f,48f,"RANDOM",0xff517a8a.toInt());art.button(c,797f,458f,138f,48f,"DONE",0xff5d9c72.toInt())
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(e.actionMasked==MotionEvent.ACTION_UP){val x=(e.x-ox)/scale;val y=(e.y-oy)/scale
            if(roster){when{y in 66f..110f&&x in 60f..230f->editing=0;y in 66f..110f&&x in 240f..410f->editing=1;y in 458f..506f&&x in 62f..347f->legacyRoster=!legacyRoster;y in 458f..506f&&x in 650f..785f->{prefs.edit().putInt("captain"+editing,rosterIds().random()).apply();greet()};y in 458f..506f&&x in 797f..935f->roster=false;else->{for((index,id) in rosterIds().withIndex()){val xx=62f+(index%4)*144f;val yy=130f+(index/4)*158f;if(x in xx..xx+134f&&y in yy..yy+145f){prefs.edit().putInt("captain"+editing,id).apply();greet()}}}};invalidate();return true}
            if(y in 93f..140f&&x in 552f..954f){val i=((x-552f)/137f).toInt().coerceIn(0,2);level=i;prefs.edit().putInt("cpuDifficulty025",i).apply();audio?.play(DuelAudio.TAP,.5f);invalidate();return true}
            val mode=when{
                x in 552f..956f&&y in 181f..269f->"cpu"
                x in 552f..747f&&y in 287f..350f->"multi"
                x in 761f..956f&&y in 287f..350f->"practice"
                else->null
            }
            if(mode!=null){audio?.play(DuelAudio.TAP);choose(mode);performClick();return true}
            when{
                x in 144f..446f&&y in 435f..482f->{roster=true;editing=0;legacyRoster=false}
                x in 552f..747f&&y in 365f..423f->showBoardGallery(context,practiceBoard)
                x in 761f..956f&&y in 365f..423f->audio?.musicScreen(context)
                x in 34f..257f&&y in 502f..545f->help()
                x in 270f..510f&&y in 502f..545f->audio?.openStudio(context)
                x in 552f..956f&&y in 436f..479f->settings()
            }
            performClick()
        };return true
    }
    override fun performClick():Boolean{super.performClick();return true}
}

internal class GameView(context:Context,private val mode:String,address:String,private val exit:()->Unit,private val restart:()->Unit,private val difficulty:BotDifficulty=BotDifficulty.NORMAL,private val sound:DuelAudio?=null,private val monitor:FrameMonitor?=null,board:Int?=null):View(context) {
    private val chosen= context.getSharedPreferences("harbor",Context.MODE_PRIVATE)
    private val localCaptain=Captains.saved(chosen.getInt("captain0",0),0)
    private val otherCaptain=if(mode=="cpu")Captains.recommended.filter{it!=localCaptain}.random() else Captains.saved(chosen.getInt("captain1",1),1)
    private val engine=Engine(characters=if(mode=="guest")listOf(0,localCaptain)else listOf(localCaptain,otherCaptain),seed=if(mode=="practice")42 else kotlin.random.Random.nextInt(),bestOf=3,practice=mode=="practice",pacing=if(mode=="cpu")MatchPacing.cpu(difficulty)else MatchPacing.DUEL,practiceBoard=board,avoidBoard=chosen.getInt("lastBoard024",-1)); private val lan=if(mode=="host"||mode=="guest")Lan(mode=="host",address) else null
    init{if(mode!="practice"&&mode!="guest")chosen.edit().putInt("lastBoard024",engine.layoutIndex).apply()}
    private var state=engine.state; private var active=true;private var paused=false;private val clock=FixedClock();private val previousFlight=arrayOfNulls<Shot>(2);private var lastSend=0L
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
    private fun clearControls(keepReleased:Boolean=false){
        pointers.clear()
        for(i in 0..1){if(!keepReleased||!gestures[i].awaitingRelease)gestures[i].cancel();controls[i]=controls[i].copy(move=0,charging=gestures[i].awaitingRelease)}
        syncGuest()
    }
    private fun cancelSide(s:Int){
        pointers.clearSide(s);gestures[s].cancel();selectedBomb[s]=false;selectedLightning[s]=false;selectedShotgun[s]=false;selectedDynamite[s]=false
        controls[s]=controls[s].copy(move=0,charging=false,armedBomb=false,armedLightning=false,armedShotgun=false,armedDynamite=false)
    }
    private fun requestPause(){
        if(screen()!="play")return
        menuPaused=true;lan?.localPaused=true;clearControls();clock.reset();wasFrozen=true
        sound?.play(DuelAudio.TAP);invalidate()
    }
    private fun askExit(){
        if(lobby())lan?.localReady=false
        else if(screen()=="pause"){menuPaused=true;lan?.localPaused=true}
        confirmAction="exit";clearControls();invalidate()
    }
    private fun continueMatch(){
        clearControls();menuPaused=false;lan?.localPaused=false;clock.reset()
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
    private val controls=Array(2){side->Input(characterId=state.boats[side].characterId)};private val pointers=TouchRoles()
    private val gestures=Array(2){DragShot(if(mode=="split")78f else 108f)}
    private val selectedBomb=BooleanArray(2)
    private val selectedLightning=BooleanArray(2)
    private val selectedShotgun=BooleanArray(2)
    private val selectedDynamite=BooleanArray(2)
    private val ammoPulse=FloatArray(2)
    private val lastAmmo=IntArray(2){-1}
    private val displayedHealth=FloatArray(2){state.boats[it].hp.toFloat()}
    private val lastUseSerial=IntArray(2)
    private val lastImpactSerial=IntArray(2)
    private val impactNotice=FloatArray(2)
    private val impactText=Array(2){""}
    private val useNotice=FloatArray(2)
    private val lastItemEvent=IntArray(2)
    private val itemResult=Array(2){""}
    private val itemResultKind=IntArray(2){-1}
    private val itemResultUntil=FloatArray(2)
    private val aimEpochSeen=IntArray(2)
    private val controlEpochSeen=IntArray(2)
    private val usedKind=IntArray(2)
    private fun bomb(s:Int)=if(owns(s))selectedBomb[s] else state.boats[s].bombSelected
    private fun zap(s:Int)=if(owns(s))selectedLightning[s] else state.boats[s].lightningSelected
    private fun displayedWeapon(s:Int):Int{val b=state.boats[s];return when{if(owns(s))selectedDynamite[s]else b.tricks.armedDynamite->12;if(owns(s))selectedShotgun[s]else b.tricks.armedShotgun->6;zap(s)->5;bomb(s)->0;else->14}}
    private val frameInputs=MutableList(2){Input()}
    private var roundSeen=1
    private val choreographer=Choreographer.getInstance()
    private var frameScheduled=false
    private var simNanos=0L
    // Which part of the slowest frame in the current WrigglePerf window was slow.
    private var tickNanos=0L;private var audioNanos=0L;private var worstTick=0L;private var worstAudio=0L;private var worstDraw=0L
    private val frameCallback=Choreographer.FrameCallback{n->advanceFrame(n)}
    private val art=HarborArt(context)
    private val lanMotion=LanMotion()
    private var frameCount=0
    private var frameCpu=0L
    private var frameWorst=0L
    private var frameSlow=0
    private var reportAt=0L
    private val lastPickupSerial=IntArray(2)
    private val pickupKind=IntArray(2)
    private val previewPoints=Array(2){mutableListOf<FlightPoint>()}
    private var diagnostics=false
    private var labDialogOpen=false
    private var labSelection=0
    private var activeLabDemo=-1
    private var runtimeGuitar=-1
    private val rejectionSeen=IntArray(2)
    private val rejectionText=Array(2){""}
    private val rejectionUntil=FloatArray(2)
    private val effectBefore=Array(2){FloatArray(6)}
    private val expiredText=Array(2){""}
    private val expiredUntil=FloatArray(2)
    private fun rejectNotice(side:Int,reason:ItemRejection){if(reason==ItemRejection.NONE)return;if(rejectionText[side]!=reason.message||visualTime>=rejectionUntil[side]){rejectionText[side]=reason.message;rejectionUntil[side]=visualTime+1.3f}}
    private val captains=Array(2){CaptainMotion()}
    private val launchSeen=IntArray(2)
    private fun haptic(s:Int){if(owns(s)&&prefs.getBoolean("haptics",false))performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)}
    private var visualTime=0f
    private var visualDt=0f
    private var visualPrev=0L
    private var bannerKey=""
    private var bannerAge=0f
    private val sparks=ArrayList<VisualSpark>()
    private val seenBursts=HashMap<Int,Float>()
    private val currentBursts=HashSet<Int>()
    private data class VisualSpark(var x:Float,var y:Float,var vx:Float,var vy:Float,var life:Float,val total:Float,val color:Int,val size:Float,val water:Boolean)
    private fun updateVisuals(){
        val now=System.nanoTime()
        visualDt=if(visualPrev==0L||paused||frozen())0f else ((now-visualPrev)/1e9).toFloat().coerceIn(0f,.05f)
        visualPrev=now;visualTime+=visualDt
        for(s in 0..1){val b=state.boats[s];if(lastAmmo[s]!=b.ammo){lastAmmo[s]=b.ammo;ammoPulse[s]=1f};ammoPulse[s]=(ammoPulse[s]-visualDt*3f).coerceAtLeast(0f);displayedHealth[s]+=(b.hp-displayedHealth[s])*(1f-exp(-visualDt*12f));useNotice[s]=(useNotice[s]-visualDt).coerceAtLeast(0f);impactNotice[s]=(impactNotice[s]-visualDt).coerceAtLeast(0f)}
        for(s in 0..1){val b=state.boats[s];captains[s].step(visualDt,b.velocityX/BOAT_SPEED,if(owns(s))gestures[s].active else b.charge>0f)}
        for(s in 0..1){hitPulse[s]=(hitPulse[s]-visualDt*1.65f).coerceAtLeast(0f);pickupPulse[s]=(pickupPulse[s]-visualDt*.88f).coerceAtLeast(0f)}
        if(frozen())return
        val iter=sparks.iterator()
        while(iter.hasNext()){val p=iter.next();p.life-=visualDt;if(p.life<=0f){iter.remove();continue};p.vy+=visualDt*if(p.water)180f else 105f;p.x+=p.vx*visualDt;p.y+=p.vy*visualDt;p.vx*=exp(-visualDt*.8f)}
        currentBursts.clear()
        for(b in state.bursts.take(18)){
            if(b.kind==7||b.kind==1||b.kind>=15)continue
            val key=b.id;currentBursts.add(key)
            val previous=seenBursts[key]
            if(previous==null||b.ttl>previous+.07f){
                val water=b.kind==3||b.kind==4
                for(i in 0..2){if(sparks.size>=64)break
                    val angle=i*PI/4+b.x*.04;val speed=40f+(i%4)*19f
                    val vx=cos(angle).toFloat()*speed;val vy=if(water)-38f-abs(sin(angle).toFloat())*100f else sin(angle).toFloat()*speed-24f
                    val life=.43f+(i%3)*.10f;sparks+=VisualSpark(b.x,b.y,vx,vy,life,life,b.color,2.4f+i%3,water)
                }
            }
            seenBursts[key]=b.ttl
        }
        seenBursts.keys.retainAll(currentBursts)
        val key=when{state.winner!=-1->"win:${state.winner}";state.roundWinner!=-1->"round:${state.roundWinner}";state.countdown>0f->"count:${ceil(state.countdown).toInt()}";else->""}
        if(key!=bannerKey){bannerKey=key;bannerAge=0f}else bannerAge+=visualDt
    }
    private var lastSoundAt=0L
    private var lastShotAt=LongArray(2)
    private var lastCharges=IntArray(2)
    private val lastDeath=IntArray(2)
    private val lastSubmerged=IntArray(2)
    private val lastRespawn=IntArray(2)
    private var lastAudioBurstId=0
    private var lastHealth=IntArray(2){state.boats[it].hp}
    private var lastLives=intArrayOf(2,2)
    private var lastWinner=-1
    private var lastRoundWinner=-1
    private var lastRound=1
    private var lastCount=-1
    private var lastGate=false
    private var lastGatePhase=-1
    private val rewardSeen=IntArray(2)
    private val bonusSeen=IntArray(2)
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
    private var lastSupplyAudioId=0
    private val supplySplashSeen=HashSet<Int>()
    private var lastHazardAudioId=0
    private val reloadWasReady=BooleanArray(2){true}
    private var ceilingWarned=false
    private fun impactSound(){
        sound?.setGamePaused(paused||frozen())
        if(paused||frozen())return
        sound?.captains(state.boats[0].characterId,state.boats[1].characterId)
        val now=System.nanoTime()
        if(lastRound!=state.round){
            sound?.resetRoundAudio();rejectionSeen.fill(0);rejectionUntil.fill(0f);itemResultUntil.fill(0f);expiredUntil.fill(0f);effectBefore.forEach{it.fill(0f)};lastSupplyAudioId=0;supplySplashSeen.clear();lastHazardAudioId=0;reloadWasReady.fill(true);ceilingWarned=false;lastRound=state.round;lastCount=-1;lastHealth=intArrayOf(100,100);lastLives=intArrayOf(2,2);lastDeath.fill(0);lastSubmerged.fill(0);lastRespawn.fill(0)
            lastCharges=IntArray(2);launchSeen.fill(0);for(s in 0..1)captains[s]=CaptainMotion();lastPickupSerial.fill(0);lastUseSerial.fill(0);lastCellCount=0;lastShots=0;lastBursts=0;lastGate=false;lastGatePhase=-1;bonusSeen[0]=state.boats[0].arcade.earned;bonusSeen[1]=state.boats[1].arcade.earned;rewardSeen[0]=state.boats[0].arcade.rewardSerial;rewardSeen[1]=state.boats[1].arcade.rewardSerial
        }
        val count=ceil(state.countdown).toInt().coerceIn(0,3)
        if(count!=lastCount){
            if(count>0)sound?.play(DuelAudio.COUNT,.58f,1f+(3-count)*.08f)
            else if(lastCount>0)sound?.play(DuelAudio.GO,.72f)
            lastCount=count
        }
        val warning=Ceiling.warning(state.time,state.practice,state.pacing)
        if(warning&&!ceilingWarned)sound?.packEvent("ceiling_warning",.55f)
        ceilingWarned=warning
        val gatePhase=MovingGate.phase(state.time);if(gatePhase!=lastGatePhase){if(mode=="practice")android.util.Log.i("WriggleRuntime","gate phase=$gatePhase time=${state.time} open=${state.gateOpen} drill=$activeLabDemo");GateAudioRules.event(lastGatePhase,gatePhase)?.let{sound?.gateEvent(it)};lastGatePhase=gatePhase}else if(gatePhase==0&&lastGate!=state.gateOpen)sound?.gateEvent(if(state.gateOpen)"gate_open"else "gate_close");lastGate=state.gateOpen
        for(s in 0..1){
            val b=state.boats[s];val pan=if(s==0)-.5f else .5f
            for(ev in state.itemEvents.filter{it.target==s&&it.id>lastItemEvent[s]}.sortedBy{it.id}){lastItemEvent[s]=ev.id;val item=Item.values()[ev.kind];val stage=ItemStage.values()[ev.stage];if(mode=="practice")android.util.Log.i("WriggleRuntime","item actor=${ev.actor} target=${ev.target} kind=${ev.kind} stage=${stage.name} amount=${ev.amount}");sound?.itemLifecycle(ev,pan);if(stage!=ItemStage.ACTIVATED){itemResultKind[s]=ev.kind;itemResult[s]=when(stage){ItemStage.ARMED->item.title+" ARMED";ItemStage.HIT->item.title+" HIT −"+ev.amount.toInt()+" HP";ItemStage.SHIELDED->if(ev.kind==4)"SHIELD · "+ev.amount.toInt()+" HITS LEFT"else item.title+" BLOCKED · SHIELD";ItemStage.PROTECTED->item.title+" BLOCKED · PROTECTED";ItemStage.EXPIRED->if(ev.kind==10)"THAWED · 8s IMMUNITY"else item.title+" ENDED";ItemStage.WATER_ENTRY->"MINE FLOATING";ItemStage.TRIGGERED->if(ev.kind==12)"DYNAMITE · FUSE BURNING"else "MINE FUSE · MOVE AWAY";ItemStage.EXPLODED->item.title+" IMPACT";ItemStage.MISSED->"MINE DODGED";ItemStage.TRANSFERRED->"RETIRED EVENT";else->item.title};itemResultUntil[s]=visualTime+1.8f;if(ev.actor!=s){itemResultKind[ev.actor]=itemResultKind[s];itemResult[ev.actor]=itemResult[s];itemResultUntil[ev.actor]=itemResultUntil[s]}}else {itemResultKind[s]=ev.kind;itemResult[s]=item.title+if(ev.target!=ev.actor)" INCOMING"else " ACTIVE";itemResultUntil[s]=visualTime+1.8f;if(ev.actor!=s){itemResultKind[ev.actor]=ev.kind;itemResult[ev.actor]=item.title+" SENT";itemResultUntil[ev.actor]=visualTime+1.8f}}}
            if(b.tricks.rejectionSerial!=rejectionSeen[s]){rejectionSeen[s]=b.tricks.rejectionSerial;val reason=ItemRejection.values().getOrElse(b.tricks.rejectionCode){ItemRejection.INVALID};rejectNotice(s,reason);sound?.event("item_unavailable",DuelAudio.TAP,.5f,pan=pan)}
            val effects=floatArrayOf(b.shieldTime,b.tricks.reverseTime,b.tricks.freezeTime,b.tricks.mineTime,b.tricks.fishTime);val ids=intArrayOf(4,9,10,8,7);for(k in effects.indices){if(effectBefore[s][k]>0f&&effects[k]<=0f&&b.active){expiredText[s]=Item.values()[ids[k]].title+" ended";expiredUntil[s]=visualTime+1.15f};effectBefore[s][k]=effects[k]}
            val ready=canFire(state,s)
            if(ready&&!reloadWasReady[s]&&owns(s)&&b.active&&state.countdown<=0f)sound?.packEvent("cannon_reload",.35f,pan)
            reloadWasReady[s]=ready
            if(b.launchSerial!=launchSeen[s]){
                launchSeen[s]=b.launchSerial;captains[s].trigger(3)
                val shot=state.shots.firstOrNull{it.owner==s}
                if(mode=="practice")android.util.Log.i("WriggleRuntime","launch side=$s serial=${b.launchSerial} kind=${if(b.useSerial!=lastUseSerial[s]&&b.lastUse in listOf(0,5,6,12))b.lastUse else 14} origin=${shot?.launchX} x=${shot?.x} vx=${shot?.vx} dividerHits=${shot?.dividerHits} drill=$activeLabDemo")
                if(!(b.lastUse in listOf(0,5,6,12)&&b.useSerial!=lastUseSerial[s]))sound?.event("cannon_fire",DuelAudio.SHOT,.65f,pan=pan);lastShotAt[s]=now;haptic(s)
            }
            if(b.pickupSerial!=lastPickupSerial[s]){lastPickupSerial[s]=b.pickupSerial;pickupKind[s]=b.lastPickup;sound?.event("mystery_collection",DuelAudio.PICKUP,.60f,pan=pan);sound?.event("mystery_open",DuelAudio.TAP,.42f,pan=pan);sound?.mysteryReveal(pan,"pickup P"+(s+1)+" serial="+b.pickupSerial);pickupPulse[s]=1f;haptic(s);captains[s].trigger(6)}
            if(b.useSerial!=lastUseSerial[s]){lastUseSerial[s]=b.useSerial;usedKind[s]=b.lastUse;useNotice[s]=1.75f;if(b.lastUse==2){captains[s].trigger(5);haptic(s)};haptic(s)}
            if(b.impactSerial!=lastImpactSerial[s]){if(mode=="practice"&&b.impactSerial>0)android.util.Log.i("WriggleRuntime","impact side=$s serial=${b.impactSerial} kind=${b.impactKind} forecast=${engine.lastImpact[s]?.kind} hitSide=${engine.lastImpact[s]?.side} matched=${b.matchCount} detached=${b.detachedCount} drill=$activeLabDemo");lastImpactSerial[s]=b.impactSerial;impactNotice[s]=.95f;impactText[s]=when(b.impactKind){0->"MATCH ×${b.matchCount}"+(if(b.detachedCount>0)"  ·  DROP ${b.detachedCount}"else "");1->"RECOLORED";2->"BOMB ×${b.matchCount}";3->"SPLASH";5->"OUT · MOVE AWAY";6->"LASER ×"+b.matchCount;7->"SHOTGUN ×"+b.matchCount;8->"DYNAMITE ×"+b.matchCount;else->"DIRECT HIT"};if(b.impactKind!=8)sound?.event(when(b.impactKind){0->PackAudioRules.matchEvent(b.matchCount);1->"block_recolor";2->"bomb_explosion";3->"small_splash";5->"projectile_miss";6->"laser_cut";7->"shotgun_hit";4->"direct_hit";else->"projectile_miss"},when(b.impactKind){0->DuelAudio.GEM;1->DuelAudio.RECOLOR;2->DuelAudio.BLAST;3->DuelAudio.SPLASH;5->DuelAudio.DROP;6->DuelAudio.SHIELD;else->DuelAudio.HIT},if(b.matchCount>=7).65f else .39f,pan=pan);if(b.matchCount>=7)sound?.voice(s,b.characterId,"combo_celebrate",pan);if(b.impactKind in listOf(0,2,6,7,8)&&b.matchCount>0){captains[s].trigger(6);haptic(s)};lastSoundAt=now}
            if(b.deathSerial!=lastDeath[s]){
                lastDeath[s]=b.deathSerial;captains[s].trigger(7);sound?.legacySink(true,pan);haptic(s);lastSoundAt=now
            }else if(b.active&&b.hp<lastHealth[s]){
                captains[s].trigger(4);haptic(s);hitPulse[s]=1f;damageAmount[s]=lastHealth[s]-b.hp;sound?.voice(s,b.characterId,"damage",pan)
            }
            if(b.deathSerial>0&&b.deathSerial!=lastSubmerged[s]&&(b.phase==LifePhase.SUBMERGED||b.phase==LifePhase.ELIMINATED)){
                lastSubmerged[s]=b.deathSerial;sound?.legacySink(false,pan);lastSoundAt=now
            }
            if(b.deathSerial>0&&(b.phase==LifePhase.SINKING||b.phase==LifePhase.SUBMERGED||b.phase==LifePhase.ELIMINATED))sound?.sink(s,b.characterId,b.deathSerial,b.lifeTime,pan)
            if(b.respawnSerial!=lastRespawn[s]){lastRespawn[s]=b.respawnSerial;captains[s].trigger(6);sound?.play(DuelAudio.PICKUP,.32f,pan=pan)}
            lastCharges[s]=b.charges;lastHealth[s]=b.hp;lastLives[s]=b.lives
        }
        // Debris/hazard IDs are authoritative and monotonically assigned. A late LAN
        // snapshot cannot replay an already consumed release or splash.
        var newestSupply=lastSupplyAudioId;var newSupply=false;var newSupplySplash=false
        val liveSupplies=HashSet<Int>()
        for(crate in state.debris)if(crate.crate&&crate.id>0){liveSupplies.add(crate.id);if(crate.id>lastSupplyAudioId){newSupply=true;newestSupply=max(newestSupply,crate.id)};if(crate.waterAge>=0f&&supplySplashSeen.add(crate.id))newSupplySplash=true}
        lastSupplyAudioId=newestSupply;supplySplashSeen.retainAll(liveSupplies)
        if(newSupply)sound?.packEvent("supply_release",.20f)
        if(newSupplySplash)sound?.packEvent("supply_splash",.20f)
        // Host-authored stage events survive snapshots and are independent of damage or cosmetic bursts.
        for(ev in state.fallEvents.filter{it.id>lastHazardAudioId}.sortedBy{it.id}){lastHazardAudioId=ev.id;if(state.time-ev.at<=.75f){sound?.fallLifecycle(ev);if(ev.stage==FallAudioStage.REBOUND.ordinal&&state.boats[ev.side].active)captains[ev.side].trigger(4)}}
        val bursts=state.bursts.size
        var hazardSound=-1;var eventName="";var splash=false;var divider=false;var newest=lastAudioBurstId
        for(event in state.bursts){
            if(event.id<=lastAudioBurstId)continue
            newest=max(newest,event.id)
            when(event.kind){
                10->Unit // authoritative falling-object lifecycle already dispatched
                9->if(state.boats[if(event.x<500f)0 else 1].active)captains[if(event.x<500f)0 else 1].trigger(6)
                3->splash=true
                8->divider=true
                11->{hazardSound=DuelAudio.SURPRISE;eventName="falling_warning";val side=if(event.x<500f)0 else 1;if(state.boats[side].active)captains[side].trigger(9)}
                14,22->Unit // authoritative shield lifecycle
                21,23,24->Unit // authoritative item lifecycle dispatch
            }
        }
        lastAudioBurstId=newest
        // At most one secondary environmental sound per burst window; never replay a snapshot event.
        if(now-lastSoundAt>220_000_000L){
            val cue=if(hazardSound>=0)hazardSound else if(divider)DuelAudio.HIT else if(splash)DuelAudio.SPLASH else -1
            if(cue>=0){sound?.event(if(hazardSound>=0)eventName else if(divider)"projectile_bounce"else "block_water_impact",cue,if(hazardSound>=0).38f else .22f);lastSoundAt=now}
        }
        val result=if(state.winner!=-1)state.winner else state.roundWinner
        if((state.winner!=-1&&lastWinner==-1)||(state.roundWinner!=-1&&lastRoundWinner==-1)){
            val local=if(mode=="guest")1 else 0
            if(result in 0..1){captains[result].trigger(6);captains[1-result].trigger(8);val winner=state.boats[result];if(winner.active)sound?.voice(result,winner.characterId,"victory",if(result==0)-.5f else .5f)}
            sound?.outcome(result,local,mode=="split",state.winner!=-1)
        }
        lastWinner=state.winner;lastRoundWinner=state.roundWinner
        lastCellCount=state.cells.size;lastShots=state.shots.size;lastBursts=bursts;shake*=exp(-visualDt*11.9f)
    }
    private var scale=1f;private var ox=0f;private var oy=0f;private val hosts=if(mode=="host")Lan.addresses().joinToString(" / ")else "";private var everConnected=false
    init{isFocusable=true;isFocusableInTouchMode=true;lan?.publish(state);lan?.start()}
    fun shutdown(){if(!active)return;active=false;monitor?.active=false;stopFrames();clearControls();lan?.close()}
    override fun onAttachedToWindow(){super.onAttachedToWindow();scheduleFrame()}
    override fun onDetachedFromWindow(){stopFrames();clearControls();super.onDetachedFromWindow()}
    override fun onWindowFocusChanged(hasWindowFocus:Boolean){
        super.onWindowFocusChanged(hasWindowFocus)
        if(!hasWindowFocus&&screen()=="play"&&!labDialogOpen)requestPause()
    }
    fun pause(){if(screen()=="play")requestPause();paused=true;monitor?.active=false;clearControls();stopFrames();clock.reset()}
    fun resume(){paused=false;clock.reset();visualPrev=0;scheduleFrame();invalidate()}
    private fun scheduleFrame(){
        if(active&&!paused&&isAttachedToWindow&&!frameScheduled){frameScheduled=true;choreographer.postFrameCallback(frameCallback)}
    }
    private fun stopFrames(){if(frameScheduled){choreographer.removeFrameCallback(frameCallback);frameScheduled=false}}
    private fun advanceFrame(now:Long){
        frameScheduled=false
        if(!active||paused||!isAttachedToWindow)return
        monitor?.active=screen()=="play"&&state.countdown<=0f&&state.roundWinner==-1
        val start=System.nanoTime()
        android.os.Trace.beginSection("Wriggle.sim")
        tick(now);updateVisuals();val ticked=System.nanoTime();impactSound()
        android.os.Trace.endSection()
        val done=System.nanoTime();tickNanos=ticked-start;audioNanos=done-ticked;simNanos=done-start
        invalidate()
        if(screen()=="play")scheduleFrame()
        else{frameScheduled=true;choreographer.postFrameCallbackDelayed(frameCallback,80L)}
    }
    private fun syncGuest(){if(mode=="guest")lan?.local=controls[1]}
    private fun tick(now:Long){
        if(paused||labDialogOpen){clock.reset();return}
        if(lan?.connected==true)everConnected=true
        if(mode=="host"&&state.time==0f&&lan?.connected==true){val id=lan.remote.characterId;if(Captains.valid(id))engine.selectCaptain(1,id)}
        if(mode=="guest")lan?.latest?.let{if(it!==state){lanMotion.observe(it,now);state=it}}
        if(roundSeen!=state.round){roundSeen=state.round;clearControls();selectedBomb.fill(false);selectedLightning.fill(false);selectedShotgun.fill(false);selectedDynamite.fill(false);lastImpactSerial.fill(0);impactNotice.fill(0f);for(s in 0..1)controls[s]=controls[s].copy(armedBomb=false,armedLightning=false,armedShotgun=false,armedDynamite=false);lastUseSerial.fill(0)}
        val stop=frozen()||state.winner!=-1
        if(stop&&!wasFrozen)clearControls()
        if(stop||wasFrozen){
            clock.reset();previousFlight.fill(null)
            if(mode!="guest"){
                frameInputs[0]=controls[0]
                frameInputs[1]=when(mode){"host"->lan!!.remote;"cpu"->lastBotInput;else->controls[1]}
                engine.discardInputs(frameInputs)
            }
        }
        wasFrozen=stop
        if(stop){syncGuest();if(mode=="host"&&now-lastSend>=33_000_000L){lan?.publish(state);lastSend=now};return}
        for(s in 0..1){
            if(!state.boats[s].active||state.finalizing){cancelSide(s);continue}
            if(controlEpochSeen[s]!=state.boats[s].tricks.controlEpoch){controlEpochSeen[s]=state.boats[s].tricks.controlEpoch;aimEpochSeen[s]=state.boats[s].tricks.aimEpoch;cancelSide(s)}
            if(aimEpochSeen[s]!=state.boats[s].tricks.aimEpoch){aimEpochSeen[s]=state.boats[s].tricks.aimEpoch;if(gestures[s].active||gestures[s].awaitingRelease){gestures[s].cancel();controls[s]=controls[s].copy(charging=false);rejectNotice(s,ItemRejection.AIM_CHANGED)}}
            if(state.boats[s].items(6)==0&&selectedShotgun[s]){selectedShotgun[s]=false;controls[s]=controls[s].copy(armedShotgun=false)}
            if(state.boats[s].items(12)==0&&selectedDynamite[s]){selectedDynamite[s]=false;controls[s]=controls[s].copy(armedDynamite=false)}
            if(state.boats[s].lightning==0&&selectedLightning[s]){selectedLightning[s]=false;controls[s]=controls[s].copy(armedLightning=false)}
            if(state.boats[s].bombs==0&&selectedBomb[s]){selectedBomb[s]=false;controls[s]=controls[s].copy(armedBomb=false)}
            if(!canFire(state,s)||state.countdown>0f||state.roundWinner!=-1){
                gestures[s].cancel();if(controls[s].charging)controls[s]=controls[s].copy(charging=false)
            }
        }
        if(mode=="guest"){syncGuest();return}
        val peer=lan?.incoming
        clock.advance(now){dt->
            frameInputs[0]=controls[0]
            frameInputs[1]=when(mode){"cpu"->engine.cpu(dt,difficulty).also{lastBotInput=it};"host"->peer!!.input;else->controls[1]}
            if(mode=="host"&&(peer!!.paused||!peer.ready||lan?.connected!=true)){engine.discardInputs(frameInputs)}else {for(s in 0..1)previousFlight[s]=state.shots.firstOrNull{it.owner==s}?.copy();engine.step(dt,frameInputs)}
        }
        for(s in 0..1)if(!state.boats[s].active||state.finalizing)cancelSide(s)else if(controlEpochSeen[s]!=state.boats[s].tricks.controlEpoch){controlEpochSeen[s]=state.boats[s].tricks.controlEpoch;aimEpochSeen[s]=state.boats[s].tricks.aimEpoch;cancelSide(s)}else if(aimEpochSeen[s]!=state.boats[s].tricks.aimEpoch){aimEpochSeen[s]=state.boats[s].tricks.aimEpoch;if(gestures[s].active||gestures[s].awaitingRelease){gestures[s].cancel();controls[s]=controls[s].copy(charging=false);rejectNotice(s,ItemRejection.AIM_CHANGED)}}
        if(mode=="host"&&(now-lastSend>=33_000_000L||state.winner!=-1)){lan?.publish(state);lastSend=now}
    }
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas);if(!active)return
        val start=System.nanoTime()
        scale=min(width/WIDTH,height/HEIGHT);ox=(width-WIDTH*scale)/2;oy=(height-HEIGHT*scale)/2
        android.os.Trace.beginSection("Wriggle.draw")
        canvas.drawColor(0xFF142A36.toInt());canvas.save();canvas.translate(ox,oy);canvas.scale(scale,scale);drawArena(canvas);canvas.restore()
        android.os.Trace.endSection()
        markRendered("render arena mode=$mode screen=${screen()} drill=$activeLabDemo weapon=${displayedWeapon(if(mode=="guest")1 else 0)} ready=${readyToShoot(if(mode=="guest")1 else 0)}")
        if(mode=="practice")state.hazards.firstOrNull{it.kind==HazardKind.GUITAR&&it.y>=50f&&it.waterAge<0f&&it.id!=runtimeGuitar}?.let{runtimeGuitar=it.id;android.util.Log.i("WriggleRuntime","render guitar id=${it.id} y=${it.y} water=${state.boats[it.side].water}")}
        // Commit only after the final trajectory and power meter have been rendered together.
        if(screen()=="play"&&!paused){for(s in 0..1){
            val q=gestures[s].consumeRelease()?:continue
            val i=controls[s]
            if(i.aimEpoch==state.boats[s].tricks.aimEpoch&&readyToShoot(s)&&(!selectedBomb[s]||state.boats[s].bombs>0)&&(!selectedLightning[s]||state.boats[s].lightning>0)&&(!selectedShotgun[s]||state.boats[s].items(6)>0)&&(!selectedDynamite[s]||state.boats[s].items(12)>0)){controls[s]=i.copy(aim=q.aim,charging=false,fire=i.fire+1,power=q.power,releaseAim=q.aim,bombSelected=selectedBomb[s],armedBomb=false,lightningSelected=selectedLightning[s],armedLightning=false,shotgunSelected=selectedShotgun[s],armedShotgun=false,dynamiteSelected=selectedDynamite[s],armedDynamite=false);selectedBomb[s]=false;selectedLightning[s]=false;selectedShotgun[s]=false;selectedDynamite[s]=false}
            else controls[s]=i.copy(charging=false)
        };syncGuest()}
        val end=System.nanoTime()
        if(screen()=="play"&&!paused){
            val cost=end-start+simNanos;frameCount++;frameCpu+=cost;if(cost>frameWorst){frameWorst=cost;worstTick=tickNanos;worstAudio=audioNanos;worstDraw=end-start};if(cost>16_666_667L)frameSlow++
            if(reportAt==0L)reportAt=end
            if(end-reportAt>5_000_000_000L){
                android.util.Log.i("WrigglePerf","mode=$mode frames=$frameCount cpuMeanMs=${frameCpu/1e6/frameCount} cpuMaxMs=${frameWorst/1e6} cpuOver16ms=$frameSlow worstTickMs=${worstTick/1e6} worstAudioMs=${worstAudio/1e6} worstDrawMs=${worstDraw/1e6}")
                reportAt=end;frameCount=0;frameCpu=0;frameWorst=0;frameSlow=0
            }
        }else{reportAt=0;frameCount=0;frameCpu=0;frameWorst=0;frameSlow=0}

    }
    private fun resultBanner(s:Int)=visualTime<itemResultUntil[s]&&!itemResult[s].endsWith(" ACTIVE")
    private val panicLevel=FloatArray(2)
    /** Cosmetic 0..1: blocks close overhead (the LOW CEILING test) or water still rising. */
    private fun panic(s:Int):Float{
        val b=state.boats[s];val scared=!state.practice&&(b.waterSurge<-4f||state.cells.any{it.side==s&&it.y>b.water-95f})
        panicLevel[s]+=((if(scared)1f else 0f)-panicLevel[s])*(1f-exp(-visualDt*6f));return if(panicLevel[s]<.02f)0f else panicLevel[s]
    }
    private fun drawArena(c:Canvas){
        art.background(c)
        art.arenaAtmosphere(c,visualTime)
        if(visualRound!=state.round){visualRound=state.round;sparks.clear();seenBursts.clear();for(s in 0..1){lastBoatX[s]=state.boats[s].x;visualVelocity[s]=0f;visualRecoil[s]=0f;hitPulse[s]=0f;pickupPulse[s]=0f}}
        val now=System.nanoTime()
        val interpolate=mode=="guest"&&!gestures.any{it.active}
        // Gate, water surfaces and boats share authoritative water coordinates, including LAN.
        for(s in 0..1)art.water(c,s*500f,500f,state.boats[s].water,visualTime,state.boats[s].waterSurge)
        c.save()
        c.save();c.clipRect(0f,43f,1000f,474f)
        for(cell in state.cells)if(cell.y>=22f)art.liveGem(c,cell,visualTime,if(bomb(cell.side))-1 else state.boats[cell.side].ammo)
        c.restore()
        for(s in 0..1)art.wood(c,s*500f+5,43f,480f,7f)
        art.barrier(c,state.gateOpen,state.time,state.boats[0].water,state.boats[1].water)
        for(s in 0..1){
            val b=state.boats[s];val a=if(owns(s)&&b.tricks.freezeTime<=0f)b.tricks.effectiveAim(controls[s].aim) else b.aim
            val bx=if(interpolate)lanMotion.boatX(s,state,now)else b.x;val wy=b.water
            if(b.active){
                val motion=captains[s]
                art.wake(c,bx,wy,visualTime,b.velocityX/BOAT_SPEED)
                art.character(c,s,bx,wy,a,b.ammo,visualTime,hit=b.invuln>0,charge=if(owns(s))gestures[s].sample?.power?:0f else b.charge,recoil=motion.recoil,lean=b.velocityX/BOAT_SPEED,hitPulse=hitPulse[s],bomb=bomb(s),motion=motion,panic=panic(s),characterId=b.characterId,lightning=zap(s),barrelScale=FlightPhysics.launchGeometry(s,bx,wy,a,state.time,state.boats[0].water,state.boats[1].water).length/FlightPhysics.MUZZLE,weaponKind=displayedWeapon(s))
                if(b.shieldTime>0f)art.shield(c,bx,wy,b.shieldTime,b.shieldHits)
                if(state.time-b.fullAt<1.2f)art.label(c,if(b.fullKind<0)"BELT FULL · USE AN ITEM"else art.itemName(b.fullKind)+" FULL",bx,wy-104f,13f,0xffffce8c.toInt(),true,true)
                art.boatFeedback(c,bx,wy,hitPulse[s],pickupPulse[s],damageAmount[s],pickupKind[s]);art.trickFeedback(c,b,bx,wy,visualTime);if(!gestures[s].active&&useNotice[s]>0f)art.activationPulse(c,usedKind[s],s,bx,wy,useNotice[s])
            }else art.sinking(c,s,b,visualTime,captains[s],if(interpolate)lanMotion.lifeTime(s,state,now)else b.lifeTime,wy)
        }
        state.shots.forEach{shot->if(interpolate){c.save();c.translate(lanMotion.shotX(shot,now)-shot.x,lanMotion.shotY(shot,now)-shot.y);art.projectile(c,shot);c.restore()}else {val prior=previousFlight[shot.owner];if(prior!=null&&prior.id==shot.id&&prior.dividerHits==shot.dividerHits&&shot.age>=prior.age&&screen()=="play"){val f=clock.fraction;c.save();c.translate((prior.x-shot.x)*(1f-f),(prior.y-shot.y)*(1f-f));art.projectile(c,shot);c.restore()}else art.projectile(c,shot)}}
        for(d in state.debris){val water=state.boats[d.side].water
            if(interpolate){c.save();c.translate(lanMotion.debrisX(d,now)-d.x,lanMotion.debrisY(d,now)-d.y);art.floatingItem(c,d,water-(lanMotion.debrisY(d,now)-d.y),visualTime,lanMotion.debrisAngle(d,now));c.restore()}else art.floatingItem(c,d,water,visualTime)}
        
        for(m in state.meteors)art.meteor(c,m,state.boats[m.side].water)
        for(arc in state.lightningArcs)if(arc.age>=0f)art.lightningArc(c,arc)
        for(h in state.hazards)art.hazard(c,h,state.boats[h.side].water,visualTime,if(interpolate)lanMotion.hazardY(h,now)else h.y,if(interpolate)lanMotion.hazardAngle(h,now)else h.angle)
        for(h in state.pendingPunishments){val w=state.boats[h.side].water;art.target(c,h.x,w-12f,0xffffa66d.toInt());art.label(c,"MISFIRE QUEUED",h.x,w-35f,12f,0xffffb16e.toInt(),true,true)}
        var effectCount=0;for(b in state.bursts)if((b.kind in 1..14||b.kind in 20..28)&&(b.kind in 2..6||effectCount++<40))art.effect(c,b)
        for(b in state.bursts.take(18))if(b.kind==0)art.effect(c,b,state.boats.any{abs(b.x-it.x)<46f&&abs(b.y-(it.water-15f))<34f})
        for(p in sparks)art.spark(c,p.x,p.y,p.vx,p.vy,p.life/p.total,p.color,p.size,p.water)
        c.restore()
        for(s in 0..1){
            val b=state.boats[s];val xx=s*500f+10f
            val level=(455f-b.water).coerceAtLeast(0f);val target=(455f-b.water-b.waterSurge).coerceAtLeast(0f)
            val events=state.waterNotices.filter{it.side==s&&state.time-it.at<=7f}.groupBy{Triple(it.cause,it.responsible,it.groupId)}.map{(_,list)->list.last().copy(rise=list.sumOf{it.rise.toDouble()}.toFloat(),count=list.sumOf{it.count})}.sortedByDescending{it.at}
            val moving=abs(b.waterSurge)>.5f;val chip=if(moving)154f else 86f;art.panel(c,xx,if(moving)79f else 77f,chip,if(moving)30f else 23f,8f)
            art.label(c,"WATER "+level.roundToInt()+(if(abs(b.waterSurge)>.5f)" → "+target.roundToInt() else ""),xx+chip*.5f,if(moving)98f else 93f,if(moving)13f else 12f,Color.WHITE,true,true)
            for((i,n) in events.take(4).withIndex()){
                val cause=when(n.cause){1->"MISS";2->"TIDE";3->if(n.groupId>0)"BLOCK #${n.groupId}"else "BLOCK";4->"HEAVY";5->"PUMP";else->"RESET"}
                val who=if(n.responsible in 0..1)Captains.name(state.boats[n.responsible].characterId)else "Board"
                val amount=String.format(java.util.Locale.US,"%.1f",abs(n.rise))
                val msg=who+" "+cause+" "+(if(n.rise>=0)"↑"else "↓")+amount+(if(n.count>1)" ×"+n.count else "")
                art.rect(c,xx,112f+i*18f,154f,17f,0xdd203645.toInt(),6f)
                art.label(c,msg,xx+77f,125f+i*18f,10f,if(n.rise>=0)0xffffd6a0.toInt()else 0xff9ef4f0.toInt(),true,true)
            }
            if(events.size>4)art.label(c,"+"+(events.size-4)+" other causes",xx+77f,197f,10f,Color.WHITE,true,true)
        }
        for(s in 0..1)if(impactNotice[s]>0f&&screen()=="play"){val z=state.boats[s].arcade;val message=if(state.boats[s].matchCount>0&&z.combo>=2)"COMBO ×"+z.multiplier+" · "+impactText[s] else if(state.boats[s].matchCount>=7)"GREAT! · "+impactText[s] else impactText[s];art.label(c,message,250f+500f*s,124f-(.95f-impactNotice[s])*9f,18f,0xffffe6a1.toInt(),true,true)}
        // No competitive currency/score meter. Item reveals and timers are localized.
        for(s in 0..1)art.hud(c,s,state.boats[s],s==1&&mode=="cpu",displayedHealth[s],ammoPulse[s]*1.7f,bomb(s),zap(s),displayedWeapon(s))
        art.panel(c,376f,45f,168f,31f,8f)
        art.label(c,if(mode=="practice")"PRACTICE"else "${state.p1Wins}   ROUND ${state.round}   ${state.p2Wins}",460f,65f,15f,0xffffe2a2.toInt(),true,true)
        art.button(c,548f,44f,78f,32f,"Ⅱ",0xff365e83.toInt())
        if(mode=="practice"){art.button(c,12f,44f,112f,32f,"DRILLS",0xffa06b44.toInt());art.button(c,635f,44f,96f,32f,if(activeLabDemo>=0)"REPEAT"else "RESET",0xff527b97.toInt());art.button(c,737f,44f,116f,32f,if(diagnostics)"TRACE ON"else "TRACE OFF",0xff527b97.toInt());art.button(c,857f,44f,62f,32f,"SINK",0xff527b97.toInt());art.button(c,923f,44f,71f,32f,"FINAL",0xff527b97.toInt());if(diagnostics)drawDiagnostics(c);if(activeLabDemo==ITEM_TYPES+3&&!diagnostics){art.panel(c,565f,90f,414f,86f,10f);art.label(c,"GATE CLOSE-UP",772f,114f,19f,0xffffe2a2.toInt(),true,true);art.label(c,"Aim inward from the wall · fire at the moving gate",772f,135f,12f,Color.WHITE,true);art.label(c,"Cannon, Bomb, Laser, Shotgun, Dynamite · REPEAT",772f,155f,12f,Color.WHITE,true)}}
        if(mode=="cpu")art.label(c,if(difficulty==BotDifficulty.NORMAL)"MEDIUM"else difficulty.name,750f,59f,12f,0xffe6f5eb.toInt(),true,true)
        for(side in 0..1){val boat=state.boats[side];if(!state.practice&&boat.active&&state.cells.any{it.side==side&&it.y>boat.water-95f})art.label(c,"LOW CEILING · CLEAR A PATH",side*500f+250f,196f,12f,0xffffbf86.toInt(),true,true)}
        if(Ceiling.warning(state.time,state.practice,state.pacing)){art.label(c,"CEILING DESCENDS IN "+ceil(state.pacing.start-state.time).toInt().coerceAtLeast(1),250f,108f,15f,0xffffdda1.toInt(),true,true)}
        // One banner per side, so the board stays visible. An aimed weapon needs none: the shot is the message.
        for(s in 0..1)if(useNotice[s]>0f&&!Item.aimed(usedKind[s])&&!resultBanner(s)){val who=Captains.name(state.boats[s].characterId);val target=Captains.name(state.boats[1-s].characterId);val item=Item.values().getOrNull(usedKind[s]);val amount=state.boats[s].tricks.lastAmount;val msg=when(usedKind[s]){13->"METEOR SHOWER";1->"$who → $target: TIDE +%.1f".format(java.util.Locale.US,amount);2->"$who · HEAL +"+amount.toInt()+" HP";3->"$who · PUMP −%.1f".format(java.util.Locale.US,amount);8->"MINE DEPLOYED";10->"$target FROZEN · 3s";else->art.itemName(usedKind[s])+(if(item!=null&&item.duration>0f)" · "+item.duration+"s"else " ACTIVE")};val cx=250f+500f*s;art.panel(c,cx-110f,80f,220f,35f,9f);art.ability(c,cx-88f,97f,usedKind[s],true);art.label(c,msg,cx+10f,102f,14f,Color.WHITE,true,true)}
        for(s in 0..1)if(resultBanner(s)){val cx=250f+500f*s;art.panel(c,cx-128f,80f,256f,35f,8f);if(itemResultKind[s]>=0)art.ability(c,cx-107f,97f,itemResultKind[s],true);art.label(c,itemResult[s],cx+12f,102f,12f,0xffffe8ad.toInt(),true,true)}
        // Foreground guide is not hidden by gems, effects or arena HUD.
        if(screen()=="play")for(s in 0..1)if(owns(s)&&gestures[s].active)trajectory(c,s)
        if(mode=="split"){drawControls(c,0,0f,500f);drawControls(c,1,500f,500f)}
        else drawControls(c,if(mode=="guest")1 else 0,0f,1000f)
        for(s in 0..1)if(owns(s)){inventoryPanel(c,s);val boat=state.boats[s];if(pickupPulse[s]>0f&&!gestures[s].active){val held=boat.heldKinds();val index=held.indexOf(pickupKind[s]);if(index>=0)art.itemReveal(c,pickupKind[s],s,boat.x,boat.water,pickupPulse[s],CompactDock.beltStart(mode=="split",s,held.size)+(index+.5f)*CompactDock.SLOT)};if(visualTime<rejectionUntil[s])art.label(c,rejectionText[s],250f+500f*s,420f,14f,0xffffd6a8.toInt(),true,true)}
        for(s in 0..1)if(visualTime<expiredUntil[s])art.label(c,expiredText[s],250f+500f*s,150f,13f,0xffe3f6ff.toInt(),true,true)
        when(screen()){
            "confirm"->confirmPanel(c)
            "connect"->connectionPanel(c)
            "lobby"->lobbyPanel(c)
            "pause"->pausePanel(c)
            "result"->resultPanel(c)
        }
        if(screen()=="play"&&(state.roundWinner!=-1||state.countdown>0f)){
            val pop=1f+.12f*sin((bannerAge/.28f).coerceIn(0f,1f)*PI).toFloat();c.save();c.scale(pop,pop,500f,264f)
            art.banner(c,if(state.roundWinner==2)"ROUND DRAW" else if(state.roundWinner==0)Captains.name(state.boats[0].characterId).uppercase()+" TAKES THE ROUND" else if(state.roundWinner==1)Captains.name(state.boats[1].characterId).uppercase()+" TAKES THE ROUND" else "ROUND ${state.round}",if(state.roundWinner!=-1)"${state.p1Wins}  —  ${state.p2Wins}" else if(state.countdown>.6f)ceil(state.countdown).toInt().toString() else "FIRE!");c.restore()
        }
    }
    private fun drawDiagnostics(c:Canvas){
        art.panel(c,535f,266f,445f,78f,8f);art.label(c,"GATE PHASE "+MovingGate.phase(state.time)+(if(!state.gateOpen&&MovingGate.phase(state.time)==0)" · HIGH WATER"else "")+" · "+(sound?.styleName()?:"Audio unavailable"),550f,286f,12f,Color.WHITE,false);art.label(c,sound?.gateDiagnostic?.take(74)?:"No event yet",550f,305f,11f,Color.WHITE,false);art.label(c,"Boat speed %.0f · target %.0f".format(java.util.Locale.US,abs(state.boats[0].velocityX),state.boats[0].tricks.speed()),550f,328f,12f,Color.WHITE,false);art.panel(c,535f,348f,445f,30f,6f);art.label(c,sound?.itemDiagnostic?.take(82)?:"No item cue yet",550f,367f,10f,Color.WHITE,false)
        for((i,event) in engine.fallHistory.takeLast(3).asReversed().withIndex())art.label(c,"#${event.id} ${event.cause} P${event.side+1} ${event.source}",550f,197f+i*16f,12f,Color.WHITE,false)
        engine.waterHistory.lastOrNull()?.let{event->art.label(c,"WATER ${event.cause} E${event.entityId?:event.sourceId} G${event.groupId} +${"%.1f".format(java.util.Locale.US,event.acceptedRise)}",550f,246f,12f,Color.WHITE,false)}
        val predicted=engine.lastPrediction[0];val actual=engine.lastImpact[0]
        if(predicted!=null&&actual!=null){
            val error=hypot(predicted.x-actual.x,predicted.y-actual.y)
            art.panel(c,535f,83f,445f,99f,10f)
            art.label(c,"Predicted ${predicted.kind}  (${predicted.x.toInt()}, ${predicted.y.toInt()})",550f,105f,15f,Color.WHITE,false)
            art.label(c,"Actual ${actual.kind}  (${actual.x.toInt()}, ${actual.y.toInt()})",550f,126f,15f,Color.WHITE,false)
            art.label(c,if(actual.kind==HitKind.ESCAPED)"Escape: punishment at original firing X" else if(actual.kind==HitKind.WATER)"Water: "+(if(actual.side==0)"own-side penalty (disabled in Practice)"else "rival splash only") else "Delta %.2f units".format(java.util.Locale.US,error),550f,146f,14f,0xffffdfa1.toInt(),false)
            val h=state.hazards.lastOrNull{it.shotId>0}?:state.pendingPunishments.lastOrNull()
            if(h!=null)art.label(c,"MISFIRE #${h.shotId} · P${h.side+1} · x=${h.x.toInt()} · queued ${state.pendingPunishments.size}",550f,169f,13f,0xffffdfa1.toInt(),false)
            art.target(c,predicted.x,predicted.y,0xff85eaff.toInt());art.target(c,actual.x,actual.y,0xffffc969.toInt())
        }
    }
    private fun trajectory(c:Canvas,s:Int){
        val sample=gestures[s].present()?:return
        val points=previewPoints[s];points.clear()
        val isBomb=selectedBomb[s];val isZap=selectedLightning[s];val isShotgun=selectedShotgun[s];val isDynamite=selectedDynamite[s]
        val hit=Ballistics.trace(state,s,state.boats[s].tricks.effectiveAim(sample.aim),sample.power,points=points,pointStride=2,bomb=isBomb,lightning=isZap,shotgun=isShotgun,dynamite=isDynamite)
        if((isZap||isShotgun)&&points.size>=2){val first=points.first();val end=points.last();art.line(c,first.x,first.y,end.x,end.y,0xff142333.toInt(),6f);art.line(c,first.x,first.y,end.x,end.y,if(isZap)0xffa5f2ff.toInt()else 0xffffce8c.toInt(),2.5f)}
        // Spatial spacing, rather than a fixed time stride, keeps slow shots legible too.
        var lx=Float.NaN;var ly=Float.NaN
        for(pt in points){
            if(pt.y !in 43f..468f||pt.x !in 5f..995f){lx=Float.NaN;continue}
            if(lx.isNaN()||hypot(pt.x-lx,pt.y-ly)>=13f){
                art.dot(c,pt.x,pt.y,5.6f,0xff101c2c.toInt())
                art.dot(c,pt.x,pt.y,3.8f,if(isZap)0xffa5f2ff.toInt()else if(isShotgun)0xffffce8c.toInt()else if(isBomb)0xffffbb65.toInt()else Color.WHITE)
                if(!isBomb&&!isZap&&!isShotgun)art.dot(c,pt.x,pt.y,1.9f,art.gems[state.boats[s].ammo])
                lx=pt.x;ly=pt.y
            }
        }
        if(hit.kind==HitKind.ESCAPED){val x=if(hit.x<0f)22f else 978f;val y=hit.y.coerceIn(65f,454f);art.aimImpact(c,x,y,0xffff9e83.toInt());art.label(c,if(hit.x<0f)"← OUT"else "OUT →",if(hit.x<0f)48f else 952f,y-20f,14f,Color.WHITE,true,true);art.target(c,state.boats[s].x,state.boats[s].water-12f,0xffffa66d.toInt())}
        else if(hit.kind!=HitKind.LOST){
            val color=when{isZap&&hit.kind==HitKind.CELL->0xffa5f2ff.toInt();isBomb->0xffffbb65.toInt();hit.kind==HitKind.CELL&&hit.cell?.color==state.boats[s].ammo->0xffa8ff75.toInt();hit.kind==HitKind.WATER->0xffffb4a1.toInt();else->0xffffdf7b.toInt()}
            val x=hit.x.coerceIn(18f,982f);val y=hit.y.coerceIn(58f,462f)
            art.aimImpact(c,x,y,color)
            if(isBomb&&hit.kind==HitKind.CELL)art.blastArea(c,hit.cell!!.x,hit.cell.y)
            if(isDynamite&&hit.kind==HitKind.DETONATED){art.blastArea(c,x,y,DYNAMITE_RADIUS);art.label(c,"FUSE",x,y-25f,13f,0xffffd09a.toInt(),true,true)}
            if(isZap&&hit.kind==HitKind.CELL)art.lightningPreview(c,hit.lightningPath)
            if(hit.y!=y)art.label(c,if(hit.y<58f)"↑ IMPACT"else "↓ IMPACT",x,(y-19f).coerceAtLeast(56f),12f,Color.WHITE,true,true)
        }
    }
    private val boundaries=floatArrayOf(0f,.17f,.34f,.405f,.47f,.535f,1f)
    private fun itemAt(s:Int,x:Float,y:Float):Int=CompactDock.heldItem(mode=="split",s,x,y,gestures[s].active,state.boats[s].heldKinds())
    private fun inventoryPanel(c:Canvas,s:Int){
        if(!state.boats[s].active||state.finalizing)return
        val b=state.boats[s];val held=b.heldKinds();val start=CompactDock.beltStart(mode=="split",s,held.size);val cw=CompactDock.SLOT
        // Individual translucent tokens, not a continuous opaque water-covering panel.
        for((index,k) in held.withIndex()){
            val x=start+index*cw;val armed=(k==0&&selectedBomb[s])||(k==5&&selectedLightning[s])||(k==6&&selectedShotgun[s])||(k==12&&selectedDynamite[s])
            val shield=k==4&&b.shieldTime>0f
            val enabled=(!gestures[s].active||!Item.aimed(k))&&(canUseItem(state,s,k)||armed)
            val color=when{armed->0xdd976127.toInt();shield->0xcc396e87.toInt();enabled->0xb52b5059.toInt();b.items(k)>0->0x80344554.toInt();else->0x42344554}
            art.rect(c,x+5f,439f,cw-10f,30f,0xb5282f40.toInt(),8f);art.rect(c,x+7f,441f,cw-14f,26f,color,6f)
            if(armed||shield)art.rect(c,x+9f,440f,cw-18f,2f,if(shield)0xffa5f2ff.toInt()else 0xffffd260.toInt(),1f)
            art.ability(c,x+20f,451f,k,enabled||shield,15f)
            art.label(c,"×"+b.items(k),x+cw-13f,452f,13f,if(enabled||shield)Color.WHITE else 0xffc0cdd0.toInt(),true,true)
            art.label(c,if(armed)"ARMED"else if(shield)b.shieldHits.toString()+"·"+ceil(b.shieldTime).toInt()+"s" else art.itemName(k),x+cw*.5f,467f,10f,Color.WHITE,true,true)
        }
    }
    private val deckTop=474f
    private fun drawControls(c:Canvas,s:Int,x:Float,w:Float){
        art.panel(c,x+3,deckTop,w-6,83f,12f)
        val b=state.boats[s];val i=controls[s];val g=gestures[s]
        if(b.tricks.freezeTime>0f){art.label(c,"FROZEN · "+ceil(b.tricks.freezeTime).toInt()+"s · TOUCH AGAIN AFTER THAW",x+w*.5f,523f,if(w<600f)16f else 23f,0xffd5faff.toInt(),true,true);return}
        if(!b.active||state.finalizing){art.label(c,when{b.phase==LifePhase.ELIMINATED->"ELIMINATED";b.phase!=LifePhase.ALIVE->"SINKING...";else->"ROUND ENDING"},x+w*.5f,523f,24f,0xffffe2a2.toInt(),true,true);return}
        for(k in 0..1){val bx=x+w*boundaries[k]+3;val bw=w*(boundaries[k+1]-boundaries[k])-6
            art.button(c,bx,480f,bw,67f,if((k==0)!=(b.tricks.reverseTime>0f))"◀"else "▶",0xff477d9f.toInt(),k==0&&i.move<0||k==1&&i.move>0)}
        if(!g.active){
            val bx=x+w*boundaries[2]+3f;val bw=w*(boundaries[5]-boundaries[2])-6f
            art.panel(c,bx,480f,bw,67f,9f)
            art.label(c,"SUPPLIES",bx+bw*.5f,503f,if(w<600f)12f else 17f,Color.WHITE,true,true)
            art.label(c,"${b.heldKinds().size}/5 SLOTS",bx+bw*.5f,529f,if(w<600f)15f else 21f,0xffffe8b5.toInt(),true,true)
        }
        val padX=x+w*boundaries[5]+4f;val padW=w*(1f-boundaries[5])-8f
        val ready=readyToShoot(s)
        val padColor=if(!ready)0xff465765.toInt()else if(displayedWeapon(s)!=14)0xff96683c.toInt()else 0xff315873.toInt()
        art.button(c,padX,480f,padW,67f,"",padColor,g.active)
        val cx=padX+padW*(if(w>=600f&&!g.active).73f else .50f);val cy=511f
        if(!g.active){
            art.dot(c,cx,cy,20f,0xff1a3349.toInt())
            art.line(c,cx,cy+9f,cx,cy-10f,0xffffdfa1.toInt(),3.4f)
            art.line(c,cx,cy-10f,cx-7f,cy-2f,0xffffdfa1.toInt(),3.4f)
            art.line(c,cx,cy-10f,cx+7f,cy-2f,0xffffdfa1.toInt(),3.4f)
            art.label(c,if(!ready)"RELOADING"else if(selectedLightning[s])"DRAG LASER"else if(selectedShotgun[s])"DRAG SHOTGUN"else if(selectedDynamite[s])"DRAG DYNAMITE"else if(selectedBomb[s])"DRAG TO BOMB"else "DRAG TO SHOOT",cx,542f,if(w<600f)12f else 19f,Color.WHITE,true,true)
            if(w<600f){art.ammoSwatch(c,padX+5f,485f,49f,52f,b.ammo,selectedBomb[s],ammoPulse[s]);if(selectedLightning[s]){art.panel(c,padX+5f,485f,49f,52f,7f);art.ability(c,padX+29f,505f,5,true);art.label(c,"LASER",padX+29f,532f,10f,Color.WHITE)}}
            if(w>=600f){art.loadedAmmo(c,padX+5f,485f,b.ammo,b.next,selectedBomb[s],ammoPulse[s]);if(selectedLightning[s]){art.panel(c,padX+5f,485f,112f,54f,7f);art.ability(c,padX+61f,505f,5,true);art.label(c,"LASER",padX+61f,533f,13f,Color.WHITE)}}
            if(selectedDynamite[s]){val tile=if(w<600f)49f else 112f;art.panel(c,padX+5f,485f,tile,54f,7f);art.ability(c,padX+5f+tile*.5f,505f,12,true);art.label(c,"DYNAMITE",padX+5f+tile*.5f,533f,if(w<600f)9f else 13f,Color.WHITE)}
            if(selectedShotgun[s]){val tile=if(w<600f)49f else 112f;art.panel(c,padX+5f,485f,tile,54f,7f);art.ability(c,padX+5f+tile*.5f,505f,6,true);art.label(c,"SHOTGUN",padX+5f+tile*.5f,533f,if(w<600f)9f else 13f,Color.WHITE)}
            
        }else{
            val q=g.sample
            art.label(c,if(q==null)"DRAG UP TO AIM"else "RELEASE TO SHOOT",cx,542f,if(w<600f)12f else 18f,Color.WHITE,true,true)
            // Origin and vector are secondary feedback; the actual trajectory and meter stay in the arena.
            art.dot(c,g.originX,g.originY,11f,0xff12283d.toInt())
            art.dot(c,g.originX,g.originY,8f,if(q==null)0xffffda8b.toInt()else 0xffa7d7e5.toInt())
            val barX=x+w*boundaries[2]+3f;val barW=w*(boundaries[5]-boundaries[2])-6f
            art.panel(c,barX,480f,barW,67f,9f)
            val sw=barW*.43f
            art.ammoSwatch(c,barX+4f,484f,sw-6f,58f,b.ammo,selectedBomb[s],ammoPulse[s]);if(selectedLightning[s]){art.panel(c,barX+4f,484f,sw-6f,58f,7f);art.ability(c,barX+sw*.5f,513f,5,true)};if(selectedShotgun[s]){art.panel(c,barX+4f,484f,sw-6f,58f,7f);art.ability(c,barX+sw*.5f,513f,6,true)};if(selectedDynamite[s]){art.panel(c,barX+4f,484f,sw-6f,58f,7f);art.ability(c,barX+sw*.5f,513f,12,true)}
            val mx=barX+sw+3f;val mw=barW-sw-9f
            art.label(c,"POWER",mx+mw*.5f,496f,if(w<600f)9f else 14f,0xffffdfa1.toInt(),true,true)
            art.label(c,"${((q?.power?:0f)*100).roundToInt()}%",mx+mw*.5f,520f,if(w<600f)17f else 26f,Color.WHITE,true,true)
            art.meter(c,mx,530f,mw,q?.power?:0f)
        }
    }
    private fun modal(c:Canvas,title:String,sub:String){
        art.rect(c,0f,0f,WIDTH,HEIGHT,0xbc172839.toInt())
        art.panel(c,196f,110f,608f,340f,22f)
        art.label(c,title,500f,159f,34f,0xffffe5a5.toInt(),true,true)
        art.label(c,sub.take(84),500f,188f,15f,Color.WHITE,true,true)
    }
    private fun connectionPanel(c:Canvas){
        modal(c,if(everConnected)"CONNECTION LOST" else if(mode=="host")"HOST A DUEL" else "JOIN A DUEL",if(mode=="host"&&!everConnected)"Waiting for your friend on the same Wi-Fi" else lan?.status.orEmpty())
        art.badgePortrait(c,state.boats[if(mode=="guest")1 else 0].characterId,500f,260f,48f)
        if(mode=="host"&&!everConnected)art.label(c,"IP: "+hosts.take(75),500f,328f,15f,0xffffe1a3.toInt(),true,true)
        art.button(c,365f,372f,270f,49f,"BACK TO HARBOR",0xff497a9f.toInt())
    }
    private fun lobbyPanel(c:Canvas){
        val l=lan?:return
        modal(c,"CAPTAINS READY?","Both players must be ready to start.")
        for(s in 0..1){
            val x=if(s==0)365f else 635f;val ready=if(owns(s))l.localReady else l.remoteReady
            art.badgePortrait(c,state.boats[s].characterId,x,258f,46f)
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
        art.button(c,266f,393f,224f,35f,"AUDIO SETTINGS",0xff527b97.toInt())
        art.button(c,510f,393f,224f,35f,"SOUND STUDIO",0xff527b97.toInt())
        art.button(c,710f,123f,92f,38f,"GUIDE",0xff527b97.toInt())

    }
    private fun confirmPanel(c:Canvas){
        val re=confirmAction=="restart"
        modal(c,if(re)"RESTART DUEL?"else "LEAVE DUEL?",if(re)"The current match will be lost."else "This ends your current match.")
        art.button(c,250f,318f,238f,53f,"CANCEL",0xff4a7b9b.toInt())
        art.button(c,512f,318f,238f,53f,if(re)"RESTART"else "EXIT",0xffbd5348.toInt())
    }
    private fun resultPanel(c:Canvas){
        val w=state.winner
        modal(c,if(w==2)"A DRAW!"else if(mode=="split")if(w==0)Captains.name(state.boats[0].characterId).uppercase()+" WINS!"else Captains.name(state.boats[1].characterId).uppercase()+" WINS!" else if(owns(w))"VICTORY!"else "DEFEAT",if(lan!=null)"Local duel complete"else "Best of three complete")
        if(w in 0..1)art.badgePortrait(c,state.boats[w].characterId,500f,242f,30f)
        else {art.badgePortrait(c,state.boats[0].characterId,430f,260f,40f);art.badgePortrait(c,state.boats[1].characterId,570f,260f,40f)}
        art.label(c,"${state.p1Wins}   —   ${state.p2Wins}",500f,283f,22f,0xffffe0a0.toInt(),true,true)
        for(side in 0..1){val z=state.boats[side].arcade;val x=365f+270f*side;art.label(c,Captains.name(state.boats[side].characterId)+"  ·  "+state.boats[side].pickupSerial+" crates",x,310f,17f,0xffffe0a0.toInt(),true,true);art.label(c,"Blocks "+z.destroyed+"  ·  Best streak "+z.bestCombo,x,332f,12f,Color.WHITE,true,true)}
        art.label(c,"Survival wins · Catch mystery crates",500f,353f,14f,0xffa5f2d2.toInt(),true,true)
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
                x in 710f..802f&&y in 123f..161f->showGameGuide(context)
                x in 352f..648f&&y in 210f..258f&&menuPaused->continueMatch()
                x in 352f..648f&&y in 270f..318f&&lan==null->confirmAction="restart"
                x in 352f..648f&&y in 330f..378f->askExit()
                y in 393f..428f&&x in 266f..490f->{sound?.settings(context)}
                y in 393f..428f&&x in 510f..734f->{sound?.openStudio(context)}
            }
            "result"->if(y in 372f..421f){if(lan==null&&x in 512f..750f)restart()else if(x in (if(lan==null)250f..488f else 365f..635f))exit()}
        };invalidate()
    }
    private fun owns(s:Int)=mode=="split"||mode=="guest"&&s==1||mode!="guest"&&s==0
    private fun side(x:Float)=if(mode=="guest")1 else if(mode=="split"&&x>=500)1 else 0
    private fun fraction(s:Int,x:Float)=if(mode=="split")(x-s*500f)/500f else x/1000f
    private fun commandAcknowledged(s:Int)=state.boats[s].seenFire==controls[s].fire&&state.boats[s].seenSpecial==controls[s].special
    private fun readyToShoot(s:Int)=canFire(state,s)&&state.boats[s].seenFire==controls[s].fire&&state.countdown<=0f&&state.roundWinner==-1
    private fun updatePointer(e:MotionEvent,k:Int){
        val id=e.getPointerId(k);val p=pointers.get(id)?:return
        val x=(e.getX(k)-ox)/scale;val y=(e.getY(k)-oy)/scale;val s=p.side
        if(!state.boats[s].active||state.finalizing||state.boats[s].tricks.freezeTime>0f){cancelSide(s);return}
        when(p.role){
            "move"->{val f=fraction(s,x);val dir=if(y<deckTop-30f||y>HEIGHT+20f||f<-.035f||f>boundaries[2]+.035f)0 else if(f<boundaries[1])-1 else 1
                pointers.move(id,dir);controls[s]=controls[s].copy(move=dir)}
            "shoot"->{
                val q=gestures[s].update(x,y)
                val old=controls[s]
                controls[s]=if(q!=null)old.copy(aim=q.aim,power=q.power,charging=true)else old.copy(charging=false)
            }
        }
    }
    private fun runLabDemo(kind:Int){
        clearControls();cancelSide(0)
        val ready=when(kind){
            in 0 until ITEM_TYPES->engine.equipPractice(kind)
            ITEM_TYPES->engine.startGateLab()
            ITEM_TYPES+1->engine.startReboundLab()
            ITEM_TYPES+2->engine.startCrateLab()
            ITEM_TYPES+3->engine.startGateLaunchLab()
            else->HazardKind.values().getOrNull(kind-ITEM_TYPES-4)?.let{engine.startHazardLab(it)}?:false
        }
        if(!ready)return
        activeLabDemo=kind;lastGatePhase=-1;diagnostics=false;android.util.Log.i("WriggleRuntime","drill selected=$kind x=${state.boats[0].x} cells=${state.cells.size} hazards=${state.hazards.size}")
        selectedBomb[0]=kind==0;selectedLightning[0]=kind==5;selectedShotgun[0]=kind==6;selectedDynamite[0]=kind==12
        val boat=state.boats[0]
        controls[0]=controls[0].copy(aim=boat.aim,aimEpoch=boat.tricks.aimEpoch,controlEpoch=boat.tricks.controlEpoch,armedBomb=selectedBomb[0],armedLightning=selectedLightning[0],armedShotgun=selectedShotgun[0],armedDynamite=selectedDynamite[0])
        engine.discardInputs(controls.toList());clock.reset();invalidate()
    }
    private fun openItemLab(){
        clearControls();labDialogOpen=true
        val names=Item.values().map{it.title.lowercase().replaceFirstChar{ch->ch.uppercase()}}+listOf("Gate cycle","Block rebound","Mystery crate","Gate close-up")+HazardKind.values().map{it.name.lowercase().replace('_',' ').replaceFirstChar{ch->ch.uppercase()}}
        val descriptions=Item.values().map{it.explanation}+listOf("Watch the opening and closing.","See the falling block bounce.","Catch and reveal a supply.","Fire from beside the divider.")+HazardKind.values().map{if(it.damage>0)"Dodge the falling object."else "Watch the playful fall."}
        val groups=listOf("Weapons & powers","Arena","Falling objects")
        val indices=listOf(Item.activeIds,(ITEM_TYPES..ITEM_TYPES+3).toList(),(ITEM_TYPES+4 until names.size).toList())
        val dialog=android.app.Dialog(context,android.R.style.Theme_Material_NoActionBar_Fullscreen)
        var studioOpen=false;var group=indices.indexOfFirst{labSelection in it}.coerceAtLeast(0)
        fun dp(n:Int)=(n*resources.displayMetrics.density+.5f).toInt()
        val root=LinearLayout(context).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(8),dp(16),dp(8));setBackgroundColor(0xff183646.toInt())}
        val header=LinearLayout(context).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        header.addView(TextView(context).apply{text="Practice Harbor";textSize=22f;setTextColor(0xffffd893.toInt())},LinearLayout.LayoutParams(0,-2,1f))
        val close=Button(context).apply{text="Back to arena";isAllCaps=false;setOnClickListener{dialog.dismiss()}};header.addView(close);root.addView(header)
        root.addView(TextView(context).apply{text="Choose a drill to play it. Repeat any drill from the arena.";textSize=13f;setTextColor(0xffd5e7db.toInt())})
        val tabs=LinearLayout(context).apply{orientation=LinearLayout.HORIZONTAL};root.addView(tabs)
        val list=LinearLayout(context).apply{orientation=LinearLayout.VERTICAL}
        root.addView(ScrollView(context).apply{addView(list)},LinearLayout.LayoutParams(-1,0,1f))
        fun button(label:String,action:()->Unit)=Button(context).apply{text=label;isAllCaps=false;minHeight=dp(42);setOnClickListener{action()}}
        fun drawIcon(c:Canvas,kind:Int,w:Int,h:Int){
            c.save();c.translate(w/2f,h/2f);c.scale(w/50f,h/50f)
            if(kind<ITEM_TYPES)art.ability(c,0f,0f,kind,true)
            else when(kind-ITEM_TYPES){
                0,3->{art.rect(c,-12f,-18f,24f,36f,0xffd6b77c.toInt(),3f);art.rect(c,-12f,-6f,24f,12f,0xff183646.toInt(),2f);art.line(c,-20f,0f,20f,0f,0xff9ce9d0.toInt(),3f)}
                1->art.gem(c,0f,0f,2,15f)
                2->{art.rect(c,-17f,-13f,34f,26f,0xffa66a3c.toInt(),4f);art.rect(c,-14f,-10f,28f,20f,0xffe6b86e.toInt(),3f);art.label(c,"?",0f,7f,21f,Color.WHITE,true,true)}
                else->{val hKind=HazardKind.values().getOrNull(kind-ITEM_TYPES-4);if(hKind!=null){c.scale(.65f,.65f);art.hazard(c,Hazard(0,0,hKind,0f,y=0f,warning=0f),70f,0f)}}
            };c.restore()
        }
        fun redraw(){
            list.removeAllViews()
            for(j in 0 until tabs.childCount)(tabs.getChildAt(j) as Button).alpha=if(j==group)1f else .65f
            for(chunk in indices[group].chunked(3)){
                val row=LinearLayout(context).apply{orientation=LinearLayout.HORIZONTAL}
                for(i in chunk){
                    val tile=LinearLayout(context).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(8),dp(8),dp(8),dp(8));setBackgroundColor(if(i==activeLabDemo)0xff396c70.toInt()else 0xff254b5c.toInt());isClickable=true;isFocusable=true;contentDescription=names[i]+". "+descriptions[i];setOnClickListener{labSelection=i;runLabDemo(i);dialog.dismiss()}}
                    tile.addView(object:View(context){override fun onDraw(canvas:Canvas){drawIcon(canvas,i,width,height)}},LinearLayout.LayoutParams(dp(54),dp(54)))
                    val copy=LinearLayout(context).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(6),0,0,0)}
                    copy.addView(TextView(context).apply{text=names[i];textSize=16f;setTextColor(0xffffe2a2.toInt());setTypeface(typeface,Typeface.BOLD)})
                    copy.addView(TextView(context).apply{text=descriptions[i];textSize=12f;setTextColor(Color.WHITE);maxLines=3})
                    tile.addView(copy,LinearLayout.LayoutParams(0,-2,1f))
                    row.addView(tile,LinearLayout.LayoutParams(0,dp(92),1f).apply{setMargins(dp(3),dp(3),dp(3),dp(3))})
                }
                repeat(3-chunk.size){row.addView(View(context),LinearLayout.LayoutParams(0,1,1f))};list.addView(row)
            }
        }
        for(i in groups.indices)tabs.addView(button(groups[i]){group=i;redraw()},LinearLayout.LayoutParams(0,-2,1f))
        val footer=LinearLayout(context).apply{orientation=LinearLayout.HORIZONTAL}
        footer.addView(button("Sound Studio"){val audio=sound;if(audio!=null){studioOpen=true;dialog.dismiss();audio.openStudio(context,when(group){1->"Gate";2->"Falling objects";else->"Weapons & items"}){labDialogOpen=false;clock.reset()}}},LinearLayout.LayoutParams(0,-2,1f))
        footer.addView(button("Free practice"){dialog.dismiss();restart()},LinearLayout.LayoutParams(0,-2,1f));root.addView(footer)
        dialog.setContentView(root);dialog.setOnDismissListener{if(!studioOpen){labDialogOpen=false;clock.reset()}}
        dialog.show();dialog.window?.setLayout(-1,-1);redraw()
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        val actionMasked=e.actionMasked
        if(actionMasked==MotionEvent.ACTION_CANCEL||e.pointerCount==0){
            clearControls();menuTouch="";return true
        }
        val idx=e.actionIndex;val x=(e.getX(idx)-ox)/scale;val y=(e.getY(idx)-oy)/scale;val id=e.getPointerId(idx)
        val which=screen()
        if(which!="play"){
            if(actionMasked==MotionEvent.ACTION_DOWN){clearControls();menuTouch=which}
            if(actionMasked==MotionEvent.ACTION_UP){if(menuTouch==which)handleModal(which,x,y);menuTouch="";performClick()}
            return true
        }
        if(mode=="practice"&&actionMasked==MotionEvent.ACTION_DOWN&&y in 44f..76f){if(x in 12f..124f){openItemLab();return true};if(x in 635f..731f){if(activeLabDemo>=0)runLabDemo(activeLabDemo)else restart();return true};if(x in 737f..853f){diagnostics=!diagnostics;invalidate();return true};if(x in 857f..994f){cancelSide(0);engine.previewSink(x>=923f);invalidate();return true}}
        if((actionMasked==MotionEvent.ACTION_DOWN||actionMasked==MotionEvent.ACTION_POINTER_DOWN)&&x in 548f..626f&&y in 44f..76f){menuTouch="";requestPause();return true}
        if(menuTouch.isNotEmpty()){if(actionMasked==MotionEvent.ACTION_UP)menuTouch="";return true}
        if(state.roundWinner!=-1||state.countdown>0f){clearControls();return true}
        when(actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->{
                if(actionMasked==MotionEvent.ACTION_DOWN)clearControls(keepReleased=true)
                if(x !in 0f..WIDTH||y !in 0f..HEIGHT)return true
                val s=side(x);if(!owns(s)||!canAct(state,s))return true
                val f=fraction(s,x);val picked=itemAt(s,x,y)
                val action=when{picked>=0->"item"+picked;y<deckTop->{invalidate();return true};f<boundaries[1]->"left";f<boundaries[2]->"right";f>=boundaries[5]->"shoot";else->return true}
                val role=when(action){"left","right"->"move";else->action}
                val dir=if(action=="left")-1 else if(action=="right")1 else 0
                if(role=="shoot"&&(!readyToShoot(s)||gestures[s].active))return true
                if(gestures[s].active&&role.startsWith("item")&&Item.aimed(picked))return true
                if(!pointers.claim(id,s,role,dir))return true
                controls[s]=controls[s].copy(controlEpoch=state.boats[s].tricks.controlEpoch)
                when(role){
                    "move"->{controls[s]=controls[s].copy(move=dir);Unit}
                    "shoot"->{controls[s]=controls[s].copy(aimEpoch=state.boats[s].tricks.aimEpoch);gestures[s].begin(x,y)}
                }
            }
            MotionEvent.ACTION_MOVE->for(k in 0 until e.pointerCount)updatePointer(e,k)
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->{
                val canceled=(e.flags and 0x20)!=0 // FLAG_CANCELED (API 33); zero on older versions.
                // Apply the other fingers' final coordinates before capturing shot angle.
                for(k in 0 until e.pointerCount)if(k!=idx)updatePointer(e,k)
                if(!canceled)updatePointer(e,idx)
                val p=pointers.release(id)
                if(p!=null){
                    val s=p.side;val i=controls[s]
                    when(p.role){
                        "move"->controls[s]=i.copy(move=0)
                        "shoot"->{
                            val valid=readyToShoot(s)&&gestures[s].requestRelease(x,y,canceled)
                            if(!valid)gestures[s].cancel()
                            val q=gestures[s].sample
                            controls[s]=if(valid&&q!=null)i.copy(aim=q.aim,charging=true,power=q.power)else i.copy(charging=false)
                        }
                        else->if(p.role.startsWith("item")){
                            val kind=p.role.removePrefix("item").toInt()
                            val f=fraction(s,x)
                            if(!canceled&&(!gestures[s].active||!Item.aimed(kind))&&state.boats[s].seenSpecial==controls[s].special&&itemAt(s,x,y)==kind){
                                if(Item.aimed(kind)){
                                    val wasArmed=when(kind){0->selectedBomb[s];5->selectedLightning[s];12->selectedDynamite[s];else->selectedShotgun[s]}
                                    if(wasArmed||canUseItem(state,s,kind)){selectedBomb[s]=kind==0&&!wasArmed;selectedLightning[s]=kind==5&&!wasArmed;selectedShotgun[s]=kind==6&&!wasArmed;selectedDynamite[s]=kind==12&&!wasArmed
                                        controls[s]=i.copy(armedBomb=selectedBomb[s],armedLightning=selectedLightning[s],armedShotgun=selectedShotgun[s],armedDynamite=selectedDynamite[s]);sound?.event("item_select",DuelAudio.TAP,.35f)}else rejectNotice(s,itemRejection(state,s,kind))
                                }
                                else {controls[s]=i.copy(special=i.special+1,weapon=kind)}
                                
                            }
                        }
                    }
                }
                if(actionMasked==MotionEvent.ACTION_UP){clearControls(keepReleased=true);performClick()}
            }
        }
        syncGuest();invalidate();return true
    }
    override fun performClick():Boolean{super.performClick();return true}
}

/** Paints a stock dialog in the harbour palette; its contents and buttons keep working as before. */
internal fun AlertDialog.harborLook():AlertDialog{
    val d=context.resources.displayMetrics.density
    window?.setBackgroundDrawable(android.graphics.drawable.InsetDrawable(android.graphics.drawable.GradientDrawable().apply{setColor(0xff1b3350.toInt());cornerRadius=14f*d;setStroke((2.5f*d).toInt(),0xffd9a860.toInt())},(16*d).toInt()))
    for(which in intArrayOf(AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL))getButton(which)?.setTextColor(0xffffd893.toInt())
    val title=context.resources.getIdentifier("alertTitle","id","android");if(title!=0)findViewById<TextView>(title)?.setTextColor(0xffffd893.toInt())
    return this
}
