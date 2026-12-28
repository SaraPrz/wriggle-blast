package com.wriggleblast.game

import android.graphics.*
import kotlin.math.*
import kotlin.random.Random

/** Original, reusable vector art. Only scenery and gem sprites are cached; gameplay is live. */
internal class HarborArt(private val context:android.content.Context) {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val labelTypeface=Typeface.create("sans-serif-condensed",Typeface.BOLD)
    private val bitmapRect=RectF()
    private data class UiKey(val w:Float,val h:Float,val detail:Float,val color:Int,val type:Int)
    private val uiCache=object:android.util.LruCache<UiKey,Bitmap>(4*1024*1024){override fun sizeOf(key:UiKey,value:Bitmap)=value.byteCount}
    companion object {
        private val spriteCache=object:android.util.LruCache<Int,Bitmap>(12*1024*1024){override fun sizeOf(key:Int,value:Bitmap)=value.byteCount}
        @Volatile private var sharedShards:Array<Array<Bitmap>>?=null
    }
    // Optional painted art pack. Every reader keeps its original fallback path below.
    private val assets=HarborAssets(context)
    private val blockKeys=arrayOf("red","green","gold","blue","violet","gray")
    private val insetPanel=intArrayOf(20,20,20,20)
    private val insetButton=intArrayOf(24,18,24,18)
    private val insetWell=intArrayOf(14,14,14,14)
    private val insetHealth=intArrayOf(20,14,20,14)
    private val hasArenaBg by lazy{assets.hasSized("arena/arena_background.png",2000,1120)}
    private val hasWaterPack by lazy{assets.hasSized("water/water_body_tile.png",512,512)&&assets.hasSized("water/water_crest_strip.png",1024,64)&&assets.hasSized("water/water_glitter_strip.png",1024,64)}
    private val hasGatePack by lazy{assets.hasSized("gate/gate_pillar_tile.png",32,96)&&assets.hasSized("gate/gate_cap_top.png",64,48)&&assets.hasSized("gate/gate_cap_bottom.png",64,48)&&assets.hasSized("gate/gate_collar_open.png",64,32)&&assets.hasSized("gate/gate_collar_closed.png",64,32)&&assets.hasSized("gate/gate_shutter.png",32,64)&&assets.hasSized("gate/gate_seal_closed.png",96,96)}
    private val hasButtonPack by lazy{assets.hasSized("ui/button_blue_9slice.png",96,72)&&assets.hasSized("ui/button_gold_9slice.png",96,72)&&assets.hasSized("ui/button_red_9slice.png",96,72)&&assets.hasSized("ui/button_green_9slice.png",96,72)}
    private val hasHealthPack by lazy{assets.hasSized("ui/health_track_9slice.png",80,48)&&assets.hasSized("ui/health_fill_green_9slice.png",80,48)&&assets.hasSized("ui/health_fill_amber_9slice.png",80,48)&&assets.hasSized("ui/health_fill_red_9slice.png",80,48)}
    // Asset paths are resolved many times per frame, so they are built once.
    private val sheetPaths=Array(10){"characters/captain_0${it}_sheet.png"}
    private val portraitPaths=Array(10){"characters/captain_0${it}_portrait.png"}
    private val boatFrontPaths=Array(10){"boats/boat_front_0${it}.png"}
    private val boatBackPaths=Array(10){"boats/boat_back_0${it}.png"}
    private val blockPaths=Array(blockKeys.size){"blocks/block_${blockKeys[it]}.png"}
    private fun characterSheet(id:Int):Bitmap?=if(id in 0..9)assets.getSized(sheetPaths[id],768,192)else null
    private fun characterPortrait(id:Int):Bitmap?=if(id in 0..9)assets.getSized(portraitPaths[id],128,128)else null
    private fun boatArt(id:Int,front:Boolean):Bitmap?=if(id in 0..9)assets.getSized(if(front)boatFrontPaths[id]else boatBackPaths[id],256,160)else null
    private fun hasCustomCaptain(id:Int)=characterSheet(id)!=null&&boatArt(id,false)!=null&&boatArt(id,true)!=null
    private fun blockBitmap(col:Int)=if(col in blockPaths.indices)assets.getSized(blockPaths[col],128,128)else null
    private fun weaponPath(kind:Int)=when(kind){0->"weapons/weapon_bomb.png";5->"weapons/weapon_laser.png";6->"weapons/weapon_shotgun.png";12->"weapons/weapon_dynamite.png";14->"weapons/weapon_bazooka.png";else->null}
    private fun weaponBitmap(kind:Int)=weaponPath(kind)?.let{assets.getSized(it,128,80)}
    private fun drawNine(c:Canvas,bm:Bitmap,l:Float,t:Float,r:Float,b:Float,insets:IntArray){solid(Color.WHITE);assets.drawNineSlice(c,bm,l,t,r,b,insets,p)}
    private val ink=0xff20303b.toInt()
    private val cream=0xffffe8b5.toInt()
    private val navy=0xff162e48.toInt()
    private val gold=0xfff4bd64.toInt()
    private val warmWhite=0xfffff4d9.toInt()
    val gems=intArrayOf(0xffed626a.toInt(),0xff74c56c.toInt(),0xfff6cf4e.toInt(),0xff4eacd7.toInt(),0xffa283cf.toInt(),0xffa1aebb.toInt())
    private fun shade(col:Int,f:Float):Int=Color.rgb((Color.red(col)*f).toInt().coerceIn(0,255),(Color.green(col)*f).toInt().coerceIn(0,255),(Color.blue(col)*f).toInt().coerceIn(0,255))
    private fun glow(col:Int,f:Float):Int=Color.rgb((Color.red(col)+(255-Color.red(col))*f).toInt(),(Color.green(col)+(255-Color.green(col))*f).toInt(),(Color.blue(col)+(255-Color.blue(col))*f).toInt())
    private fun solid(col:Int){p.shader=null;p.style=Paint.Style.FILL;p.color=col}
    private fun gradient(y:Float,bottom:Float,a:Int,b:Int){solid(Color.WHITE);p.shader=LinearGradient(0f,y,0f,bottom,a,b,Shader.TileMode.CLAMP)}
    fun rect(c:Canvas,x:Float,y:Float,w:Float,h:Float,col:Int,r:Float=0f){solid(col);c.drawRoundRect(x,y,x+w,y+h,r,r,p)}
    private fun oval(c:Canvas,x:Float,y:Float,w:Float,h:Float,col:Int){solid(col);c.drawOval(x,y,x+w,y+h,p)}
    private fun ellipse(c:Canvas,x:Float,y:Float,w:Float,h:Float,col:Int,stroke:Int=ink){oval(c,x,y,w,h,stroke);oval(c,x+2,y+2,w-4,h-4,col)}
    fun dot(c:Canvas,x:Float,y:Float,r:Float,col:Int){solid(col);c.drawCircle(x,y,r,p)}
    fun line(c:Canvas,x:Float,y:Float,xx:Float,yy:Float,col:Int,w:Float){solid(col);p.strokeWidth=w;p.strokeCap=Paint.Cap.ROUND;c.drawLine(x,y,xx,yy,p)}
    private fun path(c:Canvas,q:Path,col:Int,stroke:Int=0,width:Float=2f){solid(col);c.drawPath(q,p);if(stroke!=0){p.style=Paint.Style.STROKE;p.strokeWidth=width;p.strokeJoin=Paint.Join.ROUND;p.color=stroke;c.drawPath(q,p);p.style=Paint.Style.FILL}}
    private fun poly(vararg v:Float):Path=Path().apply{moveTo(v[0],v[1]);for(i in 2 until v.size step 2)lineTo(v[i],v[i+1]);close()}
    private fun bez(c:Canvas,col:Int,w:Float,make:Path.()->Unit){val q=Path().apply(make);solid(col);p.style=Paint.Style.STROKE;p.strokeWidth=w;p.strokeCap=Paint.Cap.ROUND;c.drawPath(q,p);p.style=Paint.Style.FILL}
    fun label(c:Canvas,t:String,x:Float,y:Float,size:Float,col:Int=cream,center:Boolean=true,outline:Boolean=false){
        solid(col);p.typeface=labelTypeface;p.textSize=size;p.textAlign=if(center)Paint.Align.CENTER else Paint.Align.LEFT
        if(outline){p.style=Paint.Style.STROKE;p.strokeWidth=size*.12f;p.strokeJoin=Paint.Join.ROUND;p.color=ink;c.drawText(t,x,y,p);p.style=Paint.Style.FILL;p.color=col};c.drawText(t,x,y,p)
    }
    private fun sprite(id:Int,w:Int,h:Int):Bitmap {
        spriteCache.get(id)?.let{return it}
        val bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
        val d=context.getDrawable(id) ?: error("Missing game artwork")
        d.setBounds(0,0,w,h);d.draw(Canvas(bitmap));spriteCache.put(id,bitmap);return bitmap
    }
    private val newCrew=listOf(1,6,0,4)
    private fun artId(name:String)=context.resources.getIdentifier("harbor031_"+name,"drawable",context.packageName)
    private val artwork031=HashMap<String,Bitmap>()
    private fun art031(name:String)=artwork031.getOrPut(name){sprite(artId(name),200,200)}
    private fun crew031(c:Canvas,id:Int,face:Int,pose:Int,time:Float,reaction:Float){
        val q=if(pose==6)1f+.045f*sin(time*13f)else if(pose==7)1f+.045f*sin(time*19f)else 1f
        c.save();c.scale(1f/q,q,0f,-30f);val bob=if(pose==6)sin(time*12f)*2.5f else sin(time*2.7f)*.7f
        image(c,art031("captain_"+id),-39f,-69f+bob,39f,9f+bob)
        image(c,art031("face_"+face.coerceIn(0,7)),-39f,-69f+bob,39f,9f+bob)
        val fur=when(id){1->0xffdcefe3.toInt();6->0xff50576d.toInt();0->0xfff09a5b.toInt();else->0xff41566d.toInt()}
        for(sign in -1..1 step 2){
            val wave=when(pose){6->-14f+sin(time*16f+sign)*8f;7->-11f+sin(time*22f+sign)*13f;3->reaction*7f;2->-4f;else->sin(time*4f+sign)*2f}
            val ex=sign*31f;val ey=-8f+wave
            bez(c,ink,10f){moveTo(sign*22f,-17f);quadTo(sign*26f,-14f,ex,ey)}
            bez(c,fur,7f){moveTo(sign*22f,-17f);quadTo(sign*26f,-14f,ex,ey)}
            dot(c,ex,ey,4.2f,if(id==4)0xffefb55d.toInt()else fur);line(c,ex-sign*1.6f,ey-1.6f,ex+sign*.8f,ey-1f,0x88ffffff.toInt(),1.1f)
        };c.restore()
    }
    private val panorama by lazy { sprite(R.drawable.harbor031_arena,1600,896) }
    private val cannon by lazy { sprite(R.drawable.lagoon_cannon,300,144) }
    private fun image(c:Canvas,b:Bitmap,l:Float,t:Float,r:Float,bot:Float,alpha:Int=255){
        solid(Color.WHITE);p.alpha=alpha;bitmapRect.set(l,t,r,bot);c.drawBitmap(b,null,bitmapRect,p);p.alpha=255
    }
    private var firstFrameDrawn=false
    /** Background thread: rasterises what a match first needs mid-play, so no frame has to. */
    private fun warmUp(){
        for(kind in 0 until ITEM_TYPES)if(Item.valid(kind))sprite(artId("item_"+kind),200,200)
        sprite(artId("guitar"),200,200)
        for(id in intArrayOf(R.drawable.lagoon_hazard_0,R.drawable.lagoon_hazard_1,R.drawable.lagoon_hazard_2,R.drawable.lagoon_hazard_3))sprite(id,120,120)
        // Only the painted path is safe here: the fallback path uses this view's shared Paint.
        if(sharedShards==null&&(0..5).all{blockBitmap(it)!=null})sharedShards=buildShards()
    }
    fun background(c:Canvas){
        if(firstFrameDrawn)assets.preload(::warmUp)else firstFrameDrawn=true
        val painted=assets.getSized("arena/arena_background.png",2000,1120)
        if(painted!=null){image(c,painted,0f,0f,1000f,560f);return}
        image(c,panorama,0f,0f,1000f,560f)
    }
    private fun alpha(color:Int,a:Float):Int=(color and 0xffffff) or ((a.coerceIn(0f,1f)*255f).toInt() shl 24)
    private fun glowSpot(c:Canvas,x:Float,y:Float,r:Float,color:Int){
        solid(Color.WHITE);p.shader=RadialGradient(x,y,r,intArrayOf(color,color and 0xffffff),null,Shader.TileMode.CLAMP)
        c.drawCircle(x,y,r,p);p.shader=null
    }
    fun arenaAtmosphere(c:Canvas,t:Float){
        if(hasArenaBg)return
        // Muted upper playfield gives the colored blocks strong silhouettes.
        solid(Color.WHITE);p.shader=LinearGradient(0f,42f,0f,310f,intArrayOf(0x54324864,0x243b6787,0x003b6787),null,Shader.TileMode.CLAMP)
        c.drawRect(0f,42f,1000f,310f,p);p.shader=null
        for(i in 0..5){
            val x=92f+i*174f+sin(t*.19f+i)*22f;val y=292f+(i%3)*15f+sin(t*.6f+i)*6f
            val wing=4f+sin(t*3.1f+i)*2.5f
            bez(c,0x9deaf5ed.toInt(),1.7f){moveTo(x-7,y);quadTo(x-3,y-wing,x,y);quadTo(x+3,y-wing,x+7,y)}
        }
        // Edge framing leaves the playfield clear and gives the arena depth.
        solid(Color.WHITE);p.shader=LinearGradient(0f,0f,33f,0f,0x55233c4e,0x00233c4e,Shader.TileMode.CLAMP);c.drawRect(0f,42f,33f,492f,p)
        p.shader=LinearGradient(967f,0f,1000f,0f,0x00233c4e,0x55233c4e,Shader.TileMode.CLAMP);c.drawRect(967f,42f,1000f,492f,p);p.shader=null
    }
    fun water(c:Canvas,x:Float,w:Float,y:Float,t:Float,surge:Float=0f){
        if(hasWaterPack){
            val body=assets.getSized("water/water_body_tile.png",512,512)
            val crest=assets.getSized("water/water_crest_strip.png",1024,64)
            val glitter=assets.getSized("water/water_glitter_strip.png",1024,64)
            if(body!=null&&crest!=null&&glitter!=null){waterAsset(c,x,w,y,t,surge,body,crest,glitter);return}
        }
        val strength=(abs(surge)/35f).coerceIn(0f,1f)
        fun surface(i:Int)=y+sin(i*.33f+t*3.1f)*(3.2f+strength*2f)+sin(i*.15f-t*1.6f)*1.5f
        val q=Path().apply{moveTo(x,surface(0));for(i in 1..32)lineTo(x+i*w/32,surface(i*3));lineTo(x+w,560f);lineTo(x,560f);close()}
        solid(Color.WHITE);p.shader=LinearGradient(0f,y,0f,560f,intArrayOf(0x9955e3d4.toInt(),0xb52c9eb5.toInt(),0xed17567a.toInt()),floatArrayOf(0f,.38f,1f),Shader.TileMode.CLAMP)
        c.drawPath(q,p);p.shader=null
        c.save();c.clipPath(q)
        underwater(c,x,w,y,t)
        for(i in 0..min(8,max(0,((560f-y-9f)/16f).toInt()))){
            val d=i*16f;val yy=y+d+9f
            val ribbon=Path().apply{moveTo(x,yy);for(k in 0..12){val xx=x+k*w/12;lineTo(xx,yy+sin(k*.63f+t*(.9f+i%3*.25f)+i*.76f)*3f)};lineTo(x+w,yy+6f);for(k in 12 downTo 0){val xx=x+k*w/12;lineTo(xx,yy+5f+sin(k*.63f+t*(.9f+i%3*.25f)+i*.76f)*3f)};close()}
            path(c,ribbon,if(i%3==0)0x1435e6db else 0x0d124e81)
        }
        for(i in 0..13){
            val xx=x+((i*93f+t*(8+i%4*3))%(w+80))-40;val yy=y+9+(i*17%123);val len=23f+i%5*11
            bez(c,if(i%3==0)0x9be8fff6.toInt()else 0x5589e9e9,if(i%3==0)2f else 1.4f){moveTo(xx,yy);quadTo(xx+len*.28f,yy-3,xx+len*.5f,yy-2);quadTo(xx+len*.75f,yy-1,xx+len,yy)}
        }
        for(i in 0..8){
            val xx=x+((i*61f+t*(9+i%3))%(w+10));val yy=y+14+i*29%116
            val a=.2f+.25f*(1+sin(t*2.7f+i));line(c,xx,yy,xx+5+(i%3)*3,yy,alpha(Color.WHITE,a),1.2f)
        }
        c.restore()
        bez(c,0xff85e8e4.toInt(),7f){moveTo(x,surface(0)+3);for(i in 1..32)lineTo(x+i*w/32,surface(i*3)+3)}
        bez(c,0xffe6fff6.toInt(),2.4f){moveTo(x,surface(0));for(i in 1..32)lineTo(x+i*w/32,surface(i*3))}
    }
    private fun waterAsset(c:Canvas,x:Float,w:Float,y:Float,t:Float,surge:Float,body:Bitmap,crest:Bitmap,glitter:Bitmap){
        val strength=(abs(surge)/35f).coerceIn(0f,1f)
        fun surface(i:Int)=y+sin(i*.33f+t*3.1f)*(3.2f+strength*2f)+sin(i*.15f-t*1.6f)*1.5f
        val q=Path().apply{moveTo(x,surface(0));for(i in 1..32)lineTo(x+i*w/32,surface(i*3));lineTo(x+w,560f);lineTo(x,560f);close()}
        c.save();c.clipPath(q)
        val offX=(x+t*5f)%256f;val offY=(t*2.5f)%256f
        var tileY=y-offY
        while(tileY<560f){
            var tileX=x-offX
            while(tileX<x+w){image(c,body,tileX,tileY,tileX+256f,tileY+256f);tileX+=256f}
            tileY+=256f
        }
        solid(Color.WHITE);p.shader=LinearGradient(0f,y,0f,560f,intArrayOf(0x00081e2d,0x55081e2d,0xaa061521.toInt()),floatArrayOf(0f,.42f,1f),Shader.TileMode.CLAMP)
        c.drawRect(x,y,x+w,560f,p);p.shader=null
        c.restore()
        c.save();c.clipRect(x,0f,x+w,560f)
        val bob=sin(t*1.55f)*.75f
        val crestOff=(x+t*22f)%512f
        var cx=x-crestOff
        while(cx<x+w){image(c,crest,cx,y-8f+bob,cx+512f,y+24f+bob);cx+=512f}
        val glitterOff=(x+t*9f)%512f
        val glitterBob=sin(t*1.15f+1.2f)*.5f
        var gx=x-glitterOff
        while(gx<x+w){image(c,glitter,gx,y-8f+glitterBob,gx+512f,y+24f+glitterBob,235);gx+=512f}
        c.restore()
    }
    private fun underwater(c:Canvas,x:Float,w:Float,y:Float,t:Float){
        val depth=(474f-y).coerceAtLeast(0f);if(depth<24f)return
        for(i in 0..2){val px=x+w*(.16f+.33f*i)+sin(t*.35f+i)*12f;path(c,poly(px-12f,y+4f,px+12f,y+4f,px+60f,474f,px-30f,474f),0x0cddfff1)}
        for(i in 0 until 4){val phase=t*(.30f+i*.07f)+i*1.65f+x*.005f;val fx=x+28f+(w-56f)*(.5f+.5f*sin(phase));val fy=y+17f+(depth-24f)*(.24f+i*.17f)+sin(t*1.7f+i)*2f
            val dir=if(cos(phase)>=0f)1f else -1f;val size=6f+(i%3)*1.8f
            c.save();c.translate(fx,fy);c.scale(dir,1f);val col=if(i%2==0)0x7774d4cc else 0x7797dbe0;val tail=sin(t*9f+i)*3f;path(c,poly(-size+1f,0f,-size*1.7f,-size*.65f+tail,-size*1.7f,size*.65f+tail),0x664a9bb5);oval(c,-size,-size*.48f,size*2f,size*.96f,col);dot(c,size*.55f,-1f,1.2f,0x99336f91.toInt());c.restore()
        }
        for(i in 0..3){val phase=(t*.15f+i*.27f)%1f;val bx=x+(i+1)*w/5f+sin(t+i)*4f;val by=y+8f+(depth-8f)*(1f-phase);solid(alpha(0xffc7fff4.toInt(),.14f+phase*.18f));p.style=Paint.Style.STROKE;p.strokeWidth=1f;c.drawCircle(bx,by,1.5f+i%2,p);p.style=Paint.Style.FILL}
        if(depth>70f)for(i in 0..4){val xx=x+20f+i*(w-40f)/4f;bez(c,0x322c6676,5f){moveTo(xx,474f);quadTo(xx+sin(t*.7f+i)*7f,457f,xx+9f,446f-i%2*9f)}}
    }
    fun wake(c:Canvas,x:Float,y:Float,time:Float,velocity:Float){
        val speed=abs(velocity).coerceIn(0f,1.6f);val direction=if(velocity>=0f)-1f else 1f
        c.save();c.translate(x,y)
        for(i in 0..4){val phase=(time*(1.1f+speed)+i*.19f)%1f;val spread=24f+phase*(18+speed*33)
            val a=(1-phase)*(.36f+speed*.32f);val col=alpha(0xffdcfff7.toInt(),a)
            for(sign in -1..1 step 2){val s=sign.toFloat();bez(c,col,2.1f-phase){moveTo(s*spread+direction*speed*phase*18,5f+phase*6f);quadTo(s*(spread+8),2f+phase*7f,s*(spread+15),5f+phase*8f)}}
        }
        for(i in 0..8){val phase=(time*2.1f+i*.17f)%1f;val dx=(if(i%2==0)-1 else 1)*(32f+phase*(8+speed*26));val dy=3f-sin(phase*PI).toFloat()*(4+speed*13)
            dot(c,dx+direction*phase*speed*15,dy,1.3f+(1-phase)*1.2f,alpha(Color.WHITE,(1-phase)*(.25f+speed*.6f)))}
        c.restore()
    }
    private val splashShape=Path()
    fun waterImpact(c:Canvas,x:Float,y:Float,age:Float){
        val a=(1-age).coerceIn(0f,1f)
        // A crown of water first, then the droplets and the ring.
        val rise=sin(age*PI).toFloat();val w=13f+age*20f
        val q=splashShape;q.rewind();q.moveTo(x-w,y+2f)
        for(i in 0..4){val tip=x+(i-2)*w*.52f;val high=y-rise*(if(i==2)44f else if(i%2==1)31f else 17f);q.quadTo(tip-w*.16f,y-6f*rise,tip,high);q.quadTo(tip+w*.10f,y-7f*rise,tip+w*.26f,y-4f*rise)}
        q.lineTo(x+w,y+2f);q.close();path(c,q,alpha(0xff9be9ea.toInt(),a*.85f),alpha(0xfff2fffb.toInt(),a),1.8f)
        for(i in 0..10){val f=(i-5)/5f;val xx=x+f*age*42;val yy=y- sin(age*PI).toFloat()*(14+25*(1-abs(f)));dot(c,xx,yy,1.5f+a*1.4f,alpha(0xffdcfff7.toInt(),a*.9f))}
        solid(alpha(0xffd0fff3.toInt(),a*.65f));p.style=Paint.Style.STROKE;p.strokeWidth=1.6f;c.drawOval(x-4-age*37,y-2-age*7,x+4+age*37,y+2+age*7,p);p.style=Paint.Style.FILL
    }
    fun wood(c:Canvas,x:Float,y:Float,w:Float,h:Float){
        if(w<=0f||h<=0f)return
        val radius=min(10f,h*.28f)
        rect(c,x-2,y+2,w+4,h+4,0xff342939.toInt(),radius)
        gradient(y,y+h,0xffedb872.toInt(),0xff9a5c38.toInt());c.drawRoundRect(x,y,x+w,y+h,radius,radius,p);p.shader=null
        if(h>=16&&w>=38){
            c.save();c.clipRect(x+4,y+3,x+w-4,y+h-3)
            val rows=max(1,(h/22).toInt())
            for(i in 0..rows){val yy=y+i*h/rows;line(c,x+3,yy,x+w-3,yy,0x60583437,1.8f);line(c,x+3,yy+2,x+w-3,yy+2,0x45ffdaa1,1f)}
            for(i in 0..5){val yy=y+5+(i*13)%max(1,h.toInt()-9);bez(c,0x32663b32,1f){moveTo(x+7,yy);quadTo(x+w*.39f,yy-4,x+w*.68f,yy+1);quadTo(x+w*.83f,yy+2,x+w-6,yy)}}
            c.restore()
        }
        if(w>12&&h>8){rect(c,x+4,y+2,w-8,2.1f,0x99ffe0a2.toInt(),1.2f);rect(c,x+4,y+h-4,w-8,1.8f,0x80552f31.toInt(),1.2f)}
        if(w>=42&&h>=20)for(xx in listOf(x+8,x+w-8))for(yy in listOf(y+8,y+h-8)){
            dot(c,xx,yy,3.8f,0xff543e40.toInt());dot(c,xx,yy,2.7f,gold);line(c,xx-1.6f,yy+1,xx+1.6f,yy-1,0xff8e623e.toInt(),1f)
        }
    }
    fun panel(c:Canvas,x:Float,y:Float,w:Float,h:Float,r:Float=14f){
        val painted=assets.getSized("ui/panel_9slice.png",96,96)
        if(painted!=null){drawNine(c,painted,x,y,x+w,y+h,insetPanel);return}
        val key=UiKey(w,h,r,0,0)
        val bm=uiCache.get(key)?:Bitmap.createBitmap(ceil(w+8).toInt(),ceil(h+10).toInt(),Bitmap.Config.ARGB_8888).also{paintPanel(Canvas(it),4f,2f,w,h,r);uiCache.put(key,it)}
        image(c,bm,x-4f,y-2f,x-4f+bm.width,y-2f+bm.height)
    }
    private fun paintPanel(c:Canvas,x:Float,y:Float,w:Float,h:Float,r:Float){
        rect(c,x-2,y+4,w+4,h+2,0x80302532.toInt(),r)
        rect(c,x,y,w,h,0xffdfb78a.toInt(),r)
        rect(c,x+3f,y+3f,w-6f,h-6f,0xff385765.toInt(),max(2f,r-2f))
        rect(c,x+12,y+5,w-24,1.6f,0x88fff0bd.toInt(),1f)
    }
    fun barrier(c:Canvas,open:Boolean,time:Float,w0:Float,w1:Float){
        if(hasGatePack&&drawGateAsset(c,open,time,w0,w1))return
        fun column(top:Float,bottom:Float){
            if(bottom<=top)return
            rect(c,MovingGate.X-MovingGate.WALL_HALF,top,MovingGate.WALL_HALF*2f,bottom-top,0xff344957.toInt(),3f)
            rect(c,494f,top,12f,bottom-top,0xff8aadb5.toInt(),3f)
            line(c,496f,top,496f,bottom,0xffd5eff0.toInt(),2f)
            var y=top+12f;while(y<bottom-5f){dot(c,500f,y,2.4f,0xff415d6b.toInt());y+=27f}
        }
        val hi=MovingGate.top(time,w0,w1);val lo=MovingGate.bottom(time,w0,w1)
        if(MovingGate.half(time,w0,w1)>=MovingGate.RADIUS){
            column(MovingGate.TOP,hi);column(lo,MovingGate.BOTTOM)
            for((index,y) in listOf(hi,lo).withIndex()){val edge=if(index==0)y-5f else y;rect(c,492f,edge,16f,5f,if(open)0xffb7f4b4.toInt()else 0xffffbd72.toInt(),1f)}
            var y=hi+12f;while(y<lo-6f){line(c,500f,y,500f,y+4f,0x55c7ffdb,1.5f);y+=14f}
        }else{
            column(MovingGate.TOP,MovingGate.BOTTOM)
            rect(c,485f,hi-13f,30f,26f,0xff523c32.toInt(),5f)
            rect(c,488f,hi-10f,24f,20f,0xffb98756.toInt(),4f)
            line(c,492f,hi,508f,hi,0xffffbd72.toInt(),4f)
        }
        // The aperture and amber shutter carriage communicate the state without countdown labels.
    }
    private fun drawGateAsset(c:Canvas,open:Boolean,time:Float,w0:Float,w1:Float):Boolean{
        val pillar=assets.getSized("gate/gate_pillar_tile.png",32,96)?:return false
        val capTop=assets.getSized("gate/gate_cap_top.png",64,48)?:return false
        val capBottom=assets.getSized("gate/gate_cap_bottom.png",64,48)?:return false
        val collarOpen=assets.getSized("gate/gate_collar_open.png",64,32)?:return false
        val collarClosed=assets.getSized("gate/gate_collar_closed.png",64,32)?:return false
        val shutter=assets.getSized("gate/gate_shutter.png",32,64)?:return false
        val seal=assets.getSized("gate/gate_seal_closed.png",96,96)?:return false
        val hi=MovingGate.top(time,w0,w1);val lo=MovingGate.bottom(time,w0,w1)
        val mid=MovingGate.center(time,w0,w1)
        fun column(bitmap:Bitmap,top:Float,bottom:Float,tileH:Float){
            if(bottom<=top)return
            c.save();c.clipRect(488f,top,512f,bottom)
            var yy=top
            // 25 of the tile's 32 px are wood: show them at the wall's real 16-unit thickness.
            while(yy<bottom){image(c,bitmap,489.4f,yy,509.9f,yy+tileH);yy+=tileH}
            c.restore()
        }
        if(MovingGate.half(time,w0,w1)<MovingGate.RADIUS){
            column(shutter,MovingGate.TOP,MovingGate.BOTTOM,32f)
            image(c,capTop,484f,43f,516f,67f)
            image(c,capBottom,484f,450f,516f,474f)
            image(c,collarClosed,484f,mid-8f,516f,mid+8f)
            image(c,seal,500f-24f,mid-24f,500f+24f,mid+24f)
            for(yy in floatArrayOf(mid-31f,mid+31f))gateLamp(c,yy,0xffff5a48.toInt(),.55f+.45f*abs(sin(time*6f)))
        }else{
            column(pillar,MovingGate.TOP,hi,48f)
            column(pillar,lo,MovingGate.BOTTOM,48f)
            image(c,capTop,484f,43f,516f,67f)
            image(c,capBottom,484f,450f,516f,474f)
            val collar=if(open)collarOpen else collarClosed
            // Collars sit on the wall, flush with the opening, so the visible gap is the real gap.
            image(c,collar,484f,hi-14f,516f,hi+2f)
            image(c,collar,484f,lo-1.5f,516f,lo+14.5f)
            for(yy in floatArrayOf(hi-6f,lo+6.5f))gateLamp(c,yy,if(open)0xff7df58c.toInt()else 0xffffb03a.toInt(),1f)
        }
        return true
    }
    private fun gateLamp(c:Canvas,y:Float,color:Int,a:Float){glowSpot(c,500f,y,13f,alpha(color,.55f*a));dot(c,500f,y,4.4f,ink);dot(c,500f,y,3.2f,shade(color,.45f+.55f*a));dot(c,498.9f,y-1.1f,1f,alpha(Color.WHITE,a))}
    private val hazardSprites by lazy {arrayOf(sprite(R.drawable.lagoon_hazard_0,120,120),sprite(R.drawable.lagoon_hazard_1,120,120),sprite(R.drawable.lagoon_hazard_2,120,120),sprite(R.drawable.lagoon_hazard_3,120,120))}
    fun hazard(c:Canvas,h:Hazard,water:Float,time:Float,y:Float=h.y,angle:Float=h.angle){
        val dangerous=h.kind.damage>0
        if(h.waterAge<0f){
            val color=if(dangerous)0xffffb16e.toInt()else 0xffc9f8b5.toInt()
            oval(c,h.x-29f,water-5f,58f,8f,if(dangerous)0x996c3330.toInt()else 0x55547965)
            if(h.warning>0f){
                rect(c,h.x-43f,82f,86f,25f,0xff233746.toInt(),5f)
                label(c,if(h.shotId!=0)"MISFIRE"else if(dangerous)"PRACTICE"else "VISITOR",h.x,99f,13f,color,true,true);line(c,h.x,109f,h.x,122f,color,3f)
                if(h.shotId==0)return
            }
        }
        if(h.shotId!=0&&h.waterAge<0f){line(c,h.x,max(43f,y),h.x,water-5f,0x55ffb16e,2f);target(c,h.x,water-12f,0xffffb16e.toInt());if(h.warning<=0f)label(c,"MISFIRE",h.x,max(60f,y-35f),12f,0xffffb16e.toInt(),true,true)}
        c.save();c.rotate(angle,h.x,y)
        val r=h.kind.radius*1.25f;if(h.kind.ordinal<4){bitmapRect.set(h.x-r,y-r,h.x+r,y+r);solid(Color.WHITE);c.drawBitmap(hazardSprites[h.kind.ordinal],null,bitmapRect,p)}else instrument(c,h.kind,h.x,y,r,time,h.waterAge);c.restore()
        if(h.waterAge>=0f&&h.waterAge<h.kind.floatTime)line(c,h.x-r,water+3f,h.x+r,water+3f,0x99dcfff5.toInt(),2f)
    }
    // Original instrument vector artwork. Scale follows the authoritative hazard radius.
    private fun instrument(c:Canvas,kind:HazardKind,x:Float,y:Float,r:Float,t:Float,waterAge:Float){
        c.save();c.translate(x,y);c.scale(r/32f,r/32f)
        val wood=0xff99583d.toInt();val edge=0xff50323a.toInt();val brass=0xffedc568.toInt()
        when(kind){
            HazardKind.PIANO->{
                rect(c,-29f,-25f,58f,43f,edge,5f);rect(c,-26f,-22f,52f,29f,wood,3f)
                rect(c,-23f,-19f,46f,23f,0xffbb7950.toInt(),3f)
                for(i in 0..2)line(c,-18f,-15f+i*7f,17f,-15f+i*7f,0xffd69a60.toInt(),1.5f)
                rect(c,-28f,4f,56f,14f,0xff382d34.toInt(),3f)
                for(i in 0..10)rect(c,-25f+i*4.6f,6f,4.1f,10f,0xfffff1d8.toInt(),.7f)
                for(i in listOf(0,1,3,4,5,7,8,10))rect(c,-22f+i*4.6f,6f,2.4f,6f,edge,.5f)
                rect(c,-25f,17f,9f,12f,edge,2f);rect(c,16f,17f,9f,12f,edge,2f);line(c,-7f,26f,7f,26f,brass,2.2f)
                line(c,-24f,-22f,24f,-22f,0xffffd09a.toInt(),2f)
            }
            HazardKind.GUITAR->{image(c,art031("guitar"),-32f,-32f,32f,32f)}
            HazardKind.DRUM_KIT->{
                val wobble=if(waterAge>=0f)sin(t*22f)*2f else sin(t*10f)
                line(c,-25f,0f,-29f,28f,edge,2.5f);line(c,25f,-9f,29f,28f,edge,2.5f)
                ellipse(c,-17f,-2f,34f,32f,0xffd55960.toInt(),edge);ellipse(c,-13f,2f,26f,24f,0xffffe8be.toInt(),0xff963d4b.toInt());dot(c,0f,14f,5f,0xffdfbfa1.toInt())
                for(i in -1..1 step 2){rect(c,i*13f-10f,-14f,20f,13f,0xff557ca0.toInt(),3f);ellipse(c,i*13f-10f,-18f,20f,9f,0xffffeed2.toInt(),edge);line(c,i*13f-7f,-8f,i*13f+7f,-8f,brass,2f)}
                line(c,23f,-16f,23f,18f,edge,2.2f);ellipse(c,9f,-23f+wobble,28f,8f,brass,edge);dot(c,23f,-20f+wobble,2f,0xfffff1bb.toInt())
                line(c,-14f,-20f,9f,-28f,0xffcd9259.toInt(),3f);line(c,5f,-15f,-10f,-28f,0xffcd9259.toInt(),3f)
            }
            else->Unit
        }
        c.restore()
    }
    private fun gemPath(x:Float,y:Float,r:Float):Path=Path().apply{
        val vx=FloatArray(6){x+cos((it*60+30)*PI/180).toFloat()*r}
        val vy=FloatArray(6){y+sin((it*60+30)*PI/180).toFloat()*r}
        for(i in 0..5){val prev=(i+5)%6;val next=(i+1)%6;val ax=vx[i]+(vx[prev]-vx[i])*.28f;val ay=vy[i]+(vy[prev]-vy[i])*.28f;val bx=vx[i]+(vx[next]-vx[i])*.28f;val by=vy[i]+(vy[next]-vy[i])*.28f
            if(i==0)moveTo(ax,ay)else lineTo(ax,ay);quadTo(vx[i],vy[i],bx,by)}
        close()
    }
    private val tiles by lazy{Array(gems.size){i->Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888).also{bm->
        val c=Canvas(bm);val color=gems[i]
        // Tropical arcade: solid molded enamel, bevel and small matte highlight.
        path(c,gemPath(48f,49f,43f),shade(color,.78f),shade(color,.56f),2.1f)
        path(c,gemPath(48f,46f,40f),color)
        solid(Color.WHITE);p.shader=LinearGradient(0f,14f,0f,80f,intArrayOf(glow(color,.30f),color,shade(color,.88f)),null,Shader.TileMode.CLAMP);c.drawPath(gemPath(48f,45f,38f),p);p.shader=null
        path(c,Path().apply{moveTo(18f,39f);quadTo(25f,22f,42f,11f);lineTo(54f,11f);quadTo(70f,22f,78f,39f);quadTo(49f,27f,18f,39f);close()},glow(color,.24f))
        path(c,Path().apply{moveTo(17f,56f);quadTo(48f,72f,79f,56f);quadTo(70f,76f,48f,80f);quadTo(26f,76f,17f,56f);close()},shade(color,.82f))
        bez(c,0xbaffffff.toInt(),3.5f){moveTo(23f,32f);quadTo(30f,20f,42f,17f)}
        dot(c,21f,39f,2.1f,0x88ffffff.toInt())
        // Each color has its own etched symbol, so matches don't rely only on hue.
        val mark=shade(color,.58f);val hi=0x9cffffff.toInt();c.save();c.scale(.65f,.65f,48f,46f)
        when(i){
            0->{path(c,poly(48f,30f,62f,46f,48f,62f,34f,46f),mark,hi,1.4f)}
            1->{dot(c,48f,46f,14f,mark);dot(c,45f,43f,5f,hi)}
            2->{path(c,poly(48f,31f,64f,58f,32f,58f),mark,hi,1.4f)}
            3->{rect(c,34f,32f,28f,28f,mark,3f);line(c,38f,36f,57f,36f,hi,1.3f)}
            4->{val star=Path().apply{for(k in 0..9){val a=k*PI/5-PI/2;val rr=if(k%2==0)15f else 6f;val x=48+cos(a).toFloat()*rr;val y=46+sin(a).toFloat()*rr;if(k==0)moveTo(x,y)else lineTo(x,y)};close()};path(c,star,mark,hi,1.3f)}
            else->{line(c,37f,36f,59f,57f,mark,5f);line(c,59f,36f,37f,57f,mark,5f);line(c,37f,35f,59f,56f,hi,1.4f)}
        };c.restore()
    }}}
    fun gem(c:Canvas,x:Float,y:Float,col:Int,r:Float=TILE_RADIUS){
        val painted=blockBitmap(col.coerceIn(0,5))
        if(painted!=null){val half=r*1.6f;image(c,painted,x-half,y-half,x+half,y+half);return}
        solid(Color.WHITE);val s=r*1.0f;val bm=art031("tile_"+col.coerceIn(0,5));bitmapRect.set(x-s,y-s,x+s,y+s);solid(Color.WHITE);c.drawBitmap(bm,null,bitmapRect,p)
    }
    private val hexRing by lazy{gemPath(0f,0f,20.5f)}
    private val matchRing=Path().apply{addRoundRect(-19f,-19f,19f,19f,5f,5f,Path.Direction.CW)}
    val colorNames=arrayOf("RED","GREEN","GOLD","BLUE","VIOLET","GRAY")
    fun liveGem(c:Canvas,cell:Cell,t:Float,ammo:Int){
        gem(c,cell.x,cell.y,cell.color)
        val hex=blockBitmap(cell.color.coerceIn(0,5))!=null
        val ring=if(hex)hexRing else matchRing
        c.save();c.translate(cell.x,cell.y)
        if(cell.color==ammo&&ammo!=GRAY){
            solid(0xff141e28.toInt());p.style=Paint.Style.STROKE;p.strokeWidth=if(hex)4.6f else 6f;c.drawPath(ring,p)
            p.color=Color.WHITE;p.strokeWidth=if(hex)2.8f else 3.5f;c.drawPath(ring,p);p.style=Paint.Style.FILL
            // A small corner notch stays visible even when the tile color is very light.
            if(!hex)line(c,-7f,-14f,0f,-18f,0xfffff6d2.toInt(),3f)
        }else if(ammo>=0){solid(0x26121e30);c.drawPath(ring,p)}
        if(Item.valid(cell.supply)){
            // A corner token leaves the central color symbol visible.
            val xx=11f;val yy=-11f
            dot(c,xx,yy,13.3f,0xff142333.toInt());dot(c,xx,yy,12.3f,0xffffe2a1.toInt())
            dot(c,xx,yy,10.1f,0xff936236.toInt());label(c,"?",xx,yy+5f,17f,0xfffff3c7.toInt(),true,true)
        }
        c.restore()
    }
    fun ammoSwatch(c:Canvas,x:Float,y:Float,w:Float,h:Float,ammo:Int,bomb:Boolean,pulse:Float=0f){
        val well=assets.getSized("ui/well_9slice.png",64,64)
        if(well!=null){
            drawNine(c,well,x,y,x+w,y+h,insetWell)
            val cx=x+w*.5f;val cy=y+h*.44f
            if(bomb)ability(c,cx,cy,0,true)else gem(c,cx,cy,ammo,min(w*.32f,17f)+pulse)
            label(c,if(bomb)"BOMB"else colorNames[ammo.coerceIn(0,5)],cx,y+h-5f,if(w<60f)9f else 13f,Color.WHITE,true,true)
            return
        }
        val col=if(bomb)0xffb77939.toInt()else gems[ammo.coerceIn(0,5)]
        rect(c,x,y,w,h,0xfff8f2d8.toInt(),8f)
        rect(c,x+3f,y+3f,w-6f,h-6f,col,6f)
        rect(c,x+5f,y+5f,w-10f,h-10f,0x33152333,5f)
        val cx=x+w*.5f;val cy=y+h*.44f
        dot(c,cx,cy,min(w*.34f,19f),0xff192938.toInt())
        if(bomb)ability(c,cx,cy,0,true)else gem(c,cx,cy,ammo,min(w*.32f,17f)+pulse)
        label(c,if(bomb)"BOMB"else colorNames[ammo.coerceIn(0,5)],cx,y+h-5f,if(w<60f)9f else 13f,Color.WHITE,true,true)
    }
    fun loadedAmmo(c:Canvas,x:Float,y:Float,ammo:Int,next:Int,bomb:Boolean,pulse:Float=0f){
        ammoSwatch(c,x,y,112f,54f,ammo,bomb,pulse)
        panel(c,x+117f,y+8f,62f,42f,7f)
        label(c,"NEXT",x+148f,y+21f,12f,cream,true,true)
        gem(c,x+148f,y+36f,if(bomb)ammo else next,11f)
    }
    fun reward(c:Canvas,r:Reward,t:Float){
        val x=r.x;val y=r.y+if(r.floating>=0f)sin(t*5f+r.id)*2f else 0f
        c.save();c.translate(x,y)
        if(r.kind==0){val scale=.35f+.65f*abs(cos(r.age*7f));c.scale(scale,1f);dot(c,0f,0f,11f,0xff573d31.toInt());dot(c,0f,0f,9f,0xfff1b84c.toInt());dot(c,0f,0f,6f,0xffffe39b.toInt());label(c,"·",0f,4f,15f,0xffab7234.toInt(),true,true)}
        else{c.rotate(r.age*80f);val star=Path();for(i in 0..9){val q=i*PI/5-PI/2;val rr=if(i%2==0)15f else 6.5f;val xx=cos(q).toFloat()*rr;val yy=sin(q).toFloat()*rr;if(i==0)star.moveTo(xx,yy)else star.lineTo(xx,yy)};star.close();path(c,star,0xffffd66b.toInt(),0xff604632.toInt(),2f);dot(c,-2f,-2f,3f,0xfffff5c5.toInt())}
        c.restore()
    }
    fun lightningPreview(c:Canvas,targets:List<Cell>){
        if(targets.isEmpty())return
        // Preview only: no mutation, particle emitters, audio or score.
        c.save();val side=targets.first().side;c.clipRect(side*500f,43f,(side+1)*500f,474f)
        for(i in 1 until targets.size){val from=targets[i-1];val to=targets[i];line(c,from.x,from.y,to.x,to.y,0xff172d43.toInt(),6f);line(c,from.x,from.y,to.x,to.y,0xffa5f2ff.toInt(),3f)}
        for((i,cell) in targets.withIndex()){
            if(cell.y !in 43f..462f)continue
            val ring=gemPath(cell.x,cell.y,21f);solid(0xff142333.toInt());p.style=Paint.Style.STROKE;p.strokeWidth=5f;c.drawPath(ring,p);p.color=0xffa5f2ff.toInt();p.strokeWidth=2.5f;c.drawPath(ring,p);p.style=Paint.Style.FILL
            dot(c,cell.x,cell.y,9f,0xee173a50.toInt());label(c,(i+1).toString(),cell.x,cell.y+4f,11f,Color.WHITE,true,true)
        }
        c.restore()
        val first=targets.first();label(c,"LASER "+targets.size+" TARGETS",first.x.coerceIn(side*500f+82f,(side+1)*500f-82f),(first.y+32f).coerceIn(58f,454f),13f,0xffa5f2ff.toInt(),true,true)
    }
    fun lightningArc(c:Canvas,a:LightningArc){
        if(a.beam>0){val life=(1f-a.age/(if(a.beam==1).32f else .22f)).coerceIn(0f,1f);if(life<=0f)return;val col=if(a.beam==1)0xff67e8ff.toInt()else 0xffffbf78.toInt();if(a.beam==1){line(c,a.x,a.y,a.toX,a.toY,alpha(col,life*.42f),15f);line(c,a.x,a.y,a.toX,a.toY,alpha(col,life),7f);line(c,a.x,a.y,a.toX,a.toY,alpha(Color.WHITE,life),2.6f);glowSpot(c,a.toX,a.toY,22f,alpha(col,life*.8f))}else{val dx=a.toX-a.x;val dy=a.toY-a.y;val length=hypot(dx,dy).coerceAtLeast(1f);val ux=dx/length;val uy=dy/length
            // Cosmetic fan and terminal impact appear simultaneously; this remains an instant weapon.
            val startLength=min(48f,length);val endLength=min(35f,length);val fade=life*life
            for(k in -2..2){val spread=k*6.5f
                line(c,a.x,a.y,a.x+ux*startLength-uy*spread,a.y+uy*startLength+ux*spread,alpha(col,fade),3.2f)
                line(c,a.toX-ux*endLength-uy*spread,a.toY-uy*endLength+ux*spread,a.toX-uy*spread*.5f,a.toY+ux*spread*.5f,alpha(col,life*.6f),2.1f)
            }
            line(c,a.x+ux*startLength,a.y+uy*startLength,a.toX-ux*endLength,a.toY-uy*endLength,alpha(col,fade*.22f),2f)
            glowSpot(c,a.x,a.y,18f,alpha(col,life));glowSpot(c,a.toX,a.toY,15f+15f*(1f-life),alpha(col,life*.8f))
            for(i in 0..3){val angle=i*PI/2+a.id*.7f;val r=6f+24f*(1f-life);dot(c,a.toX+cos(angle).toFloat()*r,a.toY+sin(angle).toFloat()*r,2.5f*life,alpha(cream,life))}};return}
        val f=(1f-a.age/.42f).coerceIn(0f,1f);if(f<=0)return
        val dx=a.toX-a.x;val dy=a.toY-a.y;val length=hypot(dx,dy).coerceAtLeast(1f)
        var x=a.x;var y=a.y
        for(i in 1..5){val q=i/5f;val offset=if(i==5)0f else sin(a.id*.7f+i*2.1f)*12f;val nx=a.x+dx*q-dy/length*offset;val ny=a.y+dy*q+dx/length*offset;line(c,x,y,nx,ny,alpha(0xff54c7ff.toInt(),f*.75f),6f);line(c,x,y,nx,ny,alpha(0xfff2ffff.toInt(),f),2.6f);x=nx;y=ny}
    }
    // Four irregular, complementary crack masks retain each actual tile's painted material and symbol.
    // Cached once; no bitmap construction in the frame-by-frame destruction effect.
    private val tileShards get()=sharedShards?:buildShards().also{sharedShards=it}
    private fun buildShards():Array<Array<Bitmap>>{
        val masks=arrayOf(
            poly(0f,0f,48f,0f,43f,23f,52f,46f,26f,51f,0f,48f),
            poly(48f,0f,96f,0f,96f,48f,73f,42f,52f,46f,43f,23f),
            poly(96f,48f,96f,96f,48f,96f,57f,74f,52f,46f,73f,42f),
            poly(48f,96f,0f,96f,0f,48f,26f,51f,52f,46f,57f,74f)
        )
        return Array(gems.size){color->Array(4){i->Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888).also{bitmap->
            val canvas=Canvas(bitmap);canvas.clipPath(masks[i])
            val painted=blockBitmap(color)
            if(painted!=null){
                val size=128f*96f/76f
                canvas.drawBitmap(painted,null,RectF(48f-size*.5f,48f-size*.5f,48f+size*.5f,48f+size*.5f),Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            }else canvas.drawBitmap(art031("tile_"+color),null,RectF(0f,0f,96f,96f),Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }}}
    }
    // The painted explosion re-graded to each block colour: dark smoke, saturated body, pale core.
    private val blastTint=Array(gems.size){i->
        val lo=shade(gems[i],.42f);val hi=glow(gems[i],.62f)
        fun row(a:Int,b:Int):FloatArray{val k=(b-a)/255f;return floatArrayOf(k*.45f,k*.45f,k*.10f,0f,a.toFloat())}
        val m=row(Color.red(lo),Color.red(hi))+row(Color.green(lo),Color.green(hi))+row(Color.blue(lo),Color.blue(hi))+floatArrayOf(0f,0f,0f,1f,0f)
        ColorMatrixColorFilter(m)
    }
    /** One painted blast. [half] is the drawn half-size in DU; [tint] is a block colour or -1 for fire. */
    private fun blast(c:Canvas,x:Float,y:Float,u:Float,half:Float,tint:Int=-1):Boolean{
        val sheet=assets.getSized("fx/explosion_small_sheet.png",1536,256)?:return false
        if(u !in 0f..1f)return true
        solid(Color.WHITE);if(tint>=0)p.colorFilter=blastTint[tint]
        assets.drawFrame(c,sheet,(u*6f).toInt().coerceIn(0,5),256,256,x-half,y-half,x+half,y+half,p)
        p.colorFilter=null;return true
    }
    /** Tumbling fragments on simple arcs; [seed] keeps one event's pattern stable between frames. */
    private fun chunks(c:Canvas,x:Float,y:Float,u:Float,count:Int,reach:Float,lift:Float,size:Float,seed:Int,colors:IntArray){
        val a=(1f-u*u).coerceIn(0f,1f)
        for(i in 0 until count){
            val n=((seed*31+i*57)%100)/100f;val dir=(i+.5f)/count*2f-1f
            val xx=x+dir*reach*(.55f+.45f*n)*u;val yy=y-lift*(.6f+.4f*n)*u*(2.1f-2.6f*u)
            c.save();c.translate(xx,yy);c.rotate((seed+i*77)%360+u*(260f+n*300f)*(if(dir<0f)-1f else 1f))
            rect(c,-size,-size*.38f,size*2f,size*.76f,alpha(ink,a),1f);rect(c,-size+.8f,-size*.38f+.8f,size*2f-1.6f,size*.76f-1.6f,alpha(colors[i%colors.size],a),.8f);c.restore()
        }
    }
    private val splinters=intArrayOf(0xffd9a066.toInt(),0xffa8683f.toInt(),0xfff1cf97.toInt())
    private val embers=intArrayOf(0xffffc857.toInt(),0xffff8a4a.toInt(),0xffffefb0.toInt())
    private val rocks=intArrayOf(0xff8a6470.toInt(),0xff5d4553.toInt(),0xffff9a4a.toInt())
    private val dynamitePaper=intArrayOf(0xffe0483a.toInt(),0xfff3d9a1.toInt(),0xff8f2f2c.toInt())
    /** [onBoat] picks the wooden hull hit instead of the block-coloured match burst. */
    fun effect(c:Canvas,b:Burst,onBoat:Boolean=false){
        when(b.kind){
            27,28->{val duration=if(b.kind==27).74f else .55f;val u=(1f-b.ttl/duration).coerceIn(0f,1f)
                // Dynamite goes off stick by stick; a meteor throws rock upward from the water.
                val painted=if(b.kind==27){blast(c,b.x-34f,b.y+12f,u/.62f,62f);blast(c,b.x+36f,b.y+4f,(u-.12f)/.66f,66f);blast(c,b.x,b.y-14f,(u-.24f)/.76f,84f)}else blast(c,b.x,b.y-14f,u,60f)
                if(painted){
                    if(u<.16f)dot(c,b.x,b.y,(if(b.kind==27)60f else 34f)*(1f-u/.16f*.4f),alpha(0xfffff6d6.toInt(),.8f*(1f-u/.16f)))
                    solid(alpha(0xffffe0a0.toInt(),(1f-u)*.8f));p.style=Paint.Style.STROKE;p.strokeWidth=1.5f+4f*(1f-u);c.drawCircle(b.x,b.y,(if(b.kind==27)DYNAMITE_RADIUS else 48f)*(.2f+.8f*u),p);p.style=Paint.Style.FILL
                    if(b.kind==27)chunks(c,b.x,b.y,u,9,104f,70f,5f,b.id,dynamitePaper)else chunks(c,b.x,b.y,u,7,62f,86f,5.5f,b.id,rocks)
                    return
                }
                val f=1f-u;val radius=if(b.kind==27)96f else 48f;val rr=radius*(.12f+.88f*u);glowSpot(c,b.x,b.y,rr,alpha(0xffffb35e.toInt(),f*.72f));solid(alpha(0xffffe0a0.toInt(),f));p.style=Paint.Style.STROKE;p.strokeWidth=2f+5f*f;c.drawCircle(b.x,b.y,rr,p);p.style=Paint.Style.FILL;for(j in 0..11){val angle=j*PI/6+b.id*.3f;val xx=b.x+cos(angle).toFloat()*rr;val yy=b.y+sin(angle).toFloat()*rr+u*u*16f;dot(c,xx,yy,2f+5f*f,alpha(if(j%3==0)0xfffff2c4.toInt()else 0xffe98a52.toInt(),f));if(j%2==0)line(c,xx,yy,b.x+cos(angle).toFloat()*rr*.76f,b.y+sin(angle).toFloat()*rr*.76f,alpha(0xffffcc83.toInt(),f),2f)}}
            26->waterImpact(c,b.x,b.y,(1-b.ttl/.38f).coerceIn(0f,1f))
            25->{val f=(b.ttl/.38f).coerceIn(0f,1f);val col=gems[b.color.coerceIn(0,5)];for(i in -2..2){val xx=b.x+i*(6f+18f*(1-f));val yy=b.y-8f-22f*(1-f)+abs(i)*3f;line(c,xx,yy,xx+i*3f,yy-5f,alpha(glow(col,.5f),f),2.6f)};solid(alpha(cream,f*.7f));p.style=Paint.Style.STROKE;p.strokeWidth=2f*f;c.drawOval(b.x-22f,b.y-8f,b.x+22f,b.y+8f,p);p.style=Paint.Style.FILL}
            23,24->{val age=(1-b.ttl/.38f).coerceIn(0f,1f);waterImpact(c,b.x,b.y,age);if(b.kind==24){val f=1-age;glowSpot(c,b.x,b.y-8f,12f+age*38f,alpha(0xffffc078.toInt(),f*.8f));for(i in 0..5){val ang=i*PI/3;val rr=8f+age*36f;val xx=b.x+cos(ang).toFloat()*rr;val yy=b.y-8f+sin(ang).toFloat()*rr;dot(c,xx,yy,3f*f+1f,alpha(cream,f))}}}
            22->{val f=(b.ttl/.38f).coerceIn(0f,1f);for(j in 0..7){val q=j*PI/4;val rr=32f+(1-f)*30f;val xx=b.x+cos(q).toFloat()*rr;val yy=b.y+sin(q).toFloat()*rr;dot(c,xx,yy,4f*f,alpha(0xffa5f2ff.toInt(),f))}}
            21->{val f=(b.ttl/.38f).coerceIn(0f,1f);solid(alpha(0xffa5f2ff.toInt(),f));p.style=Paint.Style.STROKE;p.strokeWidth=2f;c.drawCircle(b.x,b.y,42f+(1-f)*18f,p);p.style=Paint.Style.FILL;label(c,"SHIELD ENDED",b.x,b.y-49f,12f,alpha(Color.WHITE,f),true,true)}
            20->{val f=(b.ttl/.38f).coerceIn(0f,1f);glowSpot(c,b.x,b.y,25f,alpha(0xffa5f2ff.toInt(),f));for(j in 0..4){val angle=j*PI*2/5;val dx=cos(angle).toFloat();val dy=sin(angle).toFloat();val rr=10f+(1-f)*30f;line(c,b.x,b.y,b.x+dx*rr,b.y+dy*rr,alpha(0xffa5f2ff.toInt(),f),2.5f);dot(c,b.x+dx*rr,b.y+dy*rr,2f,alpha(Color.WHITE,f))}}
            0->explosion(c,b,onBoat)
            7->{if(b.ttl>.46f){gem(c,b.x,b.y,b.color,19f);return};val t=(1f-b.ttl/.46f).coerceIn(0f,1f);val f=1f-t
                val col=gems[b.color.coerceIn(0,5)]
                if(t<.18f){
                    val hit=t/.18f;c.save();c.scale(1f+.12f*hit,1f-.19f*hit,b.x,b.y);gem(c,b.x,b.y,b.color,19f);c.restore()
                    glowSpot(c,b.x,b.y,21f,alpha(glow(col,.5f),.25f*(1f-hit)))
                    bez(c,alpha(0xfff8ffff.toInt(),hit),1.8f){moveTo(b.x-2f,b.y-18f);lineTo(b.x-4f,b.y-10f);lineTo(b.x+2f,b.y-1f);lineTo(b.x+4f,b.y+10f);lineTo(b.x,b.y+18f)}
                    bez(c,alpha(Color.WHITE,hit),1.8f){moveTo(b.x-17f,b.y);lineTo(b.x-8f,b.y+2f);lineTo(b.x+2f,b.y-1f);lineTo(b.x+10f,b.y-3f);lineTo(b.x+17f,b.y)}
                }else{
                    val u=(t-.18f)/.82f;val pieces=tileShards[b.color.coerceIn(0,5)]
                    for(i in 0..3){val sx=if(i==0||i==3)-1f else 1f;val sy=if(i<2)-1f else 1f
                        val dx=sx*(2f+u*(22f+i*2f)+sin(b.id*.71f+i)*u*5f)
                        val dy=sy*(1f+u*16f)+u*u*35f
                        c.save();c.translate(b.x+dx,b.y+dy);c.rotate(sx*(u*68f+i*u*9f))
                        image(c,pieces[i],-19f,-19f,19f,19f,(255f*(1f-u*.9f)).toInt().coerceIn(0,255));c.restore()
                    }
                    if(u<.55f){solid(alpha(glow(col,.45f),(1f-u/.55f)*.65f));p.style=Paint.Style.STROKE;p.strokeWidth=2f*(1f-u)+.6f;c.drawCircle(b.x,b.y,15f+u*32f,p);p.style=Paint.Style.FILL}
                    for(i in 0..2){val angle=i*2f*PI/3+b.x*.07;val d=10f+29f*u;dot(c,b.x+cos(angle).toFloat()*d,b.y+sin(angle).toFloat()*d+u*u*20f,2.1f*f,alpha(glow(col,.4f),f))}
                }
            }
            1->{val f=(b.ttl/.38f).coerceIn(0f,1f);val col=gems[b.color.coerceIn(0,5)];solid(alpha(col,f*.8f));p.style=Paint.Style.STROKE;p.strokeWidth=4f*f;c.drawCircle(b.x,b.y,10f+12f*(1-f),p);p.style=Paint.Style.FILL;dot(c,b.x,b.y,7f*f,alpha(Color.WHITE,f*.7f))}
            2->{val f=(b.ttl/.55f).coerceIn(0f,1f)
                if(blast(c,b.x,b.y,1f-f,BOMB_RADIUS)){
                    // One round thump: white flash, a ring at the real blast radius, black casing.
                    val u=1f-f;if(u<.18f)dot(c,b.x,b.y,40f*(1f-u*2f),alpha(Color.WHITE,.85f*(1f-u/.18f)))
                    solid(alpha(0xffffcd78.toInt(),f));p.style=Paint.Style.STROKE;p.strokeWidth=5f*f;c.drawCircle(b.x,b.y,BOMB_RADIUS*(.35f+.65f*min(1f,u*1.7f)),p);p.style=Paint.Style.FILL
                    chunks(c,b.x,b.y,u,6,BOMB_RADIUS,46f,4f,b.id,embers);return
                }
                for(j in 0..7){val a=j*PI/4;val rr=10f+(1-f)*55f;val xx=b.x+cos(a).toFloat()*rr;val yy=b.y+sin(a).toFloat()*rr;dot(c,xx,yy,4f*f,alpha(cream,f))};val radius=12f+(1-f)*BOMB_RADIUS;solid(alpha(0xffffcd78.toInt(),f));p.style=Paint.Style.STROKE;p.strokeWidth=5f*f;c.drawCircle(b.x,b.y,radius,p);p.style=Paint.Style.FILL;glowSpot(c,b.x,b.y,32f+35f*(1-f),alpha(0xffffa657.toInt(),f*.7f))}
            3->waterImpact(c,b.x,b.y,(1-b.ttl/.38f).coerceIn(0f,1f))
            8->{val f=(b.ttl/.38f).coerceIn(0f,1f);for(j in -2..2)line(c,b.x+j*3f,b.y,b.x+j*13f*(1-f),b.y-18f*(1-f),alpha(gold,f),2f)}
            10->waterImpact(c,b.x,b.y,(1-b.ttl/.38f).coerceIn(0f,1f))
            12,13,14->{val f=(b.ttl/.7f).coerceIn(0f,1f);val color=itemColor(if(b.kind==12)3 else 4);if(b.kind==14){for(j in 0..5){val ang=j*PI/3;val rr=22f+(1-f)*35f;val xx=b.x+cos(ang).toFloat()*rr;val yy=b.y+sin(ang).toFloat()*rr;path(c,poly(xx,yy-5f,xx+4f,yy+3f,xx-4f,yy+3f),alpha(color,f))}};solid(alpha(color,f));p.style=Paint.Style.STROKE;p.strokeWidth=3f;c.drawCircle(b.x,b.y,25f+(1-f)*30f,p);p.style=Paint.Style.FILL;c.save();c.translate(b.x,b.y-38f);ability(c,0f,0f,if(b.kind==12)3 else 4,true);c.restore()}
            11->{val f=(b.ttl/.38f).coerceIn(0f,1f);label(c,"SHOT ESCAPED!",b.x,b.y-38f,19f,alpha(cream,f),true,true);line(c,b.x,b.y-30f,b.x,b.y-10f,alpha(0xffffb16e.toInt(),f),3f)}
            9->{val f=(b.ttl/.38f).coerceIn(0f,1f);label(c,"!",b.x,b.y-17f-12f*(1-f),20f,alpha(cream,f),true,true)}
            4,5,6->{val f=(b.ttl/.7f).coerceIn(0f,1f);val col=when(b.kind){4->0xff77e4ff.toInt();5->0xff9aef9a.toInt();else->itemColor(b.color)}
                solid(alpha(col,f*.8f));p.style=Paint.Style.STROKE;p.strokeWidth=3f*f;c.drawOval(b.x-18f-(1-f)*34f,b.y-7f-(1-f)*12f,b.x+18f+(1-f)*34f,b.y+7f+(1-f)*12f,p);p.style=Paint.Style.FILL
                if(b.kind==5)for(j in 0..2){val xx=b.x+(j-1)*19f;val yy=b.y-20f-(1-f)*34f-j*7f;line(c,xx-5f,yy,xx+5f,yy,alpha(col,f),3f);line(c,xx,yy-5f,xx,yy+5f,alpha(col,f),3f)}
            }
        }
    }

    fun character(c:Canvas,side:Int,x:Float,y:Float,aim:Float,ammo:Int,time:Float,zoom:Float=1f,hit:Boolean=false,charge:Float=0f,recoil:Float=0f,lean:Float=0f,hitPulse:Float=0f,bomb:Boolean=false,motion:CaptainMotion?=null,panic:Float=0f,characterId:Int=side,lightning:Boolean=false,barrelScale:Float=1f,weaponKind:Int=if(lightning)5 else if(bomb)0 else 14,afloat:Boolean=true){
        c.save();c.translate(x,y);c.scale(zoom,zoom)
        val tilt=motion?.tilt?:0f;val heave=motion?.heave?:sin(time*2.1f+side)*.8f
        val pose=motion?.pose?:0;val reaction=motion?.reaction?:0f
        val blink=(time+side*1.31f)%4.7f in 4.5f..4.69f
        val face=when{pose==8->7;pose==9->6;pose==4->3;pose==6||pose==5->2;pose==2->4;pose==3->5;hit->3;panic>.35f->6;blink->1;else->0}
        val custom=hasCustomCaptain(characterId)
        val boatBack=if(custom)boatArt(characterId,false) else null
        val boatFront=if(custom)boatArt(characterId,true) else null
        val useAsset=boatBack!=null&&boatFront!=null&&characterSheet(characterId)!=null
        // The painted crew only looks right; in a match the right-hand captain faces the rival.
        val mirror=useAsset&&motion!=null&&side==1
        if(afloat){
            oval(c,-38f,8f,76f,11f,0x4423425c)
            // Broken, darkened reflection: the hull again, squashed, in three drifting slices.
            if(boatFront!=null)for(i in 0..2){c.save();c.clipRect(-70f,9f+i*6f,70f,14.4f+i*6f);c.translate(sin(time*2.3f+i*1.9f)*(1.2f+i),0f);c.scale(1f,-.5f,0f,8f);image(c,boatFront,-64f,-48f,64f,32f,72-i*18);c.restore()}
        }
        c.save();c.translate(0f,heave);c.rotate(tilt,0f,-9f)
        if(useAsset&&boatBack!=null&&boatFront!=null){
            image(c,boatBack,-64f,-48f,64f,32f)
            captainLayer(c,characterId,stance(characterId,side,aim,mirror,time,motion!=null)+brace(aim,charge,recoil,pose,panic,time),-25f,(motion?.bodyLean?:-lean*2f),face,pose,time,reaction,true,mirror,if(motion!=null)side else -1,charge,panic)
            image(c,boatFront,-64f,-48f,64f,32f)
        }else{
            boatLayer(c,characterId,0f,0f)
            captainLayer(c,characterId,0f,-25f,(motion?.bodyLean?:-lean*2f),face,pose,time,reaction,false)
        }
        c.restore()
        if(useAsset&&afloat){
            val lip=assets.getSized("water/water_boat_lip_foam.png",256,64)
            if(lip!=null)image(c,lip,-64f,-8f,64f,24f)
        }
        // The launcher pivot is never translated by cosmetic hull/body springs.
        c.save();c.translate(0f,-FlightPhysics.PIVOT);c.rotate(-aim);c.scale(barrelScale.coerceIn(0f,1f),1f)
        val kick=if(charge>0f||pose==2)0f else recoil*4f
        val ammoColor=if(weaponKind==5)0xffa5f2ff.toInt()else if(weaponKind==12)0xffee8b72.toInt()else if(weaponKind==0||weaponKind==6)0xffffbb65.toInt()else gems[ammo.coerceIn(0,5)]
        c.save();if(barrelScale<.999f)c.clipRect(-16f,-24f,FlightPhysics.MUZZLE,24f)
        val weapon=weaponBitmap(weaponKind)
        if(weapon!=null){
            c.save();if(mirror)c.scale(1f,-1f)
            image(c,weapon,-24f-kick,-20f,40f-kick,20f)
            // The loaded color glows inside the painted porthole.
            if(weaponKind==14){dot(c,6.5f-kick,1.5f,5.2f,ink);dot(c,6.5f-kick,1.5f,4.5f,ammoColor);dot(c,5.2f-kick,if(mirror)2.8f else .2f,1.2f,Color.WHITE)}
            c.restore()
        }else{
            image(c,art031("launcher_"+weaponKind),-8f-kick,-14f,FlightPhysics.MUZZLE-kick,14f)
            if(weaponKind==14){dot(c,15f-kick,-2f,6f,ink);dot(c,15f-kick,-2f,4.4f,ammoColor);dot(c,13.8f-kick,-3.3f,1.2f,Color.WHITE)}
        }
        if(charge>0f){glowSpot(c,FlightPhysics.MUZZLE,0f,7f+charge*9f,alpha(ammoColor,.65f));dot(c,FlightPhysics.MUZZLE,0f,2.5f+charge*2.4f,0xcaffffff.toInt())}
        if(recoil>.12f){
            val flash=assets.getSized("fx/muzzle_flash_sheet.png",512,128)
            if(flash!=null){
                val frame=((1f-recoil.coerceIn(0f,1f))*4f).toInt().coerceIn(0,3)
                solid(Color.WHITE)
                assets.drawFrame(c,flash,frame,128,128,27f,-32f,91f,32f,p)
            }else{
                glowSpot(c,38f,0f,14f*recoil+6f,alpha(0xffffb346.toInt(),recoil));path(c,poly(33f,-4f,43f,-9f,41f,-3f,53f,0f,41f,3f,43f,9f,33f,4f),alpha(0xffffe4a0.toInt(),recoil))
            }
        }
        c.restore()
        c.restore();c.restore()
    }
    // Authored vector assets share their source paths with the offline art sheet.
    // Cached, original character faces: fox Pip and ghost Boo.
    private val heads by lazy {Array(Captains.names.size){side->Array(8){face->Bitmap.createBitmap(140,140,Bitmap.Config.ARGB_8888).also{bitmap->
        val c=Canvas(bitmap);c.translate(70f,70f);c.scale(2f,2f)
        val dark=0xff253340.toInt();val fox=0xffe98a52.toInt();val milk=0xffffecd5.toInt();val mist=0xffc7e4dc.toInt()
        if(side==0){
            path(c,poly(-25f,-10f,-28f,-33f,-7f,-20f,8f,-20f,28f,-33f,26f,-8f),fox,dark,2.4f)
            path(c,poly(-24f,-28f,-12f,-19f,-23f,-15f),0xffb95c62.toInt());path(c,poly(24f,-28f,12f,-19f,23f,-15f),0xffb95c62.toInt())
            path(c,Path().apply{moveTo(-27f,-12f);quadTo(-32f,9f,-17f,23f);quadTo(0f,34f,17f,23f);quadTo(32f,9f,27f,-12f);quadTo(0f,-30f,-27f,-12f);close()},fox,dark,2.5f)
            path(c,Path().apply{moveTo(-28f,6f);quadTo(-13f,0f,0f,15f);quadTo(13f,0f,28f,6f);quadTo(24f,29f,0f,29f);quadTo(-24f,29f,-28f,6f);close()},milk)
            path(c,poly(-4f,13f,4f,13f,0f,17f),dark)
        }else if(side==1){
            path(c,Path().apply{moveTo(-28f,15f);lineTo(-28f,-4f);cubicTo(-28f,-36f,28f,-36f,28f,-4f);lineTo(28f,20f);quadTo(20f,32f,10f,23f);quadTo(0f,34f,-10f,23f);quadTo(-23f,32f,-28f,15f);close()},mist,dark,2.5f)
            path(c,Path().apply{moveTo(-22f,-13f);quadTo(-19f,-25f,-7f,-26f);quadTo(-14f,-19f,-15f,-12f);close()},0xfff3fff2.toInt())
            path(c,poly(-20f,-23f,-10f,-36f,8f,-28f,17f,-18f),0xff397e83.toInt(),dark,2f)
            line(c,-24f,-18f,20f,-16f,dark,4f)
        }else when(side){
            2->{path(c,poly(-28f,-5f,-27f,-33f,-7f,-19f,9f,-19f,27f,-33f,29f,-4f),0xffd2a4c7.toInt(),dark,2.5f);ellipse(c,-29f,-22f,58f,51f,0xffd2a4c7.toInt(),dark);oval(c,-13f,10f,26f,17f,milk);for(sign in -1..1 step 2)for(k in 0..1)line(c,sign*19f,12f+k*5,sign*31f,8f+k*8,dark,1.4f)}
            3->{for(k in 0..3){val xx=-24f+k*14f;path(c,poly(xx,-18f,xx+7f,-33f,xx+15f,-18f),0xffe6ba71.toInt(),dark,2f)};ellipse(c,-29f,-23f,58f,54f,0xff8fc985.toInt(),dark);oval(c,-23f,11f,46f,18f,0xffe9e9b0.toInt());dot(c,-7f,17f,1.8f,dark);dot(c,7f,17f,1.8f,dark)}
            4->{ellipse(c,-29f,-30f,58f,60f,0xff354d65.toInt(),dark);ellipse(c,-23f,-16f,46f,44f,0xfff7f0d9.toInt(),dark);path(c,poly(-8f,12f,8f,12f,0f,21f),0xffedb45f.toInt(),dark,1.5f);line(c,-19f,-23f,18f,-23f,0xff91baca.toInt(),5f)}
            6->{val fur=0xff4b5664.toInt();path(c,Path().apply{moveTo(-26f,-8f);quadTo(-32f,-33f,-25f,-32f);lineTo(-9f,-23f);quadTo(0f,-27f,9f,-23f);lineTo(25f,-32f);quadTo(32f,-33f,26f,-8f);cubicTo(40f,25f,16f,31f,0f,31f);cubicTo(-16f,31f,-40f,25f,-26f,-8f);close()},fur,dark,2.6f);path(c,poly(-24f,-28f,-13f,-22f,-24f,-17f),0xffc2919f.toInt());path(c,poly(24f,-28f,13f,-22f,24f,-17f),0xffc2919f.toInt());oval(c,-18f,-19f,15f,5f,0xff697583.toInt());oval(c,-10f,9f,20f,12f,0xff5b6876.toInt());dot(c,0f,10f,2.5f,0xffd6a5a9.toInt())}
            7->{ellipse(c,-29f,-26f,58f,56f,0xffffd66b.toInt(),dark);path(c,Path().apply{moveTo(-5f,-25f);quadTo(-8f,-36f,3f,-29f);quadTo(14f,-35f,12f,-24f);close()},0xffffd66b.toInt(),dark,2f);oval(c,-10f,8f,20f,13f,0xffe99b4b.toInt());line(c,-7f,15f,7f,15f,0xffb7713a.toInt(),1.5f)}
            8->{path(c,Path().apply{moveTo(-28f,14f);lineTo(-28f,-5f);cubicTo(-30f,-36f,30f,-36f,28f,-5f);lineTo(28f,14f);quadTo(25f,29f,14f,22f);quadTo(7f,34f,0f,23f);quadTo(-7f,34f,-14f,22f);quadTo(-25f,29f,-28f,14f);close()},0xffb59ad8.toInt(),dark,2.6f);oval(c,-20f,-21f,13f,8f,0xffd5c3ee.toInt())}
            9->{ellipse(c,-30f,-25f,60f,55f,0xffe4e6ed.toInt(),dark);oval(c,-16f,8f,32f,17f,0xfffaf2e6.toInt());dot(c,0f,11f,3f,dark);for(sign in -1..1 step 2){dot(c,sign*10f,17f,1.3f,0xffa5a9b5.toInt());dot(c,sign*15f,15f,1.3f,0xffa5a9b5.toInt())}}
            else->{ellipse(c,-26f,-20f,52f,51f,0xffeac1a0.toInt(),dark);path(c,poly(-28f,-13f,-26f,-32f,-9f,-19f,-3f,-36f,10f,-28f,27f,-33f,30f,-13f),0xff655781.toInt(),dark,2f);path(c,poly(-32f,-13f,-16f,-23f,-6f,-35f,19f,-27f,17f,-15f,32f,-13f,20f,-7f,-23f,-7f),0xff76609a.toInt(),dark,2f);dot(c,6f,-21f,3f,0xffffd87b.toInt())}
        }
        val eyesY=if(side==0)1f else 0f
        for(sign in -1..1 step 2){
            val ex=sign*10f
            if(side==6){val eye=0xfffff0ca.toInt();if(face==1||face==2)line(c,ex-3f,eyesY,ex+3f,eyesY,eye,2.5f)else {oval(c,ex-4f,eyesY-5f,8f,10f,eye);oval(c,ex-2f,eyesY-3f,4f,7f,dark);dot(c,ex-1.2f,eyesY-2f,1.1f,Color.WHITE)};oval(c,ex-4f+sign*5f,eyesY+9f,7f,3f,0xffad8794.toInt());continue}
            if(face==1||face==2){bez(c,dark,2.5f){moveTo(ex-4f,eyesY+1f);quadTo(ex,eyesY-4f,ex+4f,eyesY+1f)}}
            else if(face==3||face==4){line(c,ex-4f,eyesY-5f,ex+4f,eyesY-3f,dark,2.2f);rect(c,ex-2f,eyesY,4f,7f,dark,1.7f)}
            else if(side==1||side in 7..9){oval(c,ex-5f,eyesY-6f,10f,13f,0xfffff5df.toInt());oval(c,ex-3.5f,eyesY-4f,7f,9f,dark);dot(c,ex-1.6f,eyesY-2.6f,1.3f,Color.WHITE)}else{oval(c,ex-3.8f,eyesY-4.8f,7.6f,10f,dark);dot(c,ex-1.4f,eyesY-2.8f,1.1f,0xfff8ead2.toInt())}
            oval(c,ex-5f+sign*5f,eyesY+9f,9f,4f,if(side==1)0xffb5cfc4.toInt()else 0xffe99d96.toInt())
        }
        val my=if(side==0)19f else if(side==9)19f else 13f
        if(side==6){bez(c,0xfff6d5bd.toInt(),1.5f){moveTo(-3f,my);quadTo(0f,my+3f,3f,my)}}else if(side!=7)when(face){2,5->bez(c,dark,2f){moveTo(-6f,my);quadTo(0f,my+6f,6f,my)};6,7->bez(c,dark,1.7f){moveTo(-3f,my+1f);quadTo(0f,my-1f,3f,my+1f)};3->bez(c,dark,2f){moveTo(-4f,my+3f);quadTo(0f,my-2f,4f,my+3f)};else->line(c,-2f,my,2f,my,dark,1.7f)}
    }}}}
    private fun boatLayer(c:Canvas,side:Int,x:Float,y:Float){
        c.save();c.translate(x,y)
        val newIndex=newCrew.indexOf(side)
        if(newIndex>=0){image(c,art031("boat_"+newIndex),-49f,-28f,49f,29f);c.restore();return}
        val dark=0xff273b45.toInt();val hull=intArrayOf(0xffce6750.toInt(),0xff3f9290.toInt(),0xffa775ae.toInt(),0xff77a55f.toInt(),0xff4878b3.toInt(),0xff785c98.toInt(),0xff55748c.toInt(),0xffe6a14a.toInt(),0xff9273ba.toInt(),0xff6ba5ae.toInt())[side.coerceIn(0,Captains.names.lastIndex)];val trim=0xfff6d29a.toInt()
        path(c,Path().apply{moveTo(-49f,-13f);lineTo(49f,-13f);quadTo(46f,12f,31f,19f);quadTo(0f,27f,-33f,17f);quadTo(-45f,8f,-49f,-13f);close()},hull,dark,2.8f)
        path(c,Path().apply{moveTo(-43f,5f);quadTo(0f,17f,43f,5f);quadTo(36f,19f,25f,21f);quadTo(0f,27f,-25f,21f);quadTo(-36f,18f,-43f,5f);close()},shade(hull,.75f))
        rect(c,-49f,-16f,98f,7f,dark,3f);rect(c,-47f,-15f,94f,4f,trim,2f)
        when(side){
            0->{path(c,poly(-43f,-8f,-33f,-19f,-23f,-8f),trim,dark,1.8f);for(i in -1..1){val xx=i*24f;dot(c,xx,2f,5f,dark);dot(c,xx,2f,3.2f,trim)}}
            1->{for(i in -2..2){val xx=i*16f;bez(c,trim,2f){moveTo(xx-6f,3f);quadTo(xx,-3f,xx+6f,3f)}};oval(c,-8f,-7f,16f,15f,0xffc7e4dc.toInt());dot(c,-3f,-1f,1.5f,dark);dot(c,3f,-1f,1.5f,dark)}
            2->{rect(c,-34f,-8f,68f,15f,shade(hull,.8f),4f);dot(c,0f,0f,7f,trim);for(i in 0..3){val ang=i*PI/2;dot(c,cos(ang).toFloat()*10f,sin(ang).toFloat()*7f,3f,trim)}}
            3->{for(i in -2..2){val xx=i*15f;path(c,poly(xx-5f,6f,xx,-2f,xx+5f,6f),trim,dark,1.1f)}}
            4->{path(c,poly(-44f,-10f,-30f,-20f,-18f,-10f,18f,-10f,30f,-20f,44f,-10f),0xffb5dce7.toInt(),dark,1.7f);rect(c,-22f,-2f,44f,8f,0xffc8eef3.toInt(),3f)}
            else->{for(i in -1..1){val xx=i*25f;path(c,poly(xx,-7f,xx+2f,-1f,xx+8f,0f,xx+3f,4f,xx+4f,10f,xx,6f,xx-4f,10f,xx-3f,4f,xx-8f,0f,xx-2f,-1f),trim)}}
        }
        line(c,-35f,12f,30f,12f,shade(hull,.8f),1.6f);c.restore()
    }
    /** Lean away from the muzzle as power builds, get shoved back by the shot, tremble when flooded. */
    private fun brace(aim:Float,charge:Float,recoil:Float,pose:Int,panic:Float,time:Float):Float{
        val away=-cos(aim*PI.toFloat()/180f)
        return away*(charge.coerceIn(0f,1f)*1.6f+(if(pose==3)recoil*2f else 0f))+(if(panic>0f)sin(time*38f)*panic*.7f else 0f)
    }
    // Per side: the key pose on screen, the one it replaced, and when. Used for a short dissolve.
    private val shownFrame=IntArray(2);private val oldFrame=IntArray(2);private val changedAt=FloatArray(2){-1f}
    private val stanceX=FloatArray(2)
    private val stanceAt=FloatArray(2)
    // Half-widths of the drawn busts. Drawn size plus step stays within 2 units of the 36-unit reach of
    // the Build 121 captains, so the art does not promise hits outside the 28-unit hit box.
    private val bustHalf=floatArrayOf(28f,28f,31f,33f,30f,29f,28f,31f,34f,31f)
    /** Cosmetic step around the fixed launcher so the barrel covers less of the face. */
    private fun stance(id:Int,side:Int,aim:Float,mirror:Boolean,time:Float,live:Boolean):Float{
        val q=((abs(cos(aim*PI.toFloat()/180f))-.22f)/.2f).coerceIn(0f,1f)
        val reach=(36f-bustHalf[id.coerceIn(0,9)]*1.08f).coerceIn(0f,6f)
        val target=reach*(1f-2f*q*q*(3f-2f*q))*(if(mirror)-1f else 1f)
        val i=side.coerceIn(0,1);val dt=time-stanceAt[i];stanceAt[i]=time
        stanceX[i]=if(!live||dt<0f||dt>.25f)target else stanceX[i]+(target-stanceX[i])*(1f-exp(-dt*14f))
        return stanceX[i]
    }
    private fun captainFrame(face:Int)=when(face){2->3;3,6,7->2;4,5->1;else->0}
    private fun captainLayer(c:Canvas,side:Int,x:Float,y:Float,tilt:Float,face:Int,pose:Int,time:Float,reaction:Float,useAsset:Boolean,mirror:Boolean=false,live:Int=-1,charge:Float=0f,panic:Float=0f){
        c.save();c.translate(x,y);c.rotate(tilt)
        if(useAsset){
            val sheet=characterSheet(side)
            if(sheet!=null){
                val q=if(pose==6)1f+.045f*sin(time*13f)else if(pose==7)1f+.045f*sin(time*19f)else 1f
                val bob=if(pose==6)sin(time*12f)*2.5f else sin(time*2.7f)*.7f-panic*abs(sin(time*9f))*1.6f
                // A short squash on fire, hit, repair and cheer softens the cut between key poses.
                val pop=if(pose in 3..6)1f+.04f*reaction.coerceIn(0f,1f)else 1f
                val breath=1f+.012f*sin(time*2.7f)-.05f*charge.coerceIn(0f,1f) // sinks into the shot while charging
                c.save();c.scale((if(mirror)-1f else 1f)*pop/q/breath,q/pop*breath,0f,12f)
                solid(Color.WHITE)
                val frame=captainFrame(face)
                if(live in 0..1){
                    if(frame!=shownFrame[live]){oldFrame[live]=shownFrame[live];shownFrame[live]=frame;changedAt[live]=time}
                    val f=(time-changedAt[live])/.09f
                    // The old pose fades over the new one, so the figure never turns see-through.
                    if(f in 0f..1f&&changedAt[live]>=0f){assets.drawFrame(c,sheet,frame,192,192,-42.1f,-67.8f+bob,42.1f,16.4f+bob,p);assets.drawFrame(c,sheet,oldFrame[live],192,192,-42.1f,-67.8f+bob,42.1f,16.4f+bob,p,(255*(1f-f)).toInt());c.restore();c.restore();return}
                }
                // Feet of the bust sit behind the front gunwale instead of floating above it.
                assets.drawFrame(c,sheet,frame,192,192,-42.1f,-67.8f+bob,42.1f,16.4f+bob,p)
                c.restore();c.restore();return
            }
        }
        if(side in newCrew){crew031(c,side,face,pose,time,reaction);c.restore();return}
        val fur=intArrayOf(0xffe98a52.toInt(),0xffc7e4dc.toInt(),0xffd2a4c7.toInt(),0xff8fc985.toInt(),0xff354d65.toInt(),0xffeac1a0.toInt(),0xff48505f.toInt(),0xffffd66b.toInt(),0xffb59ad8.toInt(),0xffe4e6ed.toInt())[side.coerceIn(0,Captains.names.lastIndex)];val pale=0xffffecd5.toInt()
        when(side){
            0->{path(c,Path().apply{moveTo(13f,-3f);quadTo(39f,-12f,34f,9f);quadTo(24f,20f,10f,9f);close()},fur,ink,2f);oval(c,26f,-4f,10f,10f,pale);ellipse(c,-17f,-21f,34f,33f,fur);oval(c,-10f,-11f,20f,19f,pale)}
            1->{path(c,Path().apply{moveTo(-18f,-22f);quadTo(-26f,5f,-17f,10f);quadTo(-9f,16f,0f,8f);quadTo(9f,16f,17f,10f);quadTo(26f,5f,18f,-22f);close()},fur,ink,2f)}
            2->{bez(c,ink,7f){moveTo(12f,3f);quadTo(39f,-8f,30f,-20f)};bez(c,fur,4f){moveTo(12f,3f);quadTo(39f,-8f,30f,-20f)};ellipse(c,-17f,-21f,34f,33f,fur);oval(c,-10f,-11f,20f,19f,pale)}
            3->{path(c,poly(13f,-8f,33f,0f,13f,12f),fur,ink,2f);ellipse(c,-20f,-20f,40f,32f,fur);oval(c,-12f,-9f,24f,17f,0xffe6e5ad.toInt())}
            4->{ellipse(c,-19f,-24f,38f,37f,fur);oval(c,-12f,-16f,24f,26f,pale);oval(c,-17f,8f,14f,5f,0xffedb45f.toInt());oval(c,3f,8f,14f,5f,0xffedb45f.toInt())}
            6,7,8,9->{ellipse(c,-20f,-23f,40f,36f,fur,ink);if(side==9)oval(c,-14f,-10f,28f,18f,0xfffaf2e6.toInt());if(side==8)for(k in -2..2)oval(c,k*8f-5f,5f,11f,11f,fur)}
            else->{path(c,poly(-13f,-22f,13f,-22f,23f,10f,-23f,10f),0xff776099.toInt(),ink,2f);dot(c,0f,-9f,3f,0xffffd87b.toInt())}
        }
        rect(c,-17f,-18f,34f,6f,if(side==0)0xff467d83.toInt()else 0xffd49a59.toInt(),3f)
        for(sign in -1..1 step 2){
            val wave=when(pose){6->sin(time*18f+sign)*8f-14f;7->sin(time*20f+sign)*15f-10f;3->reaction*7f;1->sign*tilt;else->0f}
            val ex=sign*20f;val ey=-7f+wave
            line(c,sign*10f,-11f,ex,ey,0xff4b4547.toInt(),10f);line(c,sign*10f,-11f,ex,ey,fur,7f)
            line(c,ex,ey,sign*25f,ey-5f,fur,7f);dot(c,sign*25f,ey-5f,4.3f,pale)
        }
        val hy=-29f+if(pose==6)sin(time*12f)*2.5f else if(pose==7)sin(time*19f)*4f else sin(time*2.7f)*.8f;bitmapRect.set(-35f,hy-35f,35f,hy+35f);solid(Color.WHITE);c.drawBitmap(heads[side][face.coerceIn(0,7)],null,bitmapRect,p);c.restore()
    }
    fun sinking(c:Canvas,side:Int,b:Boat,time:Float,motion:CaptainMotion,age:Float=b.lifeTime,water:Float=b.water){
        if(b.phase==LifePhase.ELIMINATED||b.phase==LifePhase.ALIVE)return
        val t=(age/SinkingMotion.SUBMERGE).coerceIn(0f,1f)
        val fade=1f-(age/SinkingMotion.DURATION).coerceIn(0f,1f)
        val custom=hasCustomCaptain(b.characterId)
        val boatBack=if(custom)boatArt(b.characterId,false) else null
        val boatFront=if(custom)boatArt(b.characterId,true) else null
        val useAsset=boatBack!=null&&boatFront!=null&&characterSheet(b.characterId)!=null
        if(b.phase==LifePhase.SINKING){
            val impact=exp(-age*10f)
            val hullDepth=106f*t*t
            val hullTilt=(if(b.deathCause==2)-1f else 1f)*(sin(age*3f)*3f*(1-t)+16f*t)
            val bodyDepth=122f*((t-.20f)/.80f).coerceIn(0f,1f).pow(2)
            val slip=sin(t*PI.toFloat())*(8f)
            c.save();c.clipRect(side*500f,43f,(side+1)*500f,water+1f)
            // Existing wooden hull and cannon are a separate animated assembly.
            c.save();c.translate(b.x,water+hullDepth+impact*6f);c.rotate(hullTilt)
            if(useAsset&&boatBack!=null&&boatFront!=null){
                image(c,boatBack,-64f,-48f,64f,32f)
                c.restore()
                c.save();c.translate(b.x+slip,water-28f+bodyDepth-impact*10f);c.rotate(-hullTilt*.3f)
                captainLayer(c,b.characterId,0f,0f,0f,if(t<.35f)6 else 7,7,age,1f,true,side==1)
                c.restore()
                c.save();c.translate(b.x,water+hullDepth+impact*6f);c.rotate(hullTilt)
                image(c,boatFront,-64f,-48f,64f,32f)
            }else boatLayer(c,b.characterId,0f,0f)
            c.save();c.translate(4f,-17f);c.rotate(-b.aim+age*35f)
            val sunkWeapon=weaponBitmap(14)
            if(sunkWeapon!=null){if(side==1)c.scale(1f,-1f);image(c,sunkWeapon,-24f,-20f,40f,20f)}else image(c,art031("launcher_14"),-8f,-14f,35f,14f)
            c.restore()
            // Flooding over the gunwale progresses independently of the hull.
            oval(c,-39f,-11f,78f,12f+t*9f,0xb85bb9c8.toInt())
            for(i in -2..2)line(c,i*14f,-10f,i*14f+7f,-10f+sin(age*15f+i)*3f,0xffb3e5e0.toInt(),2f)
            c.restore()
            if(!useAsset){
                c.save();c.translate(b.x+slip,water-28f+bodyDepth-impact*10f);c.rotate(-hullTilt*.3f)
                captainLayer(c,b.characterId,0f,0f,0f,if(t<.35f)6 else 7,7,age,1f,false)
                c.restore()
            }
            c.restore()
            // Fatal contact star, then splash droplets driven by elapsed time.
            if(age<.28f){val yy=water-78f;for(i in 0..5){val ang=i*PI/3;val rr=14f+age*60f;line(c,b.x+cos(ang).toFloat()*rr,yy+sin(ang).toFloat()*rr,b.x+cos(ang).toFloat()*(rr+8f),yy+sin(ang).toFloat()*(rr+8f),alpha(gold,1f-age/.28f),3f)}}
            for(i in 0..5){val q=(age*2.7f+i*.17f)%1f;val dir=if(i%2==0)-1 else 1;dot(c,b.x+dir*(18f+q*34f),water-4f-4f*q*(1f-q)*35f,2.8f*(1f-q)+1f,alpha(0xffc7fff5.toInt(),fade))}
        }
        for(i in 0..2){val spread=24f+age*19f+i*12f;solid(alpha(0xffcbfff3.toInt(),fade*.55f));p.style=Paint.Style.STROKE;p.strokeWidth=2f;c.drawOval(b.x-spread,water-4f-i*2f,b.x+spread,water+4f+i*3f,p);p.style=Paint.Style.FILL}
        for(i in 0..4){val u=(age*1.5f+i*.21f)%1f;dot(c,b.x+(i-2)*9f,water+18f*(1f-u),2f+(i%3)*.65f,alpha(0xffddfff8.toInt(),fade*(1f-u)*.7f))}
    }

    fun shield(c:Canvas,x:Float,water:Float,time:Float,hits:Int=2){
        val color=if(hits>1)0xff88e5ef.toInt()else 0xffffc27a.toInt();val fade=if(time<2f).55f+.4f*abs(sin(time*8f))else .95f
        glowSpot(c,x,water-38f,59f,alpha(color,.21f));solid(alpha(color,.11f));c.drawOval(x-56f,water-96f,x+56f,water+24f,p)
        solid(alpha(color,fade*.9f));p.style=Paint.Style.STROKE;p.strokeWidth=3.1f;c.drawOval(x-56f,water-96f,x+56f,water+24f,p)
        p.strokeWidth=1.5f;p.color=alpha(Color.WHITE,fade*.65f);c.drawArc(x-51f,water-91f,x+51f,water+19f,208f,95f,false,p);p.style=Paint.Style.FILL
        if(hits==1){bez(c,alpha(color,fade),2f){moveTo(x+42f,water-75f);lineTo(x+30f,water-54f);lineTo(x+41f,water-46f);lineTo(x+31f,water-31f)}}
        for(i in 0..1){val xx=x-12f+i*24f;dot(c,xx,water-106f,7f,ink);dot(c,xx,water-106f,5f,if(i<hits)color else 0xff3d5969.toInt())}
        label(c,"SHIELD · "+ceil(time).toInt()+"s",x,water-119f,12f,color,true,true)
    }
    fun boatFeedback(c:Canvas,x:Float,y:Float,hit:Float,pickup:Float,damage:Int,item:Int=0){
        if(hit>0f){
            val age=1f-hit
            solid(alpha(0xffff9a79.toInt(),hit*.6f));p.style=Paint.Style.STROKE;p.strokeWidth=2.5f*hit
            c.drawOval(x-31f-age*23f,y-13f-age*7f,x+31f+age*23f,y+10f+age*7f,p);p.style=Paint.Style.FILL
            if(damage>0)label(c,"-$damage",x,y-77f-age*30f,18f+4f*hit,alpha(0xffffb1a2.toInt(),hit),true,true)
        }
        if(pickup>0f){
            val age=1f-pickup;val cy=y-63f-age*26f
            glowSpot(c,x,cy,20f+age*8f,alpha(0xffffde7c.toInt(),pickup*.55f))
            // The centralized reveal is drawn in the HUD layer.
        }
    }
    fun ammoBadge(c:Canvas,x:Float,y:Float,ammo:Int,next:Int){
        panel(c,x-49f,y-13f,98f,27f,8f)
        gem(c,x-34f,y,ammo,10.4f);label(c,"NOW",x-10f,y+4f,10f,Color.WHITE,true,true)
        gem(c,x+23f,y,next,7.8f);label(c,"NEXT",x+37f,y+4f,7f,0xffd0e3e7.toInt(),true)
    }
    fun itemColor(kind:Int)=Item.values().getOrNull(kind)?.color?:cream
    fun itemName(kind:Int)=if(kind==13)"METEOR"else Item.values().getOrNull(kind)?.title?:"?"
    fun supply(c:Canvas,x:Float,y:Float,kind:Int){
        if(kind<0){mysteryCrate(c,x,y);return}
        val well=assets.getSized("ui/well_9slice.png",64,64)
        if(well!=null){
            drawNine(c,well,x-17f,y-17f,x+17f,y+17f,insetWell)
        }else{
            rect(c,x-17f,y-17f,34f,34f,navy,7f)
            rect(c,x-15f,y-15f,30f,30f,0xffeac79a.toInt(),6f);rect(c,x-13f,y-13f,26f,26f,itemColor(kind),5f)
            rect(c,x-12f,y-12f,24f,24f,0xff29384b.toInt(),5f)
        }
        ability(c,x,y,kind,true)
        label(c,itemName(kind),x,y-21f,12f,itemColor(kind),true,true)
    }
    fun floatingItem(c:Canvas,d:Debris,water:Float,time:Float,angle:Float=d.angle){
        val sinking=d.waterAge>=0f&&(!d.crate||d.waterAge>=CRATE_FLOAT)
        val age=(d.waterAge-(if(d.crate)CRATE_FLOAT else 0f)).coerceAtLeast(0f)
        val fade=if(sinking)(1f-age/1.15f).coerceIn(0f,1f)else 1f
        c.save()
        if(sinking)c.scale(.9f+.1f*fade,.9f+.1f*fade,d.x,d.y)
        c.rotate(angle,d.x,d.y)
        if(d.crate){supply(c,d.x,d.y+sin(time*4f+d.id)*1.5f,d.item)}else{gem(c,d.x,d.y,d.color,if(sinking)13f else 17f);if(!sinking){line(c,d.x-8f,d.y+7f,d.x+8f,d.y+7f,0xff3d2026.toInt(),3f)}}
        c.restore()
        if(d.crate&&d.waterAge>=0f&&!sinking){label(c,ceil(CRATE_FLOAT-d.waterAge).toInt().toString()+"s",d.x,d.y-(if(d.item>=0)39f else 26f),11f,Color.WHITE,true,true)}
        if(d.crate&&d.item>=0&&!sinking&&d.waterAge<0f){label(c,itemName(d.item),d.x,d.y-22f,12f,Color.WHITE,true,true)}
        if(d.waterAge>=0f){
            if(d.crate&&!sinking){val remain=(1f-d.waterAge/CRATE_FLOAT).coerceIn(0f,1f)
                val bar=d.y-(if(d.item>=0)37f else 24f) // clear of the item name
                rect(c,d.x-14f,bar,28f,4f,navy,2f);rect(c,d.x-13f,bar+1f,26f*remain,2f,gold,1f)}
            val f=if(sinking)fade else .9f
            line(c,d.x-18f,water+2f,d.x-7f,water+2f,alpha(0xffddfff7.toInt(),f*.8f),1.5f)
            line(c,d.x+7f,water+2f,d.x+18f,water+2f,alpha(0xffddfff7.toInt(),f*.8f),1.5f)
            if(sinking)for(i in 0..2){val by=water+5f+age*18f-i*6f;if(by>water){dot(c,d.x+(i-1)*6f,by,1.8f,alpha(0xffcbfff8.toInt(),fade*.6f))}}
        }
    }
    fun badgePortrait(c:Canvas,side:Int,x:Float,y:Float,r:Float){
        val portrait=characterPortrait(side)
        if(portrait!=null){
            val ring=assets.getSized("ui/portrait_ring.png",80,80)
            if(ring!=null){
                val scale=max(1f,(r+2f)/19.5f)
                val window=15.6f*scale
                dot(c,x,y,window,0xff478baa.toInt())
                c.save();val clip=Path().apply{addCircle(x,y,window,Path.Direction.CW)};c.clipPath(clip)
                // The bust is cropped flat at px 111 of 128; push that edge below the round window.
                val size=window*2.5f;val top=y+window-size*111f/128f
                image(c,portrait,x-size*.5f,top,x+size*.5f,top+size)
                c.restore()
                val half=20f*scale
                image(c,ring,x-half,y-half,x+half,y+half)
                return
            }
            dot(c,x,y,r+2,0xff3d3035.toInt());dot(c,x,y,r,0xffdfb76d.toInt())
            c.save();val clip=Path().apply{addCircle(x,y,r-2,Path.Direction.CW)};c.clipPath(clip)
            dot(c,x,y,r-2,if(side==0)0xffb95d46.toInt()else 0xff478baa.toInt())
            image(c,portrait,x-r+2,y-r+2,x+r-2,y+r-2)
            c.restore()
            return
        }
        dot(c,x,y,r+2,0xff3d3035.toInt());dot(c,x,y,r,0xffdfb76d.toInt())
        c.save();val clip=Path().apply{addCircle(x,y,r-2,Path.Direction.CW)};c.clipPath(clip)
        dot(c,x,y,r-2,if(side==0)0xffb95d46.toInt()else 0xff478baa.toInt())
        if(side in newCrew){image(c,art031("captain_"+side),x-r,y-r,x+r,y+r);image(c,art031("face_0"),x-r,y-r,x+r,y+r)}else{bitmapRect.set(x-r,y-r,x+r,y+r);solid(Color.WHITE);c.drawBitmap(heads[side][0],null,bitmapRect,p)}
        c.restore()
    }
    fun homeBackdrop(c:Canvas,t:Float){
        val sky=Paint(Paint.ANTI_ALIAS_FLAG).apply{shader=LinearGradient(0f,0f,1000f,520f,intArrayOf(0x10ffe4a0,0x2032a4b8,0xcc102d48.toInt()),null,Shader.TileMode.CLAMP)}
        c.drawRect(0f,0f,1000f,560f,sky)
        if(hasArenaBg)return // The painted harbor already has its own sun, clouds and quay.
        dot(c,278f,244f,110f,0x33ffeab0)
        for(i in 0..3){val xx=(100f+i*239f+sin(t*.19f+i)*18f);oval(c,xx,205f+i%2*37f,86f,18f,0x29fff3ce)}
        rect(c,530f,62f,450f,425f,0x7720384a,28f)
        for(i in 0..5){val x=24f+i*187f;dot(c,x,485f,3f,0x99ffe5ad.toInt())}
    }
    fun menuPill(c:Canvas,x:Float,y:Float,w:Float,h:Float,text:String,color:Int,size:Float){
        val skin=if(hasButtonPack)assets.getSized(buttonSkin(color,false),96,72)else null
        if(skin!=null){
            drawNine(c,skin,x,y,x+w,y+h,insetButton)
            label(c,text,x+w/2,y+h/2+size*.34f,size,0xfffff3d9.toInt(),true,true)
            return
        }
        rect(c,x,y+5f,w,h,0xff152e3b.toInt(),h*.37f);rect(c,x,y,w,h,0xfff3d9a1.toInt(),h*.37f)
        rect(c,x+3f,y+3f,w-6f,h-6f,color,h*.34f)
        rect(c,x+12f,y+6f,w-24f,3f,0x50ffffff,2f)
        label(c,text,x+w/2,y+h/2+size*.34f,size,0xfffff3d9.toInt(),true,true)
    }
    fun title(c:Canvas,x:Float,y:Float,scale:Float=1f){
        c.save();c.translate(x,y);c.scale(scale,scale)
        path(c,poly(-140f,6f,-165f,-19f,-118f,-13f,-130f,-42f,-85f,-22f,0f,-33f,85f,-22f,130f,-42f,118f,-13f,165f,-19f,140f,6f,158f,33f,103f,28f,0f,45f,-103f,28f,-158f,33f),0xffe6a544.toInt(),0xff55403a.toInt(),3f)
        rect(c,-147f,-28f,294f,91f,0xff1a3b54.toInt(),26f);rect(c,-141f,-22f,282f,79f,0xff397c92.toInt(),22f);label(c,"WRIGGLE",0f,8f,40f,0xffe5fcff.toInt(),true,true);label(c,"BLAST!",0f,52f,58f,0xffffd260.toInt(),true,true);for(sign in -1..1 step 2){dot(c,sign*146f,14f,12f,0xfff9cd76.toInt());dot(c,sign*146f,14f,6f,0xffdf8b53.toInt())};c.restore()
    }
    // Shape as well as colour says who an item affects: diamond = you aim it, disc = helps you, spiked = hits the rival.
    private val aimedToken=poly(0f,-1.42f,1.42f,0f,0f,1.42f,-1.42f,0f)
    private val rivalToken=Path().apply{for(i in 0..19){val a=i*PI/10-PI/2;val rr=if(i%2==0)1.32f else 1.02f;val x=cos(a).toFloat()*rr;val y=sin(a).toFloat()*rr;if(i==0)moveTo(x,y)else lineTo(x,y)};close()}
    private fun token(c:Canvas,x:Float,y:Float,kind:Int,active:Boolean,r:Float){
        val target=Item.values()[kind].target;val a=if(active)1f else .45f
        val fill=when(target){"Aimed"->0xffe39a35.toInt();"Self"->0xff43a56b.toInt();else->0xffb2467a.toInt()}
        c.save();c.translate(x,y);c.scale(r,r)
        when(target){
            "Self"->{dot(c,0f,0f,1.16f,alpha(ink,a));dot(c,0f,0f,1.04f,alpha(fill,a));dot(c,0f,0f,.86f,alpha(glow(fill,.72f),a))}
            else->{val q=if(target=="Aimed")aimedToken else rivalToken;path(c,q,alpha(ink,a));c.scale(.9f,.9f);path(c,q,alpha(fill,a));c.scale(.82f,.82f);path(c,q,alpha(glow(fill,.72f),a))}
        }
        c.restore()
    }
    fun ability(c:Canvas,x:Float,y:Float,kind:Int,active:Boolean,radius:Float=14f){
        if(!Item.valid(kind))return
        token(c,x,y,kind,active,radius*.88f)
        val sprite=art031("item_"+kind);solid(Color.WHITE);p.alpha=if(active)255 else 112;bitmapRect.set(x-radius,y-radius,x+radius,y+radius);c.drawBitmap(sprite,null,bitmapRect,p);p.alpha=255
    }
    fun spark(c:Canvas,x:Float,y:Float,vx:Float,vy:Float,life:Float,color:Int,size:Float,water:Boolean){
        val a=life.coerceIn(0f,1f)
        if(water){line(c,x,y,x-vx*.023f,y-vy*.023f,alpha(0xffc7fffc.toInt(),a),size*.55f);dot(c,x,y,size*a,alpha(Color.WHITE,a*.85f))}
        else{val col=gems[color.coerceIn(0,5)];c.save();c.translate(x,y);c.rotate((x+y)*3f)
            path(c,poly(-size*a,-size*.7f*a,size*a,-size*.4f*a,size*.3f*a,size*a),alpha(col,a),alpha(Color.WHITE,a*.6f),.7f);c.restore()}
    }
    fun blastArea(c:Canvas,x:Float,y:Float,radius:Float=BOMB_RADIUS){solid(0x33ffb65c);c.drawCircle(x,y,radius,p);p.color=0xffffc875.toInt();p.style=Paint.Style.STROKE;p.strokeWidth=2.2f;c.drawCircle(x,y,radius,p);p.style=Paint.Style.FILL}
    fun aimImpact(c:Canvas,x:Float,y:Float,col:Int){
        solid(0xff102034.toInt());p.style=Paint.Style.STROKE;p.strokeWidth=6f;c.drawCircle(x,y,14f,p)
        solid(col);p.style=Paint.Style.STROKE;p.strokeWidth=3f;c.drawCircle(x,y,14f,p);p.style=Paint.Style.FILL
        for(i in 0..3){val a=i*PI/2;val dx=cos(a).toFloat();val dy=sin(a).toFloat()
            line(c,x+dx*17f,y+dy*17f,x+dx*23f,y+dy*23f,0xff102034.toInt(),6f)
            line(c,x+dx*17f,y+dy*17f,x+dx*23f,y+dy*23f,col,3f)}
        dot(c,x,y,4.2f,0xff102034.toInt());dot(c,x,y,2.4f,Color.WHITE)
    }
    fun target(c:Canvas,x:Float,y:Float,col:Int){
        solid(col);p.style=Paint.Style.STROKE;p.strokeWidth=1.6f;c.drawCircle(x,y,10f,p);p.style=Paint.Style.FILL
        for(i in 0..3){val a=i*PI/2;val dx=cos(a).toFloat();val dy=sin(a).toFloat();line(c,x+dx*13,y+dy*13,x+dx*17,y+dy*17,col,1.8f)}
    }
    fun meteor(c:Canvas,m:Meteor,water:Float){oval(c,m.x-METEOR_RADIUS,water-8f,METEOR_RADIUS*2f,12f,0x65ef8156);target(c,m.x,water-10f,0xffffc269.toInt());if(m.wait>0f){label(c,"METEOR",m.x,water-32f,11f,0xffffd09a.toInt(),true,true);return};for(i in 1..5)dot(c,m.x,m.y-i*10f,11f-i*1.6f,alpha(0xffffa64b.toInt(),.8f-i*.12f));c.save();c.translate(m.x,m.y);c.scale(1.35f,1.35f);image(c,art031("item_13"),-17f,-17f,17f,17f);c.restore()}
    fun projectile(c:Canvas,s:Shot){
        if(s.dynamite){c.save();c.translate(s.x,s.y);c.rotate(if(s.resting)12f else s.age*190f);c.scale(.75f,.75f);image(c,art031("item_12"),-19f,-19f,19f,19f);c.restore();val left=(DYNAMITE_FUSE-s.age).coerceAtLeast(0f);label(c,"%.1f".format(java.util.Locale.US,left),s.x,s.y-19f,11f,0xffffd893.toInt(),true,true);dot(c,s.x+7f,s.y-7f,2f+1.4f*abs(sin(s.age*40f)),0xffffefac.toInt());return}
        val color=if(s.lightning)0xffa5f2ff.toInt()else if(s.bomb)0xffeec060.toInt()else gems[s.color.coerceIn(0,5)]
        for(i in 6 downTo 1){
            val f=i/6f;val dt=min(s.age,.010f*i);val x=s.x-s.vx*dt;val y=s.y-s.vy*dt+.5f*G*dt*dt
            dot(c,x,y,1.8f+(1-f)*4.1f,alpha(color,(1-f)*.65f))
            if(i%3==0)dot(c,x,y,1.4f,alpha(Color.WHITE,(1-f)*.5f))
        }
        if(s.lightning){glowSpot(c,s.x,s.y,18f,0xaaa5f2ff.toInt());ability(c,s.x,s.y,5,true)}else if(s.bomb){
            glowSpot(c,s.x,s.y,15f,0x88ffb650.toInt());dot(c,s.x,s.y,9.5f,navy);dot(c,s.x,s.y,7.8f,0xff61717b.toInt());dot(c,s.x-2.5f,s.y-3,2.4f,0xffbcced2.toInt())
            line(c,s.x+3,s.y-6,s.x+6,s.y-10,0xffe6ac5a.toInt(),2f);dot(c,s.x+6,s.y-10,2.6f,gold)
        }else{glowSpot(c,s.x,s.y,12f,alpha(color,.68f));c.save();c.rotate((atan2(s.vy,s.vx)*180f/PI.toFloat()),s.x,s.y);gem(c,s.x,s.y,s.color,8.2f);c.restore()}
    }
    fun mysteryCrate(c:Canvas,x:Float,y:Float){
        c.save();c.translate(x,y)
        rect(c,-21f,-17f,42f,36f,0xff303c4b.toInt(),8f);rect(c,-19f,-14f,38f,31f,0xffa45f3f.toInt(),6f);rect(c,-16f,-2f,32f,15f,0xffd28b52.toInt(),4f);for(i in 0..2)line(c,-16f,1f+i*5f,16f,1f+i*5f,0xffba7447.toInt(),1f)
        rect(c,-19f,-18f,38f,16f,0xff59bcb6.toInt(),7f);line(c,-14f,-12f,14f,-12f,0xffb7f4e4.toInt(),2.5f);line(c,-16f,-3f,16f,-3f,0xff654b38.toInt(),2f)
        for(sign in -1..1 step 2){rect(c,sign*13f-3f,-15f,6f,31f,0xff775040.toInt(),2f);rect(c,sign*13f-2f,-14f,4f,29f,0xffc7a46d.toInt(),2f);dot(c,sign*13f,12f,1.5f,0xffffe2a2.toInt())}
        rect(c,-11f,-5f,22f,18f,0xff654b38.toInt(),5f);rect(c,-9f,-3f,18f,14f,0xfff0cf85.toInt(),4f);label(c,"?",0f,9f,18f,0xff513c32.toInt(),true,true);c.restore()
    }
    fun itemReveal(c:Canvas,kind:Int,side:Int,x:Float,water:Float,progress:Float,beltX:Float){
        val item=Item.values().getOrNull(kind)?:return
        val t=(1f-progress).coerceIn(0f,1f);val cx=x.coerceIn(side*500f+133f,side*500f+367f);val y=(water-128f).coerceIn(90f,290f)
        if(t<.25f){val q=t/.25f;val yy=y+18f;glowSpot(c,cx,yy,24f+q*18f,alpha(0xffffd783.toInt(),1f-q));rect(c,cx-19f,yy-5f,38f,22f,alpha(0xffa45f3f.toInt(),1f-q),5f);rect(c,cx-16f,yy-5f,32f,7f,alpha(ink,1f-q),3f);c.save();c.rotate(-24f*q,cx-18f,yy-5f);rect(c,cx-18f,yy-21f,36f,10f,0xff59bcb6.toInt(),5f);c.restore();for(i in 0..4){val angle=i*PI/4;val rr=10f+q*24f;dot(c,cx+cos(angle).toFloat()*rr,yy-sin(angle).toFloat()*rr,2f,alpha(cream,1f-q))}}
        if(t in .22f.. .70f){val yy=y-8f*t;panel(c,cx-69f,yy-20f,138f,39f,9f);ability(c,cx-47f,yy,kind,true);label(c,item.title,cx+13f,yy+5f,14f,item.color,true,true)}
        val q=((t-.48f)/.52f).coerceIn(0f,1f);if(q>0f){val f=q*q*(3f-2f*q);val ix=cx+(beltX-cx)*f;val iy=y+(449f-y)*f-44f*sin(q*PI.toFloat());ability(c,ix,iy,kind,true)}
    }
    fun activationPulse(c:Canvas,kind:Int,side:Int,x:Float,water:Float,remaining:Float){
        if(!Item.valid(kind))return
        val age=(1.75f-remaining).coerceAtLeast(0f);if(age>.75f)return
        val fade=(1f-age/.75f).coerceIn(0f,1f);val color=itemColor(kind)
        val cx=(x+if(x<side*500f+250f)64f else -64f).coerceIn(side*500f+44f,side*500f+456f)
        val y=(water-65f-age*23f).coerceIn(70f,365f)
        glowSpot(c,cx,y,20f+age*18f,alpha(color,fade*.6f))
        c.save();c.translate(cx,y);val s=1f+.25f*sin((age/.75f)*PI.toFloat());c.scale(s,s)
        ability(c,0f,0f,kind,true);c.restore();label(c,itemName(kind),cx,y+24f,12f,alpha(cream,fade),true,true)
    }
    fun trickFeedback(c:Canvas,b:Boat,x:Float,y:Float,t:Float){val q=b.tricks
        if(q.fishTime>0f){
            val fy=y+4f+sin(t*8f)*2f;val fx=q.fishX;val warning=q.fishTime>4.2f;val dir=q.fishDir.toFloat()
            for(i in 0..2)bez(c,0x99d6fff0.toInt(),1.8f){moveTo(fx-dir*(18f+i*8f),fy+7f+i*3f);quadTo(fx-dir*(24f+i*8f),fy+3f+i*3f,fx-dir*(35f+i*8f),fy+8f+i*3f)}
            c.save();c.translate(fx,fy);c.scale(dir,1f)
            val tail=sin(t*16f)*7f;val bite=if(warning)0f else if(abs(fx-x)<75f)7f+abs(sin(t*13f))*6f else 2f
            path(c,Path().apply{moveTo(-15f,0f);quadTo(-25f,-13f+tail,-32f,-9f+tail);lineTo(-27f,0f);lineTo(-32f,10f+tail);quadTo(-23f,13f+tail,-15f,0f);close()},0xffe88e58.toInt(),ink,1.8f)
            path(c,Path().apply{moveTo(-24f,0f);cubicTo(-27f,-23f,8f,-28f,25f,-10f);quadTo(36f,4f,24f,16f);quadTo(-5f,27f,-24f,0f);close()},0xffed7468.toInt(),ink,2.1f)
            path(c,Path().apply{moveTo(-14f,7f);quadTo(5f,17f,22f,7f);quadTo(16f,19f,2f,18f);quadTo(-9f,17f,-14f,7f);close()},0xffffc390.toInt())
            path(c,poly(-12f,-12f,-6f,-24f,0f,-17f,7f,-22f,12f,-12f),0xffac5473.toInt(),ink,1.5f)
            path(c,poly(-13f,5f,-23f,14f,-6f,11f),0xffbd5870.toInt(),ink,1.5f)
            oval(c,-16f,-17f,15f,8f,0xfffa9d8a.toInt());ellipse(c,1f,-19f,21f,21f,0xfffff3d9.toInt());dot(c,14f,-8f,5.1f,ink);dot(c,16f,-11f,2.1f,Color.WHITE)
            bez(c,ink,2.6f){moveTo(2f,-20f);quadTo(13f,-23f,23f,-15f)};oval(c,-5f,-2f,8f,5f,0xfffdac85.toInt())
            path(c,Path().apply{moveTo(11f,3f);quadTo(20f,-1f,26f,1f);lineTo(23f,7f+bite);quadTo(17f,11f+bite,11f,7f);close()},0xff542b3c.toInt(),ink,1f)
            for(i in 0..2){val xx=13f+i*4f;path(c,poly(xx,3f,xx+2f,7f,xx+4f,2f),warmWhite)}
            for(i in 0..1){val xx=15f+i*5f;path(c,poly(xx,7f+bite,xx+2f,4f+bite,xx+4f,7f+bite),warmWhite)}
            c.restore()
            label(c,if(warning)"PIRANHA INCOMING"else "PIRANHA · "+ceil(q.fishTime).toInt()+"s",fx.coerceIn(if(x<500f)92f else 592f,if(x<500f)408f else 908f),fy-30f,12f,0xffffe2a2.toInt(),true,true)
        }
        if(q.minePhase in listOf(MinePhase.DEPLOYMENT,MinePhase.FALLING,MinePhase.FLOATING,MinePhase.TRIGGERED)){
            val floating=q.minePhase==MinePhase.FLOATING||q.minePhase==MinePhase.TRIGGERED
            val triggered=q.minePhase==MinePhase.TRIGGERED;val mx=q.mineX;val my=q.mineY+(if(floating)sin(t*5f+mx)*2.1f else 0f)
            if(floating){
                val radius=if(triggered)MINE_RADIUS else MINE_CONTACT
                solid(if(triggered)0x44fa786e else 0x33f9d477);c.drawOval(mx-radius,y-8f,mx+radius,y+10f,p);p.style=Paint.Style.STROKE;p.strokeWidth=2f;p.color=if(triggered)0xffff7865.toInt()else 0xfff1d28c.toInt();c.drawOval(mx-radius,y-8f,mx+radius,y+10f,p);p.style=Paint.Style.FILL
            }
            c.save();c.translate(mx,my);c.rotate(if(floating)sin(t*3f)*5f else q.mineAge*180f)
            for(i in 0..7){val angle=i*PI/4;val dx=cos(angle).toFloat();val dy=sin(angle).toFloat();line(c,dx*11f,dy*11f,dx*20f,dy*20f,ink,7f);dot(c,dx*20f,dy*20f,3.8f,0xff9a9daf.toInt())}
            ellipse(c,-17f,-17f,34f,34f,0xff5e677c.toInt());oval(c,-10f,-12f,12f,8f,0xffa8bac7.toInt());bez(c,0xffb3bec7.toInt(),2f){moveTo(-10f,9f);quadTo(0f,15f,10f,9f)};rect(c,-5f,-20f,10f,7f,ink,3f)
            if(triggered&&q.mineTime>MINE_FUSE_SECONDS-.22f){glowSpot(c,0f,0f,30f,0x88ffb35e.toInt());for(i in 0..3){val a=i*PI/2;line(c,cos(a).toFloat()*20f,sin(a).toFloat()*20f,cos(a).toFloat()*31f,sin(a).toFloat()*31f,0xffffd6a0.toInt(),2f)}}
            val lamp=if(triggered&&sin(t*22f)>0f)0xffff524b.toInt()else if(triggered)0xffaa302f.toInt()else 0xfff0d275.toInt();glowSpot(c,0f,-17f,11f,alpha(lamp,.6f));dot(c,0f,-17f,4f,lamp);c.restore()
            val message=when(q.minePhase){MinePhase.DEPLOYMENT,MinePhase.FALLING->"MINE INCOMING";MinePhase.TRIGGERED->"BLAST "+String.format(java.util.Locale.US,"%.1f",q.mineTime)+"s";else->"MINE · AVOID CONTACT"}
            label(c,message,mx.coerceIn(if(x<500f)85f else 585f,if(x<500f)415f else 915f),max(64f,my-33f),14f,if(triggered)0xffffb1a0.toInt()else 0xffffe2a2.toInt(),true,true)
        }
        if(q.minePhase==MinePhase.EXPLOSION){
            val age=1f-(q.mineTime/.45f).coerceIn(0f,1f)
            solid(alpha(0xffffb14e.toInt(),(1f-age)*.8f));p.style=Paint.Style.STROKE;p.strokeWidth=4f*(1f-age)+1f
            c.drawOval(q.mineX-MINE_RADIUS*age,y-8f-age*11f,q.mineX+MINE_RADIUS*age,y+8f+age*11f,p);p.style=Paint.Style.FILL
            glowSpot(c,q.mineX,y-16f,18f+age*65f,alpha(0xffffc670.toInt(),(1f-age)*.7f))
        }
        if(q.freezeTime>0f){
            val a=min((q.freezeTime/.25f).coerceIn(0f,1f),((Item.FREEZE.duration-q.freezeTime)/.18f).coerceIn(0f,1f))
            path(c,poly(x-49f,y-9f,x-42f,y-58f,x-23f,y-89f,x+2f,y-98f,x+34f,y-80f,x+49f,y-18f,x+31f,y+4f,x-26f,y+6f),alpha(0xff92dbf4.toInt(),.24f*a),alpha(0xffe6fcff.toInt(),.9f*a),2.6f)
            for(i in 0..5){val xx=x-38f+i*15f;val yy=y-35f-(i%3)*16f;path(c,poly(xx-5f,yy+11f,xx+2f,yy-10f,xx+8f,yy+7f),alpha(0xffd5faff.toInt(),.75f*a),alpha(0xff6faecc.toInt(),.8f*a),1.2f)}
            if(q.freezeTime<.45f){for(i in 0..3){val xx=x-27f+i*18f;bez(c,alpha(0xfff0ffff.toInt(),a),1.8f){moveTo(xx,y-70f);lineTo(xx+6f,y-54f);lineTo(xx-3f,y-43f);lineTo(xx+8f,y-31f)}}};ability(c,x,y-109f,10,true);label(c,"FROZEN · "+ceil(q.freezeTime).toInt()+"s",x,y-131f,15f,0xffd5faff.toInt(),true,true)
        }
        if(q.reverseTime>0f){ability(c,x-18f,y-139f,9,true);label(c,"←  AIM + MOVE  →",x,y-153f,12f,0xffffd88c.toInt(),true,true)}
        val statuses=mutableListOf<String>();if(q.reverseTime>0f)statuses+="REVERSE "+ceil(q.reverseTime).toInt()+"s";if(q.freezeTime>0f)statuses+="FREEZE "+ceil(q.freezeTime).toInt()+"s"
        if(statuses.isNotEmpty()){val text=statuses.joinToString(" · ");val cx=x.coerceIn(if(b.x<500f)95f else 595f,if(b.x<500f)405f else 905f);label(c,text,cx,y-118f,14f,0xffffe8ae.toInt(),true,true)}
    }
    fun crate(c:Canvas,x:Float,y:Float){
        c.save();c.translate(x,y);rect(c,-14f,-12f,28f,27f,0x44333b4c,5f)
        wood(c,-12f,-12f,24f,24f);line(c,-10f,-9f,10f,9f,0xff704a38.toInt(),3.8f);line(c,10f,-9f,-10f,9f,0xff704a38.toInt(),3.8f)
        line(c,-10f,-10f,10f,8f,0xffdca16a.toInt(),1.2f);line(c,10f,-10f,-10f,8f,0xffdca16a.toInt(),1.2f);dot(c,0f,0f,8f,navy);dot(c,0f,0f,6.6f,gold);label(c,"!",0f,4f,12f,navy)
        c.restore()
    }
    fun explosion(c:Canvas,b:Burst,onBoat:Boolean=false){
        val u=(1f-b.ttl/.38f).coerceIn(0f,1f)
        if(onBoat){if(blast(c,b.x,b.y,u,64f)){chunks(c,b.x,b.y,u,7,56f,58f,4.6f,b.id,splinters);return}}
        else if(blast(c,b.x,b.y,u,46f,b.color.coerceIn(0,5)))return // smaller: the shattering blocks are the main event
        val a=(b.ttl/.38f).coerceIn(0f,1f);val t=1-a;val col=gems[b.color.coerceIn(0,5)]
        if(a>.45f)glowSpot(c,b.x,b.y,10f+t*30f,alpha(col,a*.68f))
        for(i in 0..5){val ang=i*PI/3+b.x*.013;val d=4+t*19;val x=b.x+cos(ang).toFloat()*d;val y=b.y+sin(ang).toFloat()*d
            dot(c,x,y,3+t*9,alpha(0xff415265.toInt(),a*t*.46f))}
        for(i in 0..7){val ang=i*PI/4+b.x*.021;val dx=cos(ang).toFloat();val dy=sin(ang).toFloat();val d=6+t*(24+i%4*8);val x=b.x+dx*d;val y=b.y+dy*d+t*t*12f
            if(i%3==0){c.save();c.translate(x,y);c.rotate(t*150+i*31f);path(c,poly(-3f*a,-4f*a,4f*a,-2f*a,2f*a,5f*a),alpha(col,a),alpha(Color.WHITE,a*.65f),.8f);c.restore()}
            else{line(c,x,y,x+dx*(4+8*a),y+dy*(4+8*a),alpha(col,a),1.5f+1.8f*a);dot(c,x,y,1.6f*a,alpha(Color.WHITE,a))}
        }
        if(a>.68f){val star=Path().apply{for(i in 0..15){val angle=i*PI/8;val radius=if(i%2==0)15f*a else 5f*a;val x=b.x+cos(angle).toFloat()*radius;val y=b.y+sin(angle).toFloat()*radius;if(i==0)moveTo(x,y)else lineTo(x,y)};close()};path(c,star,alpha(0xfffff7d8.toInt(),a))}
        if(t>.06f){solid(alpha(col,a*.5f));p.style=Paint.Style.STROKE;p.strokeWidth=2f*a;c.drawCircle(b.x,b.y,9f+t*40f,p);p.style=Paint.Style.FILL}
    }
    private fun buttonSkin(color:Int,down:Boolean):String{
        if(down)return "ui/button_gold_9slice.png"
        val r=Color.red(color).toFloat();val g=Color.green(color).toFloat();val b=Color.blue(color).toFloat()
        return when{
            r>g*1.8f&&r>b*1.9f->"ui/button_red_9slice.png"
            g>r*1.3f&&g>b*1.2f->"ui/button_green_9slice.png"
            r>b*1.5f&&g>b*1.15f&&r>g->"ui/button_gold_9slice.png"
            else->"ui/button_blue_9slice.png"
        }
    }
    fun button(c:Canvas,x:Float,y:Float,w:Float,h:Float,t:String,color:Int,down:Boolean=false){
        val yy=y+if(down)2.5f else 0f
        val skin=if(hasButtonPack)assets.getSized(buttonSkin(color,down),96,72)else null
        if(skin!=null){
            drawNine(c,skin,x,yy,x+w,yy+h,insetButton)
        }else{
            val key=UiKey(w,h,0f,color,1)
            val bm=uiCache.get(key)?:Bitmap.createBitmap(ceil(w).toInt(),ceil(h+5f).toInt(),Bitmap.Config.ARGB_8888).also{paintButton(Canvas(it),0f,0f,w,h,color);uiCache.put(key,it)}
            image(c,bm,x,yy,x+bm.width,yy+bm.height)
        }
        val size=min(if(h>48)23f else 17f,max(10f,(w-12)/max(1,t.length)*1.5f))
        if(t.isNotEmpty())label(c,t,x+w/2,yy+h*.53f+size*.33f,size,warmWhite,true,true)
    }
    private fun paintButton(c:Canvas,x:Float,yy:Float,w:Float,h:Float,color:Int){
        val rr=min(13f,h*.29f)
        rect(c,x,yy+4,w,h,0xff12283d.toInt(),rr)
        gradient(yy,yy+h,0xffffd990.toInt(),0xff986443.toInt());c.drawRoundRect(x+1,yy,x+w-1,yy+h,rr,rr,p);p.shader=null
        solid(Color.WHITE);p.shader=LinearGradient(0f,yy+3,0f,yy+h-4,intArrayOf(glow(color,.38f),color,shade(color,.64f)),floatArrayOf(0f,.42f,1f),Shader.TileMode.CLAMP)
        c.drawRoundRect(x+4,yy+3,x+w-4,yy+h-4,rr-3,rr-3,p);p.shader=null
        rect(c,x+9,yy+6,w-18,2.3f,0x75ffffff,1.5f);rect(c,x+9,yy+h-8,w-18,2f,0x44253647,1.4f)
    }
    fun controlDeck(c:Canvas,x:Float,w:Float){
        panel(c,x+3,490f,w-6,66f,12f)
        line(c,x+12,494f,x+w-12,494f,0x99ffdf9a.toInt(),1.4f)
    }
    fun banner(c:Canvas,text:String,sub:String){
        panel(c,307f,214f,386f,100f,16f);label(c,text,500f,246f,24f,gold,true,true);label(c,sub,500f,294f,38f,warmWhite,true,true)
    }
    fun hud(c:Canvas,s:Int,b:Boat,cpu:Boolean,health:Float=b.hp.toFloat(),ammoPulse:Float=0f,bomb:Boolean=b.bombSelected,lightning:Boolean=b.lightningSelected,weaponKind:Int=when{b.tricks.armedDynamite->12;b.tricks.armedShotgun->6;lightning->5;bomb->0;else->14}){
        val x=s*500f;val team=if(s==0)0xffd25445.toInt()else 0xff338cbd.toInt()
        panel(c,x+5,4f,490f,39f,9f)
        gradient(8f,38f,glow(team,.20f),shade(team,.63f));c.drawRoundRect(x+9,8f,x+112,39f,6f,6f,p);p.shader=null
        badgePortrait(c,b.characterId,x+26,23f,15f);label(c,if(cpu)"CPU"else Captains.name(b.characterId).uppercase(),x+74,28f,14f,warmWhite,true,true)
        val healthFillName=if(b.hp<28)"ui/health_fill_red_9slice.png"else if(b.hp<60)"ui/health_fill_amber_9slice.png"else "ui/health_fill_green_9slice.png"
        val healthTrack=if(hasHealthPack)assets.getSized("ui/health_track_9slice.png",80,48)else null
        val healthFill=if(hasHealthPack)assets.getSized(healthFillName,80,48)else null
        if(healthTrack!=null&&healthFill!=null){
            drawNine(c,healthTrack,x+122,10f,x+257,30f,insetHealth)
            if(health>0)drawNine(c,healthFill,x+124,12f,x+124+131*health/100f,28f,insetHealth)
        }else{
            rect(c,x+122,10f,135f,20f,0xff101f36.toInt(),8f)
            val healthColor=if(b.hp<28)0xffee7357.toInt()else if(b.hp<60)0xffffca59.toInt()else 0xff87d96b.toInt()
            if(health>0){gradient(12f,28f,glow(healthColor,.36f),shade(healthColor,.70f));c.drawRoundRect(x+124,12f,x+124+131*health/100f,28f,6f,6f,p);p.shader=null}
        }
        label(c,"${b.hp} HP",x+189,25f,12f,warmWhite,true,true)
        val heartFull=assets.getSized("ui/heart_full.png",32,32);val heartEmpty=assets.getSized("ui/heart_empty.png",32,32)
        if(heartFull!=null&&heartEmpty!=null){
            for(i in 0..1){val cx=x+270f+i*16f;image(c,if(i<b.lives)heartFull else heartEmpty,cx-8f,9f,cx+8f,25f)}
        }else for(i in 0..1){val xx=x+269+i*18;val col=if(i<b.lives)0xffef8b79.toInt()else 0xff415365.toInt();val h=Path().apply{moveTo(xx,17f);cubicTo(xx-7,9f,xx-13,17f,xx,28f);cubicTo(xx+13,17f,xx+7,9f,xx,17f);close()};path(c,h,col,0xff21334b.toInt(),1f)}
        val well=assets.getSized("ui/well_9slice.png",64,64);val slotHi=assets.getSized("ui/slot_highlight_9slice.png",64,80)
        if(well!=null){
            drawNine(c,well,x+301,7f,x+341,39f,insetWell)
            if(weaponKind!=14&&slotHi!=null)drawNine(c,slotHi,x+301,7f,x+341,39f,insetWell)
        }else rect(c,x+301,7f,40f,32f,if(weaponKind==14)0xff385269.toInt()else 0xff9a713b.toInt(),6f)
        if(weaponKind==14)gem(c,x+321,20f,b.ammo,15f+ammoPulse)else ability(c,x+321,19f,weaponKind,true,15f)
        gem(c,x+355,20f,if(weaponKind!=14)b.ammo else b.next,9f)
        label(c,when(weaponKind){12->"FUSE";6->"SHOT";5->"LASER";0->"BOMB";else->"NOW"},x+321,40f,11f,cream,true,true);label(c,if(weaponKind==14)"NEXT"else "BASE",x+355,40f,10f,cream,true,true)
        val held=b.heldKinds()
        // Public read-only inventory; no hidden mystery crate contents.
        for(k in 0 until DISTINCT_ITEM_CAP){val kind=held.getOrNull(k);val xx=x+369f+k*24.8f
            if(well!=null&&slotHi!=null){
                drawNine(c,well,xx,8f,xx+23f,37f,insetWell)
                if(kind!=null){val armed=(kind==0&&b.bombSelected)||(kind==5&&b.lightningSelected)||(kind==6&&b.tricks.armedShotgun)||(kind==12&&b.tricks.armedDynamite)
                    if(armed||weaponKind==kind)drawNine(c,slotHi,xx,8f,xx+23f,37f,insetWell)
                    ability(c,xx+11.5f,18f,kind,true,10.7f)
                    label(c,"×"+b.items(kind),xx+11.5f,35f,10f,warmWhite,true,true)
                }else label(c,"–",xx+11.5f,25f,10f,0xff78909a.toInt())
            }else{
                rect(c,xx,8f,23f,29f,0xff213b4d.toInt(),4f)
                if(kind!=null){val armed=(kind==0&&b.bombSelected)||(kind==5&&b.lightningSelected)||(kind==6&&b.tricks.armedShotgun)||(kind==12&&b.tricks.armedDynamite)
                    if(armed||weaponKind==kind)rect(c,xx,8f,23f,29f,0xffb98843.toInt(),4f)
                    ability(c,xx+11.5f,18f,kind,true,10.7f)
                    label(c,"×"+b.items(kind),xx+11.5f,35f,10f,warmWhite,true,true)
                }else label(c,"–",xx+11.5f,25f,10f,0xff78909a.toInt())
            }
        }
        val q=b.tricks
        val effects=listOf("SHIELD " to b.shieldTime,"REVERSED " to q.reverseTime,"FROZEN " to q.freezeTime,"FISH " to q.fishTime,"MINE " to (if(q.minePhase==MinePhase.TRIGGERED||q.minePhase==MinePhase.FLOATING)q.mineTime else 0f)).filter{it.second>0f}
        if(effects.isNotEmpty()){val status=effects.joinToString("  "){(name,seconds)->name+ceil(seconds).toInt()+"s"}
            label(c,status,x+206f,40f,if(effects.size>2)8.5f else 11f,0xffd5faff.toInt(),true,true)
        }
    }
    fun meter(c:Canvas,x:Float,y:Float,w:Float,amount:Float){rect(c,x,y,w,8f,ink,4f);val a=amount.coerceIn(0f,1f);if(a>0f){solid(Color.WHITE);p.shader=LinearGradient(x,y,x+w,y,intArrayOf(0xff76db6a.toInt(),0xffffc94a.toInt(),0xffee5149.toInt()),null,Shader.TileMode.CLAMP);c.drawRoundRect(x+1,y+1,x+1+(w-2)*a,y+7,3f,3f,p);p.shader=null}}
}
