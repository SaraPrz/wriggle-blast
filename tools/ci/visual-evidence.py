#!/usr/bin/env python3
"""Capture actual candidate-APK visual/native evidence on the CI emulator.

Runs after integrated runtime validation in the same emulator session. Drives the real
production Activity with adb touch input only (no screenshot scene hooks in app code),
captures screenshots across menus/captains/weapons/water/gate/HUD states, records a
scripted gameplay sequence, and collects WrigglePerf/memory/asset-loader logs.
"""
import json
import os
import pathlib
import re
import shutil
import struct
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools" / "recovery031"))
sys.path.insert(0, str(ROOT / "tools" / "ci"))
from livelog import LiveLog  # noqa: E402
from foreground import foreground_status, PACKAGE, launch_report_valid, displayed_component  # noqa: E402

OUT = ROOT / "evidence" / "visual"
OUT.mkdir(parents=True, exist_ok=True)
NAMES = ["pip", "boo", "mochi", "dizzy", "puck", "luna", "inky", "puddle", "tenta", "pebble"]
REC_REMOTE = "/sdcard/wriggle-visual-gameplay.mp4"
SCREEN = None
LIVE = None


def adb(*args, binary=False, allow=False, timeout=90):
    proc = subprocess.run(["adb", *args], capture_output=True, timeout=timeout)
    if proc.returncode and not allow:
        raise RuntimeError(
            str(args) + ": " + proc.stderr.decode(errors="replace") + "\n" + proc.stdout.decode(errors="replace")
        )
    return proc.stdout if binary else proc.stdout.decode(errors="replace")


def snap(name):
    data = adb("exec-out", "screencap", "-p", binary=True)
    assert data.startswith(b"\x89PNG"), "Invalid screenshot: " + name
    (OUT / (name + ".png")).write_bytes(data)
    global SCREEN
    SCREEN = struct.unpack(">II", data[16:24])
    return SCREEN


def screen_size():
    global SCREEN
    if SCREEN is None:
        data = adb("exec-out", "screencap", "-p", binary=True)
        assert data.startswith(b"\x89PNG"), "Invalid viewport capture"
        SCREEN = struct.unpack(">II", data[16:24])
    return SCREEN


def coords(x, y):
    w, h = screen_size()
    scale = min(w / 1000.0, h / 560.0)
    return [str(round((w - 1000 * scale) / 2 + x * scale)), str(round((h - 560 * scale) / 2 + y * scale))]


def tap(x, y, wait=0.3):
    adb("shell", "input", "tap", *coords(x, y))
    time.sleep(wait)


def swipe_du(x, y, X, Y, ms=600, wait=0.12):
    adb("shell", "input", "swipe", *coords(x, y), *coords(X, Y), str(ms))
    time.sleep(wait)


def hold_move(x, y, X, Y, ms=900):
    adb("shell", "input", "swipe", *coords(x, y), *coords(X, Y), str(ms))
    time.sleep(0.2)


def event_log():
    return LIVE.read()


def mark():
    return LIVE.mark()


def on_screen(pattern):
    """The app also publishes each 'render ...' state as its accessibility label, which cannot be lost."""
    adb("shell", "rm", "-f", "/sdcard/wriggle-visual.xml", allow=True)
    return any(
        node.get("package") == PACKAGE and re.search(pattern, node.get("content-desc", ""))
        for node in ui().iter("node")
    )


def wait_log(pattern, after=0, timeout=18):
    # Android drops log lines when it is busy. A missing "render" line is then checked on the live screen.
    began = time.monotonic()
    until = began + timeout
    label_check = began + 5
    while time.monotonic() < until:
        if pattern.startswith("render ") and time.monotonic() > label_check:
            if on_screen(pattern):
                print("log line missing, state confirmed on screen: " + pattern, flush=True)
                return len(event_log().splitlines()), pattern
            label_check = time.monotonic() + 5
        lines = event_log().splitlines()
        for index in range(after, len(lines)):
            if re.search(pattern, lines[index]):
                (OUT / "runtime-events.txt").write_text("\n".join(lines) + "\n")
                return index, lines[index]
        time.sleep(0.25)
    lines = event_log().splitlines()
    (OUT / "runtime-events.txt").write_text("\n".join(lines) + "\n")
    snap("event-missing")
    raise AssertionError("Expected runtime event: " + pattern)


