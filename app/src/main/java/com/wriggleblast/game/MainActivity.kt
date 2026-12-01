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
    override fun onCreate(savedInstanceState:Bundle?) {super.onCreate(savedInstanceState);immersive();menu()}
    @Suppress("DEPRECATION") private fun immersive(){window.decorView.systemUiVisibility=5894 or 1024 or 512}
    private fun menu(){
        game?.shutdown();game=null
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setBackgroundColor(Color.rgb(17,42,56));setPadding(24,12,24,12)}
        root.addView(TextView(this).apply{text="WRIGGLE BLAST";textSize=32f;setTextColor(0xFFFFD477.toInt());gravity=Gravity.CENTER;typeface=Typeface.DEFAULT_BOLD})
        root.addView(TextView(this).apply{text="A duel on the rising tide";textSize=14f;setTextColor(Color.WHITE);gravity=Gravity.CENTER})
        val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER}
        fun button(label:String, action:()->Unit){row.addView(Button(this).apply{text=label;setOnClickListener{action()}},LinearLayout.LayoutParams(0,-2,1f))}
        button("VS CPU"){start("cpu")};button("Same device"){start("split")};button("Host LAN"){start("host")};button("Join LAN"){join()};root.addView(row,LinearLayout.LayoutParams(-1,-2))
        root.addView(TextView(this).apply{text="Drag in the arena to aim • ◀ ▶ move • Hold FIRE to charge • Release to shoot\nMatch a color to destroy blocks. Wrong color repaints them. Catch crates for bombs.\nLAN: connect to the same Wi-Fi or hotspot, then enter the host's IP.";setTextColor(0xFFC5E2E9.toInt());gravity=Gravity.CENTER;textSize=14f;setPadding(10,12,10,0)})
        setContentView(root);immersive()
    }
    private fun join(){val ip=EditText(this).apply{hint="192.168.1.10";setSingleLine(true);inputType=1};AlertDialog.Builder(this).setTitle("Host IP address").setView(ip).setNegativeButton("Cancel",null).setPositiveButton("Join"){_,_->val a=ip.text.toString().trim();if(a.isNotEmpty())start("guest",a)}.show()}
    private fun start(mode:String,address:String=""){game?.shutdown();game=GameView(this,mode,address,{menu()},{start(mode,address)});setContentView(game);immersive()}
    override fun onPause(){super.onPause();game?.pause()}
    override fun onResume(){super.onResume();game?.resume();immersive()}
    override fun onDestroy(){game?.shutdown();super.onDestroy()}
    @Deprecated("Deprecated in Android") override fun onBackPressed(){if(game!=null)menu()else super.onBackPressed()}
}

