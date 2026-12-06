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
    private val titles=arrayOf("1. MOVE & SHOOT","2. MATCH THE COLORS","3. COLLECT SUPPLIES","4. AIMED ITEMS","5. SELF-HELP ITEMS","6. RIVAL ATTACKS","7. RIVAL CONTROL","8. WIN THE DUEL")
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
                art.supply(c,130f,181f,-1);text(c,"Question-mark blocks release mystery crates.",190f,186f,24f,gold)
                art.mysteryCrate(c,130f,242f);text(c,"Catch the crate to reveal one of 13 items.",190f,249f)
                text(c,"Your belt holds five types, two charges each.",100f,309f,23f)
                text(c,"Tap a utility even during cannon reload.",100f,344f)
                text(c,"Tap an aimed item, then drag and release to shoot.",100f,375f)
                text(c,"Both HUDs show held items and quantities, not hidden crates.",100f,407f,18f)
                text(c,"Practice → DRILLS: equip, test and replay all 13.",100f,439f,20f,gold)
            }
            in 3..6->{
                val ids=when(page){3->listOf(0,5,6,12);4->listOf(2,3,4);5->listOf(1,7,8,13);else->listOf(9,10)}
                val tips=mapOf(0 to "Aim then fire. Clears blocks regardless of color.",5 to "Aim then fire. Cuts a line; blocks can stop it.",6 to "Aim then fire. Short, broad impact.",2 to "Tap when damaged; no charge spent at full HP.",3 to "Tap to lower your own water; does not hurt rival.",4 to "Tap before danger; two hits or 11s, then expires.",12 to "Lob a timed explosive; wait for its fuse.",13 to "Three warned impacts; move away from targets.",1 to "Tap to raise rival water by up to 35 units.",7 to "Move away from the approaching fish; Shield can absorb.",8 to "Solid mine: touch starts 1.75s fuse. Retreat beyond 85.",9 to "Tap to reverse both controls for 2.5s; 8s shared immunity.",10 to "Tap to freeze rival for 3s; 8s shared control immunity.")
                for((row,id) in ids.withIndex()){val it=Item.values()[id];val y=150f+row*75f
                    art.panel(c,91f,y-9f,818f,68f,9f);art.ability(c,125f,y+21f,id,true)
                    text(c,it.title+" · "+it.target,158f,y+12f,19f,gold)
                    text(c,it.explanation,158f,y+33f,17f)
                    text(c,tips.getValue(id),158f,y+53f,15f,0xffb9e8e4.toInt())
                }
            }
            else->{
                art.badgePortrait(c,0,180f,242f,61f);art.badgePortrait(c,1,334f,242f,61f)
                center(c,"VS",257f,250f,26f,gold)
                text(c,"Win 2 rounds",440f,164f,25f,gold)
                text(c,"You have 2 lives each round.",440f,197f)
                text(c,"Easy: forgiving. Hard: smarter attacks and supplies.",440f,229f,17f)
                text(c,"Own water: +4. Rival water: splash only.",440f,261f,19f)
                text(c,"Blocks rebound; untouched falls +0.4, max +8.",440f,288f,17f)
                text(c,"Misfires fall at your launch spot. Heavy: anvil, safe, piano, drums.",100f,322f,17f,gold)
                text(c,"Harmless: duck, tire, guitar. Try each in Item Lab.",100f,344f,17f,gold)
                text(c,"LAN: both phones on the same Wi-Fi or hotspot.",100f,366f,20f)
                text(c,"One taps HOST LAN; the other taps JOIN LAN.",100f,396f,20f)
                text(c,"Both tap READY. Pause whenever you need a break.",100f,426f,20f)
            }
        }
        art.button(c,90f,466f,190f,44f,if(page==0)"CLOSE"else "BACK",blue)
        for(i in titles.indices)art.dot(c,430f+i*20f,488f,5f,if(i==page)gold else 0xff829eaa.toInt())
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
            art.label(c,BoardLayouts.family(selected)+" · "+(if(variation==0)"AUTHORED" else "VARIATION "+variation)+" · MYSTERY CRATES",739f,342f,15f,Color.WHITE,true,true)
            art.mysteryCrate(c,615f,382f);art.label(c,"Catch and discover one of 13 items",770f,389f,16f,Color.WHITE)
            art.menuPill(c,531f,414f,203f,48f,"PLAY THIS BOARD",0xff5e9d72.toInt(),16f);art.menuPill(c,742f,414f,205f,48f,"VARIATION",0xff548aa6.toInt(),17f);art.menuPill(c,503f,498f,250f,43f,"RANDOM BOARD",0xffb17b42.toInt(),16f)
            art.menuPill(c,24f,498f,135f,43f,"← PREV",0xff41677f.toInt(),15f);art.label(c,(page+1).toString()+" / "+((boards.size+5)/6),235f,526f,18f,Color.WHITE);art.menuPill(c,311f,498f,135f,43f,"NEXT →",0xff41677f.toInt(),15f);art.menuPill(c,778f,498f,197f,43f,"CLOSE",0xff41677f.toInt(),16f);c.restore()
        }
        override fun onTouchEvent(e:MotionEvent):Boolean{if(e.actionMasked==MotionEvent.ACTION_UP){val sc=min(width/WIDTH,height/HEIGHT);val x=(e.x-(width-WIDTH*sc)/2)/sc;val y=(e.y-(height-HEIGHT*sc)/2)/sc
            when{y in 498f..541f&&x in 778f..975f->dialog.dismiss();y in 498f..541f&&x in 24f..159f->{page=(page-1).coerceAtLeast(0);selected=page*6;variation=0};y in 498f..541f&&x in 311f..446f->{page=(page+1).coerceAtMost((boards.size-1)/6);selected=page*6;variation=0};x in 531f..734f&&y in 414f..462f->{dialog.dismiss();practice(selected+variation*boards.size)};x in 742f..947f&&y in 414f..462f->{variation=(1..99999).random()};x in 503f..753f&&y in 498f..541f->{selected=boards.indices.filter{it!=selected}.random();page=selected/6;variation=0};else->{for(j in 0..5){val xx=24f+(j%2)*230f;val yy=62f+(j/2)*139f;val id=page*6+j;if(id<boards.size&&x in xx..xx+216f&&y in yy..yy+130f){selected=id;variation=0}}}};invalidate()};return true}
    })
    dialog.show();dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT)
}
