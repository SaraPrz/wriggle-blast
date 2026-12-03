#!/usr/bin/env python3
"""Build-time-only licensed audio packaging. Fails if any source is unavailable or invalid."""
import pathlib, subprocess, tempfile, hashlib, concurrent.futures
from urllib.parse import quote
OUT=pathlib.Path("app/src/main/res/raw")
OUT.mkdir(parents=True,exist_ok=True)
K="https://raw.githubusercontent.com/Mcamento8/open-game-sfx-index/34bbe8b525b5ceff3804915ea745532af11f6055/audio/"
SEA="https://opengameart.org/sites/default/files/"
def ken(path): return K+quote(path,safe="/")
# (source, duration ceiling, optional lower-frequency equalization)
sources=[
(SEA+"cannon_fire_1.ogg", .44, 5000),
(ken("impact-sounds/impactWood_medium_001.ogg"), .35, 5500),
(SEA+"cannon_miss_1.ogg", .80, 6500),
(ken("rpg-audio/handleCoins2.ogg"), .65, 6000),
(SEA+"cannon_hit_ship_short.ogg", 1.10, 4500),
(ken("music-jingles/jingles_PIZZI05.ogg"), 2.5, 8000),
(ken("ui-audio/click2.ogg"), .18, 6000),
(ken("impact-sounds/impactWood_light_002.ogg"), .22, 4500),
(ken("music-jingles/jingles_PIZZI01.ogg"), 1.25, 8000),
(ken("music-jingles/jingles_PIZZI12.ogg"), 2.5, 8000),
(ken("rpg-audio/metalLatch.ogg"), .30, 5500),
(ken("impact-sounds/impactGlass_medium_002.ogg"), .60, 6500),
(ken("rpg-audio/creak2.ogg"), .50, 4500),
(ken("impact-sounds/impactSoft_heavy_001.ogg"), .40, 4500),
(ken("rpg-audio/metalClick.ogg"), .20, 5000),
(SEA+"cannon_miss_1.ogg", 1.3, 3800),
(ken("rpg-audio/beltHandle2.ogg"), .75, 5500),
(ken("impact-sounds/impactGlass_light_001.ogg"), .35, 6000),
(SEA+"cannon_fire_1.ogg", .65, 3200),
(ken("impact-sounds/impactPlank_medium_001.ogg"), .65, 5000),
]
sources.extend([(SEA+"boing.flac",.55,4600),(SEA+"bloop.mp3",.38,4800),(ken("impact-sounds/impactSoft_heavy_003.ogg"),.48,3800),(ken("rpg-audio/creak3.ogg"),.65,4800),(SEA+"bloop.mp3",.65,4000),(SEA+"bloop.mp3",.5,4400),(ken("music-jingles/jingles_PIZZI03.ogg"),.7,5800)])
# Replace several overly sharp or repetitive samples with softer material cues.
sources[0]=(ken("impact-sounds/impactWood_heavy_003.ogg"),.32,5200)
sources[3]=(ken("music-jingles/jingles_PIZZI07.ogg"),.6,6500)
sources[11]=(ken("impact-sounds/impactGlass_medium_004.ogg"),.48,5600)
sources[19]=(ken("impact-sounds/impactWood_heavy_002.ogg"),.52,3300)
# Selectively softer material/jingle samples rather than another whole synthesized set.
sources[4]=(ken("impact-sounds/impactSoft_heavy_003.ogg"),.48,2800)
sources[13]=(SEA+"bloop.mp3",.38,3500)
sources[17]=(ken("impact-sounds/impactWood_light_003.ogg"),.26,3000)
MUSIC="https://raw.githubusercontent.com/Prixeree/docuforge-assets/af1ecb7a85c0b5d4dfd1af3ebe80bd75cca800b1/music/"
music=[SEA+"pirate_ship_in_game.ogg",MUSIC+"kevin-macleod-faster-does-it.mp3",MUSIC+"kevin-macleod-carefree.mp3"]
alternates={
0:(ken("impact-sounds/impactSoft_heavy_002.ogg"),.30,4800),
1:(ken("impact-sounds/impactWood_light_003.ogg"),.25,4200),
2:(SEA+"cannon_miss_1.ogg",.72,4000),
3:(ken("rpg-audio/handleCoins.ogg"),.46,6200),
4:(ken("impact-sounds/impactSoft_heavy_003.ogg"),.48,2800),
7:(ken("impact-sounds/impactWood_light_004.ogg"),.18,3500),
11:(ken("music-jingles/jingles_PIZZI07.ogg"),.44,4300),
13:(SEA+"bloop.mp3",.40,4500),
17:(ken("impact-sounds/impactGeneric_light_003.ogg"),.26,4200),
18:(ken("impact-sounds/impactWood_heavy_003.ogg"),.42,3000),
19:(ken("impact-sounds/impactPlank_medium_003.ogg"),.50,4000),
}
def run(args): subprocess.run(args,check=True)
def fetch(url,path):
    run(["curl","-fL","--retry","2","--connect-timeout","12","--max-time","60","-sS",url,"-o",str(path)])
    print("SOURCE",url,hashlib.sha256(path.read_bytes()).hexdigest(),flush=True)
