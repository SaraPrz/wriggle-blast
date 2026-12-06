#!/usr/bin/env python3
"""Compare bounded Easy policy changes in temporary source copies, never the tracked game tree."""
import pathlib,sys
root=pathlib.Path(sys.argv[1]);variant=sys.argv[2]
bot=root/"TacticalBot.kt";motion=root/"ArcadeMotion.kt"
t=bot.read_text();m=motion.read_text()
def replace(s,a,b):
    if s.count(a)!=1:raise RuntimeError("Unexpected patch context: "+a)
    return s.replace(a,b)
if variant in ("attack","combined","refined","refined-relaxed","accessible","accessible-aim","middle"):
    # Leave release error, reload, physics, crate collection and shared inputs unchanged.
    # An attack is a periodic intention; a forecast may use a naturally open aperture or arc above it.
    t=replace(t,'val attack=state.time>=easyOffenseAt&&state.gateOpen&&rng.nextFloat()<.38f',
       'val attack=state.time>=easyOffenseAt && rng.nextFloat()<.55f')
    t=replace(t,'for(angle in floatArrayOf(24f,46f,68f,90f,112f,134f,156f))for(power in floatArrayOf(.42f,.62f,.80f,.98f)){',
       'for(angle in (if(attack)floatArrayOf(24f,46f,68f,90f,112f,124f,134f,145f,156f,166f)else floatArrayOf(24f,46f,68f,90f,112f,134f,156f)))for(power in floatArrayOf(.42f,.62f,.80f,.98f)){')
    t=replace(t,'attack&&f.side==0&&f.kind==HitKind.BOAT->23f','attack&&f.side==0&&f.kind==HitKind.BOAT&&state.boats[0].invuln<=f.seconds->34f')
    t=replace(t,'attack&&f.side==0&&c!=null&&c.color!=b.ammo->20f','attack&&f.side==0&&c!=null&&c.color!=b.ammo->16f')
    # Tide is real inventory spend, not a free CPU benefit. Keep an offensive cooldown.
    t=replace(t,'if(enemy.water<405f&&canUseItem(state,1,1)&&state.time>=easyOffenseAt&&rng.nextFloat()<.32f)',
       'if(enemy.water<430f&&canUseItem(state,1,1)&&state.time>=easyOffenseAt&&rng.nextFloat()<.58f)')
    t=replace(t,'canUseItem(state,1,13)&&rng.nextFloat()<.10f->13','canUseItem(state,1,13)&&state.time>=easyOffenseAt&&rng.nextFloat()<.22f->13')
if variant in ("pressure","combined","refined","refined-relaxed","accessible","accessible-aim","middle"):
    # Easy remains less defensive than Medium, but can heal and pump through normal controls.
    t=replace(t,'if(b.hp<=65&&canUseItem(state,1,2)&&rng.nextFloat()<.65f)',
       'if(b.hp<=45&&canUseItem(state,1,2)&&rng.nextFloat()<.65f)')
    t=replace(t,'if(b.water<320f&&canUseItem(state,1,3))','if(b.water<275f&&canUseItem(state,1,3))')
    # Shared symmetric descending ceiling, still slower than Medium. No passive water change.
    m=replace(m,'EASY(30f,1.2f,2.5f,150f,.40f)','EASY(30f,1.5f,3.2f,150f,.40f)')
if variant in ("refined","refined-relaxed","accessible","accessible-aim"):
    m=replace(m,'EASY(30f,1.5f,3.2f,150f,.40f)','EASY(30f,1.7f,3.6f,130f,.40f)')
if variant in ("refined-relaxed","accessible","accessible-aim"):
    t=replace(t,'val attack=state.time>=easyOffenseAt && rng.nextFloat()<.55f','val attack=state.time>=easyOffenseAt && rng.nextFloat()<.48f')
    t=replace(t,'enemy.water<430f&&canUseItem(state,1,1)&&state.time>=easyOffenseAt&&rng.nextFloat()<.58f','enemy.water<430f&&canUseItem(state,1,1)&&state.time>=easyOffenseAt&&rng.nextFloat()<.50f')
    t=replace(t,'canUseItem(state,1,13)&&state.time>=easyOffenseAt&&rng.nextFloat()<.22f->13','canUseItem(state,1,13)&&state.time>=easyOffenseAt&&rng.nextFloat()<.16f->13')
if variant=="hard-soften":
    # No extra strength. More perceptible aim/charge rhythm, modest human-scale error.
    t=replace(t,'HARD(.24f,160f,1.8f,1.25f)','HARD(.32f,145f,2.4f,1.25f)')
if variant in ("accessible","accessible-aim"):
    t=replace(t,'candidate!=null&&rng.nextFloat()<.82f','candidate!=null&&rng.nextFloat()<.66f')
    t=replace(t,'if(b.hp<=45&&canUseItem(state,1,2)&&rng.nextFloat()<.65f)','if(b.hp<=40&&canUseItem(state,1,2)&&rng.nextFloat()<.50f)')
    t=replace(t,'if(b.water<275f&&canUseItem(state,1,3))','if(b.water<245f&&canUseItem(state,1,3))')
if variant=="accessible-aim":
    t=replace(t,'(q.aim+(rng.nextFloat()*2f-1f)*6.5f)','(q.aim+(rng.nextFloat()*2f-1f)*8.5f)')
if variant=="middle":
    m=replace(m,'EASY(30f,1.5f,3.2f,150f,.40f)','EASY(30f,1.6f,3.4f,140f,.40f)')
if variant not in ("attack","pressure","combined","refined","refined-relaxed","hard-soften","accessible","accessible-aim","middle"):raise ValueError(variant)
bot.write_text(t);motion.write_text(m)
