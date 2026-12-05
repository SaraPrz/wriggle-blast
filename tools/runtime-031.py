#!/usr/bin/env python3
"""Exercise the actual signed APK on an Android emulator. Screens are adb captures."""
import os, pathlib, re, struct, subprocess, time, xml.etree.ElementTree as ET
out=pathlib.Path("evidence");out.mkdir(exist_ok=True)
package="com.wriggleblast.game.v2preview"
def adb(*args, binary=False, timeout=60):
    return subprocess.check_output(["adb",*args],timeout=timeout,stderr=subprocess.STDOUT, text=not binary)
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
    for _ in range(3):
        try:
            adb("shell","uiautomator","dump","/sdcard/wriggle.xml")
            data=adb("shell","cat","/sdcard/wriggle.xml")
            return ET.fromstring(data)
        except (subprocess.CalledProcessError,ET.ParseError):
            time.sleep(.5)
    raise AssertionError("Native UI hierarchy unavailable")
def swipe(x,y,X,Y,ms=550):
    w,h=snap("_current")
    scale=min(w/1000,h/560)
    coords=[round((w-1000*scale)/2+x*scale),round((h-560*scale)/2+y*scale),round((w-1000*scale)/2+X*scale),round((h-560*scale)/2+Y*scale)]
    adb("shell","input","swipe",*[str(v) for v in coords],str(ms))
    time.sleep(.5)
def require_log(pattern):
    log=adb("logcat","-d","-s","WriggleAudio:I","*:S")
    (out/"audio-dispatch.txt").write_text(log)
    assert re.search(pattern,log), "Expected actual audio dispatch not observed: "+pattern
def click(label, contains=False, optional=False, scroll=False):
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
        if scroll:
            w,h=snap("_current")
            adb("shell","input","swipe",str(w//3),str(int(h*.8)),str(w//3),str(int(h*.3)),"420")
        time.sleep(.5)
    if optional:return False
    (out/"ui-missing.xml").write_text(ET.tostring(root,encoding="unicode"))
    raise AssertionError("UI control missing: "+label)
def launch():
    adb("shell","am","force-stop",package)
    # Application ID differs from Kotlin namespace. Resolve the real launcher
    # rather than treating the package suffix as a class name.
    resolved=adb("shell","cmd","package","resolve-activity","--brief","-a","android.intent.action.MAIN","-c","android.intent.category.LAUNCHER","-p",package)
    (out/"launcher-component.txt").write_text(resolved)
    components=[line.strip() for line in resolved.splitlines() if line.strip().startswith(package+"/")]
    assert len(components)==1,"No unique launcher activity: "+resolved
    component=components[0]
    for attempt in range(3):
        launched=adb("shell","am","start","-W","-n",component,timeout=90)
        with (out/"activity-launch.txt").open("a") as log:log.write(launched+"\n")
        assert "Error type" not in launched and "does not exist" not in launched,launched
        for _ in range(20):
            focus=adb("shell","dumpsys","window","windows")
            if any(package in l for l in focus.splitlines() if "mCurrentFocus" in l or "mFocusedApp" in l):
                time.sleep(1.0);return
            time.sleep(.5)
        adb("shell","input","keyevent","82")
    (out/"activity-state.txt").write_text(adb("shell","dumpsys","activity","activities"))
    snap("launch-failed")
    raise AssertionError("Application did not become focused")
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
    click("Foley previews");snap("031-foley-category")
    click("Bazooka — Fire",True,scroll=True);time.sleep(1);snap("031-foley-audition")
    require_log(r"STUDIO031 preview started resource=foley031_cannon_fire_")
    click("Stop",True);click("Like",True);click("Prefer",True)
    click("Use this sound");snap("031-foley-selected")
    click("Copy Feedback");snap("031-feedback")
    click("Back")
    launch();tap(390,523);click("Bazooka — Fire",True,scroll=True)
    assert any("Current gameplay sound" in n.get("text","") for n in ui().iter("node")),"Foley gameplay selection did not persist"
    snap("031-foley-persistence");click("Back")
    tap(858,392);snap("031-music")
    click("Play",True);time.sleep(1);snap("031-music-playing")
    click("Pause",True);click("Back")
    launch();tap(858,319);time.sleep(2);snap("031-arena")
    swipe(880,522,880,420,620);time.sleep(2)
    require_log(r"cannon_fire foley031_cannon_fire_.*PLAYED override")
    snap("031-bazooka-fired")
    tap(68,60);snap("031-practice")
    click("Dynamite",True,scroll=True);snap("031-dynamite-drill")
    swipe(880,522,880,420,620);time.sleep(.35);snap("031-dynamite-fuse")
    time.sleep(2.4);snap("031-dynamite-impact")
    tap(68,60);click("Falling objects");snap("031-falling-object-gallery")
    click("Guitar",True,scroll=True);time.sleep(.4);snap("031-guitar-falling")
    crash_check()
    (out/"status.txt").write_text("PASS: signed APK installed; menu, captain roster, Studio Foley preview, explicit save, persistence and actual Bazooka dispatch, music play/pause, practice and Dynamite drill visited. No physical audio output or subjective acceptance tested.\n")
    print("RUNTIME031 PASS")
except Exception:
    crash_check()
    (out/"status.txt").write_text("FAIL: runtime smoke failed; see job log and captured frames.\n")
    raise
