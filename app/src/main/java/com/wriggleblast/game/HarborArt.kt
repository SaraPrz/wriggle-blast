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
    }
    private val ink=0xff20303b.toInt()
    private val cream=0xffffe8b5.toInt()
    private val navy=0xff162e48.toInt()
    private val gold=0xfff4bd64.toInt()
    private val warmWhite=0xfffff4d9.toInt()
    val gems=intArrayOf(0xffef454f.toInt(),0xff70d246.toInt(),0xffffc32d.toInt(),0xff20bff0.toInt(),0xffbd63ee.toInt(),0xff8394a3.toInt())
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
    private val panorama by lazy { sprite(com.wriggleblast.game.R.drawable.harbor_panorama_deluxe,1600,896) }
    private val captains by lazy { arrayOf(sprite(com.wriggleblast.game.R.drawable.captain_coco_deluxe,360,336),sprite(com.wriggleblast.game.R.drawable.captain_finley_deluxe,360,336)) }
    private val blinkCaptains by lazy { arrayOf(sprite(R.drawable.captain_coco_blink,360,336),sprite(R.drawable.captain_finley_blink,360,336)) }
    private val cannon by lazy { sprite(com.wriggleblast.game.R.drawable.captain_cannon,300,144) }
    private fun image(c:Canvas,b:Bitmap,l:Float,t:Float,r:Float,bot:Float,alpha:Int=255){
        solid(Color.WHITE);p.alpha=alpha;bitmapRect.set(l,t,r,bot);c.drawBitmap(b,null,bitmapRect,p);p.alpha=255
    }
    fun background(c:Canvas){image(c,panorama,0f,0f,1000f,560f)}
    private fun alpha(color:Int,a:Float):Int=(color and 0xffffff) or ((a.coerceIn(0f,1f)*255f).toInt() shl 24)
    private fun glowSpot(c:Canvas,x:Float,y:Float,r:Float,color:Int){
        solid(Color.WHITE);p.shader=RadialGradient(x,y,r,intArrayOf(color,color and 0xffffff),null,Shader.TileMode.CLAMP)
        c.drawCircle(x,y,r,p);p.shader=null
    }
    fun arenaAtmosphere(c:Canvas,t:Float){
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
        val strength=(abs(surge)/35f).coerceIn(0f,1f)
        fun surface(i:Int)=y+sin(i*.33f+t*3.1f)*(3.2f+strength*2f)+sin(i*.15f-t*1.6f)*1.5f
        val q=Path().apply{moveTo(x,surface(0));for(i in 1..32)lineTo(x+i*w/32,surface(i*3));lineTo(x+w,560f);lineTo(x,560f);close()}
        solid(Color.WHITE);p.shader=LinearGradient(0f,y,0f,560f,intArrayOf(0xff47d8d1.toInt(),0xff149eb5.toInt(),0xff185b8a.toInt()),floatArrayOf(0f,.35f,1f),Shader.TileMode.CLAMP)
        c.drawPath(q,p);p.shader=null
        c.save();c.clipPath(q)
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
    fun wake(c:Canvas,x:Float,y:Float,time:Float,velocity:Float){
        val speed=abs(velocity).coerceIn(0f,1f);val direction=if(velocity>=0f)-1f else 1f
        c.save();c.translate(x,y)
        for(i in 0..4){val phase=(time*(1.1f+speed)+i*.19f)%1f;val spread=24f+phase*(18+speed*33)
            val a=(1-phase)*(.36f+speed*.32f);val col=alpha(0xffdcfff7.toInt(),a)
            for(sign in -1..1 step 2){val s=sign.toFloat();bez(c,col,2.1f-phase){moveTo(s*spread+direction*speed*phase*18,5f+phase*6f);quadTo(s*(spread+8),2f+phase*7f,s*(spread+15),5f+phase*8f)}}
        }
        for(i in 0..8){val phase=(time*2.1f+i*.17f)%1f;val dx=(if(i%2==0)-1 else 1)*(32f+phase*(8+speed*26));val dy=3f-sin(phase*PI).toFloat()*(4+speed*13)
            dot(c,dx+direction*phase*speed*15,dy,1.3f+(1-phase)*1.2f,alpha(Color.WHITE,(1-phase)*(.25f+speed*.6f)))}
        c.restore()
    }
    fun waterImpact(c:Canvas,x:Float,y:Float,age:Float){
        val a=(1-age).coerceIn(0f,1f)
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
        val key=UiKey(w,h,r,0,0)
        val bm=uiCache.get(key)?:Bitmap.createBitmap(ceil(w+8).toInt(),ceil(h+10).toInt(),Bitmap.Config.ARGB_8888).also{paintPanel(Canvas(it),4f,2f,w,h,r);uiCache.put(key,it)}
        image(c,bm,x-4f,y-2f,x-4f+bm.width,y-2f+bm.height)
    }
    private fun paintPanel(c:Canvas,x:Float,y:Float,w:Float,h:Float,r:Float){
        rect(c,x-2,y+4,w+4,h+2,0x80302532.toInt(),r)
        gradient(y,y+h,0xffe6bd74.toInt(),0xff9c653f.toInt());c.drawRoundRect(x,y,x+w,y+h,r,r,p);p.shader=null
        gradient(y+4,y+h-4,0xff31536b.toInt(),0xff182e46.toInt());c.drawRoundRect(x+4,y+4,x+w-4,y+h-4,r-3,r-3,p);p.shader=null
        rect(c,x+12,y+5,w-24,1.6f,0x88fff0bd.toInt(),1f)
    }
    fun barrier(c:Canvas,open:Boolean,time:Float){
        fun column(top:Float,bottom:Float){
            if(bottom<=top)return
            rect(c,491f,top,18f,bottom-top,0xff624936.toInt(),3f)
            rect(c,494f,top,12f,bottom-top,0xffc7a477.toInt(),3f)
            line(c,496f,top,496f,bottom,0xffead3a1.toInt(),2f)
            var y=top+12f;while(y<bottom-5f){dot(c,500f,y,2.4f,0xff72533b.toInt());y+=27f}
        }
        val hi=MovingGate.top(time);val lo=MovingGate.bottom(time)
        if(MovingGate.half(time)>0.01f){
            column(MovingGate.TOP,hi);column(lo,MovingGate.BOTTOM)
            for(y in listOf(hi,lo)){rect(c,486f,y-3f,28f,6f,0xff192e3c.toInt(),3f);rect(c,489f,y-2f,22f,4f,if(open)0xffb7f4b4.toInt()else 0xffffbd72.toInt(),2f)}
            var y=hi+12f;while(y<lo-6f){line(c,500f,y,500f,y+4f,0x55c7ffdb,1.5f);y+=14f}
        }else{
            column(MovingGate.TOP,MovingGate.BOTTOM)
            rect(c,485f,hi-13f,30f,26f,0xff523c32.toInt(),5f)
            rect(c,488f,hi-10f,24f,20f,0xffb98756.toInt(),4f)
            line(c,492f,hi,508f,hi,0xffffbd72.toInt(),4f)
        }
        // The aperture and amber shutter carriage communicate the state without countdown labels.
    }
    private val hazardSprites by lazy { Array(HazardKind.values().size){kind->
        Bitmap.createBitmap(120,120,Bitmap.Config.ARGB_8888).also{bitmap->
            val c=Canvas(bitmap);c.translate(60f,60f);c.scale(1.7f,1.7f)
            when(HazardKind.values()[kind]){
                HazardKind.ANVIL->{
                    path(c,poly(-32f,-19f,28f,-19f,32f,-12f,12f,-5f,7f,9f,22f,18f,22f,25f,-23f,25f,-23f,18f,-8f,9f,-13f,-5f,-27f,-10f),0xff657783.toInt(),ink,3f)
                    path(c,poly(-30f,-19f,28f,-19f,19f,-13f,-24f,-13f),0xffc3d1d1.toInt(),ink,1.4f)
                    line(c,-18f,18f,17f,18f,0xffa9b9be.toInt(),3f);dot(c,-3f,-3f,2.8f,ink)
                }
                HazardKind.SAFE->{
                    rect(c,-29f,-31f,58f,62f,ink,8f);rect(c,-26f,-28f,52f,56f,0xff63817f.toInt(),6f)
                    rect(c,-21f,-22f,42f,44f,0xffb4c6b6.toInt(),5f);rect(c,-18f,-19f,36f,38f,0xff627a74.toInt(),4f)
                    for(x in listOf(-23f,23f))for(y in listOf(-25f,25f))dot(c,x,y,2.5f,0xffd5e0cb.toInt())
                    dot(c,1f,0f,11f,ink);dot(c,1f,0f,8f,0xffd2c292.toInt());line(c,-5f,0f,7f,0f,ink,3f);line(c,1f,-6f,1f,6f,ink,3f)
                    rect(c,13f,-7f,5f,15f,0xffdccca4.toInt(),2f)
                }
                HazardKind.TIRE->{
                    dot(c,0f,0f,28f,ink);dot(c,0f,0f,25f,0xff46515d.toInt())
                    for(i in 0..11){val v=i*PI/6;val x=cos(v).toFloat();val y=sin(v).toFloat();line(c,x*18,y*18,x*25,y*25,0xff1a2530.toInt(),3f)}
                    dot(c,0f,0f,16f,0xff7c8790.toInt());dot(c,0f,0f,11f,ink);dot(c,0f,0f,8f,0xffb6d6d1.toInt())
                }
                HazardKind.DUCK->{
                    ellipse(c,-29f,-3f,55f,30f,0xffffc83f.toInt())
                    ellipse(c,-12f,-29f,34f,35f,0xffffdb56.toInt())
                    path(c,poly(18f,-13f,34f,-8f,31f,-1f,18f,0f),0xffff8c41.toInt(),ink,1.8f)
                    dot(c,10f,-17f,3.8f,ink);dot(c,11f,-18f,1.3f,Color.WHITE)
                    oval(c,-21f,4f,24f,13f,0xffeda231.toInt());oval(c,-17f,5f,18f,6f,0xffffe28b.toInt())
                    path(c,poly(-27f,4f,-35f,-5f,-25f,-2f),0xffffcd45.toInt(),ink,1.5f)
                }
            }
        }
    }}
    fun hazard(c:Canvas,h:Hazard,water:Float,time:Float,y:Float=h.y,angle:Float=h.angle){
        val dangerous=h.kind.damage>0
        if(h.waterAge<0f){
            val color=if(dangerous)0xffffb16e.toInt()else 0xffc9f8b5.toInt()
            oval(c,h.x-29f,water-5f,58f,8f,if(dangerous)0x996c3330.toInt()else 0x55547965)
            if(h.warning>0f){
                rect(c,h.x-20f,82f,40f,25f,0xff233746.toInt(),5f)
                label(c,"!",h.x,101f,22f,color,true,true);line(c,h.x,109f,h.x,122f,color,3f)
                if(h.shotId==0)return
            }
        }
        c.save();c.rotate(angle,h.x,y)
        val r=h.kind.radius*1.25f;bitmapRect.set(h.x-r,y-r,h.x+r,y+r);solid(Color.WHITE);c.drawBitmap(hazardSprites[h.kind.ordinal],null,bitmapRect,p);c.restore()
        if(h.waterAge>=0f&&h.waterAge<h.kind.floatTime)line(c,h.x-r,water+3f,h.x+r,water+3f,0x99dcfff5.toInt(),2f)
    }
    private fun gemPath(x:Float,y:Float,r:Float):Path=Path().apply{for(i in 0..5){val a=(i*60+30)*PI/180;val xx=x+cos(a).toFloat()*r;val yy=y+sin(a).toFloat()*r;if(i==0)moveTo(xx,yy)else lineTo(xx,yy)};close()}
    private val tiles by lazy{Array(gems.size){i->Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888).also{bm->
        val c=Canvas(bm);val color=gems[i]
        val outer=gemPath(48f,48f,43f);path(c,outer,shade(color,.40f),0xff243247.toInt(),3.4f)
        val rim=gemPath(48f,46f,39f)
        solid(Color.WHITE);p.shader=LinearGradient(14f,8f,78f,85f,intArrayOf(glow(color,.82f),color,shade(color,.57f)),floatArrayOf(0f,.42f,1f),Shader.TileMode.CLAMP);c.drawPath(rim,p);p.shader=null
        val face=gemPath(48f,46f,30f)
        solid(Color.WHITE);p.shader=RadialGradient(35f,28f,54f,intArrayOf(glow(color,.66f),color,shade(color,.71f)),floatArrayOf(0f,.42f,1f),Shader.TileMode.CLAMP);c.drawPath(face,p);p.shader=null
        path(c,poly(48f,7f,82f,26f,74f,32f,48f,16f,22f,32f,14f,26f),glow(color,.76f))
        path(c,poly(14f,26f,22f,32f,22f,60f,14f,66f),glow(color,.24f))
        path(c,poly(82f,26f,74f,32f,74f,60f,82f,66f),shade(color,.65f))
        path(c,poly(48f,85f,14f,66f,22f,60f,48f,76f,74f,60f,82f,66f),shade(color,.54f))
        line(c,24f,29f,43f,18f,0xeaffffff.toInt(),2.5f);line(c,18f,32f,18f,43f,0x8cffffff.toInt(),1.8f)
        // Each color has its own etched symbol, so matches don't rely only on hue.
        val mark=shade(color,.24f);val hi=0xeaffffff.toInt()
        when(i){
            0->{path(c,poly(48f,30f,62f,46f,48f,62f,34f,46f),mark,hi,1.4f)}
            1->{dot(c,48f,46f,14f,mark);dot(c,45f,43f,5f,hi)}
            2->{path(c,poly(48f,31f,64f,58f,32f,58f),mark,hi,1.4f)}
            3->{rect(c,34f,32f,28f,28f,mark,3f);line(c,38f,36f,57f,36f,hi,1.3f)}
            4->{val star=Path().apply{for(k in 0..9){val a=k*PI/5-PI/2;val rr=if(k%2==0)15f else 6f;val x=48+cos(a).toFloat()*rr;val y=46+sin(a).toFloat()*rr;if(k==0)moveTo(x,y)else lineTo(x,y)};close()};path(c,star,mark,hi,1.3f)}
            else->{line(c,37f,36f,59f,57f,mark,5f);line(c,59f,36f,37f,57f,mark,5f);line(c,37f,35f,59f,56f,hi,1.4f)}
        }
    }}}
    fun gem(c:Canvas,x:Float,y:Float,col:Int,r:Float=TILE_RADIUS){solid(Color.WHITE);val s=r*1.11f;val bm=tiles[col.coerceIn(0,5)];bitmapRect.set(x-s,y-s,x+s,y+s);solid(Color.WHITE);c.drawBitmap(bm,null,bitmapRect,p)}
    private val matchRing=gemPath(0f,0f,19.5f)
    val colorNames=arrayOf("RED","GREEN","GOLD","BLUE","VIOLET","GRAY")
    fun liveGem(c:Canvas,cell:Cell,t:Float,ammo:Int){
        gem(c,cell.x,cell.y,cell.color)
        c.save();c.translate(cell.x,cell.y)
        if(cell.color==ammo&&ammo!=GRAY){
            solid(0xff141e28.toInt());p.style=Paint.Style.STROKE;p.strokeWidth=6f;c.drawPath(matchRing,p)
            p.color=Color.WHITE;p.strokeWidth=3.5f;c.drawPath(matchRing,p);p.style=Paint.Style.FILL
            // A small corner notch stays visible even when the tile color is very light.
            line(c,-7f,-14f,0f,-18f,0xfffff6d2.toInt(),3f)
        }else if(ammo>=0){solid(0x26121e30);c.drawPath(matchRing,p)}
        if(cell.supply in 0..2){
            // A corner token leaves the central color symbol visible.
            val xx=11f;val yy=-11f
            dot(c,xx,yy,12.1f,0xff142333.toInt())
            dot(c,xx,yy,10.1f,itemColor(cell.supply))
            dot(c,xx,yy,8.1f,0xff253849.toInt())
            c.save();c.translate(xx,yy);c.scale(.67f,.67f);ability(c,0f,0f,cell.supply,true);c.restore()
        }
        c.restore()
    }
    fun ammoSwatch(c:Canvas,x:Float,y:Float,w:Float,h:Float,ammo:Int,bomb:Boolean,pulse:Float=0f){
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
        label(c,"NEXT",x+148f,y+21f,10f,cream,true,true)
        gem(c,x+148f,y+36f,if(bomb)ammo else next,11f)
    }
    fun effect(c:Canvas,b:Burst){
        when(b.kind){
            0->explosion(c,b)
            7->{val t=(1f-b.ttl/.28f).coerceIn(0f,1f);val f=1f-t
                if(t<.24f){c.save();c.scale(1f+.12f*t/.24f,1f-.22f*t/.24f,b.x,b.y);gem(c,b.x,b.y,b.color,19f);c.restore()}
                else{for(i in 0..3){val angle=i*PI/2+b.x*.07;val d=7f+28f*t;val x=b.x+cos(angle).toFloat()*d;val y=b.y+sin(angle).toFloat()*d+t*t*15f;dot(c,x,y,5f*f,alpha(gems[b.color.coerceIn(0,5)],f));dot(c,x-1f,y-1f,2f*f,alpha(Color.WHITE,f))}}
            }
            1->{val f=(b.ttl/.38f).coerceIn(0f,1f);val col=gems[b.color.coerceIn(0,5)];solid(alpha(col,f*.8f));p.style=Paint.Style.STROKE;p.strokeWidth=4f*f;c.drawCircle(b.x,b.y,10f+12f*(1-f),p);p.style=Paint.Style.FILL;dot(c,b.x,b.y,7f*f,alpha(Color.WHITE,f*.7f))}
            2->{val f=(b.ttl/.55f).coerceIn(0f,1f);val radius=12f+(1-f)*BOMB_RADIUS;solid(alpha(0xffffcd78.toInt(),f));p.style=Paint.Style.STROKE;p.strokeWidth=5f*f;c.drawCircle(b.x,b.y,radius,p);p.style=Paint.Style.FILL;glowSpot(c,b.x,b.y,32f+35f*(1-f),alpha(0xffffa657.toInt(),f*.7f))}
            3->waterImpact(c,b.x,b.y,(1-b.ttl/.38f).coerceIn(0f,1f))
            8->{val f=(b.ttl/.38f).coerceIn(0f,1f);for(j in -2..2)line(c,b.x+j*3f,b.y,b.x+j*13f*(1-f),b.y-18f*(1-f),alpha(gold,f),2f)}
            10->waterImpact(c,b.x,b.y,(1-b.ttl/.38f).coerceIn(0f,1f))
            11->{val f=(b.ttl/.38f).coerceIn(0f,1f);label(c,"DODGE!",b.x,b.y-38f,19f,alpha(cream,f),true,true);line(c,b.x,b.y-30f,b.x,b.y-10f,alpha(0xffffb16e.toInt(),f),3f)}
            9->{val f=(b.ttl/.38f).coerceIn(0f,1f);label(c,"!",b.x,b.y-17f-12f*(1-f),20f,alpha(cream,f),true,true)}
            4,5,6->{val f=(b.ttl/.7f).coerceIn(0f,1f);val col=when(b.kind){4->0xff77e4ff.toInt();5->0xff9aef9a.toInt();else->itemColor(b.color)}
                solid(alpha(col,f*.8f));p.style=Paint.Style.STROKE;p.strokeWidth=3f*f;c.drawOval(b.x-18f-(1-f)*34f,b.y-7f-(1-f)*12f,b.x+18f+(1-f)*34f,b.y+7f+(1-f)*12f,p);p.style=Paint.Style.FILL
                if(b.kind==5)for(j in 0..2){val xx=b.x+(j-1)*19f;val yy=b.y-20f-(1-f)*34f-j*7f;line(c,xx-5f,yy,xx+5f,yy,alpha(col,f),3f);line(c,xx,yy-5f,xx,yy+5f,alpha(col,f),3f)}
            }
        }
    }

    fun character(c:Canvas,side:Int,x:Float,y:Float,aim:Float,ammo:Int,time:Float,zoom:Float=1f,hit:Boolean=false,charge:Float=0f,recoil:Float=0f,lean:Float=0f,hitPulse:Float=0f,bomb:Boolean=false,motion:CaptainMotion?=null){
        c.save();c.translate(x,y);c.scale(zoom,zoom)
        oval(c,-38f,8f,76f,11f,0x4423425c)
        val tilt=motion?.tilt?:0f;val heave=motion?.heave?:sin(time*2.1f+side)*.8f
        val pose=motion?.pose?:0;val reaction=motion?.reaction?:0f
        val blink=(time+side*1.31f)%4.7f in 4.5f..4.69f
        val sprite=if(blink||pose==4||pose==3||pose==7)blinkCaptains[side]else captains[side]
        // The hull is a cropped layer of the original illustration. The upper body is
        // a second clipped layer, with independent weight shift and pose deformation.
        c.save();c.translate(0f,heave);c.rotate(tilt,0f,-9f)
        c.save();c.clipRect(-50f,-23f,50f,20f)
        image(c,sprite,-47f,-72f,47f,15.7f);c.restore()
        c.save();c.clipRect(-50f,-78f,50f,-23f)
        val stretch=when(pose){2->-.025f;3->-.07f*reaction;4->-.10f*reaction;7->-.065f*reaction;5,6->.065f*reaction;else->0f}
        c.rotate((motion?.bodyLean?:-lean*2f)+if(pose==4)reaction*4f else 0f,0f,-23f)
        c.scale(1f-stretch*.4f,1f+stretch,0f,-23f)
        image(c,sprite,-47f,-72f,47f,15.7f)
        c.restore();c.restore()
        // The launcher pivot is never translated by cosmetic hull/body springs.
        c.save();c.translate(0f,-FlightPhysics.PIVOT);c.rotate(-aim)
        val kick=if(charge>0f||pose==2)0f else recoil*7f
        image(c,cannon,-8f-kick,-11f,FlightPhysics.MUZZLE-kick,11f)
        val ammoColor=if(bomb)0xffffbb65.toInt()else gems[ammo.coerceIn(0,5)]
        line(c,7f-kick,-3.3f,26f-kick,-3.3f,navy,8f);line(c,7f-kick,-3.3f,26f-kick,-3.3f,ammoColor,7f)
        dot(c,22f-kick,0f,8f,navy);if(bomb)ability(c,22f-kick,0f,0,true)else gem(c,22f-kick,0f,ammo,10f)
        dot(c,FlightPhysics.MUZZLE-kick,0f,6f,navy);dot(c,FlightPhysics.MUZZLE-kick,0f,4.8f,ammoColor);dot(c,FlightPhysics.MUZZLE-kick-1.5f,-1.7f,1.3f,Color.WHITE)
        if(charge>0f){glowSpot(c,FlightPhysics.MUZZLE,0f,7f+charge*9f,alpha(ammoColor,.65f));dot(c,FlightPhysics.MUZZLE,0f,2.5f+charge*2.4f,0xcaffffff.toInt())}
        if(recoil>.12f){glowSpot(c,38f,0f,14f*recoil+6f,alpha(0xffffb346.toInt(),recoil));path(c,poly(33f,-4f,43f,-9f,41f,-3f,53f,0f,41f,3f,43f,9f,33f,4f),alpha(0xffffe4a0.toInt(),recoil))}
        c.restore();c.restore()
    }
    // Dedicated original cartoon head/body poses. No normal gameplay sprite deformation.
    private val panicHeads by lazy {Array(2){side->Array(3){pose->
        Bitmap.createBitmap(112,112,Bitmap.Config.ARGB_8888).also{bitmap->
            val c=Canvas(bitmap);c.translate(56f,56f)
            val fur=if(side==0)0xffd77d43.toInt()else 0xff65a9bd.toInt()
            val dark=if(side==0)0xff713b2e.toInt()else 0xff356779.toInt()
            val pale=if(side==0)0xffffddb0.toInt()else 0xffe6f4ec.toInt()
            if(side==0){
                path(c,poly(-35f,-19f,-43f,-47f,-13f,-32f),fur,ink,3f)
                path(c,poly(35f,-19f,43f,-47f,13f,-32f),fur,ink,3f)
                path(c,poly(-32f,-27f,-36f,-39f,-20f,-30f),0xfff0ac86.toInt())
                path(c,poly(32f,-27f,36f,-39f,20f,-30f),0xfff0ac86.toInt())
            }else{ellipse(c,-43f,-35f,25f,26f,fur);ellipse(c,18f,-35f,25f,26f,fur)}
            ellipse(c,-39f,-34f,78f,68f,fur)
            ellipse(c,-30f,-5f,60f,35f,pale)
            if(side==0){ellipse(c,-31f,-17f,24f,23f,dark);ellipse(c,7f,-17f,24f,23f,dark)}
            for(i in -1..1 step 2){
                val x=i*15f
                if(pose==2){line(c,x-7f,-8f,x+7f,-4f,ink,3.8f);line(c,x-6f,-3f,x+6f,-9f,ink,2.4f)}
                else{
                    ellipse(c,x-10f,-22f,20f,27f,Color.WHITE)
                    dot(c,x+(if(pose==0)2f else 0f),-8f,4.2f,ink);dot(c,x+1f,-10f,1.3f,Color.WHITE)
                    line(c,x-8f,-26f,x+8f,-29f+i*4f,dark,3.3f)
                }
                oval(c,x-9f,8f,18f,9f,0x55ff8b79)
            }
            ellipse(c,-6f,1f,12f,8f,ink)
            if(pose==2){bez(c,ink,3f){moveTo(-10f,20f);quadTo(0f,9f,10f,20f)}}
            else{ellipse(c,-9f,13f,18f,if(pose==0)19f else 23f,0xff603b37.toInt());oval(c,-5f,24f,10f,6f,0xffe68d83.toInt())}
            // Familiar captain cap and gold insignia.
            path(c,poly(-30f,-34f,-22f,-49f,23f,-49f,31f,-34f),navy,ink,3f)
            rect(c,-34f,-36f,68f,8f,gold,3f);dot(c,0f,-40f,4.8f,gold);dot(c,0f,-40f,2f,navy)
        }
    }}}
    fun sinking(c:Canvas,side:Int,b:Boat,time:Float,motion:CaptainMotion,age:Float=b.lifeTime,water:Float=b.water){
        if(b.phase==LifePhase.ELIMINATED||b.phase==LifePhase.ALIVE)return
        val t=(age/SinkingMotion.SUBMERGE).coerceIn(0f,1f)
        val fade=1f-(age/SinkingMotion.DURATION).coerceIn(0f,1f)
        if(b.phase==LifePhase.SINKING){
            val impact=exp(-age*10f)
            val hullDepth=106f*t*t
            val hullTilt=(if(b.deathCause==2)-1f else 1f)*(sin(age*12f)*13f*(1-t)+25f*t)
            val bodyDepth=112f*((t-.15f)/.85f).coerceIn(0f,1f).pow(2)
            val slip=sin(t*PI.toFloat())*18f
            c.save();c.clipRect(side*500f,43f,(side+1)*500f,water+1f)
            // Existing wooden hull and cannon are a separate animated assembly.
            c.save();c.translate(b.x,water+hullDepth+impact*6f);c.rotate(hullTilt)
            c.save();c.clipRect(-50f,-23f,50f,20f);image(c,captains[side],-47f,-72f,47f,15.7f);c.restore()
            c.save();c.translate(4f,-17f);c.rotate(-b.aim+age*35f);image(c,cannon,-8f,-11f,35f,11f);c.restore()
            // Flooding over the gunwale progresses independently of the hull.
            oval(c,-39f,-11f,78f,12f+t*9f,0xb85bb9c8.toInt())
            for(i in -2..2)line(c,i*14f,-10f,i*14f+7f,-10f+sin(age*15f+i)*3f,0xffb3e5e0.toInt(),2f)
            c.restore()
            c.save();c.translate(b.x+slip,water-28f+bodyDepth-impact*10f);c.rotate(-hullTilt*.65f+sin(age*17f)*7f*(1-t))
            val fur=if(side==0)0xffd77d43.toInt()else 0xff65a9bd.toInt()
            val pale=if(side==0)0xffffddb0.toInt()else 0xffe6f4ec.toInt()
            ellipse(c,-20f,-21f,40f,41f,fur)
            ellipse(c,-11f,-8f,22f,27f,pale)
            // Independently jointed arms flail, then reach up as the body slips.
            for(i in -1..1 step 2){
                val wave=sin(age*19f+i*1.7f)
                val elbowX=i*(22f+7f*wave);val elbowY=-5f-12f*wave
                val handX=i*(31f-5f*t);val handY=-19f-16f*wave-17f*t
                line(c,i*12f,-7f,elbowX,elbowY,ink,13f);line(c,elbowX,elbowY,handX,handY,ink,13f)
                line(c,i*12f,-7f,elbowX,elbowY,fur,9f);line(c,elbowX,elbowY,handX,handY,fur,9f);dot(c,handX,handY,6f,pale)
            }
            val pose=if(age<.23f)0 else if(t<.78f)1 else 2
            val head=panicHeads[side][pose];val hy=-29f-3f*sin(age*12f)
            bitmapRect.set(-36f,hy-36f,36f,hy+36f);solid(Color.WHITE);c.drawBitmap(head,null,bitmapRect,p)
            c.restore();c.restore()
            // Fatal contact star, then splash droplets driven by elapsed time.
            if(age<.28f){val yy=water-78f;for(i in 0..5){val ang=i*PI/3;val rr=14f+age*60f;line(c,b.x+cos(ang).toFloat()*rr,yy+sin(ang).toFloat()*rr,b.x+cos(ang).toFloat()*(rr+8f),yy+sin(ang).toFloat()*(rr+8f),alpha(gold,1f-age/.28f),3f)}}
            for(i in 0..5){val q=(age*2.7f+i*.17f)%1f;val dir=if(i%2==0)-1 else 1;dot(c,b.x+dir*(18f+q*34f),water-4f-4f*q*(1f-q)*35f,2.8f*(1f-q)+1f,alpha(0xffc7fff5.toInt(),fade))}
        }
        for(i in 0..2){val spread=24f+age*19f+i*12f;solid(alpha(0xffcbfff3.toInt(),fade*.55f));p.style=Paint.Style.STROKE;p.strokeWidth=2f;c.drawOval(b.x-spread,water-4f-i*2f,b.x+spread,water+4f+i*3f,p);p.style=Paint.Style.FILL}
        for(i in 0..4){val u=(age*1.5f+i*.21f)%1f;dot(c,b.x+(i-2)*9f,water+18f*(1f-u),2f+(i%3)*.65f,alpha(0xffddfff8.toInt(),fade*(1f-u)*.7f))}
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
            label(c,"+1 "+itemName(item),x,cy,18f,alpha(itemColor(item),pickup),true,true)
        }
    }
    fun ammoBadge(c:Canvas,x:Float,y:Float,ammo:Int,next:Int){
        panel(c,x-49f,y-13f,98f,27f,8f)
        gem(c,x-34f,y,ammo,10.4f);label(c,"NOW",x-10f,y+4f,10f,Color.WHITE,true,true)
        gem(c,x+23f,y,next,7.8f);label(c,"NEXT",x+37f,y+4f,7f,0xffd0e3e7.toInt(),true)
    }
    private fun itemColor(kind:Int)=when(kind){0->0xffedb45f.toInt();1->0xff53c8f3.toInt();else->0xff85e89a.toInt()}
    private fun itemName(kind:Int)=when(kind){0->"BOMB";1->"TIDE";else->"HEAL"}
    fun supply(c:Canvas,x:Float,y:Float,kind:Int){
        rect(c,x-17f,y-17f,34f,34f,navy,7f)
        rect(c,x-15f,y-15f,30f,30f,itemColor(kind),6f)
        rect(c,x-12f,y-12f,24f,24f,0xff29384b.toInt(),5f)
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
        if(d.crate){supply(c,d.x,d.y,d.item)}else{gem(c,d.x,d.y,d.color,if(sinking)13f else 17f);if(!sinking){line(c,d.x-8f,d.y+7f,d.x+8f,d.y+7f,0xff3d2026.toInt(),3f)}}
        c.restore()
        if(d.crate&&!sinking&&d.waterAge<0f){label(c,itemName(d.item),d.x,d.y-22f,12f,Color.WHITE,true,true)}
        if(d.waterAge>=0f){
            if(d.crate&&!sinking){val remain=(1f-d.waterAge/CRATE_FLOAT).coerceIn(0f,1f)
                rect(c,d.x-14f,d.y-24f,28f,4f,navy,2f);rect(c,d.x-13f,d.y-23f,26f*remain,2f,gold,1f)}
            val f=if(sinking)fade else .9f
            line(c,d.x-18f,water+2f,d.x-7f,water+2f,alpha(0xffddfff7.toInt(),f*.8f),1.5f)
            line(c,d.x+7f,water+2f,d.x+18f,water+2f,alpha(0xffddfff7.toInt(),f*.8f),1.5f)
            if(sinking)for(i in 0..2){val by=water+5f+age*18f-i*6f;if(by>water){dot(c,d.x+(i-1)*6f,by,1.8f,alpha(0xffcbfff8.toInt(),fade*.6f))}}
        }
    }
    fun badgePortrait(c:Canvas,side:Int,x:Float,y:Float,r:Float){
        dot(c,x,y,r+2,0xff3d3035.toInt());dot(c,x,y,r,0xffdfb76d.toInt())
        c.save();val clip=Path().apply{addCircle(x,y,r-2,Path.Direction.CW)};c.clipPath(clip)
        dot(c,x,y,r-2,if(side==0)0xffb95d46.toInt()else 0xff478baa.toInt())
        image(c,captains[side],x-r*1.65f,y-r*.95f,x+r*1.65f,y+r*2.13f)
        c.restore()
    }
    fun title(c:Canvas,x:Float,y:Float,scale:Float=1f){
        c.save();c.translate(x,y);c.scale(scale,scale)
        path(c,poly(-140f,6f,-165f,-19f,-118f,-13f,-130f,-42f,-85f,-22f,0f,-33f,85f,-22f,130f,-42f,118f,-13f,165f,-19f,140f,6f,158f,33f,103f,28f,0f,45f,-103f,28f,-158f,33f),0xffe6a544.toInt(),0xff55403a.toInt(),3f)
        wood(c,-134f,-21f,268f,69f);label(c,"WRIGGLE",0f,4f,39f,0xff91edff.toInt(),true,true);label(c,"BLAST",0f,43f,51f,0xffffd260.toInt(),true,true);c.restore()
    }
    fun ability(c:Canvas,x:Float,y:Float,kind:Int,active:Boolean){
        val color=if(!active)0xffaeb9b6.toInt()else when(kind){0->0xffffcf75.toInt();1->0xffb0f3ff.toInt();else->0xffddffc0.toInt()}
        when(kind){
            0->{dot(c,x,y,9f,color);dot(c,x,y,6.5f,0xff293844.toInt());dot(c,x-3,y-3,2f,color);line(c,x+3,y-8,x+7,y-14,color,2.4f);dot(c,x+8,y-14,2.8f,color)}
            1->{for(i in 0..2)bez(c,color,2.5f){moveTo(x-11,y-6+i*6f);quadTo(x-4,y-13+i*6f,x+2,y-6+i*6f);quadTo(x+7,y+i*6f,x+12,y-6+i*6f)}}
            else->{rect(c,x-4,y-11,8f,22f,color,2f);rect(c,x-11,y-4,22f,8f,color,2f)}
        }
    }
    fun spark(c:Canvas,x:Float,y:Float,vx:Float,vy:Float,life:Float,color:Int,size:Float,water:Boolean){
        val a=life.coerceIn(0f,1f)
        if(water){line(c,x,y,x-vx*.023f,y-vy*.023f,alpha(0xffc7fffc.toInt(),a),size*.55f);dot(c,x,y,size*a,alpha(Color.WHITE,a*.85f))}
        else{val col=gems[color.coerceIn(0,5)];c.save();c.translate(x,y);c.rotate((x+y)*3f)
            path(c,poly(-size*a,-size*.7f*a,size*a,-size*.4f*a,size*.3f*a,size*a),alpha(col,a),alpha(Color.WHITE,a*.6f),.7f);c.restore()}
    }
    fun blastArea(c:Canvas,x:Float,y:Float){solid(0x33ffb65c);c.drawCircle(x,y,BOMB_RADIUS,p);p.color=0xffffc875.toInt();p.style=Paint.Style.STROKE;p.strokeWidth=2.2f;c.drawCircle(x,y,BOMB_RADIUS,p);p.style=Paint.Style.FILL}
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
    fun projectile(c:Canvas,s:Shot){
        val color=if(s.bomb)0xffeec060.toInt()else gems[s.color.coerceIn(0,5)]
        for(i in 6 downTo 1){
            val f=i/6f;val dt=min(s.age,.010f*i);val x=s.x-s.vx*dt;val y=s.y-s.vy*dt+.5f*G*dt*dt
            dot(c,x,y,1.8f+(1-f)*4.1f,alpha(color,(1-f)*.65f))
            if(i%3==0)dot(c,x,y,1.4f,alpha(Color.WHITE,(1-f)*.5f))
        }
        if(s.bomb){
            glowSpot(c,s.x,s.y,15f,0x88ffb650.toInt());dot(c,s.x,s.y,9.5f,navy);dot(c,s.x,s.y,7.8f,0xff61717b.toInt());dot(c,s.x-2.5f,s.y-3,2.4f,0xffbcced2.toInt())
            line(c,s.x+3,s.y-6,s.x+6,s.y-10,0xffe6ac5a.toInt(),2f);dot(c,s.x+6,s.y-10,2.6f,gold)
        }else{glowSpot(c,s.x,s.y,12f,alpha(color,.68f));c.save();c.rotate((atan2(s.vy,s.vx)*180f/PI.toFloat()),s.x,s.y);gem(c,s.x,s.y,s.color,8.2f);c.restore()}
    }
    fun crate(c:Canvas,x:Float,y:Float){
        c.save();c.translate(x,y);rect(c,-14f,-12f,28f,27f,0x44333b4c,5f)
        wood(c,-12f,-12f,24f,24f);line(c,-10f,-9f,10f,9f,0xff704a38.toInt(),3.8f);line(c,10f,-9f,-10f,9f,0xff704a38.toInt(),3.8f)
        line(c,-10f,-10f,10f,8f,0xffdca16a.toInt(),1.2f);line(c,10f,-10f,-10f,8f,0xffdca16a.toInt(),1.2f);dot(c,0f,0f,8f,navy);dot(c,0f,0f,6.6f,gold);label(c,"!",0f,4f,12f,navy)
        c.restore()
    }
    fun explosion(c:Canvas,b:Burst){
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
    fun button(c:Canvas,x:Float,y:Float,w:Float,h:Float,t:String,color:Int,down:Boolean=false){
        val yy=y+if(down)2.5f else 0f
        val key=UiKey(w,h,0f,color,1)
        val bm=uiCache.get(key)?:Bitmap.createBitmap(ceil(w).toInt(),ceil(h+5f).toInt(),Bitmap.Config.ARGB_8888).also{paintButton(Canvas(it),0f,0f,w,h,color);uiCache.put(key,it)}
        image(c,bm,x,yy,x+bm.width,yy+bm.height)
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
    fun hud(c:Canvas,s:Int,b:Boat,cpu:Boolean,health:Float=b.hp.toFloat(),ammoPulse:Float=0f,bomb:Boolean=b.bombSelected){
        val x=s*500f;val team=if(s==0)0xffd25445.toInt()else 0xff338cbd.toInt()
        panel(c,x+5,4f,490f,39f,9f)
        gradient(8f,38f,glow(team,.20f),shade(team,.63f));c.drawRoundRect(x+9,8f,x+112,39f,6f,6f,p);p.shader=null
        badgePortrait(c,s,x+26,23f,15f);label(c,if(cpu)"CPU"else if(s==0)"COCO"else "FINLEY",x+74,28f,14f,warmWhite,true,true)
        rect(c,x+122,10f,135f,20f,0xff101f36.toInt(),8f)
        val healthColor=if(b.hp<28)0xffee7357.toInt()else if(b.hp<60)0xffffca59.toInt()else 0xff87d96b.toInt()
        if(health>0){gradient(12f,28f,glow(healthColor,.36f),shade(healthColor,.70f));c.drawRoundRect(x+124,12f,x+124+131*health/100f,28f,6f,6f,p);p.shader=null}
        label(c,"${b.hp} HP",x+189,25f,12f,warmWhite,true,true)
        for(i in 0..1){val xx=x+269+i*18;val col=if(i<b.lives)0xffef8b79.toInt()else 0xff415365.toInt();val h=Path().apply{moveTo(xx,17f);cubicTo(xx-7,9f,xx-13,17f,xx,28f);cubicTo(xx+13,17f,xx+7,9f,xx,17f);close()};path(c,h,col,0xff21334b.toInt(),1f)}
        rect(c,x+304,7f,44f,32f,0xff385269.toInt(),6f);if(bomb)ability(c,x+326,20f,0,true)else gem(c,x+326,20f,b.ammo,17f+ammoPulse);gem(c,x+365,20f,if(bomb)b.ammo else b.next,9f)
        label(c,if(bomb)"BOMB"else "NOW",x+326,39f,9f,cream);label(c,"NEXT",x+365,39f,8f,cream)
        for(i in 0..2){val xx=x+402+i*31f;ability(c,xx,15f,i,b.items(i)>0);label(c,b.items(i).toString(),xx,35f,12f,warmWhite,true,true)}
    }
    fun meter(c:Canvas,x:Float,y:Float,w:Float,amount:Float){rect(c,x,y,w,8f,ink,4f);val a=amount.coerceIn(0f,1f);if(a>0f){solid(Color.WHITE);p.shader=LinearGradient(x,y,x+w,y,intArrayOf(0xff76db6a.toInt(),0xffffc94a.toInt(),0xffee5149.toInt()),null,Shader.TileMode.CLAMP);c.drawRoundRect(x+1,y+1,x+1+(w-2)*a,y+7,3f,3f,p);p.shader=null}}
}
