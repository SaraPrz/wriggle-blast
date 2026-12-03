#!/usr/bin/env python3
"""Build original short SFX, never music or voices. Source archives remain byte-exact."""
import array, math, pathlib, random, shutil, subprocess, hashlib
OUT=pathlib.Path("app/src/main/res/raw")
RATE=44100
CAT=pathlib.Path("app/src/main/assets/original_audio/catalog.tsv")
catalog={row.split("\t")[0]:row.split("\t")[-1].split(",") for row in CAT.read_text().splitlines() if row}
def source(key):
    return catalog[key][0] if key in catalog else key
def pcm(key,limit=1.5):
    raw=subprocess.check_output(["ffmpeg","-v","error","-i",str(OUT/(source(key)+".ogg")),"-t",str(limit),"-ac","1","-ar",str(RATE),"-f","f32le","-"])
    a=array.array("f");a.frombytes(raw);return list(a)
def output(key,signals,duration=None,rms=.15):
    n=round(duration*RATE) if duration else max(round(at*RATE)+len(a) for a,at,g in signals)
    n=min(n,round(1.6*RATE));mix=[0.0]*n
    for a,at,g in signals:
        i0=round(at*RATE)
        for i,x in enumerate(a[:max(0,n-i0)]):mix[i+i0]+=x*g
    root=math.sqrt(sum(x*x for x in mix)/n);peak=max(abs(x) for x in mix)
    scale=min(rms/max(root,1e-8),.88/max(peak,1e-8))
    a=array.array("f",(v*scale*min(1,i/110,(n-i)/440) for i,v in enumerate(mix)))
    subprocess.run(["ffmpeg","-v","error","-y","-f","f32le","-ar",str(RATE),"-ac","1","-i","pipe:0","-c:a","libvorbis","-q:a","5",str(OUT/("wb29_"+key+".ogg"))],input=a.tobytes(),check=True)
    print("SFX029",key,"duration",n/RATE,"rms",root*scale,"peak",peak*scale,flush=True)
def exact(key,group):
    src=OUT/(source(group)+".ogg");dst=OUT/("wb29_"+key+".ogg");shutil.copyfile(src,dst)
    print("SFX029 EXACT",key,src.name,hashlib.sha256(src.read_bytes()).hexdigest(),flush=True)
def layers(key,recipe,duration=None,rms=.15):
    output(key,[(pcm(k),at,g) for k,at,g in recipe],duration,rms)
def piano(f,d=.65):
    return [min(1,t/.004)*sum(math.sin(2*math.pi*f*k*(1+.0009*k*k)*t)*math.exp(-t*(4+1.5*k))/(k**1.25) for k in range(1,7)) for t in (i/RATE for i in range(round(d*RATE)))]
def pluck(f,d=.75,seed=29):
    rng=random.Random(seed);n=max(2,round(RATE/f));buf=[rng.uniform(-1,1) for _ in range(n)];a=[]
    for i in range(round(d*RATE)):
        j=i%n;v=buf[j];a.append(v*math.exp(-i/RATE*1.8));buf[j]=.996*(v+buf[(j+1)%n])*.5
    return a
def drum(f,d=.32,seed=29,noise=.35):
    rng=random.Random(seed);a=[];last=0.
    for i in range(round(d*RATE)):
        t=i/RATE;white=rng.uniform(-1,1);high=white-last*.8;last=white
        a.append(math.sin(2*math.pi*(f*t+f*.08*(1-math.exp(-t*28))))*math.exp(-t*18)+noise*high*math.exp(-t*13))
    return a
def cymbal(d=.55):
    rng=random.Random(44);last=0.;a=[]
    for i in range(round(d*RATE)):
        t=i/RATE;n=rng.uniform(-1,1);a.append((n-last)*math.exp(-t*8)*.45);last=n
    return a
def sweep(start,end,d=.32,seed=8):
    rng=random.Random(seed);a=[];phase=0.;last=0.
    for i in range(round(d*RATE)):
        t=i/RATE;f=start*(end/start)**(t/d);phase+=2*math.pi*f/RATE;n=rng.uniform(-1,1);h=n-last;last=n
        a.append((math.sin(phase)+.23*math.sin(phase*2)+.18*h)*math.exp(-t*5)*min(1,t/.018))
    return a
# Restore exact variants from the supplied source family (historical variant and preset unknown).
exact("duck_fall","rubber_duck_squeak")
exact("duck_impact","rubber_duck_squeak")
layers("duck_water",[("rubber_duck_squeak",0,.45),("small_splash",.09,.75)],.65)
for kind in ["anvil","safe"]:
    exact(kind+"_fall",kind+"_fall");exact(kind+"_impact",kind+"_impact")
    layers(kind+"_water",[(kind+"_impact",0,.8),("heavy_object_splash",.06,.55)],.8)
