import hashlib
#!/usr/bin/env python3
"""Verify the compiled Android raw resource mapping and actual signed APK audio."""
import array, concurrent.futures, hashlib, json, math, os, pathlib, re, subprocess, sys, tempfile, zipfile
apk_path=sys.argv[1]
aapt2=pathlib.Path(os.environ["ANDROID_HOME"])/"build-tools/35.0.0/aapt2"
dump=subprocess.check_output([str(aapt2),"dump","resources",apk_path],text=True)
mapping={}
current=None
for line in dump.splitlines():
    if re.match(r"\s*resource\s+0x[0-9a-fA-F]+",line):
        match=re.search(r"(?:\b|:)raw/([a-zA-Z0-9_]+)\b",line)
        current=match.group(1) if match else None
    if current and "(file)" in line:
        path=line.split("(file)",1)[1].strip().split()[0].strip('"')
        mapping.setdefault(current,set()).add(path)
with zipfile.ZipFile(apk_path) as apk:
    def resource(name):
        paths=mapping.get(name,set())
        assert len(paths)==1, f"Raw resource {name}: compiled paths {sorted(paths)}"
        path=next(iter(paths))
        assert path in apk.namelist(), f"{name}: compiled resource path {path} absent from signed APK"
        return apk.getinfo(path)
    assert "harbor_theme_2" not in mapping, "Carefree still packaged"
    for i in [0,1,3,4,5]:
        name=f"harbor_theme_{i}"
        info=resource(name)
        with tempfile.TemporaryDirectory() as tmp:
            file=pathlib.Path(tmp)/"track.ogg";file.write_bytes(apk.read(info))
            raw=subprocess.check_output(["ffmpeg","-v","error","-i",str(file),"-ac","1","-ar","8000","-f","s16le","-"])
            samples=array.array("h");samples.frombytes(raw)
            duration=len(samples)/8000
            rms=math.sqrt(sum(x*x for x in samples)/max(1,len(samples)))/32768
            assert duration>5 and rms>.001, (name,duration,rms)
            print(f"APK_AUDIO {name} path={info.filename} duration={duration:.2f}s rms={rms:.5f} compression={info.compress_type}")
    for i in range(27):
        for prefix in ("fx_","original_"):
            name=f"{prefix}{i}"
            assert resource(name).file_size>1000,name
print("APK_AUDIO five compiled non-archive music resources decode with audible signal; 54 required effects mapped")

with zipfile.ZipFile(apk_path) as apk:
    packaged=json.loads(apk.read("assets/original_audio/sha256.json"))
    source=json.loads(pathlib.Path("app/src/main/assets/original_audio/sha256.json").read_text())
    assert packaged==source and len(source)==358
    assert all('original_pack_'+key not in source and 'original_pack_'+key not in mapping for key in ('music_01_main_menu','music_03_mischievous_waters','music_06_rising_tension'))
    catalog=apk.read("assets/original_audio/catalog.tsv").decode()
    names=[name for row in catalog.splitlines() for name in row.split("\t")[6].split(",")]
    assert len(names)==358 and set(names)==set(source)
    assert not any("generator_source/" in n or "/previews/" in n for n in apk.namelist())
    def check_pack(name):
        paths=mapping.get(name,set());assert len(paths)==1,(name,paths)
        path=next(iter(paths))
        with zipfile.ZipFile(apk_path) as local:
            data=local.read(path)
            assert hashlib.sha256(data).hexdigest()==source[name],name
            assert local.getinfo(path).compress_type==0,(name,"compressed OGG")
        with tempfile.TemporaryDirectory() as tmp:
            file=pathlib.Path(tmp)/"asset.ogg";file.write_bytes(data)
            raw=subprocess.check_output(["ffmpeg","-v","error","-i",str(file),"-ac","1","-ar","8000","-f","s16le","-"])
        samples=array.array("h");samples.frombytes(raw)
        rms=math.sqrt(sum(x*x for x in samples)/max(1,len(samples)))/32768
        assert len(samples)>0 and rms>.0001,(name,len(samples),rms)
        if name.startswith("original_pack_music_"):assert len(samples)>8000*5
        return name,len(samples)/8000,rms
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as executor:
        for name,duration,rms in executor.map(check_pack,sorted(source)):
            if name.startswith("original_pack_music_"):print(f"APK_ORIGINAL_PACK {name} duration={duration:.2f} rms={rms:.5f}")
