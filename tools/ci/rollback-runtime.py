#!/usr/bin/env python3
"""Rollback-only validation: independent APK fixtures, then real upgrade and clean smoke."""
import hashlib
import pathlib
import re
import sys
import time
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/ci"))
from livelog import LiveLog
ORIGINAL = ROOT / "tools/runtime-031.py"
PACKAGE = "com.wriggleblast.game.v2preview"
MENU = re.compile(r"render menu roster=([01]) captain0=(\d+) captain1=(\d+) level=([012])(?: editing=([01]))?")
START = '\ntry:\n    adb("logcat","-G","16M",allow=True);adb("logcat","-c")'
SMOKE = '    a=mark();tap(295,458);wait_log(r"render menu roster=1 .*editing=0",a);snap("031-captains")'
OLD_ROSTER = SMOKE + '\n    a=mark();tap(273,195);wait_log(r"render menu roster=1 captain0=6\\b",a);snap("031-captain-chosen")\n    a=mark();tap(866,480);wait_log(r"render menu roster=0",a)'

def load_original():
    data = ORIGINAL.read_bytes()
    assert hashlib.sha1(b"blob "+str(len(data)).encode()+b"\0"+data).hexdigest() == "c6fd09696fe8baba5ffc405e627c89d900bbe913", "Original runtime harness changed"
    source = data.decode()
    assert source.count(START) == source.count(SMOKE) == source.count(OLD_ROSTER) == 1
    helpers = source.split(START)[0]
    suffix = source[source.index(SMOKE):]
    suffix = suffix.replace(OLD_ROSTER, '    select_captain(6, "031")', 1)
    suffix = suffix.replace("PASS: verified upgrade, menu/captain selection", "PASS: clean-install smoke, menu/captain selection", 1)
    code = "try:\n"+suffix
    compile(helpers, str(ORIGINAL), "exec")
    compile(code, str(ORIGINAL), "exec")
    return helpers, code

def parse_menu(root):
    matches = []
    for node in root.iter("node"):
        if node.get("package") != PACKAGE:
            continue
        match = MENU.fullmatch(node.get("content-desc", ""))
        if match:
            state = tuple(int(v) if v is not None else None for v in match.groups())
            if (state[0] == 0) != (state[4] is None):
                raise AssertionError("Invalid roster/editing state")
            matches.append(state)
    if len(matches) != 1:
        raise AssertionError("Expected exactly one live app menu; found "+str(matches))
    return matches[0]

def assert_state(state, **expected):
    values = dict(zip(("roster","captain0","captain1","level","editing"), state))
    for k,v in expected.items():
        assert values[k] == v, (k, values, expected)
    return state

def selftest():
    load_original()
    def xml(desc, pkg=PACKAGE):
        return ET.fromstring('<hierarchy><node package="'+pkg+'" content-desc="'+desc+'"/></hierarchy>')
    d = "render menu roster=0 captain0=0 captain1=1 level=1"
    assert_state(parse_menu(xml(d)), roster=0, captain0=0, level=1)
    assert_state(parse_menu(xml("render menu roster=1 captain0=6 captain1=1 level=1 editing=0")), roster=1, captain0=6, editing=0)
    for bad in (xml(d,"other.package"), xml("render arena mode=practice screen=play drill=-1 weapon=14 ready=true"), xml(d+" garbage"), xml("render menu roster=1 captain0=6 captain1=1 level=1")):
        try: parse_menu(bad)
        except AssertionError: pass
        else: raise AssertionError("Accepted invalid menu evidence")
    try: assert_state(parse_menu(xml(d)), level=0)
    except AssertionError: pass
    else: raise AssertionError("Accepted wrong difficulty")
    print("PASS: source identity, compile, observed menu state, wrong-package/arena/malformed/wrong-level negative controls")