class GameView(context:Context,private val mode:String,address:String,private val exit:()->Unit,private val restart:()->Unit):View(context) {
    private val engine=Engine(); private val lan=if(mode=="host"||mode=="guest")Lan(mode=="host",address) else null
    private var state=engine.state; private var active=true;private var paused=false;private var prev=0L;private var accumulator=0f;private var sendClock=0f
    private val controls=Array(2){Input()};private val holds=FloatArray(2);private val pointers=mutableMapOf<Int,Pair<Int,String>>()
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG);private val colors=intArrayOf(0xFFE56B65.toInt(),0xFF72C68B.toInt(),0xFFFFD05B.toInt(),0xFF629FE7.toInt(),0xFFB88ADB.toInt(),0xFF8A939E.toInt())
    private var scale=1f;private var ox=0f;private var oy=0f;private val hosts=if(mode=="host")Lan.addresses().joinToString(" / ")else "";private var everConnected=false
    init{isFocusable=true;isFocusableInTouchMode=true;lan?.publish(state);lan?.start()}
    fun shutdown(){active=false;lan?.close()}
    fun pause(){paused=true;pointers.clear();for(i in 0..1){controls[i]=controls[i].copy(move=0,charging=false);holds[i]=0f};if(mode=="guest")lan?.local=controls[1]}
    fun resume(){paused=false;prev=0;invalidate()}
    private fun tick(){
        val now=System.nanoTime();val dt=if(prev==0L)0f else ((now-prev)/1e9).toFloat().coerceIn(0f,.08f);prev=now
        if(paused)return
        for(s in 0..1)if(controls[s].charging)holds[s]=(holds[s]+dt*.9f).coerceAtMost(1f)
        if(lan?.connected==true)everConnected=true
        if(mode=="guest"){lan?.local=controls[1];lan?.latest?.let{state=it};return}
        if(mode=="host"&&lan?.connected!=true)return
        accumulator+=dt
        while(accumulator>=1f/60){val second=when(mode){"cpu"->engine.cpu(1f/60);"host"->lan!!.remote;else->controls[1]};engine.step(1f/60,listOf(controls[0],second));accumulator-=1f/60}
        sendClock+=dt;if(sendClock>=.04f){lan?.publish(state);sendClock=0f}
    }
    override fun onDraw(canvas:Canvas){super.onDraw(canvas);if(!active)return;tick();scale=min(width/WIDTH,height/HEIGHT);ox=(width-WIDTH*scale)/2;oy=(height-HEIGHT*scale)/2;canvas.drawColor(0xFF142A36.toInt());canvas.save();canvas.translate(ox,oy);canvas.scale(scale,scale);drawArena(canvas);canvas.restore();if(!paused)postInvalidateOnAnimation()}
    private fun fill(c:Canvas,x:Float,y:Float,w:Float,h:Float,color:Int,r:Float=0f){paint.shader=null;paint.style=Paint.Style.FILL;paint.color=color;c.drawRoundRect(x,y,x+w,y+h,r,r,paint)}
    private fun text(c:Canvas,s:String,x:Float,y:Float,size:Float=16f,color:Int=Color.WHITE,center:Boolean=false){paint.shader=null;paint.style=Paint.Style.FILL;paint.color=color;paint.typeface=Typeface.create("sans-serif-condensed",Typeface.BOLD);paint.textSize=size;paint.textAlign=if(center)Paint.Align.CENTER else Paint.Align.LEFT;c.drawText(s,x,y,paint)}
    private fun circle(c:Canvas,x:Float,y:Float,r:Float,col:Int){paint.shader=null;paint.style=Paint.Style.FILL;paint.color=col;c.drawCircle(x,y,r,paint)}
    private fun line(c:Canvas,x:Float,y:Float,x2:Float,y2:Float,color:Int,w:Float){paint.shader=null;paint.color=color;paint.style=Paint.Style.STROKE;paint.strokeWidth=w;paint.strokeCap=Paint.Cap.ROUND;c.drawLine(x,y,x2,y2,paint);paint.style=Paint.Style.FILL}
    private fun shape(c:Canvas,path:Path,col:Int,stroke:Int=0){paint.shader=null;paint.style=Paint.Style.FILL;paint.color=col;c.drawPath(path,paint);if(stroke!=0){paint.style=Paint.Style.STROKE;paint.strokeWidth=2.5f;paint.color=stroke;c.drawPath(path,paint);paint.style=Paint.Style.FILL}}
    private fun hex(c:Canvas,x:Float,y:Float,col:Int,r:Float=R){val p=Path();for(i in 0..5){val a=(i*60+30)*PI/180;val xx=x+cos(a).toFloat()*r;val yy=y+sin(a).toFloat()*r;if(i==0)p.moveTo(xx,yy)else p.lineTo(xx,yy)};p.close();shape(c,p,colors[col.coerceIn(0,5)],0xFF304652.toInt());line(c,x-r*.53f,y-3,x,y-r*.64f,0x88FFFFFF.toInt(),2f)}
    private fun drawArena(c:Canvas){
        paint.style=Paint.Style.FILL;paint.shader=LinearGradient(0f,0f,0f,HEIGHT,intArrayOf(0xFF99D3DB.toInt(),0xFFF9E3AF.toInt()),null,Shader.TileMode.CLAMP);c.drawRect(0f,0f,WIDTH,HEIGHT,paint);paint.shader=null
        circle(c,810f,245f,63f,0xFFFFE6A6.toInt())
        for(i in 0..4){val x=i*260f-90;val p=Path().apply{moveTo(x,390f);quadTo(x+95,225f,x+155,325f);quadTo(x+200,295f,x+290,390f);close()};shape(c,p,0xFF91BBA6.toInt())}
        for(s in 0..1){val b=state.boats[s];val x=s*500f;val p=Path().apply{moveTo(x,b.water);for(k in 0..100){val xx=x+k*5;lineTo(xx,b.water+sin(k*.35f+state.time*3)*3.3f)};lineTo(x+500,HEIGHT);lineTo(x,HEIGHT);close()};shape(c,p,0xFF277E9C.toInt());for(k in 0..7){val xx=x+18+k*65;line(c,xx,b.water+18+(k%2)*13,xx+31,b.water+18+(k%2)*13,0x5589E0E7,2f)}}
        state.cells.forEach{hex(c,it.x,it.y,it.color)}
        fill(c,492f,40f,16f,150f,0xFF835D43.toInt(),4f);fill(c,492f,365f,16f,195f,0xFF835D43.toInt(),4f)
        if(!state.gateOpen)fill(c,492f,190f,16f,175f,0xFFBD8B58.toInt(),3f)else{line(c,500f,195f,500f,360f,0x6698F9AB,2f);text(c,"OPEN",500f,184f,12f,0xFF254D46.toInt(),true)}
        for(s in 0..1){val b=state.boats[s];val x=b.x;val y=b.water-9;val boat=Path().apply{moveTo(x-29,y-4);lineTo(x+29,y-4);lineTo(x+19,y+9);lineTo(x-19,y+9);close()};
            if(b.invuln<=0||((state.time*10).toInt()%2==0)){circle(c,x,y-25,17f,if(s==0)0xFFF6AA73.toInt()else 0xFFC6A7E7.toInt());circle(c,x-5,y-29,2.4f,0xFF263B49.toInt());circle(c,x+6,y-29,2.4f,0xFF263B49.toInt());shape(c,boat,0xFFA26D46.toInt(),0xFF573F34.toInt());val a=b.aim*PI.toFloat()/180;val x2=x+cos(a)*32;val y2=y-15-sin(a)*32;line(c,x,y-15,x2,y2,0xFF293C46.toInt(),10f);circle(c,x2,y2,5f,colors[b.ammo]);if(owns(s)){val v=190+430*(if(controls[s].charging)holds[s] else .55f);for(k in 1..13){val t=k*.04f;val xx=x2+cos(a)*v*t;val yy=y2-sin(a)*v*t+.5f*G*t*t;circle(c,xx,yy,2f,0xAFFFFFFF.toInt())}}}
            fill(c,s*500+8f,7f,484f,35f,0xE6274655.toInt(),7f);text(c,if(s==1&&mode=="cpu")"CPU" else "P${s+1}",s*500+20f,30f,18f);fill(c,s*500+68f,17f,150f,13f,0xFF142F3D.toInt(),5f);fill(c,s*500+68f,17f,150f*b.hp/100f,13f,0xFF88D798.toInt(),5f);text(c,"LIVES ${b.lives}",s*500+230f,29f,14f);circle(c,s*500+337f,24f,10f,colors[b.ammo]);circle(c,s*500+365f,24f,7f,colors[b.next]);text(c,"BOMB ${b.charges}",s*500+389f,29f,14f)
        }
        state.shots.forEach{circle(c,it.x,it.y,if(it.bomb)9f else 6f,if(it.bomb)0xFF38434B.toInt()else colors[it.color]);circle(c,it.x-2,it.y-2,2f,Color.WHITE)}
        state.debris.forEach{if(it.crate){fill(c,it.x-10,it.y-10,20f,20f,0xFFE5AB54.toInt(),3f);text(c,"!",it.x,it.y+6,16f,0xFF523E30.toInt(),true)}else hex(c,it.x,it.y,it.color,13f)}
        state.bursts.forEach{val a=(it.ttl/.38f).coerceIn(0f,1f);for(k in 0..7){val ang=k*PI/4;val d=8+(1-a)*36;circle(c,it.x+cos(ang).toFloat()*d,it.y+sin(ang).toFloat()*d,2+a*3,(colors[it.color.coerceIn(0,5)] and 0xffffff) or ((a*255).toInt() shl 24))}}
        for(s in 0..1)if(owns(s)){val x=s*500f;fill(c,x+9,492f,482f,60f,0xC9143545.toInt(),12f);control(c,x+17,500f,70f,"◀",controls[s].move<0);control(c,x+96,500f,70f,"▶",controls[s].move>0);control(c,x+174,500f,104f,"BOMB",false);control(c,x+286,500f,196f,"FIRE",controls[s].charging);if(holds[s]>0)fill(c,x+290,538f,188*holds[s],5f,0xFFFFD477.toInt(),2f)}
        if(lan!=null&&!lan.connected){overlay(c,if(everConnected)"Connection lost" else if(mode=="host")"Host game" else "Joining game",if(mode=="host"&&!everConnected)"IP: $hosts  •  ${lan.status}" else lan.status,false)}
        else if(state.winner!=-1)overlay(c,if(state.winner==2)"DRAW" else "PLAYER ${state.winner+1} WINS!",if(lan!=null)"Return to menu to start another LAN game"else "Play another round?",lan==null)
    }
    private fun control(c:Canvas,x:Float,y:Float,w:Float,label:String,pressed:Boolean){fill(c,x,y,w,44f,if(pressed)0xFFB57E47.toInt()else 0xFF365C6B.toInt(),9f);text(c,label,x+w/2,y+28,17f,Color.WHITE,true)}
    private fun overlay(c:Canvas,title:String,sub:String,again:Boolean){fill(c,0f,0f,WIDTH,HEIGHT,0xAA142B38.toInt());fill(c,170f,170f,660f,220f,0xFF203F4E.toInt(),18f);text(c,title,500f,224f,35f,0xFFFFD477.toInt(),true);text(c,sub.take(85),500f,267f,17f,Color.WHITE,true);control(c,again.let{if(it)300f else 400f},310f,190f,"MENU",false);if(again)control(c,510f,310f,190f,"REMATCH",false)}
    private fun owns(s:Int)=mode=="split"||mode=="guest"&&s==1||mode!="guest"&&s==0
    private fun side(x:Float)=if(mode=="guest")1 else if(mode=="split"&&x>=500)1 else 0
    private fun aim(s:Int,x:Float,y:Float){val b=state.boats[s];val a=atan2((b.water-24)-y,x-b.x)*180/PI;controls[s]=controls[s].copy(aim=a.toFloat().coerceIn(12f,168f))}
    override fun onTouchEvent(e:MotionEvent):Boolean{
        val idx=e.actionIndex;val x=(e.getX(idx)-ox)/scale;val y=(e.getY(idx)-oy)/scale;val id=e.getPointerId(idx)
        val blocked=lan!=null&&!lan.connected||state.winner!=-1
        if(blocked){if(e.actionMasked==MotionEvent.ACTION_UP&&y in 305f..365f){if(lan==null&&state.winner!=-1&&x in 510f..700f)restart()else if(x in 295f..595f)exit()};return true}
        when(e.actionMasked){MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->{val s=side(x);if(!owns(s))return true;val lx=x-s*500;val action=if(y>=492&&lx in 0f..500f)when{lx<91->"left";lx<170->"right";lx<282->"bomb";else->"fire"}else "aim";pointers[id]=s to action;val i=controls[s];when(action){"left"->controls[s]=i.copy(move=-1);"right"->controls[s]=i.copy(move=1);"bomb"->controls[s]=i.copy(special=i.special+1);"fire"->{if(!i.charging){holds[s]=.08f;controls[s]=i.copy(charging=true)}};else->aim(s,x,y)}}
            MotionEvent.ACTION_MOVE->{for(k in 0 until e.pointerCount){val p=pointers[e.getPointerId(k)]?:continue;if(p.second=="aim")aim(p.first,(e.getX(k)-ox)/scale,(e.getY(k)-oy)/scale)}}
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->{val p=pointers.remove(id);if(p!=null){val(s,a)=p;val i=controls[s];when(a){"left","right"->{val other=pointers.values.lastOrNull{it.first==s&&(it.second=="left"||it.second=="right")};controls[s]=i.copy(move=if(other==null)0 else if(other.second=="left")-1 else 1)};"fire"->{if(i.charging){controls[s]=i.copy(charging=false,fire=i.fire+1,power=holds[s]);holds[s]=0f}}}};performClick()}
            MotionEvent.ACTION_CANCEL->{pointers.clear();for(s in 0..1){controls[s]=controls[s].copy(move=0,charging=false);holds[s]=0f}}
        };return true
    }
    override fun performClick():Boolean{super.performClick();return true}
}
