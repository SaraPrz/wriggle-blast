#!/usr/bin/env python3
"""Original deterministic audio. No sampled or third-party music."""
import math, random, wave, array, tempfile, pathlib, subprocess
R=22050
OUT=pathlib.Path("app/src/main/res/raw")
OUT.mkdir(parents=True,exist_ok=True)
TAU=2*math.pi
def note(dst,start,dur,midi,gain=.2):
    f=440*2**((midi-69)/12);start=int(start*R)
    for k in range(min(int(dur*R),len(dst)-start)):
        t=k/R;env=min(1,t/.009)*math.exp(-t*5)*min(1,(dur-t)/.045)
        dst[start+k]+=gain*env*(math.sin(TAU*f*t)+.23*math.sin(TAU*f*2*t)+.08*math.sin(TAU*f*3*t))
def noise(dst,start,dur,gain,lo=1200,seed=1):
    rng=random.Random(seed);smooth=0;start=int(start*R)
    for k in range(min(int(dur*R),len(dst)-start)):
        t=k/R;smooth+=(rng.uniform(-1,1)-smooth)*min(.9,TAU*lo/R)
        dst[start+k]+=gain*smooth*math.exp(-t*7)*min(1,t/.008)*min(1,(dur-t)/.035)
def sweep(dst,start,dur,f0,f1,gain):
    start=int(start*R);phase=0
    for k in range(min(int(dur*R),len(dst)-start)):
        t=k/R;phase+=TAU*(f0+(f1-f0)*t/dur)/R
        dst[start+k]+=gain*math.sin(phase)*math.exp(-t*4)*min(1,t/.01)*min(1,(dur-t)/.035)
def encode(dst,name):
    peak=max(abs(x) for x in dst) or 1;gain=min(.82/peak,1.8)
    with tempfile.TemporaryDirectory() as tmp:
        src=pathlib.Path(tmp)/"source.wav"
        with wave.open(str(src),"wb") as w:
            w.setparams((1,2,R,0,"NONE","not compressed"))
            w.writeframes(array.array("h",(int(max(-1,min(1,x*gain))*32767) for x in dst)).tobytes())
        target=OUT/(name+".ogg")
        subprocess.run(["ffmpeg","-v","error","-y","-i",str(src),"-c:a","libvorbis","-q:a","5",str(target)],check=True)
        subprocess.run(["ffmpeg","-v","error","-i",str(target),"-f","null","-"],check=True)
        assert target.stat().st_size>1000
for i in range(27):
    dur=1.45 if i in (5,9) else .85 if i in (4,15,23,24,25,26) else .48
    dst=[0.0]*int(dur*R)
    if i in (0,4,18,22,13,1):
        sweep(dst,0,dur*.85,210 if i in (0,18) else 140,45,.53);noise(dst,0,dur*.75,.47,1500,i)
    elif i in (2,15,24,25):
        noise(dst,0,dur*.95,.52,2500,i)
        for j in range(4):sweep(dst,j*.055,.22,220+j*45,440+j*60,.12)
    elif i in (5,9,3,8,11,16,26,17):
        tones={5:[67,71,74,79],9:[72,69,65,60],3:[72,76,79],8:[60,67,72],11:[76,79,84],16:[65,69,74],26:[60,67,76],17:[72,67]}[i]
        for j,n in enumerate(tones):note(dst,j*(.16 if i in (5,9) else .07),min(.45,dur-j*.07),n,.28)
    elif i in (19,21,23,20):
        sweep(dst,0,dur*.9,500 if i==21 else 280,115 if i!=20 else 510,.33);noise(dst,0,dur*.55,.18,850,i)
    else:
        note(dst,0,.24,60+i%7,.22);noise(dst,0,.13,.12,1800,i)
    if i==23:
        dst=[0.0]*int(1.95*R);sweep(dst,0,.24,420,210,.32);note(dst,.10,.26,64,.18);noise(dst,.35,.8,.24,480,23);sweep(dst,.45,.95,115,52,.21);noise(dst,1.45,.48,.44,1700,24)
    elif i==24:
        dst=[0.0]*int(.72*R);noise(dst,0,.32,.28,1500,24)
        for j in range(5):sweep(dst,j*.09,.20,250+j*43,510+j*50,.16)
        note(dst,.46,.24,48,.15)
    encode(dst,"original_"+str(i))
beat=60/106;length=64*beat;dst=[0.0]*int(length*R)
chords=[(48,55,60,64),(45,52,57,60),(41,48,53,57),(43,50,55,59)]
melody=[72,76,79,76,74,72,67,69,72,74,76,72,69,67,65,67]
for bar in range(16):
    ch=chords[bar%4];t=bar*4*beat
    for j in range(4):
        note(dst,t+j*beat,.8*beat,ch[0]+(12 if j==2 else 0),.15)
        note(dst,t+(j+.5)*beat,.40*beat,ch[1+j%3],.10)
        noise(dst,t+j*beat,.10,.08,700 if j%2==0 else 3000,bar*4+j)
        note(dst,t+j*beat+.10*beat,.76*beat,melody[(bar*3+j)%len(melody)],.16)
for i in range(350):
    dst[i]*=i/350;dst[-1-i]*=i/350
encode(dst,"harbor_theme_3")
print("Verified 27 original effects and original Little Captains music")
