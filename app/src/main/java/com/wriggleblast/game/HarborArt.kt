package com.wriggleblast.game

import android.graphics.*
import kotlin.math.*
import kotlin.random.Random

/** Original, reusable vector art. Only scenery and gem sprites are cached; gameplay is live. */
internal class HarborArt {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val ink=0xff20303b.toInt()
    private val cream=0xffffe8b5.toInt()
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
        solid(col);p.typeface=Typeface.create("sans-serif-condensed",Typeface.BOLD);p.textSize=size;p.textAlign=if(center)Paint.Align.CENTER else Paint.Align.LEFT
        if(outline){p.style=Paint.Style.STROKE;p.strokeWidth=size*.12f;p.strokeJoin=Paint.Join.ROUND;p.color=ink;c.drawText(t,x,y,p);p.style=Paint.Style.FILL;p.color=col};c.drawText(t,x,y,p)
    }
    private val backdrop by lazy {
        Bitmap.createBitmap(1000,560,Bitmap.Config.ARGB_8888).also{b->
            val c=Canvas(b)
            gradient(0f,410f,0xff51abed.toInt(),0xffd0f7ef.toInt());c.drawRect(0f,0f,1000f,560f,p);p.shader=null
            dot(c,770f,91f,43f,0x55fff4bb);dot(c,770f,91f,31f,0xffffefb2.toInt())
            val rng=Random(81)
            repeat(13){val x=rng.nextInt(0,1050).toFloat();val y=rng.nextInt(45,180).toFloat();val k=rng.nextFloat()*.7f+.5f;cloud(c,x,y,k)}
            island(c,-78f,322f,1.04f,0xff6ba5ae.toInt(),0xff83c4a8.toInt())
            island(c,330f,337f,.68f,0xff7bb7bc.toInt(),0xff88cdb1.toInt())
            island(c,700f,315f,1.15f,0xff5e9da8.toInt(),0xff72bd91.toInt())
            // Distant water is beneath the independent simulated water surfaces.
            gradient(320f,560f,0xff62c2cb.toInt(),0xffb4e5e2.toInt());c.drawRect(0f,322f,1000f,560f,p);p.shader=null
            for(i in 0..27){val x=rng.nextInt(0,1000).toFloat();val y=rng.nextInt(331,490).toFloat();line(c,x,y,x+12+rng.nextInt(40),y,0x55ffffff,1.5f)}
            ship(c,330f,343f,.72f)
            ship(c,650f,332f,.38f)
            dock(c,58f,323f,.95f);dock(c,905f,325f,.78f)
            palm(c,12f,315f,1.05f,-1);palm(c,983f,320f,1.17f,1)
        }
    }
    fun background(c:Canvas){solid(Color.WHITE);c.drawBitmap(backdrop,0f,0f,p)}
    private fun cloud(c:Canvas,x:Float,y:Float,s:Float){c.save();c.translate(x,y);c.scale(s,s);oval(c,-45f,0f,95f,19f,0x80e8faff.toInt());oval(c,-24f,-19f,49f,34f,0xdfffffff.toInt());oval(c,4f,-10f,48f,26f,0xeaffffff.toInt());oval(c,-49f,-7f,44f,24f,0xcfffffff.toInt());c.restore()}
    private fun island(c:Canvas,x:Float,y:Float,s:Float,rock:Int,green:Int){
        c.save();c.translate(x,y);c.scale(s,s)
        path(c,poly(0f,0f,28f,-72f,63f,-98f,120f,-96f,140f,-147f,184f,-154f,225f,-128f,241f,-83f,284f,-53f,310f,0f),rock)
        path(c,poly(28f,-72f,63f,-98f,120f,-96f,140f,-147f,184f,-154f,225f,-128f,241f,-83f,212f,-96f,182f,-116f,146f,-104f,117f,-74f,71f,-79f),green)
        path(c,poly(140f,-132f,173f,-142f,166f,-65f,141f,0f,119f,0f,146f,-72f),0xafd9ffff.toInt())
        path(c,poly(148f,-130f,158f,-138f,153f,-72f,133f,0f,126f,0f,145f,-77f),0xddffffff.toInt())
        for(i in 0..4){val xx=35f+i*46;path(c,poly(xx,-16f,xx+14,-53f,xx+22,-45f,xx+18,0f),shade(rock,.89f))}
        for(i in 0..4)oval(c,42f+i*39,-88f-(if(i in 2..3)48f else 0f),33f,15f,green)
        c.restore()
    }
    private fun palm(c:Canvas,x:Float,y:Float,s:Float,flip:Int){
        c.save();c.translate(x,y);c.scale(s*flip,s)
        bez(c,0xff82634a.toInt(),14f){moveTo(0f,0f);quadTo(-26f,-60f,-5f,-132f)}
        bez(c,0xffbf915e.toInt(),4f){moveTo(-4f,0f);quadTo(-28f,-63f,-7f,-132f)}
        for(i in 0..4){val a=(-163+i*37)*PI/180;val xx=cos(a).toFloat()*75;val yy=sin(a).toFloat()*53
            val q=Path().apply{moveTo(-5f,-132f);quadTo(xx*.5f,-152f+yy*.5f,xx,-132f+yy);quadTo(xx*.58f,-114f+yy*.5f,-5f,-132f);close()};path(c,q,if(i%2==0)0xff207f61.toInt()else 0xff41995f.toInt())}
        dot(c,-7f,-130f,6f,0xff785333.toInt());c.restore()
    }
    private fun ship(c:Canvas,x:Float,y:Float,s:Float){
        c.save();c.translate(x,y);c.scale(s,s)
        path(c,poly(-38f,0f,42f,0f,25f,13f,-25f,13f),0xff668e9b.toInt());line(c,0f,0f,0f,-52f,0xff668e9b.toInt(),3f)
        path(c,Path().apply{moveTo(-2f,-49f);quadTo(34f,-24f,18f,-6f);lineTo(-18f,-6f);quadTo(-2f,-27f,-2f,-49f);close()},0xffedf5d9.toInt())
        path(c,poly(0f,-52f,21f,-47f,0f,-42f),0xffd98f79.toInt());c.restore()
    }
    private fun dock(c:Canvas,x:Float,y:Float,s:Float){
        c.save();c.translate(x,y);c.scale(s,s)
        for(i in 0..2){line(c,i*34f,-2f,i*34f,24f,0xff54727c.toInt(),6f)}
        rect(c,-12f,-9f,95f,10f,0xff778d86.toInt(),2f)
        rect(c,2f,-49f,46f,39f,0xffa6ad91.toInt(),1f)
        path(c,poly(-5f,-47f,24f,-72f,55f,-47f),0xffbd9c7d.toInt())
        rect(c,10f,-30f,12f,19f,0xff718c8a.toInt(),1f);rect(c,30f,-39f,10f,11f,0xff718c8a.toInt(),1f)
        line(c,63f,-9f,63f,-51f,0xff778d86.toInt(),3f);path(c,poly(63f,-51f,83f,-45f,63f,-39f),0xffd69a88.toInt());c.restore()
    }
    fun water(c:Canvas,x:Float,w:Float,y:Float,t:Float){
        val q=Path().apply{moveTo(x,y);for(i in 0..100){val xx=x+i*w/100;lineTo(xx,y+sin(i*.33f+t*3.1f)*3.2f+sin(i*.15f-t*1.6f)*1.5f)};lineTo(x+w,560f);lineTo(x,560f);close()}
        gradient(y,560f,0xff19bcca.toInt(),0xff17688f.toInt());c.drawPath(q,p);p.shader=null
        c.save();c.clipPath(q)
        for(i in 0..27){val xx=x+((i*93f+t*(8+i%4*3))% (w+80))-40;val yy=y+9+(i*17%111);val len=23f+i%5*11
            bez(c,if(i%3==0)0x8feaffff.toInt()else 0x408ae8ef,2f+i%3){moveTo(xx,yy);quadTo(xx+len*.5f,yy-5,xx+len,yy)}}
        for(i in 0..13){val xx=x+((i*57f+t*16f)%(w+20f));val yy=y+20f+(i*29%95);val a=.4f+.3f*sin(t*3+i);line(c,xx,yy,xx+7f,yy,((a*95).toInt() shl 24) or 0xffffff,1.3f)}
        c.restore()
        bez(c,0xe6e1ffff.toInt(),2.5f){moveTo(x,y);for(i in 0..100){val xx=x+i*w/100;lineTo(xx,y+sin(i*.33f+t*3.1f)*3.2f+sin(i*.15f-t*1.6f)*1.5f)}}
    }
    fun wood(c:Canvas,x:Float,y:Float,w:Float,h:Float){
        rect(c,x-2,y+2,w+4,h+4,0xff493326.toInt(),8f)
        gradient(y,y+h,0xffd59651.toInt(),0xff8c4d29.toInt());c.drawRoundRect(x,y,x+w,y+h,7f,7f,p);p.shader=null
        rect(c,x+4,y+3,w-8,3f,0xfff6c37e.toInt(),2f)
        if(w>60){for(i in 1..3){val yy=y+h*i/4;bez(c,0x55643a22,1.5f){moveTo(x+7,yy);quadTo(x+w*.4f,yy-4,x+w-7,yy)}}}
        for(xx in listOf(x+8,x+w-8)){dot(c,xx,y+h-8,3f,0xff654334.toInt());dot(c,xx-1,y+h-9,1.4f,0xffe6be8b.toInt())}
    }
    fun barrier(c:Canvas,open:Boolean,time:Float){
        for(pair in listOf(42f to 148f,365f to 127f)){wood(c,491f,pair.first,18f,pair.second);for(i in 0..3)line(c,491f,pair.first+12+i*32,509f,pair.first+12+i*32,0xff604533.toInt(),3f)}
        if(!open){wood(c,492f,190f,16f,175f);for(i in 0..5)line(c,493f,200+i*30f,507f,200+i*30f,0xff523b30.toInt(),2f)}
        else {for(y in listOf(202f,352f)){dot(c,500f,y,7f,0x8879ffad.toInt());dot(c,500f,y,3.5f,0xffe7ffad.toInt())}}
        val n=ceil((if(open)10f else 5f)-time%10f).toInt().coerceIn(1,5)
        rect(c,470f,171f,60f,19f,ink,6f);label(c,(if(open)"OPEN " else "GATE ")+n,500f,184f,11f,if(open)0xffa6f5a1.toInt()else cream)
    }
    private fun gemPath(x:Float,y:Float,r:Float):Path=Path().apply{for(i in 0..5){val a=(i*60+30)*PI/180;val xx=x+cos(a).toFloat()*r;val yy=y+sin(a).toFloat()*r;if(i==0)moveTo(xx,yy)else lineTo(xx,yy)};close()}
    private val tiles by lazy{Array(gems.size){i->Bitmap.createBitmap(48,48,Bitmap.Config.ARGB_8888).also{bm->
        val c=Canvas(bm);val color=gems[i];val q=gemPath(24f,24f,22f);path(c,q,shade(color,.46f),ink,2f)
        gradient(4f,44f,glow(color,.53f),shade(color,.76f));c.drawPath(gemPath(24f,24f,19.5f),p);p.shader=null
        path(c,gemPath(24f,24f,15.2f),color)
        path(c,poly(24f,5f,40f,14f,36f,18f,24f,12f,12f,18f,8f,14f),glow(color,.69f))
        path(c,poly(24f,43f,8f,34f,12f,30f,24f,36f,36f,30f,40f,34f),shade(color,.66f))
        line(c,14f,15f,23f,10f,0xdfffffff.toInt(),1.7f)
    }}}
    fun gem(c:Canvas,x:Float,y:Float,col:Int,r:Float=R){solid(Color.WHITE);val s=r*1.09f;c.drawBitmap(tiles[col.coerceIn(0,5)],null,RectF(x-s,y-s,x+s,y+s),p)}
    fun character(c:Canvas,side:Int,x:Float,y:Float,aim:Float,ammo:Int,time:Float,zoom:Float=1f,hit:Boolean=false,charge:Float=0f){
        c.save();c.translate(x,y);c.scale(zoom,zoom)
        // The hull rocks around the waterline; the aiming pivot stays on the simulation's cannon anchor.
        c.save();c.rotate(sin(time*3+side)*2.5f)
        val team=if(side==0)0xffd94e39.toInt()else 0xff337bbd.toInt()
        val fur=if(side==0)0xffe99340.toInt()else 0xff728eb1.toInt()
        val dark=if(side==0)0xffa7512b.toInt()else 0xff496584.toInt()
        val pale=0xffffdfb4.toInt()
        val facing=if(side==0)1f else -1f
        // Tail and ears make the two silhouettes recognizably different.
        if(side==0){ellipse(c,-29f,-25f,23f,23f,dark);ellipse(c,-26f,-22f,16f,17f,fur);line(c,-23f,-20f,-18f,-12f,pale,4f)}
        else ellipse(c,12f,-19f,22f,13f,dark)
        ellipse(c,-16f,-28f,32f,26f,dark)
        if(side==0){path(c,poly(-18f,-42f,-17f,-62f,-3f,-51f),fur,ink);path(c,poly(3f,-51f,17f,-62f,19f,-41f),fur,ink);path(c,poly(-14f,-47f,-13f,-57f,-7f,-50f),pale);path(c,poly(8f,-50f,14f,-57f,15f,-46f),pale)}
        else {ellipse(c,-22f,-49f,15f,16f,dark);ellipse(c,8f,-49f,15f,16f,dark)}
        ellipse(c,-21f,-52f,42f,33f,fur)
        oval(c,-16f,-38f,32f,18f,pale);oval(c,-18f,-44f,12f,10f,pale);oval(c,6f,-44f,12f,10f,pale)
        dot(c,-7f+facing*2,-39f,2.4f,ink);dot(c,8f+facing*2,-39f,2.4f,ink)
        dot(c,-6f+facing*2,-40f,.8f,Color.WHITE);dot(c,9f+facing*2,-40f,.8f,Color.WHITE)
        oval(c,-4f,-34f,8f,5f,ink);bez(c,ink,1.5f){moveTo(-6f,-27f);quadTo(0f,-23f,7f,-28f)}
        // Aviator goggles and scarf.
        line(c,-17f,-49f,17f,-49f,0xff704a33.toInt(),5f)
        for(xx in listOf(-10f,10f)){ellipse(c,xx-8,-57f,16f,13f,0xffe8ba63.toInt());oval(c,xx-5,-54f,10f,7f,0xff379ec4.toInt());line(c,xx-3,-53f,xx+1,-53f,0xffe2ffff.toInt(),1.7f)}
        val scarf=if(side==0)team else 0xffe9ad36.toInt();path(c,poly(-13f,-23f,13f,-23f,12f,-17f,-12f,-17f),scarf,ink,1.5f);path(c,poly(-10f*facing,-20f,-31f*facing,-26f+sin(time*7)*2,-24f*facing,-13f),scarf,ink,1.5f)
        val hull=Path().apply{moveTo(-36f,-8f);quadTo(-29f,13f,-19f,14f);lineTo(21f,14f);quadTo(32f,7f,37f,-9f);quadTo(0f,-2f,-36f,-8f);close()}
        path(c,hull,team,ink,3f);bez(c,shade(team,.63f),3f){moveTo(-27f,5f);quadTo(0f,10f,27f,5f)}
        bez(c,0xffe0ad68.toInt(),5f){moveTo(-35f,-8f);quadTo(0f,0f,36f,-9f)}
        bez(c,0xffffdf9b.toInt(),1.5f){moveTo(-34f,-9f);quadTo(0f,-2f,35f,-10f)}
        dot(c,0f,5f,5f,0xfff6cd7c.toInt());line(c,0f,1f,0f,9f,ink,1.6f);bez(c,ink,1.4f){moveTo(-4f,5f);quadTo(0f,13f,4f,5f)}
        for(xx in listOf(-24f,24f))dot(c,xx,2f,2f,cream)
        if(hit)oval(c,-30f,-55f,60f,65f,0x38ff5949)
        c.restore()
        c.save();c.translate(0f,-24f);c.rotate(-aim)
        rect(c,-7f,-9f,38f,18f,ink,5f);rect(c,-5f,-6f,34f,12f,team,4f);rect(c,17f,-7f,8f,14f,0xffd5a85a.toInt(),2f);rect(c,28f,-10f,7f,20f,ink,3f);rect(c,29f,-8f,5f,16f,0xffe5b965.toInt(),2f);dot(c,34f,0f,4f,gems[ammo.coerceIn(0,5)])
        if(charge>0f)dot(c,36f,0f,4f+charge*4,0x99ffffff.toInt());c.restore();c.restore()
    }
    fun target(c:Canvas,x:Float,y:Float,col:Int){
        solid(col);p.style=Paint.Style.STROKE;p.strokeWidth=1.6f;c.drawCircle(x,y,10f,p);p.style=Paint.Style.FILL
        for(i in 0..3){val a=i*PI/2;val dx=cos(a).toFloat();val dy=sin(a).toFloat();line(c,x+dx*13,y+dy*13,x+dx*17,y+dy*17,col,1.8f)}
    }
    fun projectile(c:Canvas,s:Shot){
        val color=if(s.bomb)0xffeec060.toInt()else gems[s.color.coerceIn(0,5)]
        for(i in 5 downTo 1){val a=(6-i)*27;dot(c,s.x-s.vx*.008f*i,s.y-s.vy*.008f*i,2f+(6-i)*.8f,(color and 0xffffff) or (a shl 24))}
        dot(c,s.x,s.y,if(s.bomb)10f else 7f,ink);dot(c,s.x,s.y,if(s.bomb)8f else 5.5f,color);dot(c,s.x-2,s.y-2,2f,Color.WHITE)
    }
    fun crate(c:Canvas,x:Float,y:Float){rect(c,x-12,y-12,24f,24f,ink,4f);wood(c,x-10,y-10,20f,20f);line(c,x-8,y-8,x+8,y+8,0xff73492e.toInt(),2.5f);line(c,x+8,y-8,x-8,y+8,0xff73492e.toInt(),2.5f);dot(c,x,y,6f,0xffe9b85a.toInt());label(c,"!",x,y+4,11f,ink)}
    fun explosion(c:Canvas,b:Burst){
        val a=(b.ttl/.38f).coerceIn(0f,1f);val t=1-a;val col=gems[b.color.coerceIn(0,5)];val alpha=(a*255).toInt()
        val radius=8f+t*25f;dot(c,b.x,b.y,radius,(col and 0xffffff) or ((alpha/5) shl 24))
        for(i in 0..9){val ang=i*PI/5+b.x*.021;val dx=cos(ang).toFloat();val dy=sin(ang).toFloat();val d=5+t*(27+i%3*8);val x=b.x+dx*d;val y=b.y+dy*d
            line(c,x,y,x+dx*(4+9*a),y+dy*(4+9*a),(col and 0xffffff) or (alpha shl 24),1.8f+2*a);if(i%2==0)dot(c,x,y,2.4f*a,0xffffff or (alpha shl 24))}
        if(a>.72f)dot(c,b.x,b.y,10*a,0xccffffff.toInt())
        if(t>.12f){solid((col and 0xffffff) or ((alpha/2) shl 24));p.style=Paint.Style.STROKE;p.strokeWidth=2f*a;c.drawCircle(b.x,b.y,9f+t*38f,p);p.style=Paint.Style.FILL}
    }
    fun button(c:Canvas,x:Float,y:Float,w:Float,h:Float,t:String,color:Int,down:Boolean=false){
        val yy=y+if(down)3f else 0f
        rect(c,x,yy+3,w,h,0xff25363e.toInt(),12f);rect(c,x+2,yy,w-4,h,0xffdfac66.toInt(),11f)
        gradient(yy+3,yy+h-4,glow(color,.32f),shade(color,.73f));c.drawRoundRect(x+5,yy+3,x+w-5,yy+h-4,8f,8f,p);p.shader=null
        rect(c,x+12,yy+6,w-24,2.5f,0x88ffffff.toInt(),2f)
        label(c,t,x+w/2,yy+h*.65f,if(h>48)22f else 17f,Color.WHITE,true,true)
    }
    fun hud(c:Canvas,s:Int,b:Boat,cpu:Boolean){
        val x=s*500f;val team=if(s==0)0xffc74537.toInt()else 0xff316fa5.toInt();rect(c,x+5,4f,490f,39f,ink,8f);rect(c,x+8,6f,484f,35f,0xff3d535e.toInt(),7f)
        rect(c,x+11,8f,91f,31f,team,6f);label(c,if(cpu)"CPU"else if(s==0)"COCO"else "FINLEY",x+56,28f,17f,Color.WHITE,true,true)
        rect(c,x+111,15f,152f,16f,0xff1c3038.toInt(),8f)
        if(b.hp>0){gradient(15f,31f,0xffb9ed65.toInt(),0xff44a743.toInt());c.drawRoundRect(x+113,17f,x+113+148*b.hp/100f,29f,5f,5f,p);p.shader=null}
        label(c,"${b.hp}",x+187,28f,13f,Color.WHITE,true,true)
        for(i in 0..1){val xx=x+276+i*19;path(c,poly(xx,17f,xx+14,17f,xx+11,28f,xx+3,28f),if(i<b.lives)cream else 0xff263943.toInt());line(c,xx+7,16f,xx+7,11f,if(i<b.lives)cream else ink,2f)}
        gem(c,x+338,23f,b.ammo,12f);gem(c,x+369,23f,b.next,8f);label(c,"BOMB ×${b.charges}",x+434,28f,13f,cream)
    }
    fun meter(c:Canvas,x:Float,y:Float,w:Float,amount:Float){rect(c,x,y,w,8f,ink,4f);val a=amount.coerceIn(0f,1f);if(a>0f){solid(Color.WHITE);p.shader=LinearGradient(x,y,x+w,y,intArrayOf(0xff76db6a.toInt(),0xffffc94a.toInt(),0xffee5149.toInt()),null,Shader.TileMode.CLAMP);c.drawRoundRect(x+1,y+1,x+1+(w-2)*a,y+7,3f,3f,p);p.shader=null}}
}
