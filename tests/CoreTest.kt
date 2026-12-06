package com.wriggleblast.game
import java.io.*
import java.net.ServerSocket
import kotlin.math.*

fun main() {
    var passed=0
    fun test(name:String, run:()->Unit){run();println("PASS: $name");passed++}
    test("sound lab choices are stable per event and invalid preferences reset"){
        for((event,options) in CueChoices.options){
            check(options.size>=2&&options.distinct().size==options.size)
            check(CueChoices.selected(event,null,"unused")==options[0])
            for(option in options)check(CueChoices.selected(event,option,"unused")==option)
            check(CueChoices.selected(event,"missing","unused")==options[0])
        }
        check(CueChoices.selected("unknown","missing","fallback")=="fallback")
    }
    test("dynamic belt preserves sixty-unit targets and control deck"){
        val held=listOf(0,4,6,9,11)
        for(split in listOf(false,true))for(side in 0..1){
            val start=CompactDock.start(split,side)+(6-held.size)*30f
            for((i,k) in held.withIndex()){
                val x=start+i*CompactDock.SLOT+30f
                check(CompactDock.heldItem(split,side,x,449f,false,held)==k)
                check(CompactDock.heldItem(split,side,x,474f,false,held)==-1)
                check(CompactDock.heldItem(split,side,x,449f,true,held)==if(Item.aimed(k))-1 else k)
            }
        }
        val roles=TouchRoles();check(roles.claim(1,0,"item5"));check(!roles.claim(3,0,"item0"));check(roles.claim(3,1,"item0"));check(roles.claim(2,0,"move",1));check(roles.release(1)?.role=="item5"&&roles.direction(0)==1)
    }
    test("gate transition events occur once and opening starts at phase 3"){
        check(GateAudioRules.event(-1,0)==null&&GateAudioRules.event(0,0)==null)
        check(GateAudioRules.event(0,1)=="gate_close"&&GateAudioRules.event(1,2)=="gate_relocate"&&GateAudioRules.event(2,3)=="gate_open"&&GateAudioRules.event(3,0)==null)
    }
    test("Original audio priority, variant and lifecycle rules"){
        check(PackAudioRules.priority(1)>PackAudioRules.priority(5))
        check(PackAudioRules.species[1]=="ghost"&&PackAudioRules.species.size==6)
        for(n in 2..4)for(previous in 0 until n)for(draw in -9..9){val v=PackAudioRules.variant(n,previous,draw);check(v in 0 until n&&v!=previous)}
        var mask=0;for(age in listOf(0f,.25f,.32f,1f,1.1f,1.92f)){val due=PackAudioRules.dueSinkLayers(age,mask);check(Integer.bitCount(due)==1);mask=mask or due}
        check(mask==63&&PackAudioRules.dueSinkLayers(2.55f,mask)==0)
        check(PackAudioRules.matchEvent(8)=="block_match_large")
    }
    test("destruction releases a hidden physical crate without star currency"){
        val e=Engine(42);val st=e.state;st.cells.clear();for(i in 0..5)st.cells+=Cell(0,0,i,2)
        val hit=st.cells.first();e.impact(Shot(0,hit.x,hit.y,0f,0f,2),hit)
        check(st.rewards.isEmpty());val crate=st.debris.single{it.crate};check(crate.item==-1&&crate.side==0)
        val boat=st.boats[0];crate.x=boat.x;crate.y=boat.water-10f;val water=boat.water
        e.step(.016f,listOf(Input(),Input()));check(boat.charges==1&&boat.hp==100&&boat.water==water&&crate !in st.debris)
        e.step(.016f,listOf(Input(),Input()));check(boat.charges==1)
        val bytes=ByteArrayOutputStream();DataOutputStream(bytes).use{Wire.state(it,st)};check(Wire.state(DataInputStream(ByteArrayInputStream(bytes.toByteArray())))==st)
    }
    test("seeded board bag avoids repeats and variations preserve fairness"){
        val a=BoardBag(13);val b=BoardBag(13);val seen=mutableSetOf<Int>()
        repeat(BoardLayouts.patterns.size){val i=a.next();check(i==b.next()&&seen.add(i));val v=a.variation();check(v==b.variation());val x=BoardLayouts.cells(i,0,variation=v);val y=BoardLayouts.cells(i,1,variation=v);check(x.map{Triple(it.row,it.col,it.color)}==y.map{Triple(it.row,it.col,it.color)}&&x.map{it.supply}==y.map{it.supply})}
    }
    test("audio migration and delivery fallback semantics"){
        check(PackAudioRules.musicIndex("music_01_main_menu",0)==1&&PackAudioRules.musicIds[PackAudioRules.musicIndex("music_02_arcade_duel",0)]=="music_02_arcade_duel"&&PackAudioRules.musicIds[PackAudioRules.musicIndex("music_04_floating_adventure",0)]=="music_04_floating_adventure"&&PackAudioRules.musicIds[PackAudioRules.musicIndex("music_05_island_trouble",0)]=="music_05_island_trouble")
        check("carefree" !in PackAudioRules.musicIds&&PackAudioRules.musicIndex("carefree",2)==1&&PackAudioRules.musicIndex(null,2)==1&&PackAudioRules.musicIds[PackAudioRules.musicIndex(null,3)]=="little_captains"&&PackAudioRules.musicResource("little_captains")=="harbor_theme_3")
        check(PackAudioRules.musicIds.size==8&&PackAudioRules.musicIds.map{PackAudioRules.musicResource(it)}.distinct().size==8)
        check(!PackAudioRules.delivery(-1).fallback&&!PackAudioRules.delivery(-2).fallback&&PackAudioRules.delivery(-4).fallback&&PackAudioRules.delivery(0).fallback&&PackAudioRules.delivery(-3).fallback)
    }
    test("five distinct slots with two charges; full mystery remains afloat"){
        val e=Engine(91);val st=e.state;st.cells.clear();val b=st.boats[0]
        for(k in 0..4)repeat(2){check(b.collect(k))}
        check(b.charges==10&&!b.room(5)&&!b.mysteryRoom())
        val d=Debris(0,b.x,b.water-4f,0f,0,true,waterAge=0f,item=-1);st.debris+=d
        repeat(30){e.step(.016f,listOf(Input(),Input()))};check(d in st.debris&&b.fullRejections>0&&b.charges==10)
        check(b.spend(2));e.step(.016f,listOf(Input(),Input()));check(d !in st.debris&&b.lastPickup==2&&b.charges==10)
    }
    test("ordinary ceiling progression never creates arcade points or collectible rewards"){
        val e=Engine(52);val st=e.state;st.cells.clear();st.time=250f;st.cells+=Cell(0,7,5,0)
        e.step(.016f,listOf(Input(),Input()))
        check(st.rewards.isEmpty()&&st.boats.all{it.arcade.total==0})
    }
    test("matching group destroyed, disconnected cells fall"){
        val e=Engine(1);val s=e.state;s.cells.clear();val a=Cell(0,0,1,1);val b=Cell(0,1,1,1);val c=Cell(0,2,1,2);val d=Cell(0,0,8,2);s.cells.addAll(listOf(a,b,c,d));e.impact(Shot(0,a.x,a.y,0f,0f,1),a);check(s.cells==listOf(d));check(s.debris.any{!it.crate&&it.color==2})
    }
    test("wrong color repaints, enemy wrong color grays"){
        val e=Engine(1);val s=e.state;s.cells.clear();val a=Cell(0,0,0,0);val b=Cell(1,0,0,0);s.cells.addAll(listOf(a,b));e.impact(Shot(0,a.x,a.y,0f,0f,3),a);check(a.color==3);e.impact(Shot(0,b.x,b.y,0f,0f,3),b);check(b.color==GRAY)
    }
    test("movement, charge, release, ammo, projectile and water"){
        val e=Engine(3);val b=e.state.boats[0];val next=b.next;repeat(20){e.step(1f/60,listOf(Input(move=1,charging=true),Input()))};check(b.x>300&&b.charge>.2);e.step(1f/60,listOf(Input(fire=1,power=.8f),Input()));check(e.state.shots.size==1&&b.ammo==next&&b.charge==0f);repeat(30){e.step(1f/60,listOf(Input(fire=1),Input()))};check(e.waterTotals[0][0]==0f)
    }
    test("closed gate reflects, open gate permits crossing"){
        val e=Engine(5);e.state.cells.clear();e.state.time=10.6f;e.state.shots+=Shot(0,492f,280f,300f,0f,1);e.step(.016f,listOf(Input(),Input()));check(e.state.shots.single().vx<0);e.state.shots.clear();e.state.time=6f;e.state.shots+=Shot(0,492f,MovingGate.center(6f),600f,0f,1);e.step(.016f,listOf(Input(),Input()));check(e.state.shots.single().x>500)
    }
    test("falling crate collected and bomb spends inventory"){
        val e=Engine(5);val b=e.state.boats[0];e.state.debris+=Debris(0,b.x,b.water-20,0f,1,true);e.step(.016f,listOf(Input(),Input()));check(b.charges==1);e.step(.016f,listOf(Input(armedBomb=true),Input()));check(b.charges==1&&b.bombSelected&&e.state.shots.isEmpty());e.step(.016f,listOf(Input(fire=1,bombSelected=true,power=.61f),Input()));check(b.charges==0&&e.state.shots.single().bomb&&!b.bombSelected)
    }
    test("direct damage and winner"){
        val e=Engine(7);val b=e.state.boats[1];b.hp=20;b.lives=1;e.state.shots+=Shot(0,b.x,b.water-20,0f,0f,1,age=.3f);e.step(.016f,listOf(Input(),Input()));check(b.lives==0&&b.phase==LifePhase.SINKING&&e.state.winner==-1);repeat(160){e.step(FlightPhysics.DT,listOf(Input(),Input()))};check(b.phase==LifePhase.ELIMINATED&&e.state.winner==0)
    }
    test("tide and repair weapons spend charges"){
        val e=Engine(11);val b=e.state.boats[0];b.tides=1;b.heals=1;b.hp=40;val rival=e.state.boats[1];val w=rival.water
        e.step(.016f,listOf(Input(special=1,weapon=1),Input()));check(rival.water>w-2f&&rival.waterSurge< -34f&&b.charges==1)
        repeat(60){e.step(.016f,listOf(Input(special=1),Input()))};check(rival.water<w-34f)
        e.step(.016f,listOf(Input(special=2,weapon=2),Input()));check(b.hp==70&&b.charges==0)
    }
    test("supply crates float, remain collectible, then sink and disappear"){
        val e=Engine(91);val s=e.state;val b=s.boats[0];b.x=120f
        val crate=Debris(0,320f,b.water-1f,60f,1,true);s.debris+=crate
        repeat(30){e.step(1f/60,listOf(Input(),Input()))}
        check(crate in s.debris&&crate.waterAge>=0f&&abs(crate.y-b.water)<6f)
        b.x=crate.x;e.step(1f/60,listOf(Input(),Input()))
        check(crate !in s.debris&&b.charges==1)
        val missed=Debris(0,120f,b.water-1f,60f,1,true);s.debris+=missed
        repeat(440){e.step(1f/60,listOf(Input(),Input()))}
        check(missed in s.debris&&missed.waterAge>=CRATE_FLOAT&&missed.y>b.water)
        repeat(100){e.step(1f/60,listOf(Input(),Input()))};check(missed !in s.debris)
    }
    test("missed gems sink and increase water only once"){
        val e=Engine(17);val s=e.state;val b=s.boats[0];b.x=100f
        val gem=Debris(0,400f,b.water-1f,90f,2);s.debris+=gem
        e.step(1f/60,listOf(Input(),Input()))
        check(gem.waterAge>=0f&&gem in s.debris)
        val water=b.water
        repeat(20){e.step(1f/60,listOf(Input(),Input()))}
        check(gem.y>b.water&&abs(water-b.water-b.waterSurge-BLOCK_RISE)<.3f)
        val bytes=ByteArrayOutputStream();DataOutputStream(bytes).use{Wire.state(it,s)}
        check(Wire.state(DataInputStream(ByteArrayInputStream(bytes.toByteArray())))==s)
        repeat(100){e.step(1f/60,listOf(Input(),Input()))}
        check(gem !in s.debris)
    }
    test("each supply has a distinct inventory, cap, and pickup identity"){
        val e=Engine(30);val b=e.state.boats[0]
        check(b.collect(1)&&b.tides==1&&b.bombs==0&&b.heals==0&&b.lastPickup==1)
        check(!b.spend(0));check(b.collect(2)&&b.heals==1&&b.lastPickup==2)
        repeat(2){check(b.collect(0))};check(!b.collect(0)&&b.charges==4&&b.pickupSerial==4)
        check(b.spend(1)&&b.tides==0&&b.bombs==2&&b.heals==1)
        val crate=Debris(0,b.x,b.water-20,0f,1,true,item=2);e.state.debris+=crate
        e.step(.016f,listOf(Input(),Input()))
        check(b.heals==2&&b.lastPickup==2&&crate !in e.state.debris)
    }
    test("rapid fire cannot launch more than one live projectile or bypass reload"){
        val e=Engine(30);val b=e.state.boats[0]
        e.state.cells.clear()
        e.step(.016f,listOf(Input(aim=90f,fire=1,power=1f),Input()))
        check(e.state.shots.count{it.owner==0}==1&&!canFire(e.state,0))
        repeat(10){e.step(.016f,listOf(Input(aim=90f,fire=it+2,power=1f),Input()));check(e.state.shots.count{it.owner==0}<=1)}
        e.state.shots.clear();check(b.reload>0f&&!canFire(e.state,0))
        e.step(.016f,listOf(Input(fire=20),Input()));check(e.state.shots.isEmpty())
        repeat(60){e.step(.016f,listOf(Input(fire=20),Input()))}
        check(canFire(e.state,0)&&e.state.shots.isEmpty())
        e.step(.016f,listOf(Input(fire=21),Input()));check(e.state.shots.count{it.owner==0}==1)
    }
    test("pointer ownership supports three simultaneous independent roles and cancellation"){
        val p=TouchRoles()
        check(p.claim(12,0,"move",-1));check(p.claim(3,0,"aim"));check(p.claim(8,0,"fire"))
        check(!p.claim(7,0,"aim")&&!p.claim(9,0,"fire")&&!p.claim(12,1,"fire"))
        check(p.claim(7,1,"fire"))
        p.move(12,1);check(p.direction(0)==1&&p.owns(0,"aim")&&p.owns(0,"fire"))
        check(p.release(3)?.role=="aim"&&p.owns(0,"fire"))
        p.clear();check(p.release(8)==null&&p.direction(0)==0&&!p.owns(1,"fire"))
    }
    test("manual drag starts without jumps, clamps and power is time based"){
        check(ManualAim.drag(90f,0f,440f)==90f)
        check(ManualAim.drag(90f,3f,440f)==90f)
        check(ManualAim.drag(90f,103f,440f)<90f)
        check(ManualAim.drag(90f,-1000f,440f)==168f)
        check(ManualAim.drag(90f,1000f,440f)==12f)
        check(ManualAim.direct(250f,416f,250f,440f,77f)==77f)
        check(ManualAim.charge(0f)==0f);check(abs(ManualAim.charge(.675f)-.5f)<.0001f);check(ManualAim.charge(1.35f)==1f)
        check(ManualAim.charge(10f)==1f)
    }
    test("fixed clock bounds catch-up and resets after pause"){
        val c=FixedClock();var steps=0
        check(c.advance(1_000_000_000L){steps++}==0)
        check(c.advance(1_050_000_000L){steps++}==2||steps==3)
        check(c.advance(3_000_000_000L){steps++}==4)
        c.reset();check(c.advance(9_000_000_000L){steps++}==0)
    }
    test("shot uses release angle and power rather than the next aim"){
        val e=Engine(30);val b=e.state.boats[0]
        val expected=FlightPhysics.create(0,b.x,b.water,57.5f,.83f,b.ammo)
        e.step(1f/60,listOf(Input(aim=125f,releaseAim=57.5f,power=.83f,fire=1),Input()))
        val actual=e.state.shots.single()
        check(abs(actual.vx-expected.vx)<.001f&&abs(actual.vy-(expected.vy+G/60f))<.001f)
        check(b.aim==125f)
    }
    test("boat stops promptly and never stores velocity at a wall"){
        val e=Engine(20);val b=e.state.boats[0]
        repeat(30){e.step(1f/60,listOf(Input(move=1),Input()))}
        val x=b.x;repeat(12){e.step(1f/60,listOf(Input(),Input()))};check(b.x-x<12f)
        repeat(180){e.step(1f/60,listOf(Input(move=1),Input()))};check(b.x==470f)
        e.step(1f/60,listOf(Input(move=-1),Input()));check(b.x<470f)
    }
    test("LAN interpolation is bounded and does not mutate authoritative states"){
        val a=Engine(1).state;val b=Engine(1).state;a.boats[0].x=100f;b.boats[0].x=108f
        a.shots+=Shot(0,100f,250f,10f,-20f,1,age=.1f)
        b.shots+=Shot(0,112f,240f,10f,-20f,1,age=.14f)
        val v=LanMotion();v.observe(a,1_000_000_000L);v.observe(b,1_040_000_000L)
        check(abs(v.boatX(0,b,1_060_000_000L)-104f)<.01f)
        check(abs(v.shotX(b.shots[0],1_060_000_000L)-106f)<.01f)
        check(v.boatX(0,b,2_000_000_000L)==108f&&a.boats[0].x==100f&&b.boats[0].x==108f)
        val next=Engine(1).state;next.round=2;next.boats[0].x=250f;v.observe(next,2_010_000_000L)
        check(v.boatX(0,next,2_010_000_000L)==250f)
    }
    test("simultaneous LAN actions, typed inventories, release angles and disconnect"){
        val port=ServerSocket(0).use{it.localPort};val h=Lan(true,port=port);val c=Lan(false,"127.0.0.1",port)
        fun until(condition:()->Boolean){val end=System.nanoTime()+4_000_000_000L;while(!condition()&&System.nanoTime()<end)Thread.sleep(10);check(condition())}
        val e=Engine(123);e.state.boats[0].bombs=1;e.state.boats[1].tides=1
        h.publish(e.state);h.start()
        try{
            until{h.status.startsWith("Waiting")};c.start();h.localReady=true;c.localReady=true;until{h.bothReady&&c.bothReady}
            c.local=Input(aim=120f,releaseAim=90f,fire=1,power=.9f);until{h.remote.fire==1}
            e.step(1f/60,listOf(Input(fire=1,bombSelected=true,aim=90f),h.remote));h.publish(e.state)
            until{c.latest?.shots?.size==2};check(c.latest==e.state&&e.state.boats[0].bombs==0&&e.state.boats[1].tides==1)
            c.local=c.local.copy(fire=2,special=1,weapon=1);until{h.remote.fire==2}
            e.step(1f/60,listOf(Input(fire=1,bombSelected=true),h.remote));h.publish(e.state)
            check(e.state.shots.count{it.owner==1}<=1&&e.state.boats[1].tides==0)
            until{c.latest?.boats?.get(1)?.seenSpecial==1};check(c.latest!!.itemEvents.any{it.kind==Item.TIDE.id&&it.actor==1&&it.target==0&&it.stage==ItemStage.ACTIVATED.ordinal})
            val serial=e.state.boats[1].useSerial;e.step(1f/60,listOf(Input(fire=1),h.remote));check(e.state.boats[1].useSerial==serial)
            c.close();until{!h.connected};check(h.remote==Input()&&!h.remoteReady&&!h.remotePaused)
        }finally{c.close();h.close()}
    }
    test("full-range charge gives distinct short, medium and high arcs"){
        val e=Engine(10,practice=true);val s=e.state;s.cells.clear()
        val apex=mutableListOf<Float>()
        for(power in listOf(0f,.5f,1f)){
            val points=mutableListOf<FlightPoint>()
            Ballistics.trace(s,0,90f,power,points=points)
            apex+=points.minOf{it.y}
        }
        check(apex[0]>300f&&apex[1] in 80f..220f&&apex[2]<80f)
        check(apex[0]>apex[1]&&apex[1]>apex[2])
    }
    test("forecast and engine flight agree over angles powers origins and gate transitions"){
        var cases=0;var worst=0f;var bounced=0;var crossed=0
        for(side in 0..1)for(x in listOf(38f,250f,462f))for(angle in listOf(12f,34f,60f,90f,120f,146f,168f))for(power in listOf(0f,.25f,.5f,.75f,1f))for(time in listOf(0f,9.95f,10.55f,11.55f)){
            val e=Engine(11,practice=true);val s=e.state;s.cells.clear();s.time=time
            s.boats[side].x=x+500f*side
            val points=mutableListOf<FlightPoint>()
            val f=Ballistics.trace(s,side,angle,power,points=points)
            val actual=mutableListOf<FlightPoint>()
            var lastV=0f
            e.flightObserver={q->if(q.owner==side){actual+=FlightPoint(q.x,q.y);if(lastV*q.vx<0)bounced++;lastV=q.vx;if((side==0&&q.x>=500f)||(side==1&&q.x<500f))crossed++}}
            val inputs=MutableList(2){Input()};inputs[side]=Input(aim=angle,releaseAim=angle,fire=1,power=power)
            var steps=0
            do{e.step(FlightPhysics.DT,inputs);steps++}while(s.shots.any{it.owner==side}&&steps<370)
            val hit=checkNotNull(e.lastImpact[side])
            check(hit.kind==f.kind&&hit.side==f.side){"kind mismatch $side $x $angle $power $time: $f vs $hit"}
            check(points.size==actual.size+1){"length mismatch ${points.size} ${actual.size}"}
            for(i in actual.indices){val error=kotlin.math.hypot(points[i+1].x-actual[i].x,points[i+1].y-actual[i].y);worst=maxOf(worst,error);check(error<=.05f)}
            check(kotlin.math.hypot(hit.x-f.x,hit.y-f.y)<=.05f);cases++
        }
        check(bounced>0&&crossed>0)
        println("  $cases controlled trajectories, maximum error $worst units; bounce/cross cases observed")
    }
    test("forecast agrees with real board collision and normal rising water"){
        for(power in listOf(.5f,.75f,1f))for(angle in listOf(45f,70f,90f,110f,135f)){
            val e=Engine(22);val s=e.state;val points=mutableListOf<FlightPoint>()
            val f=Ballistics.trace(s,0,angle,power,points=points)
            val actual=mutableListOf<FlightPoint>();e.flightObserver={actual+=FlightPoint(it.x,it.y)}
            val i=listOf(Input(aim=angle,fire=1,power=power),Input())
            var steps=0;do{e.step(FlightPhysics.DT,i);steps++}while(s.shots.isNotEmpty()&&steps<370)
            val hit=checkNotNull(e.lastImpact[0]);check(hit.kind==f.kind&&hit.cell==f.cell)
            check(points.size==actual.size+1)
            for(k in actual.indices)check(kotlin.math.hypot(points[k+1].x-actual[k].x,points[k+1].y-actual[k].y)<=.05f)
        }
    }
    test("practice has stationary water and board pressure disabled"){
        val e=Engine(42,bestOf=3,practice=true);val s=e.state;val cells=s.cells.map{it.copy()};val water=s.boats.map{it.water}
        repeat(60*90){e.step(FlightPhysics.DT,listOf(Input(),Input()))}
        check(s.cells==cells&&s.boats.map{it.water}==water&&s.winner==-1&&s.countdown==0f)
        val f=listOf(Input(fire=1,aim=90f,power=0f),Input());e.step(FlightPhysics.DT,f)
        repeat(360){e.step(FlightPhysics.DT,f)}
        check(s.boats.map{it.water}==water&&e.lastImpact[0]!=null&&e.lastPrediction[0]!=null)
    }
    test("drag mapping uses direction and distance, independent of holding time"){
        val g=DragShot(108f)
        g.begin(780f,520f)
        check(g.update(780f,520f)==null&&g.update(786f,516f)==null)
        val middle=checkNotNull(g.update(780f,461.5f))
        check(abs(middle.aim-90f)<.001f&&abs(middle.power-.5f)<.001f)
        repeat(60){check(g.update(780f,461.5f)==middle)}
        val right=checkNotNull(g.update(840f,460f));val left=checkNotNull(g.update(720f,460f))
        check(abs(right.aim-45f)<.001f&&abs(left.aim-135f)<.001f&&abs(right.power-left.power)<.001f)
        check(g.update(780f,300f)?.power==1f)
        check(g.update(780f,540f)==null)
    }
    test("unified shooting cancels taps, dead-zone returns and interruptions"){
        val g=DragShot(108f)
        g.begin(780f,520f);check(!g.requestRelease(780f,520f))
        g.begin(780f,520f);g.update(780f,430f);g.present();check(!g.requestRelease(781f,519f))
        g.begin(780f,520f);g.update(780f,430f);g.present();check(!g.requestRelease(780f,430f,true))
        g.begin(780f,520f);g.update(780f,430f);g.present();g.cancel();check(!g.requestRelease(780f,430f))
        g.begin(780f,520f);check(g.requestRelease(780f,430f));check(g.consumeRelease()==null)
        val shown=checkNotNull(g.present());check(g.consumeRelease()==shown&&g.consumeRelease()==null)
        g.begin(780f,520f);check(g.requestRelease(780f,430f));g.cancel();check(g.present()==null&&g.consumeRelease()==null)
    }
    test("practice drag release exactly preserves displayed trajectory parameters"){
        for(dx in listOf(-75f,-35f,0f,35f,75f))for(up in listOf(20f,55f,100f)){
            val e=Engine(42,practice=true);val s=e.state
            val g=DragShot(108f);g.begin(780f,520f);g.update(780f+dx,520f-up)
            g.present()
            check(g.requestRelease(781f+dx,519f-up));check(g.consumeRelease()==null)
            val shown=checkNotNull(g.present())
            val points=mutableListOf<FlightPoint>()
            val hit=Ballistics.trace(s,0,shown.aim,shown.power,points=points)
            val q=checkNotNull(g.consumeRelease());check(q==shown)
            val actual=mutableListOf<FlightPoint>();e.flightObserver={actual+=FlightPoint(it.x,it.y)}
            val input=listOf(Input(aim=q.aim,releaseAim=q.aim,power=q.power,fire=1),Input())
            var steps=0;do{e.step(FlightPhysics.DT,input);steps++}while(s.shots.isNotEmpty()&&steps<370)
            check(points.size==actual.size+1)
            for(k in actual.indices)check(kotlin.math.hypot(points[k+1].x-actual[k].x,points[k+1].y-actual[k].y)<=.05f)
            val end=checkNotNull(e.lastImpact[0]);check(hit.kind==end.kind&&kotlin.math.hypot(hit.x-end.x,hit.y-end.y)<=.05f)
        }
    }
    test("two-thumb movement and drag ownership remain independent in a competitive match"){
        val p=TouchRoles();check(p.claim(3,0,"move",1));check(p.claim(9,0,"shoot"));check(!p.claim(7,0,"shoot"))
        val g=DragShot(108f);g.begin(780f,520f);val e=Engine(42)
        val before=e.state.boats[0].x
        val q=checkNotNull(g.update(735f,430f))
        repeat(18){e.step(FlightPhysics.DT,listOf(Input(move=p.direction(0),aim=q.aim,charging=true,power=q.power),Input()))}
        check(e.state.boats[0].x>before&&g.sample==q)
        g.present();check(g.requestRelease(735f,430f));g.present();val shot=checkNotNull(g.consumeRelease())
        p.release(9);check(p.direction(0)==1)
        val b=e.state.boats[0];val expected=FlightPhysics.create(0,b.x,b.water,shot.aim,shot.power,b.ammo)
        e.step(FlightPhysics.DT,listOf(Input(move=p.direction(0),aim=shot.aim,releaseAim=shot.aim,fire=1,power=shot.power),Input()))
        val actual=e.state.shots.single()
        check(abs(actual.vx-expected.vx)<.001f&&abs(actual.vy-(expected.vy+G*FlightPhysics.DT))<.001f)
        check(!canFire(e.state,0));p.clear();check(p.direction(0)==0)
    }
    test("bomb selection cancellation and authoritative release are independent of inventory use"){
        val e=Engine(50);val b=e.state.boats[0];b.bombs=2;val ammo=b.ammo
        e.step(FlightPhysics.DT,listOf(Input(armedBomb=true),Input()));check(b.bombSelected&&b.bombs==2&&e.state.shots.isEmpty())
        e.step(FlightPhysics.DT,listOf(Input(),Input()));check(!b.bombSelected&&b.bombs==2)
        val g=DragShot(108f);g.begin(780f,520f);g.update(780f,450f);g.present();check(!g.requestRelease(780f,520f))
        e.step(FlightPhysics.DT,listOf(Input(armedBomb=true),Input()));check(b.bombs==2)
        g.begin(780f,520f);check(g.requestRelease(745f,441f));g.present();val q=checkNotNull(g.consumeRelease())
        val expected=FlightPhysics.create(0,b.x,b.water,q.aim,q.power,GRAY,true)
        val command=Input(fire=1,releaseAim=q.aim,aim=q.aim,power=q.power,bombSelected=true)
        e.step(FlightPhysics.DT,listOf(command,Input()));val actual=e.state.shots.single()
        check(actual.bomb&&b.bombs==1&&b.ammo==ammo&&b.useSerial==1&&!b.bombSelected)
        check(abs(actual.vx-expected.vx)<.001f&&abs(actual.vy-expected.vy-G*FlightPhysics.DT)<.001f)
        repeat(10){e.step(FlightPhysics.DT,listOf(command,Input()))};check(b.bombs==1)
        e.step(FlightPhysics.DT,listOf(command.copy(fire=2),Input()));check(b.bombs==1&&b.useSerial==1&&b.seenFire==2)
    }
    test("full inventory leaves falling and floating crates available"){
        val e=Engine(51);val b=e.state.boats[0];b.tides=2
        val d=Debris(0,b.x,b.water-20f,20f,1,true,item=1);e.state.debris+=d
        repeat(60){e.step(FlightPhysics.DT,listOf(Input(),Input()))}
        check(d in e.state.debris&&d.waterAge>=0f&&b.charges==2&&b.pickupSerial==0&&b.fullRejections>0)
        check(b.spend(1));e.step(FlightPhysics.DT,listOf(Input(),Input()))
        check(d !in e.state.debris&&b.tides==2&&b.pickupSerial==1)
    }
    test("repair rejects no-benefit use and tide smoothly changes synchronized water"){
        val e=Engine(52);val b=e.state.boats[0];val rival=e.state.boats[1];b.heals=2;b.tides=1;b.water=455f
        check(!canRepair(e.state,0));e.step(FlightPhysics.DT,listOf(Input(special=1,weapon=2),Input()))
        check(b.heals==2&&b.useSerial==0)
        b.hp=55;e.step(FlightPhysics.DT,listOf(Input(special=2,weapon=2),Input()))
        check(b.heals==1&&b.hp==85&&b.lastUse==2)
        repeat(60){e.step(FlightPhysics.DT,listOf(Input(special=2,weapon=2),Input()))}
        val start=rival.water;e.step(FlightPhysics.DT,listOf(Input(special=3,weapon=1),Input()))
        check(rival.water>start-1f&&rival.waterSurge< -34f&&b.tides==0)
        var prior=rival.water
        repeat(120){
            e.step(FlightPhysics.DT,listOf(Input(special=3,weapon=1),Input()))
            check(prior-rival.water<4f&&rival.water<=prior);prior=rival.water
        }
        check(rival.water<start-34f&&abs(rival.waterSurge)<.1f&&b.useSerial==2&&b.seenSpecial==3)
        val bytes=ByteArrayOutputStream();DataOutputStream(bytes).use{Wire.state(it,e.state)}
        check(Wire.state(DataInputStream(ByteArrayInputStream(bytes.toByteArray())))==e.state)
    }
    test("bomb trajectory matches during an in-progress water surge"){
        val e=Engine(53,practice=true);val s=e.state;s.debris.clear();s.boats[0].waterSurge=-35f
        val points=mutableListOf<FlightPoint>()
        val predicted=Ballistics.trace(s,0,65f,.7f,points=points,bomb=true)
        val actual=mutableListOf<FlightPoint>();e.flightObserver={actual+=FlightPoint(it.x,it.y)}
        val input=listOf(Input(fire=1,aim=65f,releaseAim=65f,power=.7f,bombSelected=true),Input())
        var steps=0;do{e.step(FlightPhysics.DT,input);steps++}while(s.shots.isNotEmpty()&&steps<370)
        check(points.size==actual.size+1)
        for(k in actual.indices)check(kotlin.math.hypot(points[k+1].x-actual[k].x,points[k+1].y-actual[k].y)<=.05f)
        val hit=checkNotNull(e.lastImpact[0]);check(hit.kind==predicted.kind&&kotlin.math.hypot(hit.x-predicted.x,hit.y-predicted.y)<=.05f)
    }
    test("marked matches release one supply and recolors emit a distinct event"){
        val e=Engine(54);val s=e.state;s.cells.clear();for(i in 0..4)s.cells+=Cell(0,0,i,1,supply=if(i==2)1 else -1)
        e.impact(Shot(0,50f,65f,0f,0f,1),s.cells.first());check(s.debris.count{it.crate}==1&&s.boats[0].matchCount==5&&s.boats[0].impactKind==0)
        val c=Cell(0,0,1,2);s.cells+=c;e.impact(Shot(0,c.x,c.y,0f,0f,3),c);check(c.color==3&&s.bursts.any{it.kind==1}&&s.boats[0].impactKind==1&&s.boats[0].impactSerial==2)
    }
    test("LAN acknowledges bomb release and synchronizes its consumption and surge"){
        val port=ServerSocket(0).use{it.localPort};val h=Lan(true,port=port);val c=Lan(false,"127.0.0.1",port)
        fun until(condition:()->Boolean){val end=System.nanoTime()+4_000_000_000L;while(!condition()&&System.nanoTime()<end)Thread.sleep(10);check(condition())}
        val e=Engine(55);val b=e.state.boats[1];b.bombs=1;b.tides=1
        h.publish(e.state);h.start()
        try{
            until{h.status.startsWith("Waiting")};c.start();h.localReady=true;c.localReady=true;until{h.bothReady&&c.bothReady}
            c.local=Input(armedBomb=true);until{h.remote.armedBomb};e.step(FlightPhysics.DT,listOf(Input(),h.remote));h.publish(e.state)
            until{c.latest?.boats?.get(1)?.bombSelected==true};check(c.latest!!.boats[1].bombs==1)
            c.local=Input(fire=1,bombSelected=true,power=.7f,releaseAim=90f);until{h.remote.fire==1}
            e.step(FlightPhysics.DT,listOf(Input(),h.remote));h.publish(e.state);until{c.latest?.boats?.get(1)?.seenFire==1}
            check(c.latest!!.boats[1].bombs==0&&c.latest!!.shots.single().bomb)
            repeat(60){e.step(FlightPhysics.DT,listOf(Input(),h.remote))}
            c.local=c.local.copy(special=1,weapon=1);until{h.remote.special==1}
            e.step(FlightPhysics.DT,listOf(Input(),h.remote));h.publish(e.state);until{c.latest?.boats?.get(1)?.seenSpecial==1}
            check(c.latest!!.boats[1].tides==0&&c.latest!!.boats[0].waterSurge<0f)
            check(e.spawnHazard(0,HazardKind.DUCK));h.publish(e.state)
            until{c.latest?.hazards?.size==1}
            val synced=checkNotNull(c.latest);check(synced.hazards==e.state.hazards&&MovingGate.top(synced.time)==MovingGate.top(e.state.time))
            b.hp=10;b.lives=1;b.invuln=0f;e.state.shots.clear();e.state.shots+=Shot(0,b.x,b.water-17f,0f,0f,0,age=.5f)
            e.step(FlightPhysics.DT,listOf(Input(),h.remote));h.publish(e.state)
            until{c.latest?.boats?.get(1)?.phase==LifePhase.SINKING};check(c.latest!!.winner==-1&&c.latest!!.boats[1].lives==0)
            repeat(160){e.step(FlightPhysics.DT,listOf(Input(),h.remote))};h.publish(e.state)
            until{c.latest?.winner==0};check(c.latest!!.boats[1].phase==LifePhase.ELIMINATED)
        }finally{c.close();h.close()}
    }
    test("ceiling moves continuously and new rows enter above the rail"){
        val e=Engine(301);val s=e.state;val cell=s.cells.first();val base=cell.y
        s.time=s.pacing.start-.1f
        var prev=cell.y
        repeat(150){
            e.step(FlightPhysics.DT,listOf(Input(),Input()))
            check(cell.y>=prev&&cell.y-prev<.12f);prev=cell.y
        }
        check(cell.y>base&&s.cells.any{it.row<0}&&s.cells.all{it.descent==s.ceiling})
        check(Ceiling.warning(20f,false)&&!Ceiling.warning(20f,true))
        val bytes=ByteArrayOutputStream();DataOutputStream(bytes).use{Wire.state(it,s)}
        check(Wire.state(DataInputStream(ByteArrayInputStream(bytes.toByteArray())))==s)
    }
    test("trajectory agrees during ceiling descent and scheduled row entry"){
        var cases=0
        for(time in listOf(23.7f,24.5f,56.9f,58.5f))for(angle in listOf(60f,90f,120f))for(power in listOf(.55f,.85f,1f)){
            val e=Engine(302);val s=e.state
            // Advance the same authoritative schedule rather than changing only the clock.
            repeat((time*60).toInt()){e.step(FlightPhysics.DT,listOf(Input(),Input()))}
            if(s.winner!=-1)continue
            val points=mutableListOf<FlightPoint>()
            val f=Ballistics.trace(s,0,angle,power,points=points)
            val actual=mutableListOf<FlightPoint>();e.flightObserver={actual+=FlightPoint(it.x,it.y)}
            val input=listOf(Input(fire=1,aim=angle,releaseAim=angle,power=power),Input())
            var steps=0;do{e.step(FlightPhysics.DT,input);steps++}while(s.shots.isNotEmpty()&&steps<370)
            val hit=checkNotNull(e.lastImpact[0])
            // Detached debris can displace water; in that dynamic world a later miss is not guaranteed.
            if(f.kind==HitKind.CELL&&hit.kind==HitKind.CELL){
                check(points.size==actual.size+1)
                for(i in actual.indices)check(kotlin.math.hypot(points[i+1].x-actual[i].x,points[i+1].y-actual[i].y)<=.05f)
                check(kotlin.math.hypot(f.x-hit.x,f.y-hit.y)<=.05f);cases++
            }
        }
        check(cases>=12);println("  $cases moving-ceiling cell trajectories verified")
    }
    test("physical debris accelerates, lands and damps without sinusoidal rotation"){
        val d=Debris(0,200f,260f,0f,1,true,vx=12f,spin=42f)
        val g=Debris(0,200f,260f,0f,1,false,vx=8f,spin=100f)
        repeat(30){FallingMotion.fall(d,FlightPhysics.DT);FallingMotion.fall(g,FlightPhysics.DT)}
        check(g.y>d.y&&g.vy>d.vy&&d.angle>0f&&g.angle>d.angle)
        FallingMotion.land(d,440f);val spin=abs(d.spin)
        repeat(120){FallingMotion.float(d,440f,FlightPhysics.DT)}
        check(abs(d.y-436f)<.2f&&abs(d.angle)<1f&&abs(d.spin)<spin)
        check(d.waterAge<CRATE_FLOAT)
    }
    test("captain springs settle and aim pose remains immediate"){
        val c=CaptainMotion()
        c.step(1f/60,1f,false);check(c.pose==1&&c.tilt<0f)
        c.trigger(3);check(c.pose==3&&c.recoil==1f)
        repeat(60){c.step(1f/60,0f,false)}
        check(abs(c.tilt)<.2f&&abs(c.heave)<.2f&&c.recoil<.01f&&c.pose==0)
        c.trigger(4);check(c.pose==4)
        c.step(1f/60,0f,true);check(c.pose==2)
        c.trigger(5);check(c.pose==5);c.trigger(6);check(c.pose==6)
    }
    test("reload pacing preserves one projectile and item opportunity cost"){
        val e=Engine(303,practice=true);val s=e.state;s.cells.clear();s.debris.clear()
        val b=s.boats[0];b.tides=1
        e.step(FlightPhysics.DT,listOf(Input(fire=1,power=1f),Input()))
        repeat(36){e.step(FlightPhysics.DT,listOf(Input(fire=1,power=1f),Input()))}
        check(b.reload==0f&&s.shots.isNotEmpty()&&!canFire(s,0))
        s.shots.clear();check(canFire(s,0))
        e.step(FlightPhysics.DT,listOf(Input(fire=1,special=1,weapon=1),Input()))
        check(b.reload==0f&&b.tricks.utilityCooldown>0f&&b.tides==0)
        println("  normal minimum reload ${RELOAD_SECONDS}s vs .85s previously; items ${ITEM_RELOAD_SECONDS}s")
    }
    test("visible supplies are deterministic, typed and never duplicated by hidden match credit"){
        val e=Engine(304);val s=e.state
        val other=Engine(304).state
        check(s.cells==other.cells)
        for(side in 0..1){val types=s.cells.filter{it.side==side&&it.supply>=0}.map{it.supply};check(types.size==6&&types.all{it==0})}
        s.cells.clear()
        val mark=Cell(0,0,5,1,supply=2);s.cells+=mark
        e.impact(Shot(0,mark.x,mark.y,0f,0f,3),mark);check(mark.supply==2&&s.debris.isEmpty())
        e.impact(Shot(0,mark.x,mark.y,0f,0f,3),mark);check(s.debris.single().crate&&s.debris.single().item==-1)
        repeat(12){s.cells+=Cell(0,0,5,1);e.impact(Shot(0,235f,65f,0f,0f,1),s.cells.first())}
        check(s.debris.count{it.crate}==1)
        val rows=mutableListOf<Cell>();Ceiling.pair(rows,-2,10f,1)
        for(side in 0..1)check(rows.count{it.side==side&&it.supply>=0}==1)
        val bytes=ByteArrayOutputStream();DataOutputStream(bytes).use{Wire.state(it,s)}
        check(Wire.state(DataInputStream(ByteArrayInputStream(bytes.toByteArray())))==s)
    }
    test("difficulty pacing is symmetric and forecasts share the selected schedule"){
        val easy=MatchPacing.EASY;val normal=MatchPacing.NORMAL;val hard=MatchPacing.HARD
        check(Ceiling.distance(29f,false,easy)==0f&&Ceiling.warning(25.1f,false,easy))
        check(Ceiling.distance(60f,false,easy)<Ceiling.distance(60f,false,normal))
        check(Ceiling.distance(60f,false,normal)<Ceiling.distance(60f,false,hard))
        for(p in listOf(easy,normal,hard)){
            val e=Engine(99,pacing=p);e.arenaEventsEnabled=false;val s=e.state
            repeat(((p.start+4f)*60).toInt()){e.step(FlightPhysics.DT,listOf(Input(),Input()))}
            check(abs(s.boats[0].water-s.boats[1].water)<.001f&&s.cells.all{it.descent==s.ceiling})
            val bytes=ByteArrayOutputStream();DataOutputStream(bytes).use{Wire.state(it,s)}
            check(Wire.state(DataInputStream(ByteArrayInputStream(bytes.toByteArray())))==s)
            val points=mutableListOf<FlightPoint>();val f=Ballistics.trace(s,0,90f,1f,points=points)
            val actual=mutableListOf<FlightPoint>();e.flightObserver={actual+=FlightPoint(it.x,it.y)}
            val input=listOf(Input(fire=1,aim=90f,power=1f),Input())
            var steps=0;do{e.step(FlightPhysics.DT,input);steps++}while(s.shots.isNotEmpty()&&steps<370)
            check(f.kind==e.lastImpact[0]?.kind&&points.size==actual.size+1)
            for(k in actual.indices)check(kotlin.math.hypot(points[k+1].x-actual[k].x,points[k+1].y-actual[k].y)<=.05f)
        }
    }
    test("seeded difficulty profiles compare actual launches, matches, offense and survival"){
        data class Stats(var seconds:Float=0f,var shots:Int=0,var matches:Int=0,var enemyImpacts:Int=0,var damage:Int=0,var items:Int=0)
        val totals=mutableMapOf<BotDifficulty,Stats>()
        for(level in BotDifficulty.values()){
            val stats=Stats();totals[level]=stats
            for(seed in 420..425){
                val e=Engine(seed,pacing=MatchPacing.cpu(level));val s=e.state
                val b=s.boats[1];b.bombs=1;b.tides=1;b.heals=1
                var lastImpact=0;var lastUse=0;var lastLaunch=0
                repeat(60*90){
                    if(s.winner!=-1)return@repeat
                    val input=e.cpu(FlightPhysics.DT,level);e.step(FlightPhysics.DT,listOf(Input(),input))
                    if(level==BotDifficulty.EASY&&s.time<3.5f)check(b.launchSerial==0)
                    if(b.launchSerial!=lastLaunch){stats.shots+=b.launchSerial-lastLaunch;lastLaunch=b.launchSerial}
                    if(b.impactSerial!=lastImpact){lastImpact=b.impactSerial;if(b.impactKind==0)stats.matches++;if(e.lastImpact[1]?.side==0)stats.enemyImpacts++}
                    if(b.useSerial!=lastUse){stats.items+=b.useSerial-lastUse;lastUse=b.useSerial}
                }
                stats.seconds+=s.time;stats.damage+=200-(s.boats[0].lives-1).coerceAtLeast(0)*100-s.boats[0].hp
            }
            println("  BALANCE "+level+" seconds="+stats.seconds+" launches="+stats.shots+" matches="+stats.matches+" enemyImpacts="+stats.enemyImpacts+" damage="+stats.damage+" items="+stats.items)
        }
        val e=totals.getValue(BotDifficulty.EASY);val n=totals.getValue(BotDifficulty.NORMAL);val h=totals.getValue(BotDifficulty.HARD)
        check(e.shots/e.seconds<n.shots/n.seconds&&e.shots/e.seconds<h.shots/h.seconds)
        check(e.enemyImpacts<=n.enemyImpacts&&e.enemyImpacts<=h.enemyImpacts)
        check(e.shots>0&&e.matches>0)
        check(e.enemyImpacts>0)
    }
    test("practice fixture supports a large connected match and physical detachment"){
        val e=Engine(42,practice=true);val s=e.state;s.debris.clear()
        val c=s.cells.first{it.side==0&&it.color==0}
        e.impact(Shot(0,c.x,c.y,0f,0f,0),c)
        check(s.boats[0].matchCount==10&&s.boats[0].detachedCount==6)
        check(s.debris.count{!it.crate}==5&&s.debris.count{it.crate}==3&&s.debris.filter{it.crate}.all{it.item==-1})
        check(s.rewards.isEmpty()&&s.boats[0].arcade.total==130)
        check(s.bursts.count{it.kind==7}==10)
    }
    test("LAN motion interpolates identified debris without changing authoritative positions"){
        val a=Engine(305).state;val b=Engine(305).state
        val d=Debris(0,200f,200f,100f,1,angle=12f,id=7)
        a.debris+=d;b.debris+=d.copy(x=204f,y=208f,angle=16f)
        val l=LanMotion();l.observe(a,1_000_000_000L);l.observe(b,1_040_000_000L)
        val q=b.debris.single();check(abs(l.debrisY(q,1_060_000_000L)-204f)<.001f&&abs(l.debrisAngle(q,1_060_000_000L)-14f)<.001f)
        check(q.y==208f&&q.angle==16f&&d.y==200f)
    }
    test("same seed and commands produce identical motion snapshots"){
        val a=Engine(306);val b=Engine(306)
        repeat(60*35){k->
            val i=listOf(Input(move=if(k%120<60)1 else -1,fire=k/180,aim=82f,power=.85f),Input())
            a.step(FlightPhysics.DT,i);b.step(FlightPhysics.DT,i)
            check(a.state==b.state)
        }
    }
    test("moving aperture tests radius, time, high arcs and both directions"){
        val dt=FlightPhysics.DT;val time=4f;val center=MovingGate.center(time)
        for(dir in listOf(-1,1)){
            val start=500f-dir*8f
            val q=Shot(0,start,center,dir*600f,0f,0);FlightPhysics.advance(q,dt,time);check(q.vx*dir>0&&q.dividerHits==0)
            val bad=Shot(0,start,MovingGate.top(time)+2f,dir*600f,0f,0);FlightPhysics.advance(bad,dt,time);check(bad.vx*dir<0&&bad.dividerHits==1)
            val closed=Shot(0,start,MovingGate.center(10.6f),dir*600f,0f,0);FlightPhysics.advance(closed,dt,10.6f);check(closed.vx*dir<0)
            val high=Shot(0,start,-80f,dir*600f,0f,0);FlightPhysics.advance(high,dt,.5f);check(high.vx*dir>0)
        }
        check(MovingGate.center(2f)==MovingGate.center(8f)&&MovingGate.half(2f)==MovingGate.half(8f));check(abs(MovingGate.center(2f)-MovingGate.center(12f))>60f)
    }
    test("gate aperture stays dry under independent water changes and on LAN"){
        for(time in listOf(.5f,10.2f,10.9f,11.6f,12.5f,24.5f))for(w0 in listOf(112f,175f,185f,235f,310f,440f,455f))for(w1 in listOf(112f,175f,185f,235f,310f,440f,455f)){
            val h=MovingGate.half(time,w0,w1);val hi=MovingGate.top(time,w0,w1);val lo=MovingGate.bottom(time,w0,w1)
            check(hi>=MovingGate.TOP-.001f&&lo<=min(w0,w1)-MovingGate.DRY_CLEARANCE+.001f)
            if(min(w0,w1)-MovingGate.DRY_CLEARANCE-MovingGate.TOP<2f*MovingGate.FULL_HALF)check(h==0f)
            check(!MovingGate.passes(min(w0,w1),time,w0,w1))
            if(h>=MovingGate.RADIUS){
                check(MovingGate.passes(MovingGate.center(time,w0,w1),time,w0,w1))
                check(!MovingGate.passes(hi+2f,time,w0,w1)&&!MovingGate.passes(lo-2f,time,w0,w1))
            }
            check(MovingGate.passes(-80f,time,w0,w1))
        }
        val e=Engine(928);val s=e.state;s.time=24.5f;s.cells.clear();s.boats[0].water=235f;s.boats[1].water=440f
        val center=MovingGate.center(s.time,235f,440f)
        for(dir in listOf(-1,1)){
            val p=Shot(0,500f-dir*8f,center,dir*600f,0f,0)
            FlightPhysics.advance(p,FlightPhysics.DT,s.time,w0=235f,w1=440f);check(p.dividerHits==0)
            val blocked=Shot(0,500f-dir*8f,338f,dir*600f,0f,0)
            FlightPhysics.advance(blocked,FlightPhysics.DT,s.time,w0=235f,w1=440f);check(blocked.dividerHits==1)
        }
        s.boats[0].waterSurge=-35f
        repeat(30){e.step(FlightPhysics.DT,listOf(Input(),Input()));check(MovingGate.bottom(s.time,s.boats[0].water,s.boats[1].water)<=s.boats[0].water-MovingGate.DRY_CLEARANCE+.001f)}
        val out=ByteArrayOutputStream();DataOutputStream(out).use{Wire.state(it,s)}
        val copy=Wire.state(DataInputStream(ByteArrayInputStream(out.toByteArray())))
        check(copy.gateOpen==s.gateOpen&&MovingGate.bottom(copy.time,copy.boats[0].water,copy.boats[1].water)==MovingGate.bottom(s.time,s.boats[0].water,s.boats[1].water))
    }
    test("outer escapes terminate without reflection and release the slot"){
        val e=Engine(910,practice=true);val s=e.state;s.cells.clear();s.debris.clear()
        s.shots+=Shot(0,2f,200f,-600f,0f,0)
        e.step(FlightPhysics.DT,listOf(Input(),Input()))
        check(s.shots.isEmpty()&&e.lastImpact[0]?.kind==HitKind.ESCAPED&&canFire(s,0))
        val high=Shot(0,200f,-100f,0f,-100f,0)
        check(FlightPhysics.collision(high,emptyList(),250f,750f,440f,440f)==null)
    }
    test("hazards warn, fall with distinct masses, bounce and clean up"){
        val e=Engine(911,pacing=MatchPacing.EASY);val s=e.state
        check(e.spawnHazard(0,HazardKind.ANVIL));check(!e.spawnHazard(0,HazardKind.SAFE))
        val h=s.hazards.single();check(h.warning>=1.25f);val y=h.y
        repeat(60){e.step(FlightPhysics.DT,listOf(Input(),Input()))};check(h.y==y)
        val a=Hazard(1,0,HazardKind.ANVIL,200f);val d=Hazard(2,0,HazardKind.DUCK,200f);val tire=Hazard(3,0,HazardKind.TIRE,200f)
        repeat(60){HazardMotion.step(a,440f,FlightPhysics.DT);HazardMotion.step(d,440f,FlightPhysics.DT)}
        check(a.y>d.y&&a.vy>d.vy)
        repeat(180){HazardMotion.step(tire,440f,FlightPhysics.DT)}
        check(tire.bounced&&tire.waterAge>0f&&!HazardMotion.expired(tire))
        repeat(360){HazardMotion.step(tire,440f,FlightPhysics.DT)}
        check(HazardMotion.expired(tire))
        s.hazards.clear();val b=s.boats[0];b.invuln=0f
        s.hazards+=Hazard(4,0,HazardKind.SAFE,b.x,y=b.water-39f,vy=170f)
        e.step(FlightPhysics.DT,listOf(Input(),Input()));check(b.hp==82)
        repeat(120){e.step(FlightPhysics.DT,listOf(Input(),Input()))};check(b.hp==82&&s.hazards.isEmpty())
    }
    test("practice cycles through all seven hazards with bounded lifetimes"){
        val e=Engine(923,practice=true);val s=e.state;val kinds=mutableSetOf<HazardKind>();val hp=s.boats[0].hp
        repeat(60*80){e.step(FlightPhysics.DT,listOf(Input(),Input()));check(s.hazards.size<=4);kinds.addAll(s.hazards.map{it.kind})}
        check(kinds.size==HazardKind.values().size&&s.boats[0].hp>=hp&&s.winner==-1)
    }
    test("both outer boundaries punish original shooter at immutable launch X"){
        for(owner in 0..1)for(exitSide in 0..1)for(bomb in listOf(false,true)){
            val e=Engine(924);val s=e.state;e.arenaEventsEnabled=false
            val b=s.boats[owner];b.x=owner*500f+150f;b.bombs=1
            val i=Input(fire=1,aim=90f,power=.9f,bombSelected=bomb)
            e.step(FlightPhysics.DT,List(2){if(it==owner)i else Input()})
            val shot=s.shots.single();check(shot.launchX==owner*500f+150f&&shot.owner==owner&&shot.id>0&&shot.launchTime==0f)
            b.x=owner*500f+380f
            // Place an already-crossed flight just before the chosen boundary.
            shot.x=if(exitSide==0)2f else 998f;shot.y=200f;shot.vx=if(exitSide==0)-600f else 600f;shot.vy=0f
            e.step(FlightPhysics.DT,List(2){if(it==owner)i else Input()})
            check(s.shots.isEmpty());val h=s.hazards.single()
            check(h.side==owner&&h.x==shot.launchX&&h.shotId==shot.id&&h.warning>0f&&h.y>25f)
            e.punish(shot);check(s.hazards.size==1)
            val bytes=ByteArrayOutputStream();DataOutputStream(bytes).use{Wire.state(it,s)}
            check(Wire.state(DataInputStream(ByteArrayInputStream(bytes.toByteArray())))==s)
        }
    }
    test("punishment queue preserves distinct escapes under active cap"){
        val e=Engine(925);val s=e.state;e.arenaEventsEnabled=false
        for(k in 1..8)e.punish(Shot(k%2,0f,0f,0f,0f,0,id=k,launchX=(k%2)*500f+150f))
        check(s.hazards.size==4&&s.pendingPunishments.size==4)
        val seen=mutableSetOf<Int>();seen.addAll(s.hazards.map{it.shotId})
        repeat(60*25){e.step(FlightPhysics.DT,listOf(Input(),Input()));check(s.hazards.size<=4);seen.addAll(s.hazards.map{it.shotId})}
        check(seen.size==8&&s.pendingPunishments.isEmpty())
    }
    test("actual launched high arcs stay valid and can escape across the gate"){
        for(owner in 0..1){
            val e=Engine(926,practice=true);val s=e.state;e.arenaEventsEnabled=false;s.cells.clear();s.debris.clear()
            val b=s.boats[owner];b.x=if(owner==0)150f else 850f
            val angle=if(owner==0)60f else 120f
            val i=Input(fire=1,aim=angle,power=1f)
            var high=false;var crossed=false;var flight=0
            do{
                e.step(FlightPhysics.DT,List(2){if(it==owner)i else Input()});flight++
                val shot=s.shots.firstOrNull()
                if(shot!=null){if(shot.y<0f){high=true;check(s.hazards.isEmpty())};if((shot.x>=500f)!=(owner==1))crossed=true}
            }while(s.shots.isNotEmpty()&&flight<360)
            check(high&&crossed&&e.lastImpact[owner]?.kind==HitKind.ESCAPED)
            check(s.hazards.single().x==b.x&&s.hazards.single().side==owner)
            println("  ESCAPE launchToEscape="+(flight/60f)+"s owner="+owner)
        }
    }
    test("own water penalty only, normal and bomb, both sides and existing surges"){
        for(owner in 0..1)for(side in 0..1)for(bomb in listOf(false,true))for(surge in listOf(0f,-18f)){
            val e=Engine(927);val control=Engine(927);e.arenaEventsEnabled=false;control.arenaEventsEnabled=false
            for(q in listOf(e,control)){q.state.boats.forEach{it.waterSurge=surge}}
            val b=e.state.boats[side];val x=side*500f+100f
            e.state.shots+=Shot(owner,x,b.water+1f,0f,50f,0,bomb,age=.5f,launchX=owner*500f+150f,id=91)
            val inputs=listOf(Input(),Input())
            e.step(FlightPhysics.DT,inputs);control.step(FlightPhysics.DT,inputs)
            check(e.lastImpact[owner]?.kind==HitKind.WATER)
            for(k in 0..1){val a=e.state.boats[k];val c=control.state.boats[k];check(abs(a.water-c.water)<.001f);check(abs(a.waterSurge-c.waterSurge+(if(k==side&&owner==side)4f else 0f))<.001f)}
            check(e.state.bursts.any{it.kind==3})
            check(abs(e.waterTotals[side][1]-(if(side==owner)4f else 0f))<.001f)
        }
    }
    test("punishment movement overlaps warning and impact timing permits dodge"){
        for(kind in HazardKind.values())for(water in listOf(440f,180f,112f)){
            val h=HazardMotion.punishment(1,Shot(0,0f,0f,0f,0f,0,launchX=150f,id=1),kind,0f)
            var n=0;var first=0
            while(h.waterAge<0f&&!h.bounced&&n<360){HazardMotion.step(h,water,FlightPhysics.DT);n++;if(first==0&&h.y>25f)first=n}
            val seconds=n/60f;println("  PUNISH "+kind+" water="+water+" first="+first/60f+" impact="+seconds)
            check(first in 1..15);if(kind.damage>0){check(seconds>=.65f);if(water==440f)check(seconds in .9f..1.4f)}
            check(!HazardMotion.intersectsBoat(h,water-65f,300f,water,300f,water))
        }
    }
    test("hazards and gate geometry survive snapshot roundtrip"){
        val s=Engine(912).state;s.time=7.1f
        s.hazards+=Hazard(31,1,HazardKind.DUCK,760f,380f,40f,12f,28f,.3f)
        val bytes=ByteArrayOutputStream();DataOutputStream(bytes).use{Wire.state(it,s)}
        val other=Wire.state(DataInputStream(ByteArrayInputStream(bytes.toByteArray())))
        check(other==s&&MovingGate.top(other.time)==MovingGate.top(s.time))
    }
    test("active scripted rivals compare beginner and expert performance"){
        for(level in BotDifficulty.values()){
            var shots=0;var matches=0;var attacks=0;var damage=0;var exposure=0f;var items=0
            for(seed in 920..922){
                val e=Engine(seed,pacing=MatchPacing.cpu(level));val s=e.state
                val b=s.boats[1];b.bombs=1;b.tides=1;b.heals=1
                var fire=0;var next=1f;var aim=90f;var power=.9f;var impact=0
                repeat(60*75){
                    if(s.winner!=-1)return@repeat
                    if(s.time>=next&&canFire(s,0)){
                        val target=s.cells.filter{it.side==0&&it.color==s.boats[0].ammo&&it.y>45f}.minByOrNull{abs(it.x-s.boats[0].x)}
                        aim=if(target==null)90f else (kotlin.math.atan2(s.boats[0].water-target.y,target.x-s.boats[0].x)*180f/kotlin.math.PI.toFloat()).coerceIn(12f,168f)
                        power=.88f;fire++;next=s.time+2.6f
                    }
                    val dir=if(s.time%8f<2f)1 else if(s.time%8f in 4f..6f)-1 else 0
                    e.step(FlightPhysics.DT,listOf(Input(move=dir,fire=fire,aim=aim,power=power),e.cpu(FlightPhysics.DT,level)))
                    if(b.impactSerial!=impact){impact=b.impactSerial;if(b.impactKind==0)matches++;if(e.lastImpact[1]?.side==0)attacks++}
                }
                shots+=b.launchSerial;items+=b.useSerial;exposure+=s.time;damage+=200-((s.boats[0].lives-1).coerceAtLeast(0)*100+s.boats[0].hp)
            }
            println("  ACTIVE "+level+" seconds="+exposure+" launches="+shots+" matches="+matches+" enemyImpacts="+attacks+" damage="+damage+" items="+items)
            check(shots>0&&matches>0)
        }
    }
    test("unseeded inventory full-round supply behavior and water-source accounting"){
        val opportunities=IntArray(1);var attempts=0;var abandoned=0;var planned=0;val pickups=IntArray(ITEM_TYPES);val uses=IntArray(ITEM_TYPES);val water=FloatArray(6);var damage=0;var seconds=0f;var completed=0
        for(seed in 970..975){
            val e=Engine(seed,pacing=MatchPacing.EASY);val s=e.state;var fire=0;var next=1f;var aim=90f
            var ticks=0
            while(s.winner==-1&&ticks<60*240){
                if(s.time>=next&&canFire(s,0)){val target=s.cells.filter{it.side==0&&it.color==s.boats[0].ammo&&it.y>45f}.minByOrNull{abs(it.x-s.boats[0].x)}
                    aim=if(target==null)90f else (kotlin.math.atan2(s.boats[0].water-target.y,target.x-s.boats[0].x)*180f/kotlin.math.PI.toFloat()).coerceIn(12f,168f)
                    fire++;next=s.time+2.6f}
                val dir=if(s.time%8f<2f)1 else if(s.time%8f in 4f..6f)-1 else 0
                e.step(FlightPhysics.DT,listOf(Input(move=dir,fire=fire,aim=aim,power=.88f),e.cpu(FlightPhysics.DT,BotDifficulty.EASY)));ticks++
            }
            if(s.winner!=-1)completed++
            seconds+=s.time;damage+=200-((s.boats[0].lives-1).coerceAtLeast(0)*100+s.boats[0].hp)
            opportunities[0]+=e.botStats.opportunities.size;attempts+=e.botStats.attempts;abandoned+=e.botStats.abandoned;planned+=e.botStats.supplyPlans
            for(k in 0 until ITEM_TYPES){pickups[k]+=e.pickups[1][k];uses[k]+=e.itemUses[1][k]}
            for(k in 0..5)water[k]+=e.waterTotals[0][k]+e.waterTotals[1][k]
        }
        println("  FULL_SUPPLY completed="+completed+" seconds="+seconds+" opportunities="+opportunities[0]+" attempts="+attempts+" abandoned="+abandoned+" supplyPlans="+planned+" pickups="+pickups.joinToString("/")+" uses="+uses.joinToString("/")+" damage="+damage)
        println("  WATER_SOURCES auto/ownMiss/tide/debris/heavy/pump="+water.joinToString("/"))
        check(opportunities[0]>0&&attempts>0&&pickups.sum()>0&&uses.sum()>0&&planned>0)
    }
    test("gate holds position, closes fully, relocates, then reopens"){
        val c=MovingGate.center(0f);val h=MovingGate.half(0f)
        repeat(600){k->val time=k/60f;check(MovingGate.open(time)&&MovingGate.center(time)==c&&MovingGate.half(time)==h)}
        check(MovingGate.phase(10.2f)==1&&MovingGate.center(10.2f)==c&&MovingGate.half(10.2f)<h)
        check(MovingGate.phase(10.9f)==2&&MovingGate.half(10.9f)==0f&&MovingGate.center(10.9f)!=c)
        check(!MovingGate.passes(MovingGate.center(10.9f),10.9f))
        check(MovingGate.phase(11.6f)==3&&MovingGate.center(11.6f)==MovingGate.center(12f))
        check(MovingGate.open(12f)&&MovingGate.center(12f)==MovingGate.center(20f))
        check(MovingGate.center(24f)>MovingGate.center(12f)+100f)
    }
    test("hazard measured fall times and swept collision at normal and high water"){
        for(kind in HazardKind.values()){
            for(w in listOf(440f,180f,112f)){
                val obj=Hazard(3,0,kind,250f);var n=0
                while(obj.waterAge<0f&&!obj.bounced&&n<360){HazardMotion.step(obj,w,FlightPhysics.DT);n++}
                val seconds=n/60f;println("  FALL "+kind+" water="+w+" seconds="+seconds+" warning="+HazardMotion.warning(kind,MatchPacing.DUEL))
                if(w==440f)check(seconds in (if(kind.damage>0)1f..1.5f else 1.5f..2.1f))
                if(kind.damage>0)check(seconds+HazardMotion.warning(kind,MatchPacing.DUEL)>.95f)
            }
        }
        val fast=Hazard(1,0,HazardKind.ANVIL,250f,y=460f,vy=420f)
        check(HazardMotion.intersectsBoat(fast,390f,250f,440f,250f,440f))
        check(!HazardMotion.intersectsBoat(fast,390f,390f,440f,400f,440f))
    }
    test("fatal hit commits one life, disables input and respawns only after sinking"){
        val e=Engine(930);val s=e.state;val b=s.boats[0];b.hp=10;b.heals=1;b.bombs=1
        val x=b.x
        s.shots+=Shot(1,x,b.water-17f,0f,0f,0,age=.5f)
        e.step(FlightPhysics.DT,listOf(Input(),Input()))
        check(b.phase==LifePhase.SINKING&&b.lives==1&&b.hp==0&&!canFire(s,0))
        repeat(100){k->
            s.shots+=Shot(1,x,b.water-17f,0f,0f,0,age=.5f)
            e.step(FlightPhysics.DT,listOf(Input(move=1,fire=k+1,special=k+1,weapon=2,bombSelected=true),Input()))
            check(b.lives==1&&b.hp==0&&b.x==x&&b.heals==1&&b.bombs==1)
            s.shots.clear()
        }
        val age=b.lifeTime;e.discardInputs(listOf(Input(fire=100,special=100),Input()));check(b.lifeTime==age)
        repeat(60){e.step(FlightPhysics.DT,listOf(Input(fire=100,special=100),Input()))}
        check(b.active&&b.lives==1&&b.hp==100&&b.respawnSerial==1&&b.invuln>1f&&s.shots.none{it.owner==0})
    }
    test("simultaneous final hits draw and outcome waits for sinking"){
        val e=Engine(931);val s=e.state
        for(side in 0..1){val b=s.boats[side];b.lives=1;b.hp=10;s.shots+=Shot(1-side,b.x,b.water-17f,0f,0f,0,age=.5f)}
        e.step(FlightPhysics.DT,listOf(Input(),Input()))
        check(s.finalizing&&s.winner==-1&&s.boats.all{it.phase==LifePhase.SINKING})
        val time=s.time
        repeat(120){e.step(FlightPhysics.DT,listOf(Input(move=1,fire=1),Input(move=-1,fire=1)))}
        check(s.time==time&&s.winner==-1&&s.boats.all{it.phase==LifePhase.SUBMERGED})
        repeat(40){e.step(FlightPhysics.DT,listOf(Input(),Input()))}
        check(s.winner==2&&s.p1Wins==0&&s.p2Wins==0&&s.boats.all{it.phase==LifePhase.ELIMINATED})
    }
    test("practice sinking and elimination remain non-scoring and repeatable"){
        val e=Engine(932,practice=true);val s=e.state
        check(e.previewSink(false)&&!e.previewSink(true))
        repeat(160){e.step(FlightPhysics.DT,listOf(Input(),Input()))}
        check(s.boats[0].active&&s.boats[0].respawnSerial==1)
        check(e.previewSink(true));repeat(160){e.step(FlightPhysics.DT,listOf(Input(),Input()))}
        check(s.boats[0].phase==LifePhase.ELIMINATED&&s.winner==-1&&s.p1Wins==0&&s.p2Wins==0)
        check(e.previewSink(false))
    }
    test("sinking snapshot preserves phase clock and gate on LAN"){
        val e=Engine(933);val s=e.state;s.time=10.7f
        val b=s.boats[1];b.hp=10;b.lives=1;s.shots+=Shot(0,b.x,b.water-17f,0f,0f,0,age=.5f)
        e.step(FlightPhysics.DT,listOf(Input(),Input()))
        repeat(60){e.step(FlightPhysics.DT,listOf(Input(),Input()))}
        val bytes=ByteArrayOutputStream();DataOutputStream(bytes).use{Wire.state(it,s)}
        val other=Wire.state(DataInputStream(ByteArrayInputStream(bytes.toByteArray())))
        check(other==s&&other.boats[1].phase==LifePhase.SINKING&&other.finalizing&&MovingGate.center(other.time)==MovingGate.center(s.time))
    }
    test("Easy pursues a specific crate during flight and later uses collected Heal"){
        var collected=0;var used=0;var movedInFlight=0
        for(seed in 950..957){
            val e=Engine(seed,pacing=MatchPacing.EASY);e.arenaEventsEnabled=false;val s=e.state;s.time=4f
            val b=s.boats[1];b.x=680f;b.hp=40;b.heals=0
            s.debris+=Debris(1,850f,436f,0f,0,true,.1f,2,id=555)
            s.shots+=Shot(1,750f,-150f,0f,0f,0,age=.2f)
            var moving=false;var healing=false
            repeat(60*14){
                val input=e.cpu(FlightPhysics.DT,BotDifficulty.EASY)
                if(input.move==1&&s.shots.any{it.owner==1}&&b.pickupSerial==0)moving=true
                e.step(FlightPhysics.DT,listOf(Input(),input))
                if(b.lastUse==2&&b.useSerial>0)healing=true
            }
            if(b.pickupSerial>0)collected++
            if(healing)used++
            if(moving)movedInFlight++
        }
        println("  COLLECTION pickups="+collected+"/8 healUses="+used+"/8 movedDuringFlight="+movedInFlight+"/8")
        check(collected>=3&&used>=2&&movedInFlight>=2)
    }
    test("per-side pointer cancellation leaves other player untouched"){
        val p=TouchRoles();check(p.claim(1,0,"shoot")&&p.claim(2,1,"move",1))
        p.clearSide(0);check(p.get(1)==null&&p.direction(1)==1&&p.get(2)!=null)
    }
    test("all authored layouts are deterministic supported and equivalent"){
        val kinds=mutableSetOf<Int>();val unique=mutableSetOf<List<Pair<Int,Int>>>()
        for(i in BoardLayouts.patterns.indices){
            val a=BoardLayouts.cells(i,0);val b=BoardLayouts.cells(i,1)
            check(a.size>=15&&a.size==b.size&&a==BoardLayouts.cells(i,0))
            check(a.map{Triple(it.row,it.col,it.color)}==b.map{Triple(it.row,it.col,it.color)})
            check(a.map{it.supply}==b.map{it.supply})
            val seen=a.filter{it.row==0}.toMutableSet();var changed=true
            while(changed){changed=false;for(c in a)if(c !in seen&&seen.any{val dx=it.x-c.x;val dy=it.y-c.y;dx*dx+dy*dy<1600f}){seen.add(c);changed=true}}
            check(seen.size==a.size&&a.count{Item.valid(it.supply)}==6)
            kinds.addAll(a.map{it.supply}.filter{Item.valid(it)});unique.add(a.map{it.row to it.col})
            val e=Engine(i,practice=false);check(e.state.boats[0].ammo==e.state.boats[1].ammo&&e.state.boats[0].next==e.state.boats[1].next)
            check(e.state.cells.any{it.side==0&&it.color==e.state.boats[0].ammo})
            var reachable=false
            for(x in 90..420 step 37)for(power in listOf(.55f,.78f,1f)){val hit=Ballistics.trace(e.state,0,90f,power,origin=x.toFloat());if(hit.kind==HitKind.CELL&&hit.side==0)reachable=true}
            check(reachable)
            println("  BOARD "+BoardLayouts.names[i]+" cells="+a.size+" supplies="+a.filter{Item.valid(it.supply)}.joinToString{Item.values()[it.supply].title})
        }
        check(unique.size==BoardLayouts.patterns.size&&kinds==setOf(0))
    }
    test("Heal and Pump independent with no-benefit guards and caps"){
        val e=Engine(71,practice=true);val s=e.state;val b=s.boats[0];e.arenaEventsEnabled=false
        b.hp=55;b.water=390f;b.waterSurge=-8f
        val control=Engine(71,practice=true);control.arenaEventsEnabled=false;val c=control.state.boats[0];c.hp=55;c.water=390f;c.waterSurge=-8f
        e.step(FlightPhysics.DT,listOf(Input(special=1,weapon=2),Input()));control.step(FlightPhysics.DT,listOf(Input(),Input()))
        check(b.hp==85&&b.heals==0&&b.water==c.water&&b.waterSurge==c.waterSurge)
        b.tricks.utilityCooldown=0f;val hp=b.hp;val old=b.water+b.waterSurge
        e.step(FlightPhysics.DT,listOf(Input(special=2,weapon=3),Input()));check(b.hp==hp&&b.pumps==0&&abs(b.water+b.waterSurge-old-22f)<.001f)
        b.hp=100;b.heals=1;b.tricks.utilityCooldown=0f;b.water=455f;b.waterSurge=0f;b.pumps=1
        check(!canUseItem(s,0,2)&&!canUseItem(s,0,3))
        e.step(FlightPhysics.DT,listOf(Input(special=3,weapon=3),Input()));check(b.pumps==1)
        val q=Boat(200f);for(k in Item.activeIds){repeat(2){check(q.collect(k))};check(!q.collect(k));repeat(2){check(q.spend(k))}};check(q.charges==0&&!q.spend(3)&&!q.collect(99))
    }
    test("Shield absorbs two physical hits, cannot stack and expires after eleven seconds"){
        val e=Engine(72);val s=e.state;val b=s.boats[0];e.arenaEventsEnabled=false
        b.shields=2;e.step(FlightPhysics.DT,listOf(Input(special=1,weapon=4),Input()))
        check(b.shields==1&&b.shieldTime==SHIELD_SECONDS)
        b.reload=0f;check(!canUseItem(s,0,4))
        s.shots+=Shot(1,b.x,b.water-17f,0f,0f,0,age=.5f)
        e.step(FlightPhysics.DT,listOf(Input(special=2,weapon=4),Input()))
        check(b.hp==100&&b.shieldHits==1&&b.shieldTime>0f&&b.shields==1&&s.bursts.any{it.kind==14})
        b.invuln=0f;s.shots+=Shot(1,b.x,b.water-17f,0f,0f,0,age=.5f);e.step(FlightPhysics.DT,listOf(Input(),Input()));check(b.hp==100&&b.shieldHits==0&&b.shieldTime==0f)
        b.tricks.utilityCooldown=0f;b.invuln=0f;e.step(FlightPhysics.DT,listOf(Input(special=3,weapon=4),Input()))
        check(b.shields==0&&b.shieldTime>0f)
        repeat(665){e.step(FlightPhysics.DT,listOf(Input(),Input()))};check(b.shieldTime==0f)
        s.cells.clear();s.cells+=Cell(0,0,0,1);s.cells+=Cell(1,0,0,1);b.shieldTime=5f;b.water=130f;b.invuln=0f
        e.step(FlightPhysics.DT,listOf(Input(),Input()));check(b.hp<100&&b.shieldTime>0f)
        val bytes=ByteArrayOutputStream();DataOutputStream(bytes).use{Wire.state(it,s)}
        check(Wire.state(DataInputStream(ByteArrayInputStream(bytes.toByteArray())))==s)
    }
    test("competitive ambient events are absent and punishment keeps its explicit cause"){
        val e=Engine(73,pacing=MatchPacing.EASY);val s=e.state;val kinds=mutableSetOf<HazardKind>()
        repeat(60*95){e.step(FlightPhysics.DT,listOf(Input(),Input()));for(h in s.hazards)if(h.shotId==0){check(h.kind.damage==0);kinds.add(h.kind)}}
        check(kinds.isEmpty())
        val p=Shot(0,100f,0f,0f,0f,0,launchX=150f,id=999)
        e.punish(p);val h=(s.hazards+s.pendingPunishments).first{it.shotId==999};check(h.x==150f&&h.side==0)
        e.punish(p);check((s.hazards+s.pendingPunishments).count{it.shotId==999}==1)
    }
    test("heavy water displacement is once per fall; harmless objects and crates are neutral"){
        val e=Engine(91);val s=e.state;val b=s.boats[0];b.x=420f
        s.hazards+=Hazard(900,0,HazardKind.ANVIL,80f,y=b.water-1f,vy=200f)
        s.hazards+=Hazard(901,0,HazardKind.TIRE,130f,y=b.water-1f,vy=200f)
        s.debris+=Debris(0,160f,b.water-1f,100f,0,true,item=0)
        repeat(180){e.step(FlightPhysics.DT,listOf(Input(),Input()))}
        check(abs(e.waterTotals[0][4]-2f)<.01f);check(e.waterTotals[0][3]==0f)
    }
    test("punishment trace records owner, source and launch position once"){
        val e=Engine(92);val p=Shot(0,1010f,10f,0f,0f,0,id=999,launchX=123f)
        e.punish(p);e.punish(p)
        val f=e.fallHistory.single();check(f.cause==FallCause.ESCAPED_SHOT&&f.responsible==0&&f.x==123f&&f.activated!=null)
    }
    test("water trace attributes Tide and Pump to the activating player"){
        val e=Engine(93,practice=true);val s=e.state
        s.boats[0].tides=1;s.boats[1].pumps=1;s.boats[1].water=390f
        e.step(FlightPhysics.DT,listOf(Input(special=1,weapon=1),Input(special=1,weapon=3)))
        val tide=e.waterHistory.first();val pump=e.waterHistory.last()
        check(tide.cause==WaterCause.TIDE&&tide.side==1&&tide.responsible==0&&abs(tide.acceptedRise-35f)<.01f)
        check(pump.cause==WaterCause.PUMP&&pump.side==1&&pump.responsible==1&&abs(pump.acceptedRise+22f)<.01f)
    }
    test("captain identity and lightning survive snapshot independent of side"){
        val e=Engine(91,characters=listOf(5,2));val st=e.state
        e.selectCaptain(0,99);check(st.boats[0].characterId==5&&st.boats[1].characterId==2)
        st.boats[0].lightning=1
        val ammo=st.boats[0].ammo;e.step(.016f,listOf(Input(fire=1,lightningSelected=true),Input()))
        check(st.lightningArcs.any{it.beam==1}&&st.boats[0].lightning==0&&st.boats[0].ammo==ammo)
        val bytes=ByteArrayOutputStream();DataOutputStream(bytes).use{Wire.state(it,st)}
        check(Wire.state(DataInputStream(ByteArrayInputStream(bytes.toByteArray())))==st)
    }
    test("directional lightning cuts multiple colors within one arena"){
        val e=Engine(92);val st=e.state;st.cells.clear()
        for(i in 0..10){st.cells+=Cell(0,0,i,i%5);st.cells+=Cell(1,0,i,i%5)}
        val hit=st.cells.first();val path=e.lightningChain(hit,1f,0f)
        check(path.size==11&&path.all{it.side==0}&&path.map{it.color}.distinct().size==5)
        check(e.lightningChain(hit,-1f,0f).size==1)
        e.impact(Shot(0,hit.x,hit.y,100f,0f,1,lightning=true),hit)
        check(st.cells.none{it.side==0}&&st.cells.count{it.side==1}==11&&st.rewards.isEmpty())
    }
    test("Lightning forecast predicts actual directional targets without changing state"){
        val e=Engine(119,practice=true);val st=e.state;st.cells.clear();st.debris.clear();e.arenaEventsEnabled=false
        val b=st.boats[0];b.x=235f;b.lightning=1
        // A vertical, mixed-color supported chain and a rival formation.
        for(row in 0..4)st.cells+=Cell(0,row,5,row%COLORS)
        for(row in 0..4)st.cells+=Cell(1,row,5,row%COLORS)
        val before=st.cells.map{it.copy()}
        val predicted=Ballistics.trace(st,0,90f,1f,lightning=true)
        check(predicted.kind==HitKind.CELL&&predicted.lightningPath.size>=3&&predicted.lightningPath.all{it.side==0})
        check(st.cells==before&&b.lightning==1&&st.shots.isEmpty()&&st.lightningArcs.isEmpty())
        check(Ballistics.trace(st,0,90f,1f).lightningPath.isEmpty())
        e.step(FlightPhysics.DT,listOf(Input(fire=1,power=1f,aim=90f,lightningSelected=true),Input()))
        repeat(180){if(st.shots.isNotEmpty())e.step(FlightPhysics.DT,listOf(Input(),Input()))}
        check(b.lightning==0&&b.impactKind==6&&b.matchCount==predicted.lightningPath.size)
        check(predicted.lightningPath.none{p->st.cells.any{it.side==p.side&&it.row==p.row&&it.col==p.col}})
        check(st.cells.filter{it.side==1}==before.filter{it.side==1}&&st.rewards.isEmpty())
    }
    test("seeded mystery selection is reproducible and includes every weapon"){
        val a=MysteryPool(923);val b=MysteryPool(923);val boat=Boat(200f);val seen=mutableSetOf<Int>()
        repeat(400){val k=a.draw(boat);check(k==b.draw(boat)&&Item.valid(k));seen+=k}
        check(seen==Item.activeIds.toSet()&&11 !in seen)
    }
    test("reverse mirrors movement and aim, expires and grants immunity; boat speed stays unchanged"){
        val e=Engine(928);val st=e.state;val b=st.boats[0];val rival=st.boats[1]
        b.collect(9);b.collect(9);e.step(.016f,listOf(Input(special=1,weapon=9),Input()))
        check(rival.tricks.reverseTime>2f&&b.items(9)==1)
        val x=rival.x;repeat(12){e.step(FlightPhysics.DT,listOf(Input(special=1),Input(move=1,aim=120f)))}
        check(rival.x<x&&rival.aim==60f)
        repeat(180){e.step(FlightPhysics.DT,listOf(Input(special=1),Input()))}
        check(rival.tricks.reverseTime==0f&&rival.tricks.reverseImmune>0f&&!canUseItem(st,0,9))
        check(b.tricks.speed()==BOAT_SPEED&&rival.tricks.speed()==BOAT_SPEED)
        val bytes=ByteArrayOutputStream();DataOutputStream(bytes).use{Wire.state(it,st)};check(Wire.state(DataInputStream(ByteArrayInputStream(bytes.toByteArray())))==st)
    }
    test("utility during cannon reload, independent cooldown and live aim remain usable"){
        val e=Engine(182);val s=e.state;val b=s.boats[0];b.collect(1);b.collect(2);b.hp=60
        e.step(FlightPhysics.DT,listOf(Input(fire=1,power=1f),Input()))
        check(b.reload>0f&&s.shots.isNotEmpty())
        val reload=b.reload;e.step(FlightPhysics.DT,listOf(Input(fire=1,special=1,weapon=1,move=1),Input()))
        check(b.tides==0&&s.boats[1].waterSurge<0f&&b.reload<reload&&s.shots.isNotEmpty())
        val serial=b.useSerial;e.step(FlightPhysics.DT,listOf(Input(fire=1,special=2,weapon=2),Input()))
        check(b.heals==1&&b.useSerial==serial&&b.tricks.rejectionCode==ItemRejection.UTILITY.ordinal)
        repeat(24){e.step(FlightPhysics.DT,listOf(Input(fire=1,special=2),Input()))}
        e.step(FlightPhysics.DT,listOf(Input(fire=1,special=3,weapon=2),Input()))
        check(b.hp==90&&b.heals==0&&b.useSerial==serial+1)
    }
    test("mine production command, delayed radial explosion, shield, immunity, avoidance and expiry"){
        for(protect in 0..4){
            val e=Engine(183);val s=e.state;e.arenaEventsEnabled=false;val a=s.boats[0];val b=s.boats[1];a.collect(8);a.reload=.4f
            fun step(move:Int=0)=e.step(FlightPhysics.DT,listOf(Input(special=1),Input(move=move)))
            e.step(FlightPhysics.DT,listOf(Input(special=1,weapon=8),Input()))
            val q=b.tricks;check(a.items(8)==0&&q.minePhase==MinePhase.DEPLOYMENT&&s.itemEvents.any{it.kind==8&&it.stage==ItemStage.ACTIVATED.ordinal})
            val x=q.mineX;check(x in 585f..915f&&abs(x-b.x)>=85f)
            var ticks=0;while(q.minePhase!=MinePhase.FLOATING&&ticks++<240){step();check(b.hp==100)}
            check(q.minePhase==MinePhase.FLOATING&&q.mineTime>14f)
            if(protect==3){
                repeat(920){step()}
                check(q.minePhase==MinePhase.RESOLVED&&b.hp==100&&s.itemEvents.any{it.kind==8&&it.stage==ItemStage.EXPIRED.ordinal})
            }else{
                ticks=0;while(q.minePhase==MinePhase.FLOATING&&ticks++<240){step(if(x>b.x)1 else -1);check(b.hp==100)}
                check(q.minePhase==MinePhase.TRIGGERED&&q.mineTime==MINE_FUSE_SECONDS&&b.hp==100)
                val before=q.mineTime;e.discardInputs(listOf(Input(special=1),Input()));check(q.mineTime==before)
                val mid=ByteArrayOutputStream();DataOutputStream(mid).use{Wire.state(it,s)};check(Wire.state(DataInputStream(ByteArrayInputStream(mid.toByteArray())))==s)
                if(protect==1){b.shieldTime=11f;b.shieldHits=2}
                if(protect==2)b.invuln=4f
                if(protect==4){val away=if(x<750f)1 else -1;repeat(40){step(away)};check(b.hp==100)}
                repeat(30){step();check(b.hp==100)}
                ticks=0;while(q.minePhase==MinePhase.TRIGGERED&&ticks++<180)step()
                val stage=when(protect){0->ItemStage.HIT;1->ItemStage.SHIELDED;2->ItemStage.PROTECTED;else->ItemStage.MISSED}
                val explosion=s.itemEvents.last{it.kind==8&&it.stage==ItemStage.EXPLODED.ordinal}
                val ev=s.itemEvents.lastOrNull{it.kind==8&&it.stage==stage.ordinal};check(ev!=null&&ev.target==1&&ev.actor==0)
                check(b.hp==if(protect==0)74 else 100)
                if(protect==0)check(ev.amount==26f)
                if(protect==1)check(b.shieldHits==1)
                if(protect==4)check(explosion.amount>MINE_RADIUS)else check(explosion.amount<=MINE_RADIUS)
                println("MINE protection=$protect startHP=100 finalHP="+b.hp+" distance="+explosion.amount+" outcome="+stage)
                repeat(35){step()};check(q.minePhase==MinePhase.RESOLVED)
            }
            val out=ByteArrayOutputStream();DataOutputStream(out).use{Wire.state(it,s)};check(Wire.state(DataInputStream(ByteArrayInputStream(out.toByteArray())))==s)
        }
        check(sweptContact(-40f,40f,30f)&&!sweptContact(-50f,-35f,30f))
        val xs=(1..12).map{seed->val e=Engine(seed);e.state.boats[0].collect(8);e.step(FlightPhysics.DT,listOf(Input(special=1,weapon=8),Input()));e.state.boats[1].tricks.mineX}
        check(xs.distinct().size>3)
        val lab=Engine(922,practice=true);check(lab.equipPractice(8));val q=lab.state.boats[1].tricks
        lab.step(FlightPhysics.DT,listOf(Input(special=1,weapon=8),Input()))
        repeat(30){lab.step(FlightPhysics.DT,listOf(Input(special=1),Input()))}
        lab.state.boats[1].waterSurge=-35f
        var n=0;while(q.minePhase!=MinePhase.FLOATING&&n++<240)lab.step(FlightPhysics.DT,listOf(Input(special=1),Input()))
        check(q.minePhase==MinePhase.FLOATING&&abs(q.mineY-(lab.state.boats[1].water-3f))<.01f)
        check(lab.equipPractice(10)&&q.minePhase==MinePhase.IDLE)
    }
    test("Reverse raw aim epoch rejects stale release and all aimed previews share effective direction"){
        for(kind in listOf(-1,0,5,6,12)){
            val e=Engine(184,practice=true);val s=e.state;val a=s.boats[0];val b=s.boats[1];b.clearItems();b.collect(9);a.clearItems();if(kind>=0)a.collect(kind)
            e.step(FlightPhysics.DT,listOf(Input(),Input(special=1,weapon=9)))
            val epoch=a.tricks.aimEpoch;check(epoch>0&&a.tricks.effectiveAim(60f)==120f)
            val command=Input(fire=1,aim=60f,releaseAim=60f,power=.9f,bombSelected=kind==0,lightningSelected=kind==5,shotgunSelected=kind==6,dynamiteSelected=kind==12)
            e.step(FlightPhysics.DT,listOf(command,Input(special=1)));check(a.launchSerial==0&&a.tricks.rejectionCode==ItemRejection.AIM_CHANGED.ordinal)
            val predicted=Ballistics.trace(s,0,a.tricks.effectiveAim(60f),.9f,bomb=kind==0,lightning=kind==5,shotgun=kind==6)
            e.step(FlightPhysics.DT,listOf(command.copy(fire=2,aimEpoch=epoch),Input(special=1)))
            check(a.launchSerial==1&&e.lastPrediction[0]==predicted)
            repeat(180){e.step(FlightPhysics.DT,listOf(command.copy(fire=2,aimEpoch=epoch),Input(special=1)))}
            check(a.tricks.reverseTime==0f&&a.tricks.aimEpoch!=epoch&&a.tricks.effectiveAim(60f)==60f)
        }
    }
    test("fish warns before contact, remains bounded and has a finite attack"){
        val e=Engine(929);val st=e.state;val b=st.boats[0];val rival=st.boats[1];b.collect(7)
        e.step(.016f,listOf(Input(special=1,weapon=7),Input()))
        rival.x=rival.tricks.fishX;repeat(20){e.step(FlightPhysics.DT,listOf(Input(special=1),Input()))};check(rival.hp==100)
        repeat(60){e.step(FlightPhysics.DT,listOf(Input(special=1),Input()))};check(rival.hp==84)
        repeat(400){e.step(FlightPhysics.DT,listOf(Input(special=1),Input()))};check(rival.hp==84)
    }
    test("piranha can be escaped by moving away during the warning"){
        val e=Engine(929);val st=e.state;val a=st.boats[0];val rival=st.boats[1];rival.x=750f;a.collect(7)
        e.step(FlightPhysics.DT,listOf(Input(special=1,weapon=7),Input()))
        val direction=rival.tricks.fishDir
        repeat(330){e.step(FlightPhysics.DT,listOf(Input(special=1),Input(move=direction)))}
        check(rival.hp==100&&rival.tricks.fishTime==0f)
    }
    test("offensive freeze blocks controls, cancels stale input, preserves simulation and grants immunity"){
        val e=Engine(930);val st=e.state;st.time=45f;val a=st.boats[0];val b=st.boats[1];a.collect(10);a.collect(10);b.collect(13)
        e.step(FlightPhysics.DT,listOf(Input(special=1,weapon=10),Input(move=1)))
        val x=b.x;val aim=b.aim;val own=st.ceilingFor(0);val rival=st.ceilingFor(1)
        check(b.tricks.freezeTime==3f&&a.tricks.freezeTime==0f&&!canFire(st,1)&&b.velocityX==0f)
        val frozenEpoch=b.tricks.controlEpoch
        repeat(90){e.step(FlightPhysics.DT,listOf(Input(special=1),Input(move=1,aim=40f,fire=1,special=1,weapon=13)))}
        check(b.x==x&&b.aim==aim&&b.launchSerial==0&&b.items(13)==1&&st.ceilingFor(0)>own&&st.ceilingFor(1)>rival)
        e.step(FlightPhysics.DT,listOf(Input(special=2,weapon=10),Input()))
        check(a.items(10)==1&&a.tricks.rejectionCode==ItemRejection.ACTIVE.ordinal)
        repeat(100){e.step(FlightPhysics.DT,listOf(Input(special=2),Input(move=1,fire=1,special=1,weapon=13,controlEpoch=frozenEpoch)))}
        check(b.tricks.freezeTime==0f&&b.tricks.freezeImmune>7f&&b.x==x&&b.tricks.controlEpoch!=frozenEpoch)
        e.step(FlightPhysics.DT,listOf(Input(special=3,weapon=10),Input(move=1,aim=45f,controlEpoch=b.tricks.controlEpoch,aimEpoch=b.tricks.aimEpoch)))
        check(b.x>x&&a.items(10)==1&&a.tricks.rejectionCode==ItemRejection.IMMUNE.ordinal)
        val out=ByteArrayOutputStream();DataOutputStream(out).use{Wire.state(it,st)};check(Wire.state(DataInputStream(ByteArrayInputStream(out.toByteArray())))==st)
    }
    test("shotgun hits with bounded spread, consumes a charge, leaves normal ammo"){
        val e=Engine(931,practice=true);val st=e.state;val b=st.boats[0];b.clearItems();b.collect(6);b.x=235f;st.cells.clear()
        for(i in 3..7)st.cells+=Cell(0,0,i,i%5)
        val ammo=b.ammo;e.step(.016f,listOf(Input(fire=1,power=1f,aim=90f,shotgunSelected=true),Input()))
        check(b.items(6)==0&&b.ammo==ammo&&st.lightningArcs.any{it.beam==2}&&b.matchCount in 1..3)
    }
    test("seeded geometry changes shapes and remains connected and symmetric"){
        for(index in BoardLayouts.patterns.indices){
            val shapes=mutableSetOf<List<Pair<Int,Int>>>()
            for(seed in 1..16){
                val a=BoardLayouts.cells(index,0,variation=seed);val b=BoardLayouts.cells(index,1,variation=seed)
                check(a.map{listOf(it.row,it.col,it.color,it.supply)}==b.map{listOf(it.row,it.col,it.color,it.supply)})
                check(a.map{it.supply}.filter{Item.valid(it)}.size==6)
                val seen=a.filter{it.row==0}.toMutableSet();var changed=true
                while(changed){changed=false;for(c in a)if(c !in seen&&seen.any{hypot(it.x-c.x,it.y-c.y)<40f}){seen.add(c);changed=true}}
                check(seen.size==a.size);shapes.add(a.map{it.row to it.col})
            }
            check(shapes.size>1)
            val bag=BoardBag(13,index);check(bag.next()!=index)
        }
    }
    test("standard water remains unchanged without events across all difficulties"){
        for(p in MatchPacing.values()){
            for(time in listOf(0f,30f,300f,3600f))check(FlightPhysics.waterAfter(440f,time,FlightPhysics.DT,false,p)==440f)
            val e=Engine(91,pacing=p);val st=e.state
            repeat(60*35){e.step(FlightPhysics.DT,listOf(Input(),Input()))}
            check(st.boats.all{it.water==440f&&it.waterSurge==0f}&&st.waterNotices.isEmpty())
            check(e.waterTotals.all{it[0]==0f})
        }
    }
    test("descending block can threaten at baseline water without direct water rise"){
        val e=Engine(91);val st=e.state;st.cells.clear();val b=st.boats[0];b.x=250f
        st.cells+=Cell(0,10,5,0);st.cells+=Cell(1,0,5,0)
        e.step(FlightPhysics.DT,listOf(Input(),Input()))
        check(b.hp==80&&b.water==440f&&b.waterSurge==0f&&st.waterNotices.isEmpty())
    }
    test("water notices preserve simultaneous distinct actors and causes and survive wire"){
        val e=Engine(91);val st=e.state;val b=st.boats[0];b.x=100f;b.pumps=1;st.boats[1].tides=1
        st.debris+=Debris(0,400f,439f,200f,0);st.debris+=Debris(0,420f,439f,200f,0)
        e.step(FlightPhysics.DT,listOf(Input(),Input(special=1,weapon=1)))
        check(st.waterNotices.any{it.cause==2&&it.responsible==1})
        check(st.waterNotices.any{it.cause==3&&it.count==2&&abs(it.rise-(2*BLOCK_RISE))<.01f})
        check(abs(b.water+b.waterSurge-(440f-35f-(2*BLOCK_RISE)))<.01f)
        val out=ByteArrayOutputStream();DataOutputStream(out).use{Wire.state(it,st)}
        check(Wire.state(DataInputStream(ByteArrayInputStream(out.toByteArray())))==st)
        b.reload=0f;e.step(FlightPhysics.DT,listOf(Input(special=1,weapon=3),Input(special=1)))
        check(st.waterNotices.any{it.cause==5&&it.responsible==0}&&st.waterNotices.any{it.cause==2})
    }
    test("all six practice items can be equipped directly and selected gallery board is exact"){
        val e=Engine(91,practice=true,practiceBoard=8);val st=e.state
        check(st.cells.filter{it.side==0}==BoardLayouts.cells(8,0))
        for(k in Item.activeIds){check(e.equipPractice(k));check(st.boats[0].charges==1&&st.boats[0].items(k)==1)}
        check(!Engine(91).equipPractice(5))
    }
    test("supply refresh marks reachable block without gifting inventory"){
        val e=Engine(91);val st=e.state
        st.cells.replaceAll{it.copy(supply=-1)}
        repeat(60*19){e.step(FlightPhysics.DT,listOf(Input(),Input()))}
        check(st.cells.count{it.side==0&&it.supply==0}==1&&st.cells.count{it.side==1&&it.supply==0}==1)
        check(st.boats.all{it.charges==0}&&st.debris.none{it.crate})
    }
    test("public water notices keep independent groups separate through LAN"){
        val e=Engine(121);val s=e.state;s.boats[0].x=70f;e.arenaEventsEnabled=false
        for(g in 701..702)for(i in 0..24)s.debris+=Debris(0,400f,439f,200f,0,id=g*100+i,groupId=g,responsible=1)
        repeat(30){e.step(FlightPhysics.DT,listOf(Input(),Input()))}
        val groups=s.waterNotices.filter{it.cause==3}.groupBy{it.groupId}
        check(groups.keys==setOf(701,702))
        for(group in groups.values)check(abs(group.sumOf{it.rise.toDouble()}-8.0)<.02)
        val out=ByteArrayOutputStream();DataOutputStream(out).use{Wire.state(it,s)}
        check(Wire.state(DataInputStream(ByteArrayInputStream(out.toByteArray())))==s)
    }
    test("destruction group cap survives staggered impacts and separate groups"){
        for(n in listOf(1,5,10,20,40))for(stagger in listOf(false,true)){
            val e=Engine(121);val s=e.state;val b=s.boats[0];b.x=70f;e.arenaEventsEnabled=false
            for(i in 0 until n){s.debris+=Debris(0,400f,if(stagger)440f-(i%10)*24f else 439f,200f,0,id=500+i,groupId=700,responsible=1)}
            repeat(180){e.step(FlightPhysics.DT,listOf(Input(),Input()))}
            val accepted=minOf(n*BLOCK_RISE,BLOCK_GROUP_CAP)
            check(kotlin.math.abs(440f-b.water-b.waterSurge-accepted)<.02f)
            check(e.waterHistory.filter{it.cause==WaterCause.BLOCK}.all{it.sourceId==700&&it.responsible==1})
            println("GROUPWATER n=$n stagger=$stagger old="+n*1.8f+" requested="+n*BLOCK_RISE+" accepted="+accepted+" applied="+b.appliedSurgeRise)
            s.debris+=Debris(0,400f,b.water-1f,200f,0,id=900,groupId=701,responsible=0)
            repeat(60){e.step(FlightPhysics.DT,listOf(Input(),Input()))}
            check(kotlin.math.abs(440f-b.water-b.waterSurge-accepted-BLOCK_RISE)<.03f)
            val out=ByteArrayOutputStream();DataOutputStream(out).use{Wire.state(it,s)}
            check(Wire.state(DataInputStream(ByteArrayInputStream(out.toByteArray())))==s)
        }
    }
    test("retired Snatch slot rejects collection, activation and audio; active roster is thirteen"){
        check(Item.activeIds.size==13&&!Item.valid(11)&&!Item.aimed(11)&&Item.capacity(11)==0)
        val e=Engine(122,practice=true);val a=e.state.boats[0];val rival=e.state.boats[1]
        a.clearItems();rival.clearItems();rival.collect(2);check(!a.collect(11)&&!e.equipPractice(11))
        e.step(FlightPhysics.DT,listOf(Input(special=1,weapon=11),Input()))
        check(a.items(11)==0&&rival.heals==1&&e.state.itemEvents.none{it.kind==11})
        check(ItemAudioRules.key(ItemEvent(1,0,1,11,ItemStage.ACTIVATED.ordinal,0f,0f))==null)
        val b=Engine(123).state.boats[0];check(b.collect(12)&&b.collect(13))
    }
    test("timed Dynamite uses the same launch and forecast, waits on contact and cannot cross a closed Gate at spawn"){
        val e=Engine(312,practice=true);check(e.equipPractice(12));val st=e.state;val b=st.boats[0];st.cells.clear();for(i in 3..7)st.cells+=Cell(0,0,i,i%5);b.x=235f
        val prediction=Ballistics.trace(st,0,90f,1f,dynamite=true);check(prediction.kind==HitKind.DETONATED&&prediction.side==0)
        val ammo=b.ammo;e.step(FlightPhysics.DT,listOf(Input(fire=1,aim=90f,power=1f,dynamiteSelected=true),Input()))
        check(b.items(12)==0&&b.ammo==ammo&&st.shots.single().dynamite)
        repeat(50){e.step(FlightPhysics.DT,listOf(Input(fire=1),Input()))}
        check(st.shots.single().resting&&st.cells.size==5)
        val bytes=ByteArrayOutputStream();DataOutputStream(bytes).use{Wire.state(it,st)};check(Wire.state(DataInputStream(ByteArrayInputStream(bytes.toByteArray())))==st)
        repeat(90){e.step(FlightPhysics.DT,listOf(Input(fire=1),Input()))}
        val actual=checkNotNull(e.lastImpact[0]);check(st.shots.isEmpty()&&actual.kind==HitKind.DETONATED&&hypot(actual.x-prediction.x,actual.y-prediction.y)<.1f&&st.cells.size<5)
        check(st.itemEvents.any{it.kind==12&&it.stage==ItemStage.EXPLODED.ordinal})
        check(e.startGateLaunchLab());st.boats[0].clearItems();st.boats[0].collect(12);val q=st.boats[0].tricks
        e.step(FlightPhysics.DT,listOf(Input(fire=2,aim=12f,power=1f,dynamiteSelected=true,aimEpoch=q.aimEpoch,controlEpoch=q.controlEpoch),Input()))
        check(st.shots.single().let{it.x<486f&&it.vx<0f&&it.dynamite})
    }
    test("Meteor shower is seeded, staggered, capped and avoidable; no direct water rise"){
        for(dodge in listOf(false,true)){
            val e=Engine(313,practice=true);check(e.equipPractice(13));val st=e.state;st.cells.clear();val a=st.boats[0];val b=st.boats[1]
            e.step(FlightPhysics.DT,listOf(Input(special=1,weapon=13),Input()))
            check(a.items(13)==0&&st.meteors.size==3&&st.meteors.all{it.side==1}&&st.meteors.zipWithNext().all{(x,y)->y.wait>x.wait})
            val positions=st.meteors.map{it.x};b.x=if(dodge)970f else positions[1]
            val water=b.water;val bytes=ByteArrayOutputStream();DataOutputStream(bytes).use{Wire.state(it,st)};check(Wire.state(DataInputStream(ByteArrayInputStream(bytes.toByteArray())))==st)
            repeat(60){e.step(FlightPhysics.DT,listOf(Input(special=1),Input()))};check(b.hp==100)
            repeat(300){e.step(FlightPhysics.DT,listOf(Input(special=1),Input()))}
            check(st.meteors.isEmpty()&&b.water==water&&b.hp==(if(dodge)100 else 100-METEOR_DAMAGE))
        }
    }
    test("Medium incoming-shot comparison against exact v0.25 policy and paired v0.26 speed"){
        data class Scenario(val kind:Int,val time:Float,val x:Float,val rivalX:Float,val water:Float,val rivalWater:Float,val aim:Float,val power:Float,val crate:Boolean,val protection:Int)
        data class Metrics(var trials:Int=0,var cross:Int=0,var hits:Int=0,var dodges:Int=0,var blocked:Int=0,var stationary:Int=0,var ticks:Int=0,var latency:Float=0f,var responses:Int=0,var damaging:Int=0,var hpLoss:Int=0,var flight:Float=0f,var resolved:Int=0,var potential:Int=0)
        val cases=mutableListOf<Scenario>();val scanned=IntArray(4);val validGate=IntArray(4);val stationaryHit=IntArray(4)
        fun fixture(seed:Int,time:Float,x:Float,rx:Float,water:Float,rw:Float,scale:Float=1.3f):Engine{
            val e=Engine(seed,pacing=MatchPacing.NORMAL,flightScale=scale);val st=e.state;st.time=time;e.arenaEventsEnabled=false
            st.cells.clear();st.cells+=Cell(0,0,0,0);st.cells+=Cell(1,0,10,1)
            st.boats[0].x=x;st.boats[0].water=water;st.boats[1].x=rx;st.boats[1].water=rw
            return e
        }
        // Search the shared authoritative forecast for valid access and stationary-target contact.
        // Count all scanned releases, then execute identical selected releases in both live policies.
        for(kind in 0..3)for(time in listOf(.5f,12.5f,24.5f))for(x in listOf(310f,400f,465f))for(rx in listOf(620f,750f,880f))for(rw in listOf(310f,390f,440f)){
            val e=fixture(145,time,x,rx,440f,rw);val st=e.state
            var candidate:Scenario?=null
            for(angle in 12..84 step 4)for(power in listOf(.4f,.55f,.7f,.85f,1f)){
                val points=mutableListOf<FlightPoint>()
                val hit=Ballistics.trace(st,0,angle.toFloat(),power,bomb=kind==1,lightning=kind==2,shotgun=kind==3,points=points,pointStride=3)
                scanned[kind]++
                if(points.any{it.x>MovingGate.X+MovingGate.CONTACT}||hit.side==1&&hit.kind==HitKind.BOAT)validGate[kind]++
                if(hit.kind==HitKind.BOAT&&hit.side==1){stationaryHit[kind]++;if(candidate==null)candidate=Scenario(kind,time,x,rx,440f,rw,angle.toFloat(),power,cases.size%3==1,cases.size%7)}
            }
            candidate?.let{cases+=it}
        }
        // Additional targeted straight-line scenarios: align the ray with each gate position.
        for(kind in 2..3)for(time in listOf(.5f,12.5f,24.5f))for(x in listOf(390f,430f))for(rx in listOf(540f,550f,560f,570f,590f,620f,650f,730f))for(angle in listOf(12f,15f,18f,21f,24f)){
            val slope=tan(angle*PI.toFloat()/180f)
            // Aim near the upper edge of the rival's hitbox; the ray must be
            // above both surfaces while crossing, rather than through a submerged gap.
            val crossingY=MovingGate.center(time)+35f
            val water=crossingY+FlightPhysics.PIVOT+(500f-x)*slope
            val rw=crossingY+25f
            if(water !in 150f..455f||rw !in 150f..455f)continue
            val st=fixture(145,time,x,rx,water,rw).state
            for(power in listOf(.75f,1f)){
                val points=mutableListOf<FlightPoint>()
                val hit=Ballistics.trace(st,0,angle,power,lightning=kind==2,shotgun=kind==3,points=points)
                scanned[kind]++
                if(points.any{it.x>MovingGate.X+MovingGate.CONTACT}||hit.side==1&&hit.kind==HitKind.BOAT)validGate[kind]++
                if(hit.kind==HitKind.BOAT&&hit.side==1){stationaryHit[kind]++;cases+=Scenario(kind,time,x,rx,water,rw,angle,power,cases.size%3==1,cases.size%7);break}
            }
        }
        val stats=Array(3){Array(4){Metrics()}}
        for((index,c) in cases.withIndex())for(policy in 0..2){
            val e=fixture(145+index,c.time,c.x,c.rivalX,c.water,c.rivalWater,if(policy==2)V027_FLIGHT_SCALE else FLIGHT_SCALE);val st=e.state;val target=st.boats[1]
            val legacy=TacticalBot025(kotlin.random.Random(index+19));val current=TacticalBot(kotlin.random.Random(index+19))
            if(c.crate)st.debris+=Debris(1,(target.x+if(target.x<750f)130f else -130f).coerceIn(535f,965f),target.water-4f,0f,0,true,waterAge=0f,item=-1,id=9000)
            if(c.protection==2){target.shieldTime=11f;target.shieldHits=2}else if(c.protection==3)target.invuln=4f
            val held=when(c.kind){1->0;2->5;3->6;else->-1};if(held>=0)check(st.boats[0].collect(held))
            val input=Input(fire=1,aim=c.aim,power=c.power,bombSelected=c.kind==1,lightningSelected=c.kind==2,shotgunSelected=c.kind==3)
            val s=stats[policy][c.kind];s.trials++;val potential=Ballistics.trace(st,0,c.aim,c.power,bomb=c.kind==1,lightning=c.kind==2,shotgun=c.kind==3);if(potential.kind==HitKind.BOAT&&potential.side==1)s.potential++;var crossed=false;var response=-1;var ticks=0
            e.flightObserver={q->if(q.owner==0&&q.x>MovingGate.X+MovingGate.CONTACT)crossed=true}
            do{
                val ai=if(policy==0)legacy.update(st,FlightPhysics.DT,BotDifficulty.NORMAL)else current.update(st,FlightPhysics.DT,BotDifficulty.NORMAL)
                e.step(FlightPhysics.DT,listOf(input,ai));ticks++;s.ticks++;if(abs(target.velocityX)<5f)s.stationary++ else if(response<0)response=ticks
            }while(e.lastImpact[0]==null&&ticks<300)
            val hit=e.lastImpact[0];val contact=hit?.kind==HitKind.BOAT&&hit.side==1
            if(c.kind>=2&&contact)crossed=true
            if(crossed)s.cross++
            if(contact){s.hits++;if(target.hp==100)s.blocked++ else{s.damaging++;s.hpLoss+=100-target.hp}}else if(crossed)s.dodges++;if(hit!=null){s.resolved++;s.flight+=hit.seconds}
            if(response>=0){s.responses++;s.latency+=response*FlightPhysics.DT}
        }
        for(k in 0..3){
            println("INCOMING_SCAN kind=$k candidates="+scanned[k]+" validGate="+validGate[k]+" stationaryHit="+stationaryHit[k])
            for(p in 0..2){val s=stats[p][k];println("INCOMING policy=$p kind=$k trials="+s.trials+" potential="+s.potential+" damaging="+s.damaging+" hpLoss="+s.hpLoss+" meanFlight="+(s.flight/s.resolved.coerceAtLeast(1))+" gate="+s.cross+" hits="+s.hits+" dodges="+s.dodges+" protected="+s.blocked+" stationaryPct="+(100f*s.stationary/s.ticks.coerceAtLeast(1))+" meanResponse="+(s.latency/s.responses.coerceAtLeast(1))+" responses="+s.responses)}
        }
        check(cases.count{it.kind==0}>=8&&cases.count{it.kind==1}>=8&&cases.count{it.kind==2}>=12&&cases.count{it.kind==3}>=12)
        check(stats[1].take(2).sumOf{it.hits}>=stats[0].take(2).sumOf{it.hits})
    }
    test("lab equips all items and offensive Freeze stops moving rival without stopping ceiling"){
        val e=Engine(127,practice=true);val st=e.state
        check(e.equipPractice(10));repeat(60){e.step(FlightPhysics.DT,listOf(Input(),Input()))};check(st.ceilingFor(0)>0f)
        e.step(FlightPhysics.DT,listOf(Input(special=1,weapon=10),Input()));val own=st.ceilingFor(0);val rival=st.ceilingFor(1);val frozenX=st.boats[1].x
        repeat(60){e.step(FlightPhysics.DT,listOf(Input(special=1),Input()))}
        check(st.ceilingFor(0)>own&&st.ceilingFor(1)>rival&&st.boats[1].x==frozenX&&st.boats[1].tricks.freezeTime>0f)
        check(e.equipPractice(2));val b=st.boats[0];e.step(.016f,listOf(Input(special=2,weapon=2),Input()));check(b.hp==90&&b.tricks.lastAmount==30f)
        check(e.equipPractice(3));e.step(.016f,listOf(Input(special=3,weapon=3),Input()));check(b.hp==100&&abs(b.tricks.lastAmount-22f)<.01f)
    }
    test("Freeze and Reverse cannot chain through each other's active and immunity windows"){
        for(first in listOf(9,10)){
            val e=Engine(830);val st=e.state;val a=st.boats[0];val b=st.boats[1]
            val other=if(first==9)10 else 9;check(a.collect(first)&&a.collect(other))
            e.step(FlightPhysics.DT,listOf(Input(special=1,weapon=first),Input()))
            repeat(30){e.step(FlightPhysics.DT,listOf(Input(special=1),Input()))}
            check(!canUseItem(st,0,other))
            e.step(FlightPhysics.DT,listOf(Input(special=2,weapon=other),Input()));check(a.items(other)==1)
            repeat(210){e.step(FlightPhysics.DT,listOf(Input(special=2),Input()))}
            check(b.tricks.freezeTime==0f&&b.tricks.reverseTime==0f&&!canUseItem(st,0,other))
            repeat(490){e.step(FlightPhysics.DT,listOf(Input(special=2),Input()))}
            check(canUseItem(st,0,other))
            e.step(FlightPhysics.DT,listOf(Input(special=3,weapon=other),Input()));check(a.items(other)==0)
        }
    }
    test("all thirteen lab items activate through normal inputs and cannot consume duplicate commands"){
        for(kind in Item.activeIds){
            val e=Engine(128,practice=true);val st=e.state;check(e.equipPractice(kind));val b=st.boats[0];val serial=b.useSerial
            val input=when(kind){0->Input(fire=1,bombSelected=true,power=1f);5->Input(fire=1,lightningSelected=true,power=1f);6->Input(fire=1,shotgunSelected=true,power=1f);12->Input(fire=1,dynamiteSelected=true,power=1f);else->Input(special=1,weapon=kind)}
            e.step(FlightPhysics.DT,listOf(input,Input()))
            check(b.items(kind)==0&&b.useSerial==serial+1){"Lab item "+kind+" failed"}
            repeat(10){e.step(FlightPhysics.DT,listOf(input,Input()))}
            check(b.useSerial==serial+1)
        }
        val e=Engine(129,practice=true);check(e.startGateLab());check(e.state.boats[0].charges==0)
        val phases=mutableSetOf<Int>();repeat(60*20){e.step(FlightPhysics.DT,listOf(Input(),Input()));phases+=MovingGate.phase(e.state.time)}
        check(phases.containsAll(listOf(0,1,2,3)))
    }
    test("water indicator persists and authoritative displacement balances"){
        val e=Engine(94,practice=true);val st=e.state;val b=st.boats[1];b.water=390f
        val initial=b.water;st.boats[0].tides=1
        e.step(.016f,listOf(Input(special=1,weapon=1),Input()))
        check(b.waterCause==2&&abs(b.waterNoticeRise-35f)<.01f&&abs(b.water-initial)<.01f)
        repeat(180){e.step(FlightPhysics.DT,listOf(Input(),Input()))}
        check(abs(initial-b.water-b.appliedSurgeRise)<.02f&&abs(b.waterSurge)<.1f&&b.waterCause==2)
    }
    test("input protocol includes special weapon"){
        val input=Input(move=-1,aim=125f,special=4,weapon=2,releaseAim=47.5f,power=.87f);val buf=ByteArrayOutputStream();DataOutputStream(buf).use{Wire.input(it,input)};check(Wire.input(DataInputStream(ByteArrayInputStream(buf.toByteArray())))==input)
    }
    test("snapshot binary round trip"){
        val e=Engine(2);e.step(.016f,listOf(Input(fire=1),Input()));val bytes=ByteArrayOutputStream();DataOutputStream(bytes).use{Wire.state(it,e.state)};val decoded=Wire.state(DataInputStream(ByteArrayInputStream(bytes.toByteArray())));check(decoded==e.state)
    }
    test("two independent TCP peers exchange input and authoritative state"){
        val port=ServerSocket(0).use{it.localPort};val h=Lan(true,port=port);val e=Engine(8);h.publish(e.state);h.start();val c=Lan(false,"127.0.0.1",port);try{val end=System.currentTimeMillis()+3000;while(!h.status.startsWith("Waiting")&&System.currentTimeMillis()<end)Thread.sleep(10);c.local=Input(move=-1,aim=123f,fire=1);c.start();while((c.latest==null||h.remote.fire!=1)&&System.currentTimeMillis()<end)Thread.sleep(10);check(c.latest==e.state);check(h.remote==c.local);e.step(.016f,listOf(Input(),h.remote));h.publish(e.state);val until=System.currentTimeMillis()+2000;while(c.latest?.boats?.get(1)?.x==750f&&System.currentTimeMillis()<until)Thread.sleep(10);check(c.latest!!.boats[1].x<750f)}finally{c.close();h.close()}
    }
    test("paused engine discards queued fire and special edges without advancing time"){
        val e=Engine(30);val b=e.state.boats[0];b.heals=2;val oldTime=e.state.time;val water=b.water
        val input=Input(fire=1,special=1,weapon=2)
        e.discardInputs(listOf(input,Input()))
        check(e.state.time==oldTime&&b.water==water&&b.charges==2&&e.state.shots.isEmpty())
        e.step(1f/60,listOf(input,Input()))
        check(e.state.shots.isEmpty()&&b.charges==2)
        e.step(1f/60,listOf(input.copy(fire=2),Input()))
        check(e.state.shots.size==1)
    }
    test("LAN peers exchange ready and independent pause requests"){
        val port=ServerSocket(0).use{it.localPort};val h=Lan(true,port=port);val c=Lan(false,"127.0.0.1",port)
        fun until(condition:()->Boolean){val end=System.nanoTime()+3_000_000_000L;while(!condition()&&System.nanoTime()<end)Thread.sleep(10);check(condition())}
        h.publish(Engine(8).state);h.start()
        try{
            until{h.status.startsWith("Waiting")};c.start();until{h.connected&&c.connected}
            check(!h.bothReady&&!c.bothReady)
            h.localReady=true;until{c.remoteReady};check(!h.bothReady&&!c.bothReady)
            c.localReady=true;until{h.bothReady&&c.bothReady}
            c.localPaused=true;until{h.remotePaused};check(h.matchPaused&&c.matchPaused)
            h.localPaused=true;until{c.remotePaused}
            c.localPaused=false;until{!h.remotePaused};check(h.matchPaused&&c.matchPaused)
            h.localPaused=false;until{!h.matchPaused&&!c.matchPaused}
        }finally{c.close();h.close()}
    }
    test("forecast identifies a reachable matching block and agrees with real projectile"){
        val e=Engine(31);val st=e.state;st.cells.clear();val b=st.boats[1];b.ammo=1
        val c=Cell(1,0,5,1);b.x=c.x;st.cells.add(c)
        val f=Ballistics.trace(st,1,90f,1f);check(f.kind==HitKind.CELL&&f.cell==c)
        e.step(1f/60,listOf(Input(),Input(aim=90f,fire=1,power=1f)))
        repeat(75){e.step(1f/60,listOf(Input(),Input(aim=90f,fire=1,power=1f)))}
        check(e.lastImpact[1]?.kind==HitKind.CELL&&e.lastImpact[1]?.cell==c&&b.arcade.destroyed==1)
        check(st.cells.none{it===c}) // refill may contain a value-identical, new cell
    }
    test("tactical bot prioritizes hittable matching groups against a protected rival"){
        val e=Engine(25);val s=e.state;s.cells.clear();s.boats[0].invuln=6f;val b=s.boats[1];b.ammo=2
        for(col in 3..7)s.cells+=Cell(1,0,col,2)
        b.x=Cell(1,0,5,2).x
        val p=TacticalBot(kotlin.random.Random(1)).choose(s,1,BotDifficulty.HARD)
        check(p.hit.kind==HitKind.CELL&&p.hit.side==1&&p.hit.cell?.color==2)
    }
    test("bot dodges falling debris and seeks crates"){
        val e=Engine(8);val s=e.state;val b=s.boats[1]
        s.debris+=Debris(1,b.x,b.water-100f,0f,0)
        val bot=TacticalBot(kotlin.random.Random(1));check(bot.safeMove(s)!=0)
        s.debris.clear();s.debris+=Debris(1,b.x+90f,b.water-100f,0f,1,true)
        check(bot.safeMove(s)==1)
    }
    test("bot visibly charges before firing and uses repair when hurt"){
        val e=Engine(42);val b=e.state.boats[1];b.hp=40;b.heals=1;var charged=false;var fired=false
        repeat(900){val i=e.cpu(1f/60);charged=charged||i.charging;fired=fired||i.fire>0;e.step(1f/60,listOf(Input(),i))}
        check(charged&&fired);check(b.charges==0||b.hp>40)
    }
    test("local discovery advertises and finds a waiting host"){
        val port=java.net.DatagramSocket(0).use{it.localPort};val d=HarborDiscovery(discoveryPort=port);d.start()
        try{val hosts=HarborDiscovery.scan(1200,port,listOf(java.net.InetAddress.getByName("127.0.0.1")));check("127.0.0.1" in hosts)}finally{d.close()}
    }
    test("best of three completes two wins and resets round state"){
        val e=Engine(91,bestOf=3)
        val s=e.state
        fun kill(){s.boats[1].lives=1;s.boats[1].hp=10;s.shots+=Shot(0,s.boats[1].x,s.boats[1].water-20,0f,0f,1,age=.3f);e.step(.016f,listOf(Input(),Input()));check(s.roundWinner==-1&&s.winner==-1);repeat(160){e.step(FlightPhysics.DT,listOf(Input(),Input()))}}
        repeat(200){e.step(1f/60,listOf(Input(),Input()))}
        kill();check(s.roundWinner==0&&s.winner==-1&&s.p1Wins==1)
        repeat(330){e.step(1f/60,listOf(Input(),Input()))}
        check(s.round==2&&s.countdown==0f&&s.boats[1].lives==2)
        kill();check(s.winner==0&&s.p1Wins==2)
    }
    test("extended best-of-three active seeded pacing telemetry"){
        val elapsed=mutableListOf<Float>();val roundTimes=mutableListOf<Float>();var complete=0;var totalShots=0;var totalSeconds=0f
        for(seed in 970..972){
            val e=Engine(seed,bestOf=3,pacing=MatchPacing.EASY);val st=e.state;var ticks=0;var fire=0;var special=0;var next=1f;var aim=90f;var round=st.round
            while(st.winner==-1&&ticks<60*1200){
                if(st.round!=round){round=st.round;next=1f}
                val boat=st.boats[0];var weapon=0;var bomb=false;var zap=false;var shotgun=false
                if(st.time>=next&&canFire(st,0)){
                    val utility=when{boat.hp<=65&&canUseItem(st,0,2)->2;boat.water<360f&&canUseItem(st,0,3)->3;canUseItem(st,0,4)&&st.hazards.any{it.side==0&&it.kind.damage>0&&abs(it.x-boat.x)<75f}->4;canUseItem(st,0,1)->1;canUseItem(st,0,7)->7;canUseItem(st,0,8)->8;canUseItem(st,0,9)->9;canUseItem(st,0,10)->10;canUseItem(st,0,13)->13;else->-1}
                    if(utility>=0){special++;weapon=utility;next=st.time+1.1f}
                    else{val target=st.cells.filter{it.side==0&&it.color==boat.ammo&&it.y>45f}.minByOrNull{abs(it.x-boat.x)}
                        aim=if(target==null)90f else (atan2(boat.water-target.y,target.x-boat.x)*180f/PI.toFloat()).coerceIn(12f,168f)
                        zap=target!=null&&canUseItem(st,0,5);shotgun=!zap&&target!=null&&canUseItem(st,0,6);bomb=!zap&&!shotgun&&target!=null&&canUseItem(st,0,0);fire++;next=st.time+2.6f}
                }
                val crate=st.debris.filter{it.side==0&&it.crate&&boat.mysteryRoom()&&it.waterAge<CRATE_FLOAT&&it.y>boat.water-170f}.minByOrNull{abs(it.x-boat.x)}
                val dir=if(crate!=null){if(abs(crate.x-boat.x)<23f)0 else if(crate.x>boat.x)1 else -1}else if(st.time%8f<2f)1 else if(st.time%8f in 4f..6f)-1 else 0
                e.step(FlightPhysics.DT,listOf(Input(move=dir,fire=fire,aim=aim,power=.88f,special=special,weapon=weapon,bombSelected=bomb,lightningSelected=zap,shotgunSelected=shotgun),e.cpu(FlightPhysics.DT,BotDifficulty.EASY)));ticks++
            }
            val sec=ticks/60f;totalSeconds+=sec;totalShots+=e.totalLaunches[1]
            if(st.winner!=-1){complete++;elapsed+=sec};roundTimes+=e.roundDurations
            println("PACEMATCH seed=$seed complete="+(st.winner!=-1)+" seconds=$sec rounds="+e.roundDurations.joinToString("/")+" deaths="+e.deaths.joinToString("/")+" shots="+e.totalLaunches.joinToString("/")+" water="+e.waterTotals[1].joinToString("/")+" marks="+e.marked[0].joinToString("/")+" releases="+e.releases[0].joinToString("/")+" collects="+e.pickups[0].joinToString("/")+" uses="+e.itemUses[0].joinToString("/")+" expired="+e.expirations[0].joinToString("/")+" firstRelease="+e.firstRelease[0].joinToString("/")+" longestGap="+e.longestReleaseGap[0].joinToString("/")+" score="+st.boats.joinToString("/") { it.arcade.total.toString() }+" redeemed="+st.boats.joinToString("/"){it.arcade.earned.toString()}+" rewards="+st.boats.joinToString("/") { it.arcade.rewards.toString() }+" combo="+st.boats.joinToString("/") { it.arcade.bestCombo.toString() }+" full="+st.boats.joinToString("/") { it.fullRejections.toString() })
        }
        println("PACERESULT completed=$complete/3 matchSeconds="+elapsed.sorted().joinToString("/")+" roundSeconds="+roundTimes.sorted().joinToString("/")+" cpuShotsPerMinute="+(totalShots*60/totalSeconds))
        check(totalShots>0)
    }
    test("CPU simulation completes full match without exception"){
        val e=Engine(4);var steps=0;while(e.state.winner==-1&&steps<60*1200){e.step(1f/60,listOf(Input(),e.cpu(1f/60)));steps++};check(e.state.winner in 0..2);check(e.state.boats.all{it.hp in 0..100});println("  simulated ${steps/60}s, winner=${e.state.winner}")
    }
    test("paired seeded v027 policy and v028 policy difficulty telemetry"){ runDifficultyComparison() }
    test("solid mine prevents crossing from either direction and while allowing retreat"){
        for(dir in listOf(-1,1)){
            val e=Engine(1190);val s=e.state;val b=s.boats[0];val q=b.tricks;q.mineX=250f;q.mineY=b.water-3f;q.minePhase=MinePhase.FLOATING;q.mineTime=15f
            b.x=250f-dir*110f
            fun step(move:Int)=e.step(FlightPhysics.DT,listOf(Input(move=move,controlEpoch=q.controlEpoch,aimEpoch=q.aimEpoch),Input()))
            var n=0;while(q.minePhase==MinePhase.FLOATING&&n++<100)step(dir)
            check(q.minePhase==MinePhase.TRIGGERED&&abs(b.x-(250f-dir*MINE_CONTACT))<.1f&&b.hp==100)
            val contact=b.x;repeat(25){step(dir);check(abs(b.x-contact)<.1f&&b.hp==100)}
            repeat(24){step(-dir)};val retreat=abs(b.x-250f);check(retreat>MINE_RADIUS)
            while(q.minePhase==MinePhase.TRIGGERED)step(0)
            check(b.hp==100)
            println("MINE_SOLID dir=$dir contact=$contact retreat=$retreat hp=${b.hp}")
            repeat(100){step(dir)};check((b.x-250f)*dir>0f)
        }
    }
    test("debris sweeps and rebounds once with no extra water displacement"){
        for(protection in 0..2)for(move in listOf(-1,0,1)){
            val e=Engine(1191);val s=e.state;val b=s.boats[0];e.arenaEventsEnabled=false
            if(protection==1){b.shieldTime=11f;b.shieldHits=2};if(protection==2)b.invuln=5f
            val d=Debris(0,b.x,b.water-110f,265f,0,id=700,groupId=701,responsible=1);s.debris+=d
            val initial=b.water;var n=0
            while(!d.contactResolved&&n++<25)e.step(FlightPhysics.DT,listOf(Input(move=move),Input()))
            check(d.contactResolved&&d in s.debris&&d.vy<0f&&d.y<=b.water-55f+.1f)
            val hp=b.hp;check(hp==if(protection==0)84 else 100)
            if(protection==1)check(b.shieldHits==1)
            val output=ByteArrayOutputStream();DataOutputStream(output).use{Wire.state(it,s)};check(Wire.state(DataInputStream(ByteArrayInputStream(output.toByteArray())))==s)
            println("REBOUND protection=$protection move=$move x=${d.x} y=${d.y} vx=${d.vx} vy=${d.vy} hp=$hp")
            repeat(240){e.step(FlightPhysics.DT,listOf(Input(),Input()))}
            check(b.hp==hp&&d !in s.debris&&abs(b.water+b.waterSurge-initial)<.01f)
            check(s.fallEvents.count{it.source==700&&it.stage==FallAudioStage.REBOUND.ordinal}==1)
            check(s.fallEvents.single{it.source==700&&it.stage==FallAudioStage.REBOUND.ordinal}.outcome==when(protection){0->16;1->-1;else->-2})
            check(s.fallEvents.count{it.source==700&&it.stage==FallAudioStage.WATER.ordinal}==1)
        }
    }
    test("all seven production hazards keep heavy weighting ownership and distinct descent audio"){
        val e=Engine(1192);val s=e.state;val counts=IntArray(HazardKind.values().size)
        for(i in 0 until 24){e.punish(Shot(0,900f,20f,0f,0f,0,id=900+i,launchX=123f));val h=(s.hazards+s.pendingPunishments).last();counts[h.kind.ordinal]++;check(h.side==0&&h.x==123f&&h.shotId==900+i);s.hazards.clear();s.pendingPunishments.clear()}
        check(counts.all{it>0}&&HazardKind.values().filter{it.damage>0}.sumOf{counts[it.ordinal]}==18)
        println("HAZARD_WEIGHTS "+HazardKind.values().joinToString{it.title+"="+counts[it.ordinal]})
        for(k in HazardKind.values()){val lab=Engine(1193,practice=true);check(lab.startHazardLab(k));val st=lab.state
            repeat(300){lab.step(FlightPhysics.DT,listOf(Input(),Input()))}
            val events=st.fallEvents.filter{it.kind==k.ordinal};check(events.count{it.stage==FallAudioStage.DESCENT.ordinal}==1)
            check(events.any{it.stage==FallAudioStage.BOAT.ordinal}&&events.any{it.stage in listOf(FallAudioStage.WATER.ordinal,FallAudioStage.BOUNCE.ordinal,FallAudioStage.SETTLE.ordinal)})
            check(FallAudioRules.key(events.first())==k.descentCue);check(st.boats[0].hp==100-k.damage)
            println("HAZARD "+k.title+" hp="+st.boats[0].hp+" keys="+events.map{FallAudioRules.key(it)})
            val out=ByteArrayOutputStream();DataOutputStream(out).use{Wire.state(it,st)};check(Wire.state(DataInputStream(ByteArrayInputStream(out.toByteArray())))==st)
        }
    }
    test("Mine fair placement leaves an escape corridor, Freeze and Reverse preserve solid retreat"){
        for(seed in 0..39)for(x in listOf(530f,585f,750f,915f,970f)){
            val e=Engine(seed);val s=e.state;val b=s.boats[1];b.x=x;s.boats[0].collect(8)
            e.step(FlightPhysics.DT,listOf(Input(special=1,weapon=8),Input()))
            val mx=b.tricks.mineX;check(mx-530f>=MINE_RADIUS&&970f-mx>=MINE_RADIUS&&abs(mx-x)>=85f)
        }
        val e=Engine(1194);val s=e.state;val b=s.boats[0];val q=b.tricks;q.mineX=250f;q.minePhase=MinePhase.TRIGGERED;q.mineTime=MINE_FUSE_SECONDS;q.mineY=b.water-3f;b.x=250f-MINE_CONTACT
        q.freezeTime=.3f;repeat(12){e.step(FlightPhysics.DT,listOf(Input(move=1,controlEpoch=q.controlEpoch),Input()));check(abs(b.x-(250f-MINE_CONTACT))<.1f)}
        repeat(15){e.step(FlightPhysics.DT,listOf(Input(controlEpoch=q.controlEpoch),Input()))}
        q.reverseTime=2.5f;repeat(20){e.step(FlightPhysics.DT,listOf(Input(move=1,controlEpoch=q.controlEpoch,aimEpoch=q.aimEpoch),Input()))}
        check(b.x<250f-MINE_RADIUS&&b.hp==100)
        while(q.minePhase==MinePhase.TRIGGERED)e.step(FlightPhysics.DT,listOf(Input(),Input()))
        check(b.hp==100)
    }
    test("strict lifecycle audio mapping and rejected comparison persistence"){
        for(k in Item.values().filter{Item.valid(it.id)}){val ev=ItemEvent(1,0,1,k.ordinal,ItemStage.ACTIVATED.ordinal,0f,0f);check(ItemAudioRules.key(ev)==k.audioKey)}
        fun key(kind:Int,stage:ItemStage,amount:Float=0f)=ItemAudioRules.key(ItemEvent(1,0,1,kind,stage.ordinal,amount,0f))
        check(key(8,ItemStage.EXPLODED)=="mine_explosion"&&key(8,ItemStage.HIT)==null&&key(8,ItemStage.PROTECTED)==null&&key(8,ItemStage.SHIELDED)==null&&key(8,ItemStage.MISSED)==null)
        check(key(5,ItemStage.ACTIVATED)=="laser_fire"&&key(10,ItemStage.ACTIVATED)=="freeze_activate"&&key(10,ItemStage.EXPIRED)=="freeze_expire")
        check(key(7,ItemStage.HIT)=="fish_contact"&&key(2,ItemStage.HIT)==null&&key(4,ItemStage.SHIELDED,1f)=="shield_absorb"&&key(4,ItemStage.SHIELDED)=="shield_break")
        check(CueChoices.rejected("reject_both")&&!CueChoices.rejected(null)&&CueChoices.selected("mine_explosion","reject_both","fallback")=="wb31_mine_explosion"&&CueChoices.selected("mine_explosion","wb29_mine_explosion","fallback")=="wb29_mine_explosion")
        check(FallAudioRules.key(FallAudioEvent(1,1,0,HazardKind.DUCK.ordinal,FallAudioStage.DESCENT.ordinal,0f))=="duck_fall")
        check(FallAudioRules.key(FallAudioEvent(2,1,0,-1,FallAudioStage.WATER.ordinal,0f))=="block_rebound_water")
    }
    test("mirrored cannon and bomb gate transition samples share collision geometry"){
        var cases=0
        for(time in listOf(9.5f,9.7f,9.8f,9.9f,9.99f,10f,10.05f,10.15f,10.25f,10.35f,10.4f,10.9f,11.4f,11.5f,11.7f,11.79f,11.8f))for(offset in listOf(-55f,-30f,0f,30f,55f))for(bomb in listOf(false,true))for(water in listOf(440f,190f)){
            val y=MovingGate.center(time,water,440f)+offset
            val l=Shot(0,480f,y,600f,0f,0,bomb);val r=Shot(1,520f,y,-600f,0f,0,bomb)
            val a=mutableListOf<GateContact>();val b=mutableListOf<GateContact>()
            repeat(8){val now=time+(it+1)*FlightPhysics.DT;FlightPhysics.advance(l,FlightPhysics.DT,now,w0=water,w1=440f,gateObserver={a+=it});FlightPhysics.advance(r,FlightPhysics.DT,now,w0=water,w1=440f,gateObserver={b+=it})}
            check(l.dividerHits==r.dividerHits&&abs(l.x+r.x-1000f)<.1f&&abs(l.y-r.y)<.01f)
            check(a.size==b.size&&a.zip(b).all{(u,v)->u.blocked==v.blocked&&abs(u.time-v.time)<.0001f&&abs(u.x+v.x-1000f)<.1f&&u.top==v.top&&u.bottom==v.bottom})
            if(offset==0f&&water==440f&&!bomb)println("GATE_PAIR time=$time left=${a.firstOrNull()} right=${b.firstOrNull()} hits=${l.dividerHits}")
            cases++
        }
        println("GATE_PARITY mirroredPairs=$cases")
    }
    test("simultaneous rebound, independent groups and Tide preserve source attribution"){
        val e=Engine(1198);val s=e.state;val a=s.boats[0];val b=s.boats[1];e.arenaEventsEnabled=false;a.x=250f;b.collect(1)
        val rebound=Debris(0,a.x,a.water-110f,265f,0,id=850,groupId=851,responsible=1);s.debris+=rebound
        for(g in 851..852)for(n in 0..19)s.debris+=Debris(0,400f,a.water-1f,200f,0,id=g*100+n,groupId=g,responsible=1)
        e.step(FlightPhysics.DT,listOf(Input(),Input(special=1,weapon=1)))
        repeat(300){e.step(FlightPhysics.DT,listOf(Input(),Input(special=1)))}
        val groups=e.waterHistory.filter{it.cause==WaterCause.BLOCK}.groupBy{it.groupId}
        check(rebound.contactResolved&&groups.keys==setOf(851,852))
        check(groups.values.all{abs(it.sumOf{w->w.acceptedRise.toDouble()}-8.0)<.02})
        check(e.waterHistory.single{it.entityId==850}.acceptedRise==0f)
        check(abs(e.waterHistory.filter{it.cause==WaterCause.TIDE}.sumOf{it.acceptedRise.toDouble()}-35.0)<.01)
        check(abs(a.appliedSurgeRise-51f)<.05f)
        println("WATER_MIX groups="+groups.mapValues{it.value.sumOf{w->w.acceptedRise.toDouble()}}+" rebound="+e.waterHistory.single{it.entityId==850}+" applied="+a.appliedSurgeRise)
    }
    test("Sound Studio includes all item lifecycle and falling audio routes"){
        val keys=StudioRules.events(emptySet(),emptyList(),emptyList(),emptyList())
        for(item in Item.values())for(stage in ItemStage.values()){
            val key=ItemAudioRules.key(ItemEvent(1,0,1,item.ordinal,stage.ordinal,0f,0f))
            if(key!=null)check(key in keys){key}
        }
        check(listOf("dynamite_launch","dynamite_fuse","dynamite_explosion","meteor_warning","meteor_descent","meteor_impact","projectile_bounce","block_water_impact","freeze_activate","freeze_expire","gate_open","gate_close","gate_relocate").all{it in keys})
        for(k in -1 until HazardKind.values().size)for(stage in FallAudioStage.values()){val key=FallAudioRules.key(FallAudioEvent(1,1,0,k,stage.ordinal,0f));if(key!=null)check(key in keys){key}}
        println("STUDIO_LIFECYCLE keys="+StudioRules.lifecycleKeys().size)
        check(!StudioRules.safeDisable("gate_close")&&!StudioRules.safeDisable("mine_fuse")&&StudioRules.safeDisable("button_tap"))
        check(!StudioRules.selectable("turbo_activate")&&PackAudioRules.species.indices.map{StudioRules.voicePreference(it)}.distinct().size==PackAudioRules.species.size)
        check(PackAudioRules.musicIds.size==8&&"carefree" !in PackAudioRules.musicIds)
    }
    test("mirrored straight weapon forecasts use identical gate opening"){
        val e=Engine(1199);val s=e.state;s.cells.clear();s.boats[0].x=250f;s.boats[1].x=750f
        s.boats.forEach{it.water=440f}
        var cases=0
        for(time in listOf(9.7f,9.99f,10f,10.15f,10.25f,10.35f,10.4f,10.9f,11.4f,11.5f,11.7f,11.8f))for(offset in listOf(-30f,0f,30f))for(laser in listOf(true,false)){
            s.time=time;val y=MovingGate.center(time,440f,440f)+offset;val aim=(atan2(440f-FlightPhysics.PIVOT-y,250f)*180f/PI.toFloat()).coerceIn(12f,168f)
            val a=StraightAttack.trace(s,0,aim,1f,laser);val b=StraightAttack.trace(s,1,180f-aim,1f,laser)
            check(a.kind==b.kind&&abs(a.x+b.x-1000f)<.1f&&abs(a.y-b.y)<.1f){"$time $offset $laser $a $b"}
            cases++
        }
        println("GATE_STRAIGHT mirroredPairs=$cases")
    }

    test("point-blank Gate launch origin and actual Cannon Bomb Laser Shotgun Dynamite commands"){
        var cases=0
        for(side in 0..1)for(kind in listOf(-1,0,5,6,12))for(x in listOf(456f,462f,470f))for(angle0 in listOf(12f,18f,25f,40f,65f,90f))for(power in listOf(0f,1f))for(time in listOf(0f,9.99f,10.15f,10.6f,11.55f,11.79f))for(water in listOf(190f,440f)){
            val e=Engine(3101,practice=true);val s=e.state;s.cells.clear();s.time=time
            val b=s.boats[side];s.boats.forEach{it.clearItems();it.hp=100};s.debris.clear();b.x=if(side==0)x else 1000f-x;b.water=water;s.boats[1-side].water=440f
            val angle=if(side==0)angle0 else 180f-angle0
            if(kind>=0)check(b.collect(kind))
            val g=FlightPhysics.launchGeometry(side,b.x,b.water,angle,time,s.boats[0].water,s.boats[1].water)
            val predicted=Ballistics.trace(s,side,angle,power,bomb=kind==0,lightning=kind==5,shotgun=kind==6,dynamite=kind==12)
            val input=MutableList(2){Input()};input[side]=Input(fire=1,aim=angle,releaseAim=angle,power=power,bombSelected=kind==0,lightningSelected=kind==5,shotgunSelected=kind==6,dynamiteSelected=kind==12)
            e.step(FlightPhysics.DT,input);check(b.launchSerial==1)
            if(g.contact!=null){
                check(if(side==0)g.x<500f-MovingGate.CONTACT else g.x>500f+MovingGate.CONTACT)
                check(g.contact.incomingSide==side)
                if(kind==5||kind==6){val hit=checkNotNull(e.lastImpact[side]);check(hit.kind==HitKind.LOST&&hit.side==side&&predicted==hit)}
                else {val shot=s.shots.single();check(shot.dividerHits==1&&shot.owner==side&&shot.launchX==b.x&&if(side==0)shot.vx<0f&&shot.x<500f else shot.vx>0f&&shot.x>500f)}
                check(s.boats[1-side].hp==100)
            }
            if(x==470f&&angle0==12f&&power==1f&&time==10.6f&&water==440f)println("GATE031_AFTER side=$side kind=$kind geometry=$g shot=${s.shots.firstOrNull()} beam=${s.lightningArcs.lastOrNull()}")
            cases++
        }
        println("GATE031_PRODUCTION launchCases=$cases")
    }
    test("moving shutter catches a shot inside its passage and returns it to entry side"){
        for(side in 0..1){
            val p=Shot(side,if(side==0)502f else 498f,258f,if(side==0)200f else -200f,0f,1)
            val contacts=mutableListOf<GateContact>()
            FlightPhysics.advance(p,FlightPhysics.DT,10.4f,gateObserver={contacts+=it})
            check(p.dividerHits==1&&contacts.single().incomingSide==side)
            check(if(side==0)p.x<486f&&p.vx<0f else p.x>514f&&p.vx>0f)
            FlightPhysics.advance(p,FlightPhysics.DT,10.4f+FlightPhysics.DT)
            check(p.dividerHits==1)
        }
        // Legal high arcs still traverse the solid divider's top.
        val h=Shot(0,480f,10f,650f,0f,1);repeat(5){FlightPhysics.advance(h,FlightPhysics.DT,10.6f+it*FlightPhysics.DT)};check(h.x>514f&&h.dividerHits==0)
    }
    test("Practice Gate close-up resets both launch positions and enables real weapon commands"){
        val e=Engine(311,practice=true)
        repeat(2){
            check(e.startGateLaunchLab())
            check(e.state.time==10.6f&&e.state.cells.isEmpty())
            for(s in 0..1){val boat=e.state.boats[s];check(boat.x==(if(s==0)470f else 530f));check(boat.heldKinds()==listOf(0,5,6,12));check(boat.hp==100)}
            val b=e.state.boats[0];val rival=e.state.boats[1]
            e.step(FlightPhysics.DT,listOf(Input(fire=it+1,aim=12f,power=1f,releaseAim=12f,aimEpoch=b.tricks.aimEpoch,controlEpoch=b.tricks.controlEpoch),Input(aim=168f,aimEpoch=rival.tricks.aimEpoch,controlEpoch=rival.tricks.controlEpoch)))
            val shot=e.state.shots.single();check(shot.owner==0&&shot.x<486f&&shot.vx<0f&&shot.dividerHits==1)
        }
    }
    test("mirrored drag releases reach the same Gate decisions around closure"){
        fun release(aim:Float,power:Float):DragSample {
            val gesture=DragShot(100f)
            val radians=aim*PI.toFloat()/180f
            val radius=9f+power*91f
            gesture.begin(0f,0f)
            check(gesture.requestRelease(cos(radians)*radius,-sin(radians)*radius))
            gesture.present()
            return checkNotNull(gesture.consumeRelease())
        }
        val outcomes=mutableSetOf<Boolean>()
        for(time in listOf(9.94f,10.03f,10.12f,10.26f,10.40f,10.43f)){
            for(waterSurge in listOf(0f,-30f)){
                val e=Engine(32,practice=true)
                check(e.startGateClosureLab())
                val s=e.state;s.time=time
                s.boats.forEach{it.waterSurge=waterSurge}
                val commands=s.boats.mapIndexed { side,b ->
                    val shot=release(if(side==0)46f else 134f,.90f)
                    Input(fire=1,aim=shot.aim,releaseAim=shot.aim,power=shot.power,aimEpoch=b.tricks.aimEpoch,controlEpoch=b.tricks.controlEpoch)
                }
                e.step(FlightPhysics.DT,commands)
                check(s.shots.size==2)
                var blocked=false
                repeat(24){
                    if(s.shots.size==2){
                        val (left,right)=s.shots
                        check(left.dividerHits==right.dividerHits)
                        check(abs(left.x+right.x-WIDTH)<.02f&&abs(left.y-right.y)<.02f)
                        blocked=blocked||left.dividerHits>0
                    }
                    e.step(FlightPhysics.DT,commands)
                }
                outcomes+=blocked
                val trace=e.gateTrace.export()
                check(trace.contains("APERTURE")||trace.contains("BLOCK"))
                println("GATE032_CLOSURE t=$time surge=$waterSurge blocked=$blocked")
                if(waterSurge==0f&&(time==9.94f||time==10.26f))println(trace.lineSequence().filter{it.contains(" LAUNCH ")||it.contains(" BLOCK ")}.joinToString("\n"))
            }
        }
        check(outcomes==setOf(false,true))
    }
    test("actual CPU release and mirrored human drag cross or rebound together"){
        val training=Engine(31,practice=true)
        var command=Input()
        repeat(1500){
            if(command.fire==0){
                val next=training.cpu(FlightPhysics.DT,BotDifficulty.NORMAL)
                if(next.fire!=training.state.boats[1].seenFire&&next.releaseAim in 125f..157f&&next.power>.55f&&
                    !next.bombSelected&&!next.lightningSelected&&!next.shotgunSelected&&!next.dynamiteSelected)command=next
                else training.step(FlightPhysics.DT,listOf(Input(),next))
            }
        }
        check(command.fire>0)
        val expected=listOf(9.94f to " APERTURE ",10.36f to " BLOCK ")
        for((time,decision) in expected){
            val e=Engine(31,practice=true)
            check(e.startGateClosureLab())
            val s=e.state;s.time=time
            s.boats.forEach{it.water=372f}
            val human=s.boats[0];val cpu=s.boats[1]
            val aim=180f-command.releaseAim
            val gesture=DragShot(100f)
            val angle=aim*PI.toFloat()/180f;val radius=9f+91f*command.power
            gesture.begin(0f,0f)
            check(gesture.requestRelease(cos(angle)*radius,-sin(angle)*radius))
            gesture.present()
            val drag=checkNotNull(gesture.consumeRelease())
            val player=Input(move=-command.move,fire=1,aim=drag.aim,releaseAim=drag.aim,power=drag.power,aimEpoch=human.tricks.aimEpoch,controlEpoch=human.tricks.controlEpoch)
            val inputs=listOf(player,command.copy(aimEpoch=cpu.tricks.aimEpoch,controlEpoch=cpu.tricks.controlEpoch))
            e.step(FlightPhysics.DT,inputs)
            val (left,right)=s.shots
            check(left.launchTime==right.launchTime&&left.launchTime==time)
            repeat(30){
                check(abs(left.x+right.x-WIDTH)<.02f&&abs(left.y-right.y)<.02f&&left.dividerHits==right.dividerHits)
                e.step(FlightPhysics.DT,inputs)
            }
            val trace=e.gateTrace.export()
            check(trace.lineSequence().count{decision in it}==2){trace}
            println("GATE032_PLAYER_CPU $trace")
        }
    }
    test("Meteor lanes mirror and warning marks match board cover and exposed water"){
        for(x in listOf(30f,170f,250f,330f,470f)){
            val left=MeteorStrike.lanes(0,x);val right=MeteorStrike.lanes(1,1000f-x)
            check(left.indices.all{left[it]+right[it]==1000f})
            check(left.distinct().size==3&&left.all{it in 45f..455f})
        }
        val e=Engine(322,practice=true)
        check(e.equipPractice(13))
        val s=e.state;val target=s.boats[1]
        s.cells.clear()
        val roof=Cell(1,0,5,0)
        target.x=roof.x
        s.cells+=roof
        val m=Meteor(1001,1,roof.x,1000,0f)
        s.meteors+=m
        check(MeteorStrike.impactY(s,m)==MeteorStrike.contactY(roof))
        repeat(70){e.step(FlightPhysics.DT,listOf(Input(),Input()))}
        check(target.hp==100&&roof !in s.cells)
    }
    test("a returning Dynamite charge is ejected toward its last entry side"){
        val p=Shot(0,500f,258f,0f,0f,0,age=DYNAMITE_FUSE-.005f,dynamite=true,resting=true,restEntrySide=1)
        check(FlightPhysics.advanceCollision(p,FlightPhysics.DT,10.40f,emptyList(),470f,530f,440f,440f)==HitKind.DETONATED)
        check(p.owner==0&&p.x>514f&&p.dividerHits==1)
    }
    test("projectile interpolation cannot draw an old pose inside the current Gate"){
        val motion=LanMotion()
        fun snapshot(x:Float,time:Float)=State(mutableListOf(Boat(250f),Boat(750f)),mutableListOf(),shots=mutableListOf(Shot(1,x,258f,-400f,0f,0,id=12,age=time)),time=time)
        motion.observe(snapshot(501f,10.35f),1L)
        val closed=snapshot(479f,10.42f)
        motion.observe(closed,30_000_000L)
        check(motion.shotX(closed.shots.single(),30_000_000L)==479f)
        check(!MovingGate.canBlendShot(501f,479f)&&MovingGate.canBlendShot(479f,460f))
    }
    test("simple Studio browser exposes every catalog row and prioritizes selected candidate"){
        val rows=listOf(StudioEntry("duck_fall","Duck fall","Falling objects",listOf("a","b")),StudioEntry("cannon_fire","Cannon fire","Cannon",listOf("c")),StudioEntry("music:test","Track","Music",listOf("d")),StudioEntry("asset:old","Old","Legacy & reference",listOf("z")))
        check(StudioBrowserRules.categories.size==10)
        check(StudioBrowserRules.mainEntries(rows,"Weapons")==listOf(rows[1]))
        check(StudioBrowserRules.mainEntries(rows,"Advanced")==rows)
        check(StudioBrowserRules.name(rows[0])=="Rubber duck — Falling sound")
        check(StudioBrowserRules.candidates(rows[0],"b",setOf("a","b"))==listOf("b","a"))
        check(StudioBrowserRules.initial("Crates & inventory")=="Mystery crates")
    }
    test("resting Dynamite cannot detonate inside a closing shutter"){
        for(side in 0..1){
            val p=Shot(side,500f,258f,0f,0f,0,age=DYNAMITE_FUSE-.005f,dynamite=true,resting=true)
            val k=FlightPhysics.advanceCollision(p,FlightPhysics.DT,10.6f,emptyList(),470f,530f,440f,440f)
            check(k==HitKind.DETONATED&&p.dividerHits==1&&if(side==0)p.x<486f else p.x>514f)
        }
    }
    test("saved captain IDs remain stable; CPU and recommended cast use four new artwork IDs"){
        check(Captains.recommended==listOf(1,6,0,4)&&Captains.name(1)=="Boo")
        for(i in Captains.names.indices)check(Captains.saved(i,0)==i)
        check(Captains.saved(-20,1)==1&&Captains.saved(90,90)==1)
    }
    println("$passed tests passed")
}
