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
            AlertDialog.Builder(this).setTitle("How to play").setMessage("Tap or drag to select a target; the cannon solves the arc for you. Hold FIRE, slide sideways to fine-tune the angle or up/down for power, and release. Power stays where you set it. You can steer and aim/fire using two thumbs. Move to catch crates. Matching colors destroy connected gems; other shots repaint them. The gate opens every five seconds. Use BOMB, TIDE or REPAIR with collected crates. Win two rounds to take the match. Each round gives you two lives. LAN: both phones must run this release on the same local Wi-Fi or hotspot. Join LAN discovers waiting hosts; manual IP also works.").setPositiveButton("Got it",null).show()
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
    @Deprecated("Deprecated in Android") override fun onBackPressed(){if(game!=null)menu()else super.onBackPressed()}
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
        art.button(c,48f,506f,178f,40f,"HOW TO PLAY",0xff347e9f.toInt());art.button(c,236f,506f,176f,40f,if(prefs.getBoolean("sound",true))"SFX ON" else "SFX OFF",0xff347e9f.toInt());art.button(c,422f,506f,180f,40f,if(prefs.getBoolean("music",true))"MUSIC ON" else "MUSIC OFF",0xff347e9f.toInt());art.label(c,"HARBOR SHOWDOWN  •  0.5",808f,532f,18f,0xffe6f5eb.toInt(),true,true)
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
    private val controls=Array(2){Input()};private val holds=FloatArray(2);private val pointers=mutableMapOf<Int,Pair<Int,String>>()
    private val art=HarborArt(context)
    private data class FireOrigin(val x:Float,val y:Float,val aim:Float,val power:Float)
    private val fireOrigins=mutableMapOf<Int,FireOrigin>()
    private val targets=arrayOfNulls<FlightPoint>(2)
    private val selectedPower=FloatArray(2){PlayerAim.DEFAULT_POWER}
    private val lastSolve=LongArray(2)
    private val lastAimX=FloatArray(2){Float.NaN}
    private val lastAimY=FloatArray(2){Float.NaN}
    private val lastAimPower=FloatArray(2){Float.NaN}
    private val fireFreeze=LongArray(2)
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
        visualDt=if(visualPrev==0L||paused)0f else ((now-visualPrev)/1e9).toFloat().coerceIn(0f,.05f)
        visualPrev=now;visualTime+=visualDt
        val iter=sparks.iterator()
        while(iter.hasNext()){val p=iter.next();p.life-=visualDt;if(p.life<=0f){iter.remove();continue};p.vy+=visualDt*if(p.water)180f else 105f;p.x+=p.vx*visualDt;p.y+=p.vy*visualDt;p.vx*=exp(-visualDt*.8f)}
        val current=mutableSetOf<String>()
        for(b in state.bursts.take(75)){
            val key="${b.x.toInt()}:${b.y.toInt()}:${b.color}";current.add(key)
            val previous=seenBursts[key]
            if(previous==null||b.ttl>previous+.07f){
                val water=abs(b.y-state.boats[if(b.x<500f)0 else 1].water)<11f
                for(i in 0..7){if(sparks.size>=240)break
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
    private fun refreshAim(s:Int,force:Boolean=false){
        val t=targets[s]?:return
        val now=System.nanoTime()
        if(!force&&now<fireFreeze[s])return
        val b=state.boats[s]
        if(!force&&(now-lastSolve[s]<95_000_000L||now-lastSolve[s]<450_000_000L&&abs(b.x-lastAimX[s])<3f&&abs(b.water-lastAimY[s])<3f&&abs(selectedPower[s]-lastAimPower[s])<.015f))return
        val solved=PlayerAim.solve(state,s,t.x,t.y,selectedPower[s],controls[s].aim)
        controls[s]=controls[s].copy(aim=solved.angle)
        lastSolve[s]=now;lastAimX[s]=b.x;lastAimY[s]=b.water;lastAimPower[s]=selectedPower[s]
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
    private fun impactSound(){
        if(paused||(lan!=null&&!lan.connected))return
        val now=System.nanoTime()
        if(lastRound!=state.round){
            lastRound=state.round;lastCount=-1;lastHealth=intArrayOf(100,100);lastLives=intArrayOf(2,2)
            lastCharges=IntArray(2);lastCellCount=0;lastShots=0;lastBursts=0;lastGate=false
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
            if(b.charges>lastCharges[s])sound?.play(DuelAudio.PICKUP,.7f,pan=pan)
            if(b.charges<lastCharges[s]&&state.roundWinner==-1)sound?.play(DuelAudio.POWER,.48f,pan=pan)
            if(b.hp<lastHealth[s]||b.lives<lastLives[s]){sound?.play(DuelAudio.HURT,.68f,pan=pan);shake=max(shake,2.4f)}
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
    fun pause(){paused=true;pointers.clear();fireOrigins.clear();for(i in 0..1){controls[i]=controls[i].copy(move=0,charging=false);holds[i]=0f};if(mode=="guest")lan?.local=controls[1]}
    fun resume(){paused=false;prev=0;visualPrev=0;invalidate()}
    private fun tick(){
        val now=System.nanoTime();val dt=if(prev==0L)0f else ((now-prev)/1e9).toFloat().coerceIn(0f,.08f);prev=now
        if(paused)return
        for(s in 0..1)if(owns(s)){if(state.countdown==0f&&state.roundWinner==-1&&state.winner==-1)refreshAim(s);if(controls[s].charging)holds[s]=selectedPower[s]}
        if(lan?.connected==true)everConnected=true
        if(mode=="guest"){lan?.local=controls[1];lan?.latest?.let{state=it};return}
        if(mode=="host"&&lan?.connected!=true)return
        accumulator+=dt
        while(accumulator>=1f/60){val second=when(mode){"cpu"->engine.cpu(1f/60,difficulty);"host"->lan!!.remote;else->controls[1]};engine.step(1f/60,listOf(controls[0],second));accumulator-=1f/60}
        sendClock+=dt;if(sendClock>=.04f){lan?.publish(state);sendClock=0f}
    }
    override fun onDraw(canvas:Canvas){super.onDraw(canvas);if(!active)return;tick();impactSound();updateVisuals();scale=min(width/WIDTH,height/HEIGHT);ox=(width-WIDTH*scale)/2;oy=(height-HEIGHT*scale)/2;canvas.drawColor(0xFF142A36.toInt());canvas.save();canvas.translate(ox,oy);canvas.scale(scale,scale);drawArena(canvas);canvas.restore();if(!paused)postInvalidateOnAnimation()}
    private fun drawArena(c:Canvas){
        art.background(c)
        art.arenaAtmosphere(c,visualTime)
        if(visualRound!=state.round){visualRound=state.round;sparks.clear();seenBursts.clear();for(s in 0..1){lastBoatX[s]=state.boats[s].x;visualVelocity[s]=0f;visualRecoil[s]=0f;targets[s]=null}}
        for(s in 0..1)art.water(c,s*500f,500f,state.boats[s].water,visualTime)
        for(s in 0..1)art.wood(c,s*500f+5,43f,480f,7f)
        c.save();if(shake>.1f)c.translate(sin(visualTime*91f)*shake,cos(visualTime*79f)*shake*.55f)
        state.cells.forEach{art.liveGem(c,it,visualTime,state.boats[it.side].ammo)}
        art.barrier(c,state.gateOpen,state.time)
        for(s in 0..1){
            val b=state.boats[s];val a=if(owns(s))controls[s].aim else b.aim
            if(b.lives>0){
                if(owns(s))trajectory(c,s,a)
                val v=((b.x-lastBoatX[s])/4f).coerceIn(-1f,1f)
                visualVelocity[s]=visualVelocity[s]*.76f+v*.24f;lastBoatX[s]=b.x
                val recent=state.shots.filter{it.owner==s&&it.age<.10f}.minByOrNull{it.age};if(recent!=null)visualRecoil[s]=max(visualRecoil[s],1f-recent.age*5f) else visualRecoil[s]*=exp(-visualDt*8.5f)
                art.wake(c,b.x,b.water,visualTime,visualVelocity[s])
                art.character(c,s,b.x,b.water,a,b.ammo,visualTime,hit=b.invuln>0,charge=if(owns(s))holds[s] else b.charge,recoil=visualRecoil[s])
            }
        }
        state.shots.forEach{art.projectile(c,it)}
        state.debris.forEach{c.save();c.rotate(sin(visualTime*5f+it.x*.04f)*(if(it.crate)13f else 32f),it.x,it.y);if(it.crate)art.crate(c,it.x,it.y)else art.gem(c,it.x,it.y,it.color,13f);c.restore()}
        state.bursts.forEach{b->val side=if(b.x<500f)0 else 1;val water=state.boats[side].water;if(abs(b.y-water)<9f)art.waterImpact(c,b.x,water,(1f-b.ttl/.38f).coerceIn(0f,1f))else art.explosion(c,b)}
        for(p in sparks)art.spark(c,p.x,p.y,p.vx,p.vy,p.life/p.total,p.color,p.size,p.water)
        c.restore()
        for(s in 0..1)art.hud(c,s,state.boats[s],s==1&&mode=="cpu")
        art.panel(c,400f,45f,200f,25f,8f)
        art.label(c,"${state.p1Wins}   ROUND ${state.round}   ${state.p2Wins}",500f,63f,15f,0xffffe2a2.toInt(),true,true)
        if(mode=="cpu")art.label(c,difficulty.name,750f,59f,12f,0xffe6f5eb.toInt(),true,true)
        if(mode=="split"){drawControls(c,0,0f,500f);drawControls(c,1,500f,500f)}
        else drawControls(c,if(mode=="guest")1 else 0,0f,1000f)
        if(lan!=null&&!lan.connected){overlay(c,if(everConnected)"CONNECTION LOST" else if(mode=="host")"HOST GAME" else "JOINING GAME",if(mode=="host"&&!everConnected)"IP: $hosts  •  ${lan.status}" else lan.status,false)}
        else if(state.winner!=-1)overlay(c,if(state.winner==2)"DRAW" else if(state.winner==0)"COCO WINS!" else "FINLEY WINS!",if(lan!=null)"Return to menu to start another LAN match"else "Play another match?",lan==null)
        else if(state.roundWinner!=-1||state.countdown>0f){
            val pop=1f+.12f*sin((bannerAge/.28f).coerceIn(0f,1f)*PI).toFloat();c.save();c.scale(pop,pop,500f,264f)
            art.banner(c,if(state.roundWinner==2)"ROUND DRAW" else if(state.roundWinner==0)"COCO TAKES THE ROUND" else if(state.roundWinner==1)"FINLEY TAKES THE ROUND" else "ROUND ${state.round}",if(state.roundWinner!=-1)"${state.p1Wins}  —  ${state.p2Wins}" else if(state.countdown>.6f)ceil(state.countdown).toInt().toString() else "FIRE!");c.restore()
        }
    }
    private fun trajectory(c:Canvas,s:Int,aim:Float){
        val points=mutableListOf<FlightPoint>()
        val b=state.boats[s]
        val forecast=Ballistics.trace(state,s,aim,selectedPower[s],points=points)
        val match=forecast.kind==HitKind.CELL&&forecast.side==s&&forecast.cell?.color==b.ammo
        val color=when{match->0xffb5ff92.toInt();forecast.kind==HitKind.BOAT&&forecast.side!=s->0xffffcc83.toInt();forecast.kind==HitKind.WATER&&forecast.side==s->0xffffa19b.toInt();else->0xffe6f4ff.toInt()}
        art.aimGuide(c,b,aim,points,forecast,color,visualTime,controls[s].charging)
    }
    private val boundaries=floatArrayOf(0f,.15f,.30f,.43f,.56f,.69f,1f)
    private val actions=arrayOf("left","right","bomb","tide","repair","fire")
    private fun drawControls(c:Canvas,s:Int,x:Float,w:Float){
        art.controlDeck(c,x,w)
        val b=state.boats[s];val i=controls[s]
        val titles=arrayOf("◀","▶","BOMB","TIDE","REPAIR","FIRE!")
        val cols=intArrayOf(0xff477d9f.toInt(),0xff477d9f.toInt(),0xffd68c42.toInt(),0xff239ec4.toInt(),0xff529e66.toInt(),0xffe54d39.toInt())
        for(k in actions.indices){
            val bx=x+w*boundaries[k]+5;val bw=w*(boundaries[k+1]-boundaries[k])-10
            val down=k==0&&i.move<0||k==1&&i.move>0||k==5&&i.charging
            val label=if(k in 2..4&&b.charges==0)titles[k]+" ·" else titles[k]
            art.button(c,bx,497f,bw,43f,if(k in 2..4&&w>=900f)"" else label,if(k in 2..4&&b.charges==0)0xff64747c.toInt()else cols[k],down)
            if(k in 2..4&&w>=900f){art.ability(c,bx+19,518f,k-2,b.charges>0);art.label(c,label,bx+bw*.63f,525f,16f,Color.WHITE,true,true)}
        }
        art.meter(c,x+w*.69f+10,546f,w*.31f-20,selectedPower[s]);art.label(c,"POWER ${(selectedPower[s]*100).toInt()}%",x+w*.845f,545f,9f,0xffe8f4ef.toInt(),true,true)
    }
    private fun overlay(c:Canvas,title:String,sub:String,again:Boolean){
        art.rect(c,0f,0f,WIDTH,HEIGHT,0xb5223441.toInt())
        art.panel(c,170f,170f,660f,220f,20f);art.label(c,title,500f,224f,35f,0xffffe6a3.toInt(),true,true);art.label(c,sub.take(85),500f,267f,17f,Color.WHITE,true,true)
        art.button(c,if(again)300f else 400f,310f,190f,44f,"MENU",0xff357b9c.toInt())
        if(again)art.button(c,510f,310f,190f,44f,"REMATCH",0xff55a64c.toInt())
    }
    private fun owns(s:Int)=mode=="split"||mode=="guest"&&s==1||mode!="guest"&&s==0
    private fun side(x:Float)=if(mode=="guest")1 else if(mode=="split"&&x>=500)1 else 0
    private fun aim(s:Int,x:Float,y:Float){
        val old=targets[s];targets[s]=FlightPoint(x.coerceIn(5f,995f),y.coerceIn(44f,490f))
        if(old==null||hypot(old.x-x,old.y-y)>5f&&System.nanoTime()-lastSolve[s]>40_000_000L)refreshAim(s,true)
    }
    private fun dragFire(s:Int,origin:FireOrigin,x:Float,y:Float){
        val dx=x-origin.x;val dy=y-origin.y
        if(abs(dx)>8f){targets[s]=null;controls[s]=controls[s].copy(aim=PlayerAim.angle(origin.aim,dx))}
        if(abs(dy)>7f){selectedPower[s]=PlayerAim.power(origin.power,dy);holds[s]=selectedPower[s];refreshAim(s)}
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        val idx=e.actionIndex;val x=(e.getX(idx)-ox)/scale;val y=(e.getY(idx)-oy)/scale;val id=e.getPointerId(idx)
        val blocked=lan!=null&&!lan.connected||state.winner!=-1
        if(blocked){if(e.actionMasked==MotionEvent.ACTION_UP&&y in 305f..365f){sound?.play(DuelAudio.TAP);if(lan==null&&state.winner!=-1&&x in 510f..700f)restart()else if(x in 295f..595f)exit()};return true}
        if((state.roundWinner!=-1||state.countdown>0f)&&(e.actionMasked==MotionEvent.ACTION_DOWN||e.actionMasked==MotionEvent.ACTION_POINTER_DOWN))return true
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->{
                if(x !in 0f..WIDTH||y !in 0f..HEIGHT)return true
                val s=side(x);if(!owns(s))return true
                val fraction=if(mode=="split")(x-s*500f)/500f else x/1000f
                val zone=actions.indices.firstOrNull{fraction>=boundaries[it]&&fraction<boundaries[it+1]}?:5
                val action=if(y>=492f)actions[zone]else "aim"
                if(action=="fire"&&pointers.values.any{it.first==s&&it.second=="fire"})return true
                pointers[id]=s to action;val i=controls[s]
                when(action){
                    "left"->{controls[s]=i.copy(move=-1);sound?.play(DuelAudio.TAP,.24f)}
                    "right"->{controls[s]=i.copy(move=1);sound?.play(DuelAudio.TAP,.24f)}
                    "bomb","tide","repair"->{if(state.boats[s].charges>0){controls[s]=i.copy(special=i.special+1,weapon=when(action){"tide"->1;"repair"->2;else->0})}}
                    "fire"->{sound?.play(DuelAudio.CHARGE,.37f);holds[s]=selectedPower[s];fireOrigins[id]=FireOrigin(x,y,i.aim,selectedPower[s]);controls[s]=i.copy(charging=true)}
                    else->aim(s,x,y)
                }
            }
            MotionEvent.ACTION_MOVE->{for(k in 0 until e.pointerCount){val p=pointers[e.getPointerId(k)]?:continue;if(p.second=="aim")aim(p.first,(e.getX(k)-ox)/scale,(e.getY(k)-oy)/scale)else if(p.second=="fire"){val origin=fireOrigins[e.getPointerId(k)];if(origin!=null){dragFire(p.first,origin,(e.getX(k)-ox)/scale,(e.getY(k)-oy)/scale)}}}}
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->{fireOrigins.remove(id);val p=pointers.remove(id);if(p!=null){val(s,a)=p;val i=controls[s];when(a){"left","right"->{val other=pointers.values.lastOrNull{it.first==s&&(it.second=="left"||it.second=="right")};controls[s]=i.copy(move=if(other==null)0 else if(other.second=="left")-1 else 1)};"fire"->{if(i.charging){refreshAim(s,true);fireFreeze[s]=System.nanoTime()+180_000_000L;controls[s]=controls[s].copy(charging=false,fire=i.fire+1,power=selectedPower[s]);holds[s]=0f}}}};performClick()}
            MotionEvent.ACTION_CANCEL->{pointers.clear();fireOrigins.clear();for(s in 0..1){controls[s]=controls[s].copy(move=0,charging=false);holds[s]=0f}}
        };return true
    }
    override fun performClick():Boolean{super.performClick();return true}
}