def main(mode, baseline, candidate):
    assert mode in ("migration","smoke","integrated"), mode
    helpers, smoke_code = load_original()
    env = {"__file__":str(ORIGINAL), "__name__":"rollback_helpers"}
    exec(compile(helpers,str(ORIGINAL),"exec"),env)
    adb, snap, launch, metadata = (env[k] for k in ("adb","snap","launch","metadata"))
    tap, wait_log, require_ui, click = (env[k] for k in ("tap","wait_log","require_ui","click"))
    mark = lambda: env["mark"]()
    studio_category, choose_foley = env["studio_category"],env["choose_foley"]
    top = ROOT/"evidence"
    top.mkdir(exist_ok=True)
    sequence = 0

    def evidence_dir(name):
        p = top/name
        p.mkdir(exist_ok=True)
        env["out"] = p
        return p

    def fresh_ui():
        # No stale XML from an earlier screen may be accepted.
        path = "/sdcard/wriggle-rollback.xml"
        for _ in range(4):
            adb("shell","rm","-f",path)
            result=adb("shell","uiautomator","dump",path,allow=True)
            data=adb("shell","cat",path,allow=True)
            try:
                root=ET.fromstring(data)
                if root.tag=="hierarchy" and "dumped" in result.lower(): return root
            except ET.ParseError: pass
            time.sleep(.3)
        raise AssertionError("Fresh accessibility hierarchy unavailable")

    env["ui"] = fresh_ui

    def state(name, **expected):
        nonlocal sequence
        sequence += 1
        stem=f"{sequence:03d}-{name}"
        root = fresh_ui()
        (env["out"]/(stem+".xml")).write_text(ET.tostring(root, encoding="unicode"))
        snap(stem)
        current=parse_menu(root)
        print(stem, current, flush=True)
        return assert_state(current, **expected)

    def menu(level=None):
        launch("menu-restart")
        expected={"roster":0}
        if level is not None: expected["level"]=level
        return state("cold-menu", **expected)

    env["menu"] = menu

    def select_difficulty():
        before=state("difficulty-before", roster=0, level=0)
        tap(755,116)
        after=state("difficulty-selected", roster=0, level=1, captain0=before[1], captain1=before[2])
        assert before!=after

    def select_captain(target, prefix):
        assert target==6
        before=state(prefix+"-captain-before",roster=0,level=1)
        assert before[1]!=target, "Fixture must start with a different captain"
        tap(295,458)
        state(prefix+"-roster-open",roster=1,captain0=before[1],captain1=before[2],level=1,editing=0)
        snap(prefix+"-captains")
        tap(273,195)
        state(prefix+"-captain-selected",roster=1,captain0=target,captain1=before[2],level=1,editing=0)
        snap(prefix+"-captain-chosen")
        tap(866,480)
        state(prefix+"-roster-closed",roster=0,captain0=target,captain1=before[2],level=1)

    env["select_captain"]=select_captain

    def pkg(name, version):
        x=metadata(name)
        assert x["versionCode"].split()[0]==str(version), x
        assert x.get("userId") and x.get("firstInstallTime"),x
        return x

    def restart_preferences(name, foley):
        launch(name+"-cold")
        state(name+"-menu",roster=0,captain0=6,captain1=1,level=1)
        tap(858,392);require_ui("Music")
        require_ui("Gameplay: Pirate Ship Theme",True)
        require_ui("Saved for gameplay",True);snap(name+"-music");click("Back")
        state(name+"-after-music",roster=0,captain0=6,level=1)
        tap(390,523);require_ui("Sound Studio");studio_category("Weapons")
        a=mark();click("Bazooka — Fire",True,scroll="vertical")
        wait_log(r"studio event=cannon_fire asset="+re.escape(foley)+r" committed="+re.escape(foley)+r" available=true",a)
        require_ui("Current gameplay sound",True);snap(name+"-foley");click("Back")
        state(name+"-after-foley",roster=0,captain0=6,level=1)

    def migration():
        p=evidence_dir("migration")
        assert "Success" in adb("install",baseline)
        launch("118-initial")
        old=pkg("118",44)
        state("118-initial",roster=0,captain0=0,captain1=1,level=0)
        select_difficulty()
        a=mark();tap(858,319);wait_log(r"render arena mode=practice screen=play .*ready=true",a,30);snap("118-practice")
        tap(68,60);require_ui("Practice Harbor");snap("118-practice-dialog")
        menu(1)
        select_captain(6,"118")
        tap(390,523);require_ui("Sound Studio");studio_category("Weapons")
        asset=choose_foley("Bazooka — Fire","cannon_fire")
        require_ui("Current gameplay sound",True);click("Back")
        state("118-after-foley",roster=0,captain0=6,level=1)
        tap(858,392);require_ui("Music");require_ui("Gameplay: Faster Does It",True)
        click("Pirate Ship Theme",True);click("Use this track in game")
        require_ui("Gameplay: Pirate Ship Theme",True);require_ui("Saved for gameplay",True);snap("118-music-selected");click("Back")
        restart_preferences("118-persisted",asset)
        assert pkg("118-persisted",44)==old
        if mode=="integrated":
            adb("shell","am","force-stop",PACKAGE)
            assert "Success" in adb("install","-r",candidate)
            new=pkg("rollback",45)
            assert old["userId"]==new["userId"] and old["firstInstallTime"]==new["firstInstallTime"],"Upgrade changed package identity"
            restart_preferences("rollback-preserved",asset)
            assert pkg("rollback-persisted",45)==new
        env["crash_check"]();env["require_foreground"]("migration-final")
        (p/"runtime-events.txt").write_text(env["event_log"]())
        (p/"status.txt").write_text("PASS: 118 selection and cold persistence"+("; actual 44 -> 45 upgrade, preserved identity and preferences" if mode=="integrated" else "; no upgrade attempted in independent fixture")+"\n")

    def smoke():
        p=evidence_dir("smoke")
        if mode=="integrated":
            # Only the disposable CI emulator, after verified migration.
            assert (top/"migration/status.txt").read_text().startswith("PASS:")
            assert "Success" in adb("shell","pm","clear",PACKAGE)
        else:
            assert "Success" in adb("install",candidate)
        launch("smoke-initial")
        pkg("smoke",45 if mode=="integrated" else 43)
        state("smoke-clean-defaults",roster=0,captain0=0,captain1=1,level=0)
        select_difficulty()
        menu(1)
        exec(compile(smoke_code,str(ORIGINAL),"exec"),env)
        assert (p/"status.txt").read_text().startswith("PASS:")

    try:
        assert adb("get-serialno").strip()=="emulator-5554", "CI emulator only"
        adb("logcat","-G","16M",allow=True);adb("logcat","-c")
        live=LiveLog("WriggleRuntime:I","WriggleAudio:I","WrigglePerf:I","HarborAssets:W")
        env["event_log"]=live.read;env["mark"]=live.mark
        if mode in ("migration","integrated"): migration()
        if mode in ("smoke","integrated"):
            adb("logcat","-c");live.reset()
            smoke()
            live.sync();assert "Art asset" not in live.read(),"An art asset failed to load"
        (top/"status.txt").write_text("PASS: "+mode+" validation completed\n")
    except Exception:
        snap("rollback-failure")
        (env["out"]/"runtime-events.txt").write_text(env["event_log"]())
        (top/"status.txt").write_text("FAIL: "+mode+"\n")
        raise

if __name__=="__main__":
    if sys.argv[1:]==["--selftest"]: selftest()
    else:
        assert len(sys.argv)==4, "usage: rollback-runtime.py MODE BASELINE CANDIDATE"
        main(*sys.argv[1:])
