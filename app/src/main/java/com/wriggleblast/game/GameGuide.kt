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
                text(c,"Catch falling supplies; hold up to 5 items.",100f,199f,21f)
                val names=arrayOf("BOMB","TIDE","HEAL")
                val descriptions=arrayOf("Tap to arm; drag to launch a bomb.","Raise your rival's water level.","Restore health and lower your water.")
                for(i in 0..2){
                    val y=245f+i*66f
                    art.button(c,96f,y-22f,114f,53f,"",arrayOf(0xffb67d45.toInt(),0xff278dab.toInt(),0xff55996a.toInt())[i])
                    art.ability(c,153f,y+4f,i,true)
                    text(c,names[i],234f,y,22f,gold);text(c,descriptions[i],362f,y,20f)
                }
                text(c,"Items float for 4.5 seconds, then sink.",100f,438f,19f)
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