exact("tire_fall","tire_bounce");exact("tire_impact","tire_bounce")
layers("tire_water",[("tire_bounce",0,.8),("small_splash",.07,.6)],.55)
exact("hazard_settle","heavy_object_splash")
exact("hazard_settle_light","small_splash")
exact("block_rebound_water","small_splash")
layers("block_rebound",[("fx_1",0,.8),("fx_20",.03,.22)],.36,.12)
# Original non-composition instrument gestures; each object has its own descent and collision.
for kind in ["piano","guitar","drums"]:
    if kind=="piano":
        descent=[(piano(f),i*.105,.75) for i,f in enumerate([587.33,440,329.63])]
        impact=[(piano(f,.85),i*.022,.8) for i,f in enumerate([130.81,146.83,195.99,233.08,311.13])]
        impact.append((pcm("fx_19"),0,.65))
    elif kind=="guitar":
        descent=[(pluck(f,seed=30+i),i*.045,.8) for i,f in enumerate([329.63,246.94,196])]
        impact=[(pluck(f,seed=37+i),i*.018,.85) for i,f in enumerate([164.81,196,233.08,329.63])]
        impact.append((pcm("fx_1"),.01,.45))
    else:
        descent=[(drum(f,seed=50+i),i*.095,.85) for i,f in enumerate([155,118,86])]
        impact=[(drum(72,.43),0,.95),(drum(180,.26,seed=73),.035,.65),(cymbal(),.05,.48)]
    output(kind+"_fall",descent,.62,.14)
    output(kind+"_impact",impact,.85,.16)
    output(kind+"_water",impact+[(pcm("small_splash" if kind=="guitar" else "heavy_object_splash"),.075,.65)],.88,.15)
# Mechanical gate family timed to the .4 / 1 / .4-second movement intervals.
layers("gate_open",[("fx_10",0,.85),("fx_19",.07,.5),("fx_14",.31,.45)],.40)
layers("gate_close",[("fx_19",0,.45),("fx_1",.26,.75),("fx_10",.32,.45)],.40)
layers("gate_relocate",[("fx_19",0,.6),("fx_19",.26,.45),("fx_19",.52,.38),("fx_7",.83,.8),("fx_14",.91,.5)],1.0)
# Alternate rail-and-ratchet family uses a different set of licensed recordings,
# rather than re-normalizing candidate A. Belt-handle metal movement and muted
# wood stops align with the same authoritative gate motion intervals.
layers("gate_open_b",[("fx_14",0,.45),("fx_16",.055,.78),("fx_7",.32,.42)],.40)
layers("gate_close_b",[("fx_16",0,.66),("fx_7",.24,.5),("fx_0",.32,.62)],.40)
layers("gate_relocate_b",[("fx_16",0,.75),("fx_14",.20,.38),("fx_16",.33,.68),("fx_14",.56,.33),("fx_16",.64,.52),("fx_0",.91,.56)],1.0)
# Mine B uses real ship-explosion recording; A uses a mid-band physical hit and water transient.
layers("mine_explosion",[("fx_27",0,.9),("fx_22",.015,.65),("fx_2",.12,.55)],.82,.18)
layers("mine_explosion_b",[("bomb_explosion",0,1),("heavy_object_splash",.12,.65)],.9,.18)
output("laser_fire",[(sweep(1450,350,.27),0,1),(pcm("fx_14"),0,.35)],.32,.15)
layers("laser_fire_b",[("lightning_launch",0,1)],.5,.15)
layers("laser_cut",[("lightning_chain",0,.85),("fx_11",.035,.5)],.45,.15)
layers("laser_cut_b",[("lightning_impact",0,1)],.45,.15)
layers("freeze_activate",[("fx_11",0,.85),("fx_11",.105,.62),("fx_14",.22,.38)],.48)
output("freeze_activate_b",[(sweep(480,2200,.31),0,.6),(pcm("fx_11"),.11,.8)],.5)
layers("freeze_expire",[("fx_17",0,.85),("fx_24",.08,.65)],.4)
layers("freeze_expire_b",[("fx_11",0,.65),("small_splash",.05,.5)],.48)
output("mystery_reveal",[(pcm("fx_10"),0,.38),(piano(659.25,.25),.07,.7),(piano(880,.28),.16,.7)],.46,.13)
output("mystery_reveal_b",[(pcm("fx_7"),0,.4),(pluck(523.25,.33),.07,.85),(pluck(783.99,.35),.13,.7)],.5,.13)
layers("piranha_activate",[("small_splash",0,.8),("fx_24",.1,.65)],.48)
output("piranha_activate_b",[(pcm("fx_24"),0,.9),(sweep(270,460,.19),.08,.3)],.4)
layers("fish_contact",[("fx_1",0,.9),("fx_22",.025,.6),("small_splash",.065,.8)],.42)
layers("fish_contact_b",[("impactSoft",0,.8)] if "impactSoft" in catalog else [("fx_22",0,.9),("fx_7",.03,.5),("fx_24",.08,.7)],.47)
