package com.wriggleblast.game
import kotlin.math.*
/** Identical compiled source on both release trees. Observation cap only; no forced game termination. */
fun main(){
    val cap=1800
    for(level in BotDifficulty.values()){
        val times=mutableListOf<Float>();val rounds=mutableListOf<Float>();var censored=0
        for(seed in (920..925)+(970..975)){
            val e=Engine(seed,bestOf=3,pacing=MatchPacing.cpu(level));val s=e.state
            var tick=0;var next=1f;var fire=0;var special=0;var aim=90f;var round=s.round
            val impacts=Array(2){IntArray(12)};val cleared=IntArray(2);val damage=IntArray(2)
            val active=IntArray(2);val ready=IntArray(2);val stationary=IntArray(2);val readyIdle=IntArray(2);val gateLaunch=IntArray(2)
            var roundStart=0;var lastRoundCount=0;var snapshots=0
            while(s.winner==-1&&tick<cap*60){
                if(s.round!=round){round=s.round;next=1f;roundStart=tick}
                val player=s.boats[0];var weapon=0;var bomb=false;var laser=false;var shotgun=false
                if(s.time>=next&&canFire(s,0)){
                    val item=listOf(2,3,4,1,7,8,9,10).firstOrNull{canUseItem(s,0,it)&&(it!=2||player.hp<=65)&&(it!=3||player.water<350f)}
                    if(item!=null){weapon=item;special++;next=s.time+1.1f}
                    else{
                        val target=s.cells.filter{it.side==0&&it.color==player.ammo&&it.y>45f}.minByOrNull{abs(it.x-player.x)}
                        aim=if(target==null)90f else (atan2(player.water-target.y,target.x-player.x)*180f/PI.toFloat()).coerceIn(12f,168f)
                        laser=canUseItem(s,0,5);shotgun=!laser&&canUseItem(s,0,6);bomb=!laser&&!shotgun&&canUseItem(s,0,0);fire++;next=s.time+2.6f
                    }
                }
                val crate=s.debris.filter{it.side==0&&it.crate&&player.mysteryRoom()&&it.y>player.water-170f&&it.waterAge<CRATE_FLOAT}.minByOrNull{abs(it.x-player.x)}
                val dir=if(crate!=null){if(abs(crate.x-player.x)<23f)0 else if(crate.x>player.x)1 else -1}else if(s.time%8f<2f)1 else if(s.time%8f in 4f..6f)-1 else 0
                val inputs=listOf(Input(move=dir,fire=fire,aim=aim,power=.88f,special=special,weapon=weapon,bombSelected=bomb,lightningSelected=laser,shotgunSelected=shotgun,aimEpoch=player.tricks.aimEpoch,controlEpoch=player.tricks.controlEpoch),e.cpu(FlightPhysics.DT,level))
                val beforeHP=s.boats.map{it.hp};val beforeImpact=s.boats.map{it.impactSerial};val beforeLaunch=e.totalLaunches.copyOf()
                val isOpen=s.gateOpen
                for(side in 0..1){val q=s.boats[side];if(canAct(s,side)){active[side]++;if(abs(q.velocityX)<5f)stationary[side]++};if(canFire(s,side)){ready[side]++;if(inputs[side].fire==q.seenFire&&inputs[side].special==q.seenSpecial&&inputs[side].move==0)readyIdle[side]++}}
                e.step(FlightPhysics.DT,inputs);tick++
                for(side in 0..1){val q=s.boats[side];if(q.hp<beforeHP[side])damage[side]+=beforeHP[side]-q.hp
                    if(q.impactSerial>beforeImpact[side]){if(q.impactKind in impacts[side].indices)impacts[side][q.impactKind]++;cleared[side]+=q.matchCount+q.detachedCount}
                    if(isOpen)gateLaunch[side]+=e.totalLaunches[side]-beforeLaunch[side]
                }
                if(e.roundDurations.size>lastRoundCount){lastRoundCount=e.roundDurations.size
                    println("ROUND level=$level seed=$seed round=$round seconds="+e.roundDurations.last()+" winner="+s.roundWinner+" final="+s.winner+" deaths="+e.deaths.joinToString("/")+" lives="+s.boats.joinToString("/"){it.lives.toString()}+" water="+s.boats.joinToString("/"){it.water.toString()})}
                if(tick%(60*30)==0){snapshots++;println("SAMPLE level=$level seed=$seed round=$round wall="+tick/60f+" roundWall="+(tick-roundStart)/60f+" gameTime="+s.time+" ceiling="+s.ceilingFor(0)+" water="+s.boats.joinToString("/"){it.water.toString()}+" hp="+s.boats.joinToString("/"){it.hp.toString()}+" lives="+s.boats.joinToString("/"){it.lives.toString()}+" launches="+e.totalLaunches.joinToString("/")+" cleared="+cleared.joinToString("/")+" cells="+(0..1).joinToString("/"){side->s.cells.count{it.side==side}.toString()}+" deaths="+e.deaths.joinToString("/"))}
            }
            val elapsed=tick/60f;val complete=s.winner!=-1;if(complete){times+=elapsed;rounds+=e.roundDurations}else censored++
            fun pct(x:Int,y:Int)=100f*x/y.coerceAtLeast(1)
            println("MATCH level=$level seed=$seed completed=$complete elapsed=$elapsed winner="+s.winner+" roundTimes="+e.roundDurations.joinToString("/")+" launches="+e.totalLaunches.joinToString("/")+" cleared="+cleared.joinToString("/")+" impacts="+impacts.joinToString(";"){it.joinToString("/")}+" hpLoss="+damage.joinToString("/")+" stationaryPct="+(0..1).joinToString("/"){pct(stationary[it],active[it]).toString()}+" readyIdlePct="+(0..1).joinToString("/"){pct(readyIdle[it],ready[it]).toString()}+" gateOpenLaunches="+gateLaunch.joinToString("/")+" pickups="+e.pickups.joinToString(";"){it.joinToString("/")}+" uses="+e.itemUses.joinToString(";"){it.joinToString("/")}+" waterCauses="+e.waterTotals.joinToString(";"){it.joinToString("/")}+" deaths="+e.deaths.joinToString("/"))
        }
        fun summary(values:List<Float>):String{if(values.isEmpty())return "none";val v=values.sorted();fun q(p:Double):Float { return v[(ceil(v.size*p).toInt()-1).coerceIn(0,v.lastIndex)] };val median=if(v.size%2==0)(v[v.size/2-1]+v[v.size/2])/2f else v[v.size/2];return "min="+v.first()+" median="+median+" p90="+q(.9)+" p95="+q(.95)+" max="+v.last()}
        println("SUMMARY level=$level completed="+times.size+"/12 censored=$censored cap=$cap match "+summary(times)+" round "+summary(rounds))
    }
}