def build(job):
    name,i,(url,duration,cutoff)=job
    with tempfile.TemporaryDirectory() as tmp:
        f=pathlib.Path(tmp)/"source"
        fetch(url,f)
        filt=f"lowpass=f={cutoff},loudnorm=I=-20:TP=-3:LRA=8,afade=t=out:st={max(.03,duration-.09):.3f}:d=0.090"
        if i in (15,18) or (name.startswith("alt") and i in (0,4)): filt="aresample=44100,asetrate=36000,aresample=44100,"+filt
        run(["ffmpeg","-v","error","-y","-i",str(f),"-t",str(duration),"-af",filt,"-ac","1","-ar","44100","-c:a","libvorbis","-q:a","4",str(OUT/f"{name}.ogg")])
        run(["ffmpeg","-v","error","-i",str(OUT/f"{name}.ogg"),"-f","null","-"])
with concurrent.futures.ThreadPoolExecutor(max_workers=5) as pool:
    list(pool.map(build,[(f"fx_{i}",i,v) for i,v in enumerate(sources)]+[(f"alt_{i}",i,v) for i,v in alternates.items()]))
for i,url in enumerate(music):
    with tempfile.TemporaryDirectory() as tmp:
        f=pathlib.Path(tmp)/"music"
        fetch(url,f)
        out=OUT/f"harbor_theme_{i}.ogg"
        run(["ffmpeg","-v","error","-y","-i",str(f),"-af","loudnorm=I=-22:TP=-3:LRA=10","-c:a","libvorbis","-q:a","5",str(out)])
        run(["ffmpeg","-v","error","-i",str(out),"-f","null","-"])
assert all((OUT/f"fx_{i}.ogg").stat().st_size>1000 for i in range(len(sources)))
print("Verified "+str(len(sources)+len(alternates))+" effects and "+str(len(music))+" music tracks: "+str(sum(p.stat().st_size for p in OUT.glob("*.ogg")))+" bytes")

run(["python3","tools/original-audio.py"])

# Jazz additions: original recordings from the author, with a Wikimedia archive fallback.
jazz=[
 ("https://incompetech.com/music/royalty-free/mp3-royaltyfree/NoGoodLayabout.mp3","https://upload.wikimedia.org/wikipedia/commons/5/56/No_Good_Layabout_%28ISRC_USUAN1100131%29.mp3"),
 ("https://incompetech.com/music/royalty-free/mp3-royaltyfree/Hot%20Swing.mp3","https://upload.wikimedia.org/wikipedia/commons/f/f6/Hot_Swing_%28ISRC_USUAN1100202%29.mp3")
]
for i,(primary,backup) in enumerate(jazz,4):
    with tempfile.TemporaryDirectory() as tmp:
        f=pathlib.Path(tmp)/"jazz.mp3"
        out=OUT/f"harbor_theme_{i}.ogg"
        try:
            fetch(primary,f)
            run(["ffmpeg","-v","error","-y","-i",str(f),"-af","loudnorm=I=-22:TP=-3:LRA=10","-c:a","libvorbis","-q:a","4",str(out)])
        except subprocess.CalledProcessError:
            fetch(backup,f)
            run(["ffmpeg","-v","error","-y","-i",str(f),"-af","loudnorm=I=-22:TP=-3:LRA=10","-c:a","libvorbis","-q:a","4",str(out)])
        run(["ffmpeg","-v","error","-i",str(out),"-f","null","-"])
        assert out.stat().st_size>10000
