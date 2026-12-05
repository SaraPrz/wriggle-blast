#!/usr/bin/env python3
"""Targeted candidates from already licensed materials; metadata for the exact packaged catalog."""
import array, math, pathlib, subprocess, concurrent.futures
OUT=pathlib.Path("app/src/main/res/raw")
RATE=44100
def pcm(key):
    raw=subprocess.check_output(["ffmpeg","-v","error","-i",str(OUT/(key+".ogg")),"-t","2","-ac","1","-ar",str(RATE),"-f","f32le","-"])
    a=array.array("f");a.frombytes(raw);return a
def make(key,recipe,duration,rms=.15):
    n=round(duration*RATE);mix=[0.0]*n
    for name,start,gain in recipe:
        at=round(start*RATE)
        for i,v in enumerate(pcm(name)[:n-at]):mix[at+i]+=v*gain
    peak=max(abs(v) for v in mix);level=math.sqrt(sum(v*v for v in mix)/n)
    scale=min(rms/max(level,1e-8),.86/max(peak,1e-8))
    a=array.array("f",(v*scale*min(1,i/100,(n-i)/400) for i,v in enumerate(mix)))
    subprocess.run(["ffmpeg","-v","error","-y","-f","f32le","-ar",str(RATE),"-ac","1","-i","pipe:0","-c:a","libvorbis","-q:a","5",str(OUT/("wb30_"+key+".ogg"))],input=a.tobytes(),check=True)
# Use original supplied mechanical families as alternatives; recorded metal-latch/handle materials.
for key,recipe,duration in [
 ("gate_open",[("fx_10",0,.8),("fx_16",.06,1),("fx_14",.32,.8)],.40),
 ("gate_close",[("fx_16",0,.8),("fx_14",.24,.8),("fx_10",.32,1)],.40),
 ("gate_relocate",[("fx_16",0,.9),("fx_14",.12,.5),("fx_16",.28,.85),("fx_14",.48,.65),("fx_16",.58,.8),("fx_10",.92,.8)],1.0),
 ("freeze_activate",[("fx_11",0,1),("fx_11",.08,.7),("fx_11",.19,.7)],.48),
 ("freeze_expire",[("fx_11",0,1),("fx_11",.09,.75),("fx_24",.21,.35)],.50),
 ("mystery_collection",[("alt_3",0,.8),("fx_7",.06,.5)],.32),
 ("mystery_open",[("fx_10",0,.7),("fx_14",.09,.45)],.25),
 ("mystery_reveal",[("original_3",0,.75),("fx_26",.08,.5)],.55),
 ("snatch_activate",[("fx_20",0,.7),("fx_14",.08,.55)],.35),
 ("snatch_transfer",[("alt_3",0,.7),("fx_10",.13,.6)],.4),
 ("snatch_rejected",[("fx_6",0,.7),("fx_14",.08,.3)],.22),
 ("shield_activate",[("fx_16",0,.8),("fx_11",.07,.6)],.48),
 ("heal_activate",[("fx_26",0,1),("fx_24",.14,.3)],.55),
 ("reverse_activate",[("fx_20",0,1),("fx_20",.14,.55)],.42),
 ("piranha_activate",[("fx_24",0,.8),("fx_2",.08,.65)],.52),
 ("fish_contact",[("fx_0",0,.85),("fx_24",.07,.65)],.38),
 ("dynamite_launch",[("fx_18",0,.85),("fx_19",.10,.4)],.35),
 ("dynamite_fuse",[("fx_14",0,.55),("fx_14",.23,.7),("fx_14",.46,.85)],.74),
 ("dynamite_explosion",[("fx_4",0,.9),("fx_22",.12,.6),("fx_11",.27,.25)],.65),
 ("meteor_warning",[("fx_19",0,.6),("fx_21",.14,.6)],.55),
 ("meteor_descent",[("fx_19",0,.85),("fx_20",.12,.3)],.55),
 ("meteor_impact",[("fx_22",0,.9),("fx_4",.05,.5)],.48)]:
    make(key,recipe,duration)
# No longer package the removed track even if a cached checkout contains it.
(OUT/"harbor_theme_2.ogg").unlink(missing_ok=True)
def metadata(path):
    duration=float(subprocess.check_output(["ffprobe","-v","error","-show_entries","format=duration","-of","default=nw=1:nk=1",str(path)],text=True).strip())
    raw=subprocess.check_output(["ffmpeg","-v","error","-i",str(path),"-t","10","-ac","1","-ar","8000","-f","s16le","-"])
    samples=array.array("h");samples.frombytes(raw)
    rms=math.sqrt(sum(x*x for x in samples)/max(1,len(samples)))/32768
    assert duration>0 and rms>0,(path,duration,rms)
    return f"{path.stem}\t{duration:.5f}\t{rms:.7f}"
files=sorted(OUT.glob("*.ogg"))
with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:rows=list(pool.map(metadata,files))
path=pathlib.Path("app/src/main/assets/studio030/catalog.tsv");path.parent.mkdir(parents=True,exist_ok=True);path.write_text("\n".join(rows)+"\n")
import os
path.with_name("build.txt").write_text(os.environ.get("GITHUB_RUN_NUMBER","local")+"\n")
print("STUDIO030 packaged previewable assets",len(rows))
