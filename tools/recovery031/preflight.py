#!/usr/bin/env python3
"""Baseline-only live test: no Gradle build, signing secrets, or release write."""
import json,os,pathlib,re,struct,subprocess,time,xml.etree.ElementTree as ET
from foreground import foreground_status,PACKAGE,launch_report_valid,displayed_component
out=pathlib.Path("evidence");out.mkdir(exist_ok=True)
def adb(*args,binary=False,allow=False):
    p=subprocess.run(["adb",*args],capture_output=True,timeout=60)
    if p.returncode and not allow:raise RuntimeError(str(args)+": "+p.stderr.decode(errors="replace"))
    return p.stdout if binary else p.stdout.decode(errors="replace")
def frame(name):
    data=adb("exec-out","screencap","-p",binary=True);assert data.startswith(b"\x89PNG")
    (out/(name+".png")).write_bytes(data);return struct.unpack(">II",data[16:24])
def capture_state(name):
    a=adb("shell","dumpsys","activity","activities");w=adb("shell","dumpsys","window");t=adb("shell","dumpsys","activity","top");pid=adb("shell","pidof",PACKAGE,allow=True)
    for key,value in dict(activity=a,window=w,top=t,pid=pid).items():(out/(name+"-"+key+".txt")).write_text(value)
    info=foreground_status(a,w,pid,t);(out/(name+"-foreground.json")).write_text(json.dumps(info,indent=2));return info
def require_foreground(name,want=True):
    for i in range(12):
        result=capture_state(name)
        if result["ok"]==want:return result
        time.sleep(.5)
    frame(name+"-failed");raise AssertionError(str(result))
def tap(x,y):
    w,h=frame("_current");scale=min(w/1000,h/560)
    adb("shell","input","tap",str(round((w-1000*scale)/2+x*scale)),str(round((h-560*scale)/2+y*scale)));time.sleep(.6)
def native_label(label):
    for i in range(4):
        adb("shell","uiautomator","dump","/sdcard/preflight.xml",allow=True)
        data=adb("shell","cat","/sdcard/preflight.xml",allow=True)
        try:
            root=ET.fromstring(data)
            if any(label in (n.get("text",""),n.get("content-desc","")) for n in root.iter("node")):
                (out/"baseline-practice.xml").write_text(data);return
        except ET.ParseError:pass
    raise AssertionError("Practice dialog missing "+label)
try:
    apk=os.environ["WRIGGLE_BASELINE"]
    assert "Success" in adb("install",apk)
    resolved=adb("shell","cmd","package","resolve-activity","--brief","-a","android.intent.action.MAIN","-c","android.intent.category.LAUNCHER","-p",PACKAGE)
    component=next(l.strip() for l in resolved.splitlines() if l.strip().startswith(PACKAGE+"/"))
    # A cold launch can outlive am's internal wait (observed Build 113).
    # Record the launch result, but require a new first-drawn-frame event
    # AND actual foreground state before interacting with the canvas.
    def activity_log():return adb("logcat","-d","-v","brief","-s","ActivityTaskManager:I","*:S")
    before=len(activity_log().splitlines())
    result=adb("shell","am","start","-W","-n",component)
    (out/"baseline-launch.txt").write_text(result)
    assert launch_report_valid(result,component),result
    deadline=time.monotonic()+45
    while time.monotonic()<deadline:
        log="\n".join(activity_log().splitlines()[before:])
        info=capture_state("baseline-menu")
        (out/"baseline-launch-events.txt").write_text(log)
        if info["ok"] and displayed_component(log,component):break
        time.sleep(.5)
    else:
        frame("baseline-not-displayed");raise AssertionError("Cold launch never confirmed drawn and foreground: "+str(info))
    require_foreground("baseline-menu");frame("030-menu")
    adb("shell","input","keyevent","KEYCODE_HOME");require_foreground("launcher-negative",False)
    result=adb("shell","am","start","-W","-n",component);assert "Status: ok" in result
    require_foreground("baseline-return")
    tap(858,319);time.sleep(2);frame("030-arena")
    tap(68,60);native_label("Back to Practice");frame("030-practice-dialog")
    require_foreground("baseline-dialog")
    (out/"status.txt").write_text("PASS: baseline APK installed, resumed foreground positively detected, HOME rejected, relaunch verified and real native Practice dialog reached.\n")
finally:
    logs=adb("logcat","-d",allow=True);(out/"logcat.txt").write_text(logs)
    assert not re.search(r"(?:FATAL EXCEPTION[\s\S]{0,500}Process: |ANR in )"+re.escape(PACKAGE),logs),"Application crash/ANR"
