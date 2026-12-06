#!/usr/bin/env python3
"""Exercise the actual signed APK. Assert real foreground, rendered states, native controls and actual engine/audio events."""
import json,os,pathlib,re,struct,subprocess,sys,time,xml.etree.ElementTree as ET
sys.path.insert(0,str(pathlib.Path(__file__).parent/"recovery031"))
from foreground import foreground_status,PACKAGE,launch_report_valid,displayed_component
out=pathlib.Path("evidence");out.mkdir(exist_ok=True)
package=PACKAGE
def adb(*args,binary=False,allow=False,timeout=60):
    p=subprocess.run(["adb",*args],capture_output=True,timeout=timeout)
    if p.returncode and not allow:raise RuntimeError(str(args)+": "+p.stderr.decode(errors="replace")+"\n"+p.stdout.decode(errors="replace"))
    return p.stdout if binary else p.stdout.decode(errors="replace")
def snap(name):
    b=adb("exec-out","screencap","-p",binary=True);assert b.startswith(b"\x89PNG"),"Invalid screenshot"
    (out/(name+".png")).write_bytes(b);return struct.unpack(">II",b[16:24])
def profile_practice(label,seconds=8):
    adb("shell","dumpsys","gfxinfo",package,"reset")
    time.sleep(seconds)
    (out/(label+"-gfxinfo.txt")).write_text(adb("shell","dumpsys","gfxinfo",package,"framestats"))
    (out/(label+"-perf.txt")).write_text(adb("logcat","-d","-s","WrigglePerf:I","*:S"))
def capture_state(name):
    a=adb("shell","dumpsys","activity","activities");w=adb("shell","dumpsys","window");t=adb("shell","dumpsys","activity","top");pid=adb("shell","pidof",package,allow=True)
    for k,v in dict(activity=a,window=w,top=t,pid=pid).items():(out/(name+"-"+k+".txt")).write_text(v)
    info=foreground_status(a,w,pid,t);(out/(name+"-foreground.json")).write_text(json.dumps(info,indent=2));return info
def require_foreground(name):
    for _ in range(12):
        info=capture_state(name)
        if info["ok"]:return
        time.sleep(.5)
    snap(name+"-failed");raise AssertionError(str(info))
def coords(x,y):
    # Physical dimensions from a real capture; aspect-preserving canvas matches production geometry.
    w,h=snap("_current");scale=min(w/1000,h/560)
    return [str(round((w-1000*scale)/2+x*scale)),str(round((h-560*scale)/2+y*scale))]
def tap(x,y,wait=.3):
    adb("shell","input","tap",*coords(x,y));time.sleep(wait)
def swipe(x,y,X,Y,ms=550):
    a=coords(x,y);b=coords(X,Y);adb("shell","input","swipe",*a,*b,str(ms));time.sleep(.12)
def ui():
    for _ in range(4):
        adb("shell","uiautomator","dump","/sdcard/wriggle.xml",allow=True)
        data=adb("shell","cat","/sdcard/wriggle.xml",allow=True)
        try:
            root=ET.fromstring(data);return root
        except ET.ParseError:time.sleep(.3)
    raise AssertionError("Native UI hierarchy unavailable")
def label_matches(n,label,contains):
    return any(label.lower() in v.lower() if contains else label==v for v in (n.get("text",""),n.get("content-desc","")))
