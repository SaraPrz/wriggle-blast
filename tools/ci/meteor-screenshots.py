#!/usr/bin/env python3
"""Isolated candidate-APK Meteor telegraph screenshots after integrated runtime validation."""
import json
import pathlib
import re
import struct
import subprocess
import sys
import time

ROOT = pathlib.Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools" / "recovery031"))
from foreground import foreground_status, PACKAGE  # noqa: E402

OUT = ROOT / "evidence" / "meteor"
OUT.mkdir(parents=True, exist_ok=True)


def adb(*args, binary=False, allow=False, timeout=60):
    proc = subprocess.run(["adb", *args], capture_output=True, timeout=timeout)
    if proc.returncode and not allow:
        raise RuntimeError(
            str(args) + ": " + proc.stderr.decode(errors="replace") + "\n" + proc.stdout.decode(errors="replace")
        )
    return proc.stdout if binary else proc.stdout.decode(errors="replace")


def snap(name):
    data = adb("exec-out", "screencap", "-p", binary=True)
    assert data.startswith(b"\x89PNG"), "Invalid screenshot"
    (OUT / (name + ".png")).write_bytes(data)
    return struct.unpack(">II", data[16:24])


def event_log():
    return adb("logcat", "-d", "-v", "brief", "-s", "WriggleRuntime:I", "WriggleAudio:I", "WrigglePerf:I", "*:S")


def mark():
    return len(event_log().splitlines())


def wait_log(pattern, after, timeout):
    until = time.monotonic() + timeout
    while time.monotonic() < until:
        lines = event_log().splitlines()
        for line in lines[after:]:
            if re.search(pattern, line):
                return
        time.sleep(.25)
    (OUT / "runtime-events.txt").write_text(event_log())
    snap("event-missing")
    raise AssertionError("Expected runtime event: " + pattern)


def require_foreground(name):
    for _ in range(12):
        activity = adb("shell", "dumpsys", "activity", "activities")
        window = adb("shell", "dumpsys", "window")
        top = adb("shell", "dumpsys", "activity", "top")
        pid = adb("shell", "pidof", PACKAGE, allow=True)
        info = foreground_status(activity, window, pid, top)
        (OUT / (name + "-foreground.json")).write_text(json.dumps(info, indent=2))
        if info["ok"]:
            return
        time.sleep(.5)
    snap(name + "-failed")
    raise AssertionError(str(info))


def crash_check():
    log = adb("logcat", "-d", allow=True)
    events = adb("logcat", "-b", "events", "-d", allow=True)
    (OUT / "logcat.txt").write_text(log)
    (OUT / "android-events.txt").write_text(events)
    assert not re.search(r"(?:FATAL EXCEPTION[\s\S]{0,500}Process: |ANR in )" + re.escape(PACKAGE), log)
    assert not any(PACKAGE in line and ("am_crash" in line or "am_anr" in line) for line in events.splitlines())


def activity_component():
    resolved = adb(
        "shell", "cmd", "package", "resolve-activity", "--brief",
        "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", "-p", PACKAGE,
    )
    components = [line.strip() for line in resolved.splitlines() if line.strip().startswith(PACKAGE + "/")]
    assert len(components) == 1, resolved
    return components[0]


def launch_scene(scene):
    adb("shell", "am", "force-stop", PACKAGE)
    before = mark()
    result = adb(
        "shell", "am", "start", "-W", "-n", activity_component(), "--es", "wriggle_screenshot_scene", scene,
        timeout=90,
    )
    (OUT / (scene + "-launch.txt")).write_text(result)
    wait_log("screenshot scene=" + re.escape(scene), before, 45)
    wait_log(r"render arena mode=practice screen=play", before, 45)
    require_foreground(scene)
    return before


def capture(scene, name):
    launch_scene(scene)
    time.sleep(.35)
    snap(name)
    assert (OUT / (name + ".png")).read_bytes().startswith(b"\x89PNG"), "Invalid PNG for " + name


def main():
    assert adb("get-serialno").strip() == "emulator-5554", "CI emulator only"
    capture("meteor_uncovered", "meteor-uncovered")
    capture("meteor_covered", "meteor-covered")
    capture("meteor_multiple", "meteor-multiple")
    before = launch_scene("meteor_dynamic")
    snap("meteor-dynamic-before")
    before_png = (OUT / "meteor-dynamic-before.png").read_bytes()
    wait_log(r"item actor=0 target=1 kind=13 stage=EXPLODED", before, 45)
    time.sleep(.25)
    snap("meteor-dynamic-after")
    after_png = (OUT / "meteor-dynamic-after.png").read_bytes()
    assert before_png.startswith(b"\x89PNG") and after_png.startswith(b"\x89PNG")
    assert before_png != after_png, "Dynamic cover removal did not change the rendered frame"
    crash_check()
    require_foreground("meteor-final")
    (OUT / "status.txt").write_text(
        "PASS: Meteor telegraph screenshots captured: uncovered, covered, dynamic cover removal, multiple simultaneous warnings.\n"
    )
    print("METEOR_SCREENSHOTS PASS")


if __name__ == "__main__":
    main()
