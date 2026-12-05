package com.wriggleblast.game
import kotlin.math.*
import kotlin.random.Random

/** Paired common-engine benchmark: identical seed, scripted player, pacing and physics
 * within a difficulty; only policy differs. Time cap explicitly censors unfinished matches. */
internal fun runDifficultyComparison(){
    for(level in BotDifficulty.values())for(policy in 0..1){
        var launches=0;var attackAttempts=0;var boatOpportunities=0;var contacts=0;var hits=0;var hpLoss=0;var blocks=0;var stationary=0;var active=0;var completed=0;var seconds=0f;var rounds=0;var reactions=0;var responseTicks=0;var responses=0;var interference=0;var defensive=0;var shieldAbsorptions=0;var directHpLoss=0;var mineHits=0;var fishHits=0;var tideRise=0f
        val pickups=IntArray(ITEM_TYPES);val uses=IntArray(ITEM_TYPES)
        for(seed in 920..922){
            val e=Engine(seed,bestOf=3,pacing=MatchPacing.cpu(level))
            val s=e.state;val legacy=TacticalBot027(Random(seed xor 0x4C414E))
            var tick=0;var next=1f;var fire=0;var special=0;var aim=90f;var round=s.round
            var seenEvent=0;var incomingId=-1;var incomingAt=0;var reacted=false
            while(s.winner==-1&&tick<60*600){
                if(s.round!=round){round=s.round;next=1f;incomingId=-1}
                val player=s.boats[0];val b=s.boats[1]
                var weapon=0;var bomb=false;var laser=false;var shotgun=false;var dynamite=false
                if(s.time>=next&&canFire(s,0)){
                    val item=listOf(2,3,4,1,7,8,9,10,13).firstOrNull{canUseItem(s,0,it)&&(it!=2||player.hp<=65)&&(it!=3||player.water<350f)}
                    if(item!=null){weapon=item;special++;next=s.time+1.1f}
                    else{val target=s.cells.filter{it.side==0&&it.color==player.ammo&&it.y>45f}.minByOrNull{abs(it.x-player.x)}
                        aim=if(target==null)90f else (atan2(player.water-target.y,target.x-player.x)*180f/PI.toFloat()).coerceIn(12f,168f)
                        laser=canUseItem(s,0,5);shotgun=!laser&&canUseItem(s,0,6);bomb=!laser&&!shotgun&&canUseItem(s,0,0);dynamite=!laser&&!shotgun&&!bomb&&canUseItem(s,0,12)&&Ballistics.trace(s,0,aim,.88f,dynamite=true).let{it.kind==HitKind.DETONATED&&it.side==0&&abs(it.y-player.water)>45f}
                        fire++;next=s.time+2.6f}
                }
                val crate=s.debris.filter{it.side==0&&it.crate&&player.mysteryRoom()&&it.y>player.water-170f&&it.waterAge<CRATE_FLOAT}.minByOrNull{abs(it.x-player.x)}
                val dir=if(crate!=null){if(abs(crate.x-player.x)<23f)0 else if(crate.x>player.x)1 else -1}else if(s.time%8f<2f)1 else if(s.time%8f in 4f..6f)-1 else 0
                val q=b.tricks
                val ai=if(policy==1)e.cpu(FlightPhysics.DT,level)else (if(canAct(s,1))legacy.update(s,FlightPhysics.DT,level)else legacy.idle()).let{it.copy(aimEpoch=q.aimEpoch,controlEpoch=q.controlEpoch,aim=q.effectiveAim(it.aim),releaseAim=if(it.releaseAim in 12f..168f)q.effectiveAim(it.releaseAim)else it.releaseAim)}
                val before=b.launchSerial;val beforeImpact=b.impactSerial;val beforeHP=player.hp
                val incoming=s.shots.firstOrNull{it.owner==0&&it.x>500f&&it.vy>0f&&it.y>b.water-220f}
                if(incoming!=null&&incoming.id!=incomingId){incomingId=incoming.id;incomingAt=tick;reacted=false;reactions++}
                if(incoming!=null&&!reacted&&ai.move!=0){reacted=true;responseTicks+=tick-incomingAt;responses++}
                if(canFire(s,1)&&ai.fire!=b.seenFire){
                    val f=Ballistics.trace(s,1,b.tricks.effectiveAim(if(ai.releaseAim in 12f..168f)ai.releaseAim else ai.aim),ai.power,bomb=ai.bombSelected,lightning=ai.lightningSelected,shotgun=ai.shotgunSelected,dynamite=ai.dynamiteSelected)
                    if(f.side==0){attackAttempts++;if(f.kind==HitKind.BOAT)boatOpportunities++}
                }
                e.step(FlightPhysics.DT,listOf(Input(move=dir,fire=fire,aim=aim,power=.88f,special=special,weapon=weapon,bombSelected=bomb,lightningSelected=laser,shotgunSelected=shotgun,dynamiteSelected=dynamite,aimEpoch=player.tricks.aimEpoch,controlEpoch=player.tricks.controlEpoch),ai))
                if(b.launchSerial>before)launches++
                if(b.impactSerial>beforeImpact){blocks+=b.matchCount+b.detachedCount;if(e.lastImpact[1]?.kind==HitKind.BOAT&&e.lastImpact[1]?.side==0){contacts++;if(player.hp<beforeHP){hits++;directHpLoss+=beforeHP-player.hp}}}
                if(player.hp<beforeHP)hpLoss+=beforeHP-player.hp
                if(canAct(s,1)){active++;if(abs(b.velocityX)<5f)stationary++}
                for(ev in s.itemEvents)if(ev.id>seenEvent){seenEvent=ev.id;if(ev.actor==1&&ev.stage==ItemStage.ACTIVATED.ordinal&&ev.kind in listOf(1,7,8,9,10,13))interference++;if(ev.actor==1&&ev.stage==ItemStage.ACTIVATED.ordinal&&ev.kind in listOf(2,3,4))defensive++;if(ev.target==1&&ev.kind==4&&ev.stage==ItemStage.SHIELDED.ordinal)shieldAbsorptions++;if(ev.actor==1&&ev.target==0&&ev.stage==ItemStage.HIT.ordinal){if(ev.kind==8)mineHits++;if(ev.kind==7)fishHits++};if(ev.actor==1&&ev.kind==1&&ev.stage==ItemStage.ACTIVATED.ordinal)tideRise+=ev.amount}
                tick++
            }
            seconds+=tick/60f;rounds+=e.roundDurations.size;if(s.winner!=-1)completed++
            for(k in 0 until ITEM_TYPES){pickups[k]+=e.pickups[1][k];uses[k]+=e.itemUses[1][k]}
        }
        println("DIFFICULTY028 policy=$policy level=$level complete=$completed/3 rounds=$rounds seconds=$seconds launches=$launches attackAttempts=$attackAttempts predictedBoat=$boatOpportunities contacts=$contacts damagingContacts=$hits totalPlayerHpLoss=$hpLoss blocks=$blocks pickups="+pickups.joinToString("/")+" uses="+uses.joinToString("/")+" opponentUtilityActivations=$interference defensiveActivations=$defensive shieldAbsorptions=$shieldAbsorptions directHpLoss=$directHpLoss mineHits=$mineHits fishHits=$fishHits tideRise=$tideRise stationaryPct="+(100f*stationary/active.coerceAtLeast(1))+" incoming=$reactions movementResponses=$responses meanMovementSeconds="+(responseTicks/60f/responses.coerceAtLeast(1)))
        check(launches>0&&active>0&&blocks>0)
    }
}