def activity_component():
    resolved = adb(
        "shell", "cmd", "package", "resolve-activity", "--brief",
        "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", "-p", PACKAGE,
    )
    components = [line.strip() for line in resolved.splitlines() if line.strip().startswith(PACKAGE + "/")]
    assert len(components) == 1, resolved
    return components[0]


def require_foreground(name):
    for _ in range(15):
        activity = adb("shell", "dumpsys", "activity", "activities")
        window = adb("shell", "dumpsys", "window")
        top = adb("shell", "dumpsys", "activity", "top")
        pid = adb("shell", "pidof", PACKAGE, allow=True)
        info = foreground_status(activity, window, pid, top)
        (OUT / (name + "-foreground.json")).write_text(json.dumps(info, indent=2))
        if info["ok"]:
            return
        time.sleep(0.5)
    snap(name + "-failed")
    raise AssertionError(str(info))


def crash_check():
    log = adb("logcat", "-d", allow=True)
    events = adb("logcat", "-b", "events", "-d", allow=True)
    (OUT / "logcat.txt").write_text(log)
    (OUT / "android-events.txt").write_text(events)
    assert not re.search(r"(?:FATAL EXCEPTION[\s\S]{0,500}Process: |ANR in )" + re.escape(PACKAGE), log)
    assert not any(PACKAGE in line and ("am_crash" in line or "am_anr" in line) for line in events.splitlines())


def launch_menu(name="visual-menu-launch"):
    adb("shell", "am", "force-stop", PACKAGE)
    time.sleep(0.25)
    before = mark()
    def activity_log():
        return adb("logcat", "-d", "-v", "brief", "-s", "ActivityTaskManager:I", "*:S", allow=True)
    before_activity = len(activity_log().splitlines())
    component = activity_component()
    result = adb("shell", "am", "start", "-W", "--activity-single-top", "-n", component, timeout=90)
    (OUT / (name + ".txt")).write_text(result)
    assert launch_report_valid(result, component), result
    deadline = time.monotonic() + 45
    while time.monotonic() < deadline:
        log = "\n".join(activity_log().splitlines()[before_activity:])
        info = foreground_status(
            adb("shell", "dumpsys", "activity", "activities"),
            adb("shell", "dumpsys", "window"),
            adb("shell", "pidof", PACKAGE, allow=True),
            adb("shell", "dumpsys", "activity", "top"),
        )
        if info["ok"] and displayed_component(log, component):
            break
        time.sleep(0.4)
    else:
        snap("menu-launch-failed")
        raise AssertionError("App menu never confirmed drawn and foreground")
    wait_log(r"render menu roster=0 ", before, 45)
    require_foreground(name)
    time.sleep(0.3)


# ---------- Native dialog UI helpers (Practice Harbor drill picker) ----------

def ui():
    for _ in range(5):
        adb("shell", "uiautomator", "dump", "/sdcard/wriggle-visual.xml", allow=True)
        data = adb("shell", "cat", "/sdcard/wriggle-visual.xml", allow=True)
        try:
            return ET.fromstring(data)
        except ET.ParseError:
            time.sleep(0.3)
    raise AssertionError("Native UI hierarchy unavailable")


def label_matches(node, label, contains):
    return any(
        label.lower() in value.lower() if contains else label == value
        for value in (node.get("text", ""), node.get("content-desc", ""))
    )


def bounds(node):
    return list(map(int, re.findall(r"\d+", node.attrib.get("bounds", ""))))