print("Verified two additional licensed jazz recordings")

# v0.26 targeted material-cue edits, from already licensed packaged CC0 recordings.
# Neither supplied ZIP nor its generator is modified or executed.
import array, math, sys
POLISH_026={"laser_fire":[["fx_14",0,0.65,1.08],["fx_11",28,0.36,1.14]],"laser_cut":[["fx_11",0,0.8,1.08],["fx_17",50,0.3,1.12]],"shotgun_fire":[["fx_18",0,0.9,1.14],["fx_14",0,0.35,0.92]],"shotgun_hit":[["fx_22",0,0.8,1.08],["fx_19",35,0.35,1.08]],"piranha_activate":[["fx_21",0,1,1.12]],"mine_activate":[["fx_10",0,0.85,0.92],["fx_2",80,0.3,1.1]],"reverse_activate":[["fx_20",0,1,0.92],["fx_14",95,0.35,1.04]],"freeze_activate":[["fx_11",0,0.8,0.86],["fx_14",70,0.25,0.86]],"turbo_activate":[["fx_15",0,0.8,1.14],["fx_14",0,0.3,1.12]],"shield_activate":[["fx_16",0,0.8,1.08],["fx_21",40,0.35,1.14]],"shield_absorb":[["fx_11",0,0.7,0.88],["fx_22",0,0.5,1.1]],"shield_break":[["fx_11",0,0.8,1.14],["fx_19",45,0.4,1.12]],"shield_expire":[["fx_10",0,1,1.14]],"block_match_small":[["fx_11",0,1,1.12]],"block_match_medium":[["fx_11",0,0.8,1.02],["fx_11",55,0.35,1.14]],"block_match_large":[["fx_11",0,0.8,0.94],["fx_11",48,0.55,1.06],["fx_11",110,0.33,1.14]],"sink_creak":[["fx_23",0,1,0.9]],"sink_splash":[["fx_2",0,0.8,0.94],["fx_24",120,0.32,1]],"sink_bubbles":[["fx_24",0,0.8,0.9],["fx_24",140,0.4,1.1]],"gate":[["fx_12",0,1,1]]}
for key,layers in POLISH_026.items():
    mixed=[]
    for source,delay,gain,rate in layers:
        raw=subprocess.check_output(["ffmpeg","-v","error","-i",str(OUT/(source+".ogg")),"-af",f"asetrate={int(44100*rate)},aresample=44100","-ac","1","-ar","44100","-f","f32le","-"])
        pcm=array.array("f");pcm.frombytes(raw)
        if sys.byteorder!="little":pcm.byteswap()
        offset=round(delay*44.1)
        if len(mixed)<offset+len(pcm):mixed.extend([0.0]*(offset+len(pcm)-len(mixed)))
        for i,sample in enumerate(pcm):mixed[offset+i]+=sample*gain
    mixed=mixed[:int(44100*1.35)]
    rms=math.sqrt(sum(x*x for x in mixed)/len(mixed));peak=max(abs(x) for x in mixed)
    scale=min((.135 if key=="gate" else .11)/max(rms,1e-8),.86/max(peak,1e-8))
    data=array.array("f",(x*scale*min(1.0,(len(mixed)-i)/441.0) for i,x in enumerate(mixed)))
    if sys.byteorder!="little":data.byteswap()
    subprocess.run(["ffmpeg","-v","error","-y","-f","f32le","-ar","44100","-ac","1","-i","pipe:0","-c:a","libvorbis","-q:a","5",str(OUT/("wb26_"+key+".ogg"))],input=data.tobytes(),check=True)
    print("POLISH026",key,"layers",layers,"duration",len(mixed)/44100,"rms",rms*scale,"peak",peak*scale,flush=True)
