package com.wriggleblast.game

/** One pointer owns each independent role per captain. Android event IDs are stable,
 * unlike pointer indices. No release from a canceled or unrelated finger can fire. */
internal class TouchRoles {
    data class Claim(val side:Int,val role:String,var direction:Int=0)
    private val claims=linkedMapOf<Int,Claim>()
    fun claim(id:Int,side:Int,role:String,direction:Int=0):Boolean {
        if(id in claims||side !in 0..1||claims.values.any{it.side==side&&it.role==role})return false
        claims[id]=Claim(side,role,direction);return true
    }
    fun get(id:Int)=claims[id]
    fun owns(side:Int,role:String)=claims.values.any{it.side==side&&it.role==role}
    fun move(id:Int,direction:Int):Boolean {val p=claims[id]?:return false;if(p.role!="move")return false;p.direction=direction.coerceIn(-1,1);return true}
    fun direction(side:Int)=claims.values.firstOrNull{it.side==side&&it.role=="move"}?.direction?:0
    fun release(id:Int)=claims.remove(id)
    fun clearSide(side:Int){claims.entries.removeAll{it.value.side==side}}
    fun clear(){claims.clear()}
}

/** Keep all state on the UI thread. Cap catch-up after a stall without a runaway loop. */
internal class FixedClock(private val step:Float=1f/60f,private val maxSteps:Int=4){
    private var last=0L
    private var remainder=0.0
    fun reset(){last=0L;remainder=0.0}
    fun advance(now:Long,run:(Float)->Unit):Int{
        if(last==0L){last=now;return 0}
        val elapsed=(now-last).coerceAtLeast(0L)/1e9
        last=now;remainder=(remainder+elapsed).coerceAtMost(step.toDouble()*maxSteps)
        var count=0
        while(remainder+1e-9>=step&&count<maxSteps){run(step);remainder=(remainder-step).coerceAtLeast(0.0);count++}
        return count
    }
}