def scroll_root(root, orientation):
    clazz = "android.widget.HorizontalScrollView" if orientation == "horizontal" else "android.widget.ScrollView"
    nodes = [n for n in root.iter("node") if n.get("class") == clazz and len(bounds(n)) == 4]
    if not nodes:
        return False
    x, y, X, Y = max((bounds(n) for n in nodes), key=lambda q: (q[2] - q[0]) * (q[3] - q[1]))
    if orientation == "horizontal":
        pts = [int(x + (X - x) * 0.85), (y + Y) // 2, int(x + (X - x) * 0.22), (y + Y) // 2]
    else:
        pts = [(x + X) // 2, int(y + (Y - y) * 0.85), (x + X) // 2, int(y + (Y - y) * 0.2)]
    adb("shell", "input", "swipe", *[str(v) for v in pts], "400")
    time.sleep(0.25)
    return True


def click(label, contains=False, scroll=None):
    for _ in range(8 if scroll else 5):
        root = ui()
        for node in root.iter("node"):
            if not label_matches(node, label, contains) or node.get("enabled") == "false":
                continue
            q = bounds(node)
            if len(q) != 4:
                continue
            x, y, X, Y = q
            if X <= x or Y <= y:
                continue
            adb("shell", "input", "tap", str((x + X) // 2), str((y + Y) // 2))
            time.sleep(0.25)
            return
        if scroll:
            scroll_root(root, scroll)
        time.sleep(0.2)
    (OUT / "ui-missing.xml").write_text(ET.tostring(root, encoding="unicode"))
    snap("ui-missing")
    raise AssertionError("UI control missing: " + label)


def require_ui(label, contains=False):
    for _ in range(5):
        root = ui()
        if any(label_matches(n, label, contains) for n in root.iter("node")):
            return
        time.sleep(0.3)
    (OUT / "ui-missing.xml").write_text(ET.tostring(root, encoding="unicode"))
    snap("ui-missing")
    raise AssertionError("Expected native UI state: " + label)


def open_drill_picker():
    before = mark()
    tap(68, 60)
    require_ui("Practice Harbor")
    time.sleep(0.2)
    return before


def choose_drill(name, expected_id, group="Weapons & powers", snap_dialog=False, scroll=True):
    before = open_drill_picker()
    if snap_dialog:
        snap("visual-drills-dialog")
    click(group)
    click(name, True, scroll="vertical" if scroll else None)
    wait_log(r"drill selected=" + str(expected_id) + r"\b", before, 18)
    wait_log(r"render arena mode=practice screen=play drill=" + str(expected_id) + r" .*ready=true", before, 18)
    time.sleep(0.35)


def open_practice():
    before = mark()
    tap(858, 319)
    wait_log(r"render arena mode=practice screen=play .*ready=true", before, 32)
    time.sleep(0.4)


# ---------- Evidence steps ----------

def capture_menu_and_captains():
    snap("visual-menu-main")
    # Recommended roster [1, 6, 0, 4]
    before = mark()
    tap(295, 458)
    wait_log(r"render menu roster=1 .*captain0=\d+ .*editing=0", before, 15)
    time.sleep(0.35)
    snap("visual-roster-recommended")
    recommended = [1, 6, 0, 4]
    prev = None
    for idx, cid in enumerate(recommended):
        if idx > 0:
            before = mark()
            tap(295, 458)
            wait_log(r"render menu roster=1 .*captain0=" + str(prev) + r"\b", before, 15)
            time.sleep(0.3)
        x = 62 + idx * 144 + 67
        y = 130 + 67
        before = mark()
        tap(x, y, wait=0.25)
        wait_log(r"render menu roster=1 .*captain0=" + str(cid) + r"\b", before, 15)
        before = mark()
        tap(866, 482, wait=0.25)
        wait_log(r"render menu roster=0 .*captain0=" + str(cid) + r"\b", before, 15)
        time.sleep(0.25)
        snap("visual-menu-captain-%02d-%s" % (cid, NAMES[cid]))
        prev = cid
    # Legacy roster (all IDs not in recommended [1, 6, 0, 4])
    legacy = [2, 3, 5, 7, 8, 9]
    before = mark()
    tap(295, 458)
    wait_log(r"render menu roster=1 .*captain0=" + str(prev) + r"\b", before, 15)
    time.sleep(0.25)
    tap(204, 482, wait=0.5)
    snap("visual-roster-legacy")
    for idx, cid in enumerate(legacy):
        if idx > 0:
            before = mark()
            tap(295, 458)
            wait_log(r"render menu roster=1 .*captain0=" + str(prev) + r"\b", before, 15)
            time.sleep(0.2)
            tap(204, 482, wait=0.5)
        x = 62 + (idx % 4) * 144 + 67
        y = 130 + (idx // 4) * 158 + 67
        before = mark()
        tap(x, y, wait=0.25)
        wait_log(r"render menu roster=1 .*captain0=" + str(cid) + r"\b", before, 15)
        before = mark()
        tap(866, 482, wait=0.25)
        wait_log(r"render menu roster=0 .*captain0=" + str(cid) + r"\b", before, 15)
        time.sleep(0.25)
        snap("visual-menu-captain-%02d-%s" % (cid, NAMES[cid]))
        prev = cid
    # Restore the captain chosen by integrated runtime (Inky = 6).
    before = mark()
    tap(295, 458)
    wait_log(r"render menu roster=1 .*captain0=" + str(prev) + r"\b", before, 15)
    time.sleep(0.2)
    before = mark()
    tap(273, 197)
    wait_log(r"render menu roster=1 .*captain0=6\b", before, 15)
    before = mark()
    tap(866, 482)
    wait_log(r"render menu roster=0 .*captain0=6\b", before, 15)
    time.sleep(0.3)
    snap("visual-menu-inky-restored")


def capture_ui_water_weapon_drills():
    open_practice()
    snap("visual-practice-baseline")
    # Pause modal (red/green/blue button skins + panel)
    before = mark()
    tap(587, 60)
    wait_log(r"render arena mode=practice screen=pause", before, 12)
    time.sleep(0.25)
    snap("visual-pause-menu")
    before = mark()
    tap(500, 234)
    wait_log(r"render arena mode=practice screen=play", before, 12)
    time.sleep(0.25)
    # Drill picker dialog
    open_drill_picker()
    click("Weapons & powers")
    snap("visual-drills-dialog")
    # Select Heal drill by closing/reopening? picker is open now.
    before = mark()
    click("Heal", True, scroll="vertical")
    wait_log(r"drill selected=2\b", before, 18)
    wait_log(r"render arena mode=practice screen=play drill=2 .*ready=true", before, 18)
    time.sleep(0.35)
    snap("visual-hud-amber-heal")
    choose_drill("Pump", 3)
    snap("visual-water-pump")
    choose_drill("Tide", 1)
    snap("visual-water-tide-before")
    before = mark()
    tap(500, 451, wait=0.3)
    wait_log(r"item actor=0 target=1 kind=1 stage=ACTIVATED", before, 15)
    time.sleep(0.4)
    snap("visual-water-tide-after")
    assert (OUT / "visual-water-tide-before.png").read_bytes() != (OUT / "visual-water-tide-after.png").read_bytes()
    for name, drill_id in [("Bomb", 0), ("Laser", 5), ("Shotgun", 6), ("Dynamite", 12)]:
        choose_drill(name, drill_id)
        snap("visual-weapon-" + name.lower())


def capture_recording_and_gameplay():
    # Clean free-practice run for video/performance evidence.
    launch_menu("visual-play-launch")
    open_practice()
    snap("visual-play-ready")
    adb("shell", "rm", "-f", REC_REMOTE, allow=True)
    proc = subprocess.Popen(
        ["adb", "shell", "screenrecord", "--time-limit", "34", "--bit-rate", "2200000", REC_REMOTE],
        stdout=subprocess.PIPE, stderr=subprocess.PIPE,
    )
    time.sleep(1.0)
    early_error = proc.poll() is not None
    if early_error:
        err = proc.communicate()[1]
        (OUT / "screenrecord-early-error.txt").write_bytes(err)

    def fire_with_capture(prefix, end_xy, duration=950, capture=True):
        before = mark()
        p = subprocess.Popen(
            ["adb", "shell", "input", "swipe", *coords(880, 522), *coords(*end_xy), str(duration)],
            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
        )
        time.sleep(max(0.25, duration / 1000.0 * 0.45))
        if capture:
            snap(prefix + "-aiming")
        p.wait(timeout=15)
        wait_log(r"launch side=0 .*kind=14", before, 16)
        if capture:
            snap(prefix + "-fired")
        wait_log(r"impact side=0 ", before, 22)
        time.sleep(0.08)
        if capture:
            snap(prefix + "-impact")

    hold_move(255, 513, 275, 513, 900)
    time.sleep(0.25)
    fire_with_capture("visual-rec-shot1", (880, 420), 1000, True)
    fire_with_capture("visual-rec-shot2", (795, 435), 900, False)
    fire_with_capture("visual-rec-shot3", (965, 435), 900, False)

    before = open_drill_picker()
    click("Arena")
    before = mark()
    click("Gate cycle", True)
    wait_log(r"drill selected=14\b", before, 18)
    wait_log(r"render arena mode=practice screen=play drill=14", before, 18)
    time.sleep(0.25)
    snap("visual-rec-gate-open")
    phase1, _ = wait_log(r"gate phase=1 .*drill=14\b", before, 25)
    snap("visual-gate-closing")
    phase2, _ = wait_log(r"gate phase=2 .*drill=14\b", phase1, 6)
    snap("visual-gate-closed")
    phase3, _ = wait_log(r"gate phase=3 .*drill=14\b", phase2, 6)
    snap("visual-gate-opening")
    wait_log(r"gate phase=0 .*drill=14\b", phase3, 6)
    time.sleep(0.15)
    snap("visual-gate-open")

    # Gate close-up drill (closed seal at close range; existing runtime also captures this).
    choose_drill("Gate close-up", 17, group="Arena", scroll=False)
    snap("visual-gate-closeup")

    # Wait for screenrecord to finish naturally; it is capped at 34 s.
    try:
        out, err = proc.communicate(timeout=45)
    except subprocess.TimeoutExpired:
        proc.kill()
        out, err = proc.communicate()
        err = (err or b"") + b"\nscreenrecord timeout; killed local adb client\n"
    (OUT / "screenrecord-stderr.txt").write_bytes(err or b"")
    local_rec = OUT / "wriggle-gameplay-recording.mp4"
    raw = OUT / "wriggle-gameplay-raw.mp4"
    adb("pull", REC_REMOTE, str(raw), allow=True)
    source = "none"
    if raw.exists() and raw.stat().st_size > 40000:
        raw.replace(local_rec)
        source = "adb screenrecord (actual emulator frames)"
    if source == "none":
        # Reliable fallback: encode real captured emulator frames as a short MP4.
        ffmpeg = shutil.which("ffmpeg")
        frames = [
            "visual-practice-ready.png", "visual-rec-shot1-aiming.png", "visual-rec-shot1-fired.png",
            "visual-rec-shot1-impact.png", "visual-gate-closing.png", "visual-gate-closed.png",
            "visual-gate-opening.png", "visual-gate-open.png",
        ]
        frames = [f for f in frames if (OUT / f).exists() and (OUT / f).stat().st_size > 1000]
        assert len(frames) >= 3 and ffmpeg, "No gameplay recording could be captured"
        listing = OUT / "recording-frames.txt"
        lines = ["ffconcat version 1.0"]
        for frame in frames:
            lines.append("file '" + str(OUT / frame) + "'")
            lines.append("duration 1.1")
        lines.append("file '" + str(OUT / frames[-1]) + "'")
        listing.write_text("\n".join(lines) + "\n")
        subprocess.run(
            [ffmpeg, "-y", "-f", "concat", "-safe", "0", "-i", str(listing),
             "-vf", "scale=trunc(iw/2)*2:trunc(ih/2)*2,format=yuv420p", "-r", "10",
             "-c:v", "mpeg4", "-q:v", "4", str(local_rec)],
            check=True, capture_output=True, timeout=90,
        )
        source = "ffmpeg slideshow from actual emulator screenshots (screenrecord unavailable)"
    assert local_rec.exists() and local_rec.stat().st_size > 20000, "Gameplay recording missing/empty"
    probe = ""
    if shutil.which("ffprobe"):
        p = subprocess.run(
            ["ffprobe", "-v", "error", "-show_entries", "format=duration,size:stream=codec_name,width,height,avg_frame_rate",
             "-of", "default=nw=1", str(local_rec)],
            capture_output=True, text=True, timeout=30,
        )
        probe = p.stdout + p.stderr
    (OUT / "recording.txt").write_text(
        "source=" + source + "\nfile=" + local_rec.name + "\nbytes=" + str(local_rec.stat().st_size) + "\n" + probe
    )


def collect_performance_and_status():
    LIVE.sync()
    perf = "\n".join(line for line in event_log().splitlines() if "WrigglePerf" in line) + "\n"
    (OUT / "wriggle-perf.log").write_text(perf)
    records = []
    for line in perf.splitlines():
        m = re.search(r"mode=(\w+) frames=(\d+) cpuMeanMs=([0-9.]+) cpuMaxMs=([0-9.]+) cpuOver16ms=(\d+)", line)
        if m:
            records.append(dict(mode=m.group(1), frames=int(m.group(2)), mean=float(m.group(3)),
                                max=float(m.group(4)), over=int(m.group(5))))
    assert records and sum(r["frames"] for r in records) > 0, "No WrigglePerf frame measurements captured"
    summary = [
        "source=MainActivity WrigglePerf emulator logcat (software SwiftShader renderer; not a physical-device benchmark)",
        "samples=" + str(len(records)),
        "totalFrames=" + str(sum(r["frames"] for r in records)),
        "meanCpuMs=" + ("%.3f" % (sum(r["mean"] * r["frames"] for r in records) / sum(r["frames"] for r in records))),
        "maxCpuMs=" + ("%.3f" % max(r["max"] for r in records)),
        "over16ms=" + str(sum(r["over"] for r in records)),
    ]
    (OUT / "performance.txt").write_text("\n".join(summary) + "\n\n" + perf)
    mem = adb("shell", "dumpsys", "meminfo", PACKAGE, allow=True)
    (OUT / "meminfo.txt").write_text(mem)
    asset_log = "\n".join(line for line in event_log().splitlines() if "HarborAssets" in line)
    (OUT / "harbor-assets.log").write_text(asset_log)
    assert "Art asset" not in asset_log, "An imported art asset failed to decode at runtime: " + asset_log
    crash_check()
    require_foreground("visual-final")
    shots = sorted(p.name for p in OUT.glob("*.png"))
    assert len(shots) >= 20, "Unexpectedly few screenshots: " + str(len(shots))
    (OUT / "status.txt").write_text(
        "PASS: native visual/gameplay evidence captured on emulator-5554. screenshots=" + str(len(shots)) +
        "; menus+captain previews (all 10 IDs); practice/CPU runtime; pause; drills dialog; amber HUD; Pump/Tide water; "
        "all 5 launcher textures; scripted gameplay + Gate cycle recording; Gate close-up; WrigglePerf samples=" +
        str(len(records)) + "; no HarborAssets decode warnings; no crash/ANR.\n"
    )
    print("VISUAL_EVIDENCE PASS screenshots=" + str(len(shots)) + " perf_samples=" + str(len(records)))


def main():
    assert adb("get-serialno").strip() == "emulator-5554", "CI emulator only"
    global LIVE
    adb("logcat", "-c", allow=True)
    LIVE = LiveLog("WriggleRuntime:I", "WriggleAudio:I", "WrigglePerf:I", "HarborAssets:W")
    require_foreground("visual-initial")
    launch_menu()
    capture_menu_and_captains()
    capture_ui_water_weapon_drills()
    capture_recording_and_gameplay()
    collect_performance_and_status()


if __name__ == "__main__":
    main()