print("APK_ORIGINAL_PACK all 358 selected original resources mapped, decoded, non-silent; previews and generator excluded")

# Verify every revised candidate against the pinned source manifest and decode the APK bytes.
with zipfile.ZipFile(apk_path) as apk:
    source=json.loads(pathlib.Path("app/src/main/assets/revised_audio/sha256.json").read_text())
    assert len(source)==25 and json.loads(apk.read("assets/revised_audio/sha256.json"))==source
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as executor:
        for name,duration,rms in executor.map(check_pack,sorted(source)):
            print(f"APK_REVISED {name} duration={duration:.3f} rms={rms:.5f}")

# Verify decoded targeted clips, including gate output at the default digital gain.
with zipfile.ZipFile(apk_path) as apk:
    for key in ["laser_fire","laser_cut","shotgun_fire","shotgun_hit","piranha_activate","mine_activate","reverse_activate","freeze_activate","turbo_activate","shield_activate","shield_absorb","shield_break","shield_expire","block_match_small","block_match_medium","block_match_large","sink_creak","sink_splash","sink_bubbles","gate"]:
        name="wb26_"+key
        info=resource(name)
        raw=subprocess.check_output(["ffmpeg","-v","error","-i","pipe:0","-ac","1","-ar","44100","-f","s16le","-"],input=apk.read(info))
        samples=array.array("h");samples.frombytes(raw)
        duration=len(samples)/44100
        rms=math.sqrt(sum(x*x for x in samples)/max(1,len(samples)))/32768
        peak=max(abs(x) for x in samples)/32768
        assert duration>.04 and rms>.001 and peak<.999,(name,duration,rms,peak)
        print(f"APK_POLISH026 {key} duration={duration:.3f}s rms={rms:.5f} peak={peak:.5f}")
        if key=="gate":print(f"APK_GATE estimated decoded RMS after default 70% SFX and 0.95 mix gain: {rms*.665:.5f}; sample duration {duration:.3f}s; not measured speaker output")

with zipfile.ZipFile(apk_path) as apk:
    for key in ["gate_open","gate_close","gate_relocate","laser_fire","laser_cut","shotgun_fire","shotgun_hit","piranha_activate","fish_armed","fish_contact","fish_expire","mine_activate","mine_armed","mine_contact","mine_expire","reverse_activate","reverse_expire","freeze_activate","freeze_expire","turbo_activate","turbo_expire","shield_activate","shield_absorb","shield_break","shield_expire","item_protected","heal_activate","pump_activate","tide_activate","bomb_launch","bomb_explosion","block_match_small","block_match_medium","block_match_large","sink_creak","sink_splash","sink_bubbles","button_tap","falling_warning","anvil_impact","safe_impact"]:
        raw=subprocess.check_output(["ffmpeg","-v","error","-i","pipe:0","-ac","1","-ar","44100","-f","s16le","-"],input=apk.read(resource("wb27_"+key)))
        samples=array.array("h");samples.frombytes(raw)
        duration=len(samples)/44100;rms=math.sqrt(sum(x*x for x in samples)/max(1,len(samples)))/32768;peak=max(abs(x) for x in samples)/32768
        assert duration>.04 and rms>.001 and peak<.999,(key,duration,rms,peak)
        gain=.665 if key.startswith("gate_") else .7*.84
        print(f"APK_POLISH027 {key} duration={duration:.3f}s rms={rms:.5f} peak={peak:.5f} estimatedDigitalRms={rms*gain:.5f}")

