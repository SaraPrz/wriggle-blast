package com.wriggleblast.game

import android.app.Dialog
import android.content.Context
import android.graphics.*
import android.view.*
import kotlin.math.*

internal fun showGameGuide(context:Context){
    val dialog=Dialog(context,android.R.style.Theme_Material_NoActionBar_Fullscreen)
    dialog.setContentView(GameGuideView(context){dialog.dismiss()})
    dialog.window?.decorView?.systemUiVisibility=5894 or 1024 or 512
    dialog.show()
    dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT)
}

private class GameGuideView(context:Context,private val close:()->Unit):View(context){
    private val art=HarborArt(context)
    private var page=0
    private var scale=1f
    private var ox=0f
    private var oy=0f
    private val gold=0xffffe0a0.toInt()
    private val white=Color.WHITE
    private val blue=0xff467d9e.toInt()
    private val green=0xff4c9f68.toInt()
    private val titles=arrayOf("1. MOVE & SHOOT","2. MATCH THE COLORS","3. COLLECT SUPPLIES","4. WIN THE DUEL")
    private fun text(c:Canvas,t:String,x:Float,y:Float,size:Float=21f,col:Int=white){
        art.label(c,t,x,y,size,col,false)
    }
    private fun center(c:Canvas,t:String,x:Float,y:Float,size:Float=20f,col:Int=white){
        art.label(c,t,x,y,size,col,true)
    }
    override fun onDraw(canvas:Canvas){
        val c=canvas
        scale=min(width/WIDTH,height/HEIGHT);ox=(width-WIDTH*scale)/2;oy=(height-HEIGHT*scale)/2
        c.drawColor(0xff172d43.toInt());c.save();c.translate(ox,oy);c.scale(scale,scale)
        art.background(c);art.rect(c,0f,0f,WIDTH,HEIGHT,0x9e152d43.toInt())
        art.panel(c,42f,28f,916f,504f,25f)
        center(c,"HOW TO PLAY",500f,67f,30f,gold)
        center(c,titles[page],500f,109f,25f)
        when(page){
            0->{
                art.button(c,100f,154f,138f,75f,"◀",blue);art.button(c,252f,154f,138f,75f,"▶",blue)
                text(c,"Move your boat",434f,180f,24f,gold)
                text(c,"Hold an arrow. Slide to change direction.",434f,211f,20f)
                art.character(c,0,180f,350f,58f,0,0f,1.3f)
                for(i in 0..5)art.dot(c,207f+i*16f,304f-i*17f+i*i*.9f,3.2f,white)
                art.target(c,287f,244f,gold)
                text(c,"Aim",434f,268f,24f,gold)
                text(c,"Touch the right pad and drag upward.",434f,297f)
                text(c,"Direction = angle; distance = power.",434f,324f,20f)
                art.button(c,100f,375f,290f,65f,"DRAG TO SHOOT",0xff315873.toInt())
                text(c,"Shoot",434f,374f,24f,gold)
                text(c,"Release to shoot. Holding stays steady.",434f,402f,20f)
                text(c,"Return to the start to cancel.",434f,430f,19f)
            }
            1->{
                art.gem(c,151f,204f,0,25f);art.gem(c,197f,204f,0,25f);art.gem(c,243f,204f,0,25f);art.gem(c,289f,204f,1,25f)
                art.character(c,0,220f,326f,90f,0,0f,1.2f)
                text(c,"Match your loaded color",385f,167f,25f,gold)
                text(c,"Same color: break connected gems.",385f,204f)
                text(c,"Different color: repaint nearby gems.",385f,236f)
                text(c,"Loose gems fall. Dodge them!",385f,268f)
                art.gem(c,132f,385f,0,25f);art.gem(c,250f,385f,3,18f)
                center(c,"NOW",132f,423f,17f,gold);center(c,"NEXT",250f,423f,17f,gold)
                text(c,"The cannon and shooting pad show",385f,354f,21f,gold)
                text(c,"your current color. NEXT shows",385f,384f)
                text(c,"the following shot.",385f,415f)
            }
            2->{
                art.supply(c,117f,157f,0);text(c,"Marked gems contain supplies. Clear them to release.",153f,163f,21f,gold)
                text(c,"Catch supplies; each item has its own capacity.",100f,199f,21f)
                val names=Item.values().map{it.title}
                val descriptions=arrayOf("Tap to arm; drag to launch a bomb.","Raise your rival's water level. No automatic rise.","Restore 30 HP only.","Lower your water by 22 units.","Block two hits within eleven seconds.","Aim a narrow cut through up to 12 gems.")
                for(i in 0 until ITEM_TYPES){
                    val y=220f+i*39f
                    art.button(c,96f,y-19f,114f,39f,"",0xff47677b.toInt())
                    art.ability(c,153f,y+4f,i,true)
                    text(c,names[i],234f,y,22f,gold);text(c,descriptions[i],362f,y,20f)
                }
                text(c,"Tap a supply slot directly. Crates float for 7 seconds.",100f,453f,16f)
            }
            else->{
                art.badgePortrait(c,0,180f,242f,61f);art.badgePortrait(c,1,334f,242f,61f)
                center(c,"VS",257f,250f,26f,gold)
                text(c,"Win 2 rounds",440f,164f,25f,gold)
                text(c,"You have 2 lives each round.",440f,197f)
                text(c,"Pressure is slower on Easy; both sides are equal.",440f,229f)
                text(c,"Own water: penalty. Rival water: splash only.",440f,261f,19f)
                text(c,"Escaped shot? Dodge your original firing spot.",440f,288f,18f)
                text(c,"Play with a friend",100f,333f,25f,gold)
                text(c,"Connect both phones to the same Wi-Fi or hotspot.",100f,366f,20f)
                text(c,"One taps HOST LAN; the other taps JOIN LAN.",100f,396f,20f)
                text(c,"Both tap READY. Pause whenever you need a break.",100f,426f,20f)
            }
        }
        art.button(c,90f,466f,190f,44f,if(page==0)"CLOSE"else "BACK",blue)
        for(i in titles.indices)art.dot(c,470f+i*20f,488f,5f,if(i==page)gold else 0xff829eaa.toInt())
        art.button(c,720f,466f,190f,44f,if(page==titles.lastIndex)"DONE"else "NEXT",green)
        c.restore()
    }
    override fun onTouchEvent(event:MotionEvent):Boolean{
        if(event.actionMasked==MotionEvent.ACTION_UP){
            val x=(event.x-ox)/scale;val y=(event.y-oy)/scale
            if(y in 466f..510f){if(x in 90f..280f){if(page==0)close()else page--}else if(x in 720f..910f){if(page==titles.lastIndex)close()else page++}}
            invalidate();performClick()
        };return true
    }
    override fun performClick():Boolean{super.performClick();return true}
}

