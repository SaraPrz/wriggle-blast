#!/usr/bin/env python3
"""Exercise the actual signed APK on an Android emulator. Screens are adb captures."""
import os, pathlib, re, struct, subprocess, time, xml.etree.ElementTree as ET
out=pathlib.Path("evidence");out.mkdir(exist_ok=True)
package="com.wriggleblast.game.v2preview"
def adb(*args, binary=False):
    return subprocess.check_output(["adb",*args],timeout=45,stderr=subprocess.STDOUT, text=not binary)
def snap(name):
    b=adb("exec-out","screencap","-p",binary=True)
    assert b.startswith(b"\x89PNG"),"invalid screenshot"
    (out/(name+".png")).write_bytes(b)
    return struct.unpack(">II",b[16:24])
def tap(x,y):
    w,h=snap("_current")
    scale=min(w/1000,h/560)
    adb("shell","input","tap",str(round((w-1000*scale)/2+x*scale)),str(round((h-560*scale)/2+y*scale)))
    time.sleep(.8)
def ui():
    adb("shell","uiautomator","dump","/sdcard/wriggle.xml")
    data=adb("shell","cat","/sdcard/wriggle.xml")
    return ET.fromstring(data)
def click(label, contains=False, optional=False):
    for attempt in range(3):
        root=ui()
        for n in root.iter("node"):
            vals=[n.get("text",""),n.get("content-desc","")]
            if any((label.lower() in v.lower()) if contains else (v==label) for v in vals):
                x,y,X,Y=map(int,re.findall(r"\d+",n.attrib["bounds"]))
                if X<=x or Y<=y:continue
                adb("shell","input","tap",str((x+X)//2),str((y+Y)//2))
                time.sleep(.8)
                return True
        time.sleep(.5)
    if optional:return False
    (out/"ui-missing.xml").write_text(ET.tostring(root,encoding="unicode"))
    raise AssertionError("UI control missing: "+label)
def launch():
    adb("shell","am","force-stop",package)
    adb("shell","am","start","-W","-n",package+"/.MainActivity")
    time.sleep(2)
def crash_check():
    log=adb("logcat","-d","-t","3000")
    (out/"logcat.txt").write_text(log)
    assert not re.search(r"FATAL EXCEPTION[\s\S]{0,400}Process: "+re.escape(package),log),"App runtime exception"
try:
    baseline=os.environ.get("WRIGGLE_BASELINE")
    if baseline and pathlib.Path(baseline).exists():
        adb("install",baseline)
        launch();snap("030-menu");tap(858,319);snap("030-arena")
        adb("shell","am","force-stop",package)
    adb("install","-r","wriggle-blast-v2.apk")
    adb("logcat","-c")
    launch();snap("031-menu")
    tap(295,458);snap("031-captains")
    tap(129,195);tap(866,480)
    tap(390,523);snap("031-studio")
    click("Play",True);time.sleep(1);snap("031-audition")
    click("Stop",True);click("Like",True,True)
    click("Prefer",True,True)
    click("Copy Feedback");snap("031-feedback")
    click("Back");tap(858,392);snap("031-music")
    click("Play",True,True);time.sleep(1);snap("031-music-playing")
    adb("shell","input","keyevent","4");time.sleep(.8)
    launch();tap(858,319);snap("031-arena")
    tap(68,60);snap("031-practice")
    click("Dynamite",True);snap("031-dynamite-drill")
    crash_check()
    (out/"status.txt").write_text("PASS: signed APK installed; menu, captain roster, Studio playback/feedback, music screen, practice and Dynamite drill visited. No physical audio output or subjective acceptance tested.\n")
    print("RUNTIME031 PASS")
except Exception:
    crash_check()
    (out/"status.txt").write_text("FAIL: runtime smoke failed; see job log and captured frames.\n")
    raise