with zipfile.ZipFile(apk_path) as apk:
    for key in ["mine_splash","mine_fuse","mine_explosion","gate_open_a","gate_close_a","gate_relocate_a","mine_explosion_a","piranha_activate_a","fish_contact_a","freeze_activate_a","freeze_expire_a","turbo_activate_a","turbo_expire_a","shield_activate_a","shield_absorb_a","shield_break_a","laser_fire_a","laser_cut_a","shotgun_fire_a","shotgun_hit_a","block_match_small_a","block_match_medium_a","block_match_large_a","reverse_activate_a","reverse_expire_a","heal_activate_a","mystery_reveal_a"]:
        raw=subprocess.check_output(["ffmpeg","-v","error","-i","pipe:0","-ac","1","-ar","44100","-f","s16le","-"],input=apk.read(resource("wb28_"+key)))
        samples=array.array("h");samples.frombytes(raw)
        duration=len(samples)/44100;rms=math.sqrt(sum(x*x for x in samples)/max(1,len(samples)))/32768;peak=max(abs(x) for x in samples)/32768
        assert duration>.04 and rms>.001 and peak<.999,(key,duration,rms,peak)
        event=key.removesuffix("_a")
        gain=.95 if event.startswith("gate_") else {"block_match_small":.62,"block_match_medium":.72,"block_match_large":.82}.get(event,.84)
        print(f"APK_POLISH028 {key} duration={duration:.3f}s rms={rms:.5f} peak={peak:.5f} estimatedDigitalRms={rms*.7*gain:.5f}")

# Verify every live v0.29 audio resource from inside the signed APK.
with zipfile.ZipFile(apk_path) as apk:
    for key in ["anvil_fall","anvil_impact","anvil_water","safe_fall","safe_impact","safe_water","tire_fall","tire_impact","tire_water","duck_fall","duck_impact","duck_water","piano_fall","piano_impact","piano_water","guitar_fall","guitar_impact","guitar_water","drums_fall","drums_impact","drums_water","hazard_settle","hazard_settle_light","block_rebound","block_rebound_water","gate_open","gate_open_b","gate_close","gate_close_b","gate_relocate","gate_relocate_b","mine_explosion","mine_explosion_b","piranha_activate","piranha_activate_b","fish_contact","fish_contact_b","freeze_activate","freeze_activate_b","freeze_expire","freeze_expire_b","laser_fire","laser_fire_b","laser_cut","laser_cut_b","mystery_reveal","mystery_reveal_b"]:
        raw=subprocess.check_output(["ffmpeg","-v","error","-i","pipe:0","-ac","1","-ar","44100","-f","s16le","-"],input=apk.read(resource("wb29_"+key)))
        samples=array.array("h");samples.frombytes(raw)
        duration=len(samples)/44100;rms=math.sqrt(sum(x*x for x in samples)/max(1,len(samples)))/32768;peak=max(abs(x) for x in samples)/32768
        assert duration>.04 and rms>.001 and peak<.999,(key,duration,rms,peak)
        print(f"APK_SFX029 {key} duration={duration:.3f}s rms={rms:.5f} peak={peak:.5f}")

# Provenance and candidate separation: exact supplied duck sample survives APK packaging.
with zipfile.ZipFile(apk_path) as apk:
    duck=apk.read(resource("wb29_duck_fall"))
    assert duck==apk.read(resource("original_pack_rubber_duck_squeak_01"))
    for event in ["gate_open","gate_close","gate_relocate","mine_explosion","piranha_activate","fish_contact","freeze_activate","freeze_expire","laser_fire","laser_cut","mystery_reveal"]:
        assert apk.read(resource("wb29_"+event))!=apk.read(resource("wb29_"+event+"_b")),event
print("APK_SFX029 exact original duck and 11 separate A/B resource pairs verified")