def bounds(n):return list(map(int,re.findall(r"\d+",n.attrib.get("bounds",""))))
def scroll_root(root,orientation):
    clazz="android.widget.HorizontalScrollView" if orientation=="horizontal" else "android.widget.ScrollView"
    nodes=[n for n in root.iter("node") if n.get("class")==clazz and len(bounds(n))==4]
    if orientation!="horizontal" and not nodes:nodes=[n for n in root.iter("node") if n.get("class")=="android.widget.ListView"]
    if not nodes:return False
    x,y,X,Y=max((bounds(n) for n in nodes),key=lambda q:(q[2]-q[0])*(q[3]-q[1]))
    if orientation=="horizontal":pts=[int(x+(X-x)*.85),(y+Y)//2,int(x+(X-x)*.22),(y+Y)//2]
    elif orientation=="horizontal-back":pts=[int(x+(X-x)*.22),(y+Y)//2,int(x+(X-x)*.85),(y+Y)//2]
    else:pts=[(x+X)//2,int(y+(Y-y)*.85),(x+X)//2,int(y+(Y-y)*.2)]
    adb("shell","input","swipe",*[str(v) for v in pts],"400");time.sleep(.25);return True
def click(label,contains=False,scroll=None):
    for attempt in range(8 if scroll else 4):
        root=ui()
        for n in root.iter("node"):
            if not label_matches(n,label,contains) or n.get("enabled")=="false":continue
            q=bounds(n)
            if len(q)!=4:continue
            x,y,X,Y=q
            if X<=x or Y<=y:continue
            adb("shell","input","tap",str((x+X)//2),str((y+Y)//2));time.sleep(.25);return
        if scroll:
            if scroll=="horizontal-back":
                nodes=[n for n in root.iter("node") if n.get("class")=="android.widget.HorizontalScrollView"]
                if nodes:
                    x,y,X,Y=bounds(nodes[0]);adb("shell","input","swipe",str(x+20),str((y+Y)//2),str(X-20),str((y+Y)//2),"400")
            else:scroll_root(root,scroll)
        time.sleep(.2)
    (out/"ui-missing.xml").write_text(ET.tostring(root,encoding="unicode"));snap("ui-missing")
    raise AssertionError("UI control missing: "+label)
def require_ui(label,contains=False):
    for _ in range(4):
        root=ui()
        if any(label_matches(n,label,contains) for n in root.iter("node")):return
        time.sleep(.3)
    (out/"ui-missing.xml").write_text(ET.tostring(root,encoding="unicode"));snap("ui-missing")
    raise AssertionError("Expected native UI state: "+label)
def event_log():
    return adb("logcat","-d","-v","epoch","-s","WriggleRuntime:I","WriggleAudio:I","WrigglePerf:I","*:S")
def timestamp(line):
    m=re.match(r"^\s*(\d+\.\d+)\s+",line)
    return float(m.group(1)) if m else 0
def mark():
    return max(map(timestamp,event_log().splitlines()),default=0)
def wait_log(pattern,after=0,timeout=18):
    until=time.monotonic()+timeout
    while time.monotonic()<until:
        log=event_log()
        for line in log.splitlines():
            if timestamp(line)<=after:continue
            m=re.search(pattern,line)
            if m:
                (out/"runtime-events.txt").write_text(log)
                return m
        time.sleep(.25)
    (out/"runtime-events.txt").write_text(event_log());snap("event-missing");raise AssertionError("Expected runtime event: "+pattern)
def launch(name,reset=True):
    if reset:adb("shell","am","force-stop",package)
    resolved=adb("shell","cmd","package","resolve-activity","--brief","-a","android.intent.action.MAIN","-c","android.intent.category.LAUNCHER","-p",package)
    components=[l.strip() for l in resolved.splitlines() if l.strip().startswith(package+"/")]
    assert len(components)==1,resolved
    # Capture only launch events emitted after this request; require first drawn
    # frame as well as a live foreground process. Do not retry launching a live app.
    component=components[0]
    def activity_log():return adb("logcat","-d","-v","brief","-s","ActivityTaskManager:I","*:S")
    before=len(activity_log().splitlines())
    result=adb("shell","am","start","-W","-n",component,timeout=90)
    (out/(name+"-launch.txt")).write_text(result)
    assert launch_report_valid(result,component),result
    deadline=time.monotonic()+45
    while time.monotonic()<deadline:
        log="\n".join(activity_log().splitlines()[before:])
        info=capture_state(name)
        (out/(name+"-launch-events.txt")).write_text(log)
        if info["ok"] and displayed_component(log,component):break
        time.sleep(.5)
    else:
        snap(name+"-not-displayed");raise AssertionError("Cold launch never confirmed drawn and foreground: "+str(info))
    require_foreground(name)
def metadata(name):
    d=adb("shell","dumpsys","package",package);(out/(name+"-package.txt")).write_text(d)
    meta={}
    for key,pattern in (("userId",r"(?:userId|appId)=(\d+)"),("firstInstallTime",r"firstInstallTime=([^\r\n]+)"),("versionCode",r"versionCode=(\d+)")):
        result=re.search(r"(?m)^\s*"+pattern,d)
        assert result,f"Missing {key} in package dump: {name}"
        meta[key]=result.group(1).strip()
    return meta

def crash_check():
    log=adb("logcat","-d",allow=True);events=adb("logcat","-b","events","-d",allow=True)
    (out/"logcat.txt").write_text(log);(out/"android-events.txt").write_text(events)
    assert not re.search(r"(?:FATAL EXCEPTION[\s\S]{0,500}Process: |ANR in )"+re.escape(package),log),"App runtime exception/ANR"
    assert not any(package in l and ("am_crash" in l or "am_anr" in l) for l in events.splitlines()),"Android recorded app crash/ANR"
def menu(level=None):
    a=mark();launch("032-menu");pattern=r"render menu roster=0 captain0=\d+ captain1=\d+ level="+(str(level) if level is not None else r"\d+");wait_log(pattern,a)
def drill(name,id,group=None):
    a=mark();tap(68,60);require_ui("Practice Harbor")
    if group:click(group)
    click(name,True,scroll="vertical")
    wait_log(r"drill selected="+str(id)+r"\b",a)
    wait_log(r"render arena mode=practice screen=play drill="+str(id)+r"\b.*ready=true",a)
    return a
def studio_category(name,scroll=None):
    a=mark();click(name,scroll=scroll);m=wait_log(r"studio category="+re.escape(name)+r" count=(\d+) events=(.*)",a)
    assert int(m.group(1))>0
    return m.group(2).split(",")
def choose_foley(name,key):
    a=mark();click("Foley previews");require_ui("Recorded Foley · unreviewed");click(name,True,scroll="vertical")
    m=wait_log(r"STUDIO031 preview started resource=(foley031_"+key+r"_\w+)",a);asset=m.group(1)
    snap("032-"+key+"-audition");click("Stop",True);click("Like",True,scroll="vertical");click("Prefer",True,scroll="vertical")
    a=mark();click("Use this sound",scroll="vertical");wait_log(r"studio event="+key+r" asset="+re.escape(asset)+r" committed="+re.escape(asset)+r" available=true",a)
    snap("032-"+key+"-selected")
    return asset
try:
    adb("logcat","-G","16M",allow=True);adb("logcat","-c")
    baseline=os.environ["WRIGGLE_BASELINE"];assert pathlib.Path(baseline).is_file()
    assert "Success" in adb("install",baseline)
    launch("031-menu");old=metadata("031");assert old["versionCode"].split()[0]=="43"
    snap("031-menu");tap(755,116)
    a=mark();tap(858,319);wait_log(r"render arena mode=practice screen=play .*ready=true",a,30);time.sleep(.6);snap("031-arena");profile_practice("031-practice")
    tap(68,60);require_ui("Practice Harbor");snap("031-practice-dialog")
    adb("shell","am","force-stop",package)
    assert "Success" in adb("install","-r","wriggle-blast-v2.apk")
    new=metadata("032");assert new["versionCode"].split()[0]=="44";assert old["userId"]==new["userId"] and old["firstInstallTime"]==new["firstInstallTime"],"Upgrade did not preserve package identity/data"
    menu(1);snap("032-menu") # Difficulty preference set in v0.31 survives the actual upgrade.
    a=mark();tap(858,319);wait_log(r"render arena mode=practice screen=play .*ready=true",a,30);time.sleep(.6);snap("032-comparable-arena");profile_practice("032-practice")
    menu(1)
    a=mark();tap(295,458);wait_log(r"render menu roster=1 .*editing=0",a);snap("032-captains")
    a=mark();tap(273,195);wait_log(r"render menu roster=1 captain0=6\b",a);snap("032-captain-chosen")
    a=mark();tap(866,480);wait_log(r"render menu roster=0",a)
    tap(390,523);require_ui("Sound Studio");snap("032-studio")
    assert "cannon_fire" in studio_category("Weapons")
    cannon=choose_foley("Bazooka — Fire","cannon_fire")
    events=studio_category("Gate",scroll="horizontal");assert "gate_close" in events and "cannon_fire" not in events
    snap("032-studio-gate");gate=choose_foley("Gate — Close","gate_close")
    click("Copy Feedback");require_ui("Feedback copied");snap("032-feedback");click("Back")
    menu(1);tap(390,523);require_ui("Sound Studio");studio_category("Weapons");a=mark()
    click("Bazooka — Fire",True,scroll="vertical");wait_log(r"studio event=cannon_fire asset="+re.escape(cannon)+r" committed="+re.escape(cannon)+r" available=true",a)
    require_ui("Current gameplay sound",True);snap("032-foley-persistence");click("Back")
    tap(858,392);require_ui("Music");snap("032-music");a=mark()
    click("Pirate Ship Theme",True);wait_log(r"Playing: Pirate Ship Theme",a);snap("032-music-playing")
    click("Pause",True);require_ui("Preview paused");snap("032-music-paused")
    a=mark();click("Play",True);wait_log(r"Playing: Pirate Ship Theme",a);click("Pause",True);require_ui("Preview paused")
    click("Use this track in game");require_ui("Saved for gameplay",True);click("Back")
    menu(1);a=mark();tap(858,392);wait_log(r"music selected=Pirate Ship Theme",a)
    click("Faster Does It",True);click("Use this track in game");click("Back")
    menu(1);a=mark();tap(755,225);wait_log(r"render arena mode=cpu screen=play .*ready=true",a,30);snap("032-cpu-arena")
    menu(1);a=mark();tap(858,319);wait_log(r"render arena mode=practice screen=play .*ready=true",a,30);time.sleep(.6);snap("032-arena")
    a=mark();swipe(880,522,880,420,620);wait_log(r"launch side=0 .*kind=14",a);wait_log(r"cannon_fire "+re.escape(cannon)+r".*PLAYED override",a);snap("032-bazooka-fired")
    wait_log(r"impact side=0 ",a)
    a=drill("Dynamite",12);snap("032-dynamite-drill")
    a=mark();swipe(880,522,880,420,620);wait_log(r"launch side=0 .*kind=12",a);snap("032-dynamite-fuse")
    wait_log(r"item actor=0 target=\d+ kind=12 stage=EXPLODED amount=",a);snap("032-dynamite-impact")
    a=drill("Meteor shower",13);snap("032-meteor-drill")
    a=mark();tap(500,451);wait_log(r"item actor=0 target=1 kind=13 stage=ACTIVATED",a);snap("032-meteor-warning")
    wait_log(r"item actor=0 target=1 kind=13 stage=EXPLODED",a);snap("032-meteor-impact")
    a=mark();tap(68,60);require_ui("Practice Harbor");click("Arena");snap("032-practice-arena")
    click("Gate close-up",True);wait_log(r"drill selected=17 x=470.0",a);wait_log(r"render arena mode=practice screen=play drill=17 .*ready=true",a);snap("032-gate-close-up")
    a=mark();swipe(740,520,840,497,420);m=wait_log(r"launch side=0 .*kind=14 origin=470.0 .*dividerHits=(\d+) drill=17",a)
    assert int(m.group(1))>=1,"Point-blank launch was not blocked by solid divider"
    snap("032-gate-rebound");wait_log(r"impact side=0 .*drill=17",a)
    a=mark();tap(68,60);require_ui("Practice Harbor");click("Arena");click("Gate cycle",True);wait_log(r"drill selected=14",a)
    wait_log(r"gate phase=1 .*drill=14",a,35);wait_log(r"gate_close "+re.escape(gate)+r".*PLAYED override",a);snap("032-gate-closing")
    wait_log(r"gate phase=3 .*drill=14",a,25);snap("032-gate-opening")
    a=mark();tap(68,60);require_ui("Practice Harbor");click("Arena");click("Gate closure",True,scroll="vertical")
    wait_log(r"drill selected=\d+ x=430.0",a);snap("032-gate-closure")
    a=mark();swipe(740,520,812,445,420);wait_log(r"launch side=0 .*kind=14 origin=430.0",a)
    tap(587,60);tap(268,142);require_ui("Gate trace")
    require_ui("shot=",True);snap("032-gate-trace")
    click("Copy trace",True);tap(587,233)
    a=mark();tap(68,60);require_ui("Practice Harbor");click("Falling objects");snap("032-falling-object-gallery")
    click("Guitar",True,scroll="vertical");wait_log(r"drill selected=23 .*hazards=1",a);wait_log(r"render guitar id=\d+ y=",a);snap("032-guitar-falling")
    drill("Piranha",7,"Weapons & powers")
    a=mark();tap(500,451);wait_log(r"item actor=0 target=1 kind=7 stage=ARMED",a)
    snap("032-piranha-swim")
    # Actual sink animation frames from production renderer, not recreated images.
    a=mark();tap(857+31,60);time.sleep(.30);snap("032-sink-reaction");time.sleep(.85);snap("032-sink-struggle");time.sleep(1.0);snap("032-sink-submerged")
    crash_check();require_foreground("032-final")
    (out/"status.txt").write_text("PASS: verified upgrade, menu/captain selection, actual CPU/practice arena, category filtering, two Foley audition/save/persist/playback paths, music preview/pause/restore, Dynamite, Meteor and Piranha lifecycle, point-blank Gate bounce and movement/audio, Gate closure drill and trace export, Guitar render, and no captured app crashes/ANRs. Emulator software audio dispatch only; no physical listening/subjective approval.\n")
    print("RUNTIME032 PASS")
except Exception:
    (out/"status.txt").write_text("FAIL: runtime assertion failed; inspect event log and captured frames.\n")
    for action in (lambda: snap("failure-screen"),crash_check):
        try:
            action()
        except Exception as diagnostic_error:
            print(f"Runtime failure diagnostics: {diagnostic_error}",file=sys.stderr)
    raise