internal fun showBoardGallery(context:Context,practice:(Int)->Unit){
    val dialog=Dialog(context,android.R.style.Theme_Material_NoActionBar_Fullscreen)
    dialog.setContentView(object:View(context){
        val art=HarborArt(context)
        val boards=BoardLayouts.patterns.indices.map{BoardLayouts.cells(it,0)}
        var selected=0
        var page=0
        var variation=0
        private fun board(c:Canvas,id:Int,x:Float,y:Float,sc:Float){c.save();c.translate(x,y);c.scale(sc,sc);for(cell in if(id==selected&&variation>0)BoardLayouts.cells(id,0,variation=variation)else boards[id])art.liveGem(c,cell.copy(descent=-45f),0f,-1);c.restore()}
        override fun onDraw(c:Canvas){
            val sc=min(width/WIDTH,height/HEIGHT);c.drawColor(0xff142e42.toInt());c.save();c.translate((width-WIDTH*sc)/2,(height-HEIGHT*sc)/2);c.scale(sc,sc)
            art.background(c);art.rect(c,0f,0f,1000f,560f,0xd0183044.toInt());art.label(c,"THE BOARD ATLAS",500f,38f,30f,0xffffdea1.toInt(),true,true)
            for(i in page*6 until min(boards.size,(page+1)*6)){val j=i%6;val x=24f+(j%2)*230f;val y=62f+(j/2)*139f
                art.button(c,x,y,216f,130f,"",if(selected==i)0xffb17b42.toInt()else 0xff355e76.toInt(),selected==i)
                board(c,i,x+15f,y+7f,.44f);art.label(c,BoardLayouts.names[i],x+108f,y+117f,16f,Color.WHITE,true,true)
            }
            art.panel(c,503f,62f,472f,415f,18f);art.label(c,BoardLayouts.names[selected],739f,99f,26f,0xffffe6af.toInt(),true,true)
            board(c,selected,545f,126f,.86f)
            art.label(c,BoardLayouts.family(selected)+" · "+(if(variation==0)"AUTHORED" else "VARIATION "+variation)+" · SIX SUPPLIES",739f,342f,15f,Color.WHITE,true,true)
            for(k in 0 until ITEM_TYPES){art.ability(c,567f+k*68f,375f,k,true);art.label(c,Item.values()[k].title,567f+k*68f,399f,11f,Color.WHITE)}
            art.menuPill(c,531f,414f,203f,48f,"PLAY THIS BOARD",0xff5e9d72.toInt(),16f);art.menuPill(c,742f,414f,205f,48f,"VARIATION",0xff548aa6.toInt(),17f);art.menuPill(c,503f,498f,250f,43f,"RANDOM BOARD",0xffb17b42.toInt(),16f)
            art.menuPill(c,24f,498f,135f,43f,"← PREV",0xff41677f.toInt(),15f);art.label(c,(page+1).toString()+" / "+((boards.size+5)/6),235f,526f,18f,Color.WHITE);art.menuPill(c,311f,498f,135f,43f,"NEXT →",0xff41677f.toInt(),15f);art.menuPill(c,778f,498f,197f,43f,"CLOSE",0xff41677f.toInt(),16f);c.restore()
        }
        override fun onTouchEvent(e:MotionEvent):Boolean{if(e.actionMasked==MotionEvent.ACTION_UP){val sc=min(width/WIDTH,height/HEIGHT);val x=(e.x-(width-WIDTH*sc)/2)/sc;val y=(e.y-(height-HEIGHT*sc)/2)/sc
            when{y in 498f..541f&&x in 778f..975f->dialog.dismiss();y in 498f..541f&&x in 24f..159f->{page=(page-1).coerceAtLeast(0);selected=page*6;variation=0};y in 498f..541f&&x in 311f..446f->{page=(page+1).coerceAtMost((boards.size-1)/6);selected=page*6;variation=0};x in 531f..734f&&y in 414f..462f->{dialog.dismiss();practice(selected+variation*boards.size)};x in 742f..947f&&y in 414f..462f->{variation=(1..99999).random()};x in 503f..753f&&y in 498f..541f->{selected=boards.indices.filter{it!=selected}.random();page=selected/6;variation=0};else->{for(j in 0..5){val xx=24f+(j%2)*230f;val yy=62f+(j/2)*139f;val id=page*6+j;if(id<boards.size&&x in xx..xx+216f&&y in yy..yy+130f){selected=id;variation=0}}}};invalidate()};return true}
    })
    dialog.show();dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT)
}