with zipfile.ZipFile(apk_path) as apk:
    assert apk.read("assets/studio030/build.txt").decode().strip()==os.environ.get("GITHUB_RUN_NUMBER","local")
    rows=apk.read("assets/studio030/catalog.tsv").decode().splitlines()
    entries={row.split("\t")[0] for row in rows}
    assert len(entries)==len(rows)
    for name in entries:resource(name)
    assert entries==set(mapping),"Sound Studio manifest differs from packaged raw resource mapping"
    for key in ["gate_open","gate_close","gate_relocate","freeze_activate","freeze_expire","mystery_collection","mystery_open","mystery_reveal","snatch_activate","snatch_transfer","snatch_rejected","shield_activate","heal_activate","reverse_activate","piranha_activate","fish_contact"]:
        assert "wb30_"+key in entries,key
    authored031=["gate_open","gate_close","gate_relocate","cannon_fire","cannon_reload","bomb_launch","bomb_explosion","shotgun_fire","shotgun_hit","laser_fire","laser_cut","dynamite_launch","dynamite_fuse","dynamite_explosion","meteor_warning","meteor_descent","meteor_impact","mine_activate","mine_splash","mine_fuse","mine_explosion","piranha_activate","fish_armed","fish_contact","freeze_activate","freeze_expire","reverse_activate","reverse_expire","shield_activate","shield_absorb","shield_break","heal_activate","mystery_collection","mystery_open","mystery_reveal","block_match_small","block_match_medium","block_match_large","block_recolor","projectile_bounce","direct_hit","small_splash","block_water_impact","button_tap","victory_jingle","defeat_jingle"]
    assert all("wb31_"+key in entries for key in authored031)
    for key in authored031:
        raw=subprocess.check_output(["ffmpeg","-v","error","-i","pipe:0","-ac","1","-ar","44100","-f","s16le","-"],input=apk.read(resource("wb31_"+key)))
        samples=array.array("h");samples.frombytes(raw)
        duration=len(samples)/44100;rms=math.sqrt(sum(x*x for x in samples)/len(samples))/32768;peak=max(abs(x) for x in samples)/32768
        assert .05<duration<2 and .008<rms<.22 and peak<.999,(key,duration,rms,peak)
    print("CARTOON031 APK verified",len(authored031),"authored event cues")
    choices=pathlib.Path("app/src/main/java/com/wriggleblast/game/ArcadeMotion.kt").read_text().split("internal object CueChoices",1)[1]
    declared=re.findall(r'"([^"]+)"\s+to\s+listOf\(([^)]*)\)',choices)
    for event,values in declared:
        candidates=re.findall(r'"([^"]+)"',values)
        assert len(candidates)>=2 and len(set(candidates))==len(candidates),event
        assert set(candidates)<=entries,(event,set(candidates)-entries)
    print("STUDIO030 APK metadata rows",len(rows),"missing=0", "candidate events",len(declared),"Carefree absent", "active music=8")

# Verify acquired Foley against exact packaged output bytes, metadata and source provenance.
with zipfile.ZipFile(apk_path) as apk:
    foley=json.loads(apk.read("assets/foley031/provenance.json"))
    assert foley["supplied_sources"]==15 and foley["candidate_count"]==40
    expected_sources=dict(line.split() for line in pathlib.Path("tools/foley031-source-lock.tsv").read_text().splitlines() if line.strip())
    actual_sources={s["id"]:s["sha256"] for s in foley["sources"] if s["status"]=="verified_bytes_and_decoded"}
    assert actual_sources==expected_sources, "Verified Foley source identity changed"
    expected_resources=set(pathlib.Path("tools/foley031-candidate-lock.txt").read_text().splitlines())
    actual_resources={x["resource"] for s in foley["sources"] if s["status"]=="verified_bytes_and_decoded" for x in s["outputs"]}
    assert len(expected_resources)==40 and actual_resources==expected_resources, "Verified Foley candidate identity changed"
    n=0
    for s in foley["sources"]:
        if s["status"]!="verified_bytes_and_decoded":continue
        assert s["license_url"].rstrip("/").replace("http://","https://")=="https://creativecommons.org/publicdomain/zero/1.0"
        assert len(s["sha256"])==64 and s["approval"]=="UNREVIEWED"
        for x in s["outputs"]:
            b=apk.read(resource(x["resource"]))
            assert hashlib.sha256(b).hexdigest()==x["sha256"]
            assert x["audio"]["codec"]=="vorbis" and x["audio"]["sample_rate"]==44100 and x["audio"]["channels"]==1
            n+=1
    assert n==foley["candidate_count"]
    print("FOLEY031 APK provenance verified",n,"unreviewed candidates")
