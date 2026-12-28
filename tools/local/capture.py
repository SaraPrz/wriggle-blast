#!/usr/bin/env python3
"""capture.py <apk> <outdir>: 1 to 2 min on emulator-5554 at 1280x720. Reinstalls the app. Menu, captain select, three explosive drills recorded, then a CPU match; prints per-phase perf."""
import subprocess,sys,time,struct,pathlib,re
apk,out=sys.argv[1],pathlib.Path(sys.argv[2]);out.mkdir(parents=True,exist_ok=True);P='com.wriggleblast.game.v2preview'
def adb(*a,b=False):
    r=subprocess.run(['adb','-s','emulator-5554',*a],capture_output=True,timeout=60);return r.stdout if b else r.stdout.decode(errors='replace')
def snap(n): (out/(n+'.png')).write_bytes(adb('exec-out','screencap','-p',b=True))
H=struct.unpack('>I',adb('exec-out','screencap','-p',b=True)[20:24])[0]
def px(x,y): s=min(1.28,H/560);return [str(round((1280-1000*s)/2+x*s)),str(round((H-560*s)/2+y*s))]
def tap(x,y,w=.5): adb('shell','input','tap',*px(x,y));time.sleep(w)
adb('uninstall',P);print(adb('install','-g',apk).split()[-1:]);adb('shell','wm','size','720x1280');adb('shell','wm','density','160');adb('logcat','-c')
def start(): adb('shell','am','force-stop',P);adb('shell','am','start','-W','-n',P+'/com.wriggleblast.game.MainActivity');time.sleep(2)
start();snap('menu');tap(295,458,1.6);snap('roster');tap(866,482)
tap(858,319,1.5)
rec=subprocess.Popen(['adb','-s','emulator-5554','shell','screenrecord','--time-limit','28','--bit-rate','12000000','/sdcard/fx.mp4']);t0=time.time()
for name,(x,y) in dict(bomb=(225,.271),dynamite=(1060,.729),shotgun=(225,.577),shield=(640,.423)).items():
    tap(68,60,.9);adb('shell','input','tap',str(x),str(int(y*H)));time.sleep(.8)
    print(name,round(time.time()-t0,1));adb('shell','input','swipe',*px(880,522),*px(850,420),'700');snap(name)
    time.sleep(1.2 if name!='dynamite' else 2.2)
rec.wait();adb('pull','/sdcard/fx.mp4',str(out/'fx.mp4'))
start();tap(755,225,5);snap('cpu');time.sleep(9)
L=adb('logcat','-d');(out/'logcat.txt').write_text(L)
print('\n'.join(l.split('mode=')[1] for l in L.splitlines() if 'WrigglePerf' in l));print('crash' if 'FATAL' in L else 'no crash',set(re.findall(r'HarborAssets: .*|slow play.*|dropped sample.*',L)))
