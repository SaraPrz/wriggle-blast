#!/usr/bin/env python3
"""Import the supplied, pinned, original OGGs; never execute generator scripts."""
import hashlib, json, pathlib, re, sys, zipfile
archive=pathlib.Path(sys.argv[1] if len(sys.argv)>1 else "audio-packs/original/Wriggle_Blast_Audio_Pack.zip")
expected="313d48ba21604d14a3379a892cc233fac3cee68a4b73f4f876f8f3449771200b"
if not archive.is_file():
    raise SystemExit(f"Required original audio archive missing: {archive}; publication blocked")
assert hashlib.sha256(archive.read_bytes()).hexdigest()==expected,"Original supplied archive SHA-256 mismatch"
root="Wriggle_Blast_Audio/"
raw=pathlib.Path("app/src/main/res/raw")
assets=pathlib.Path("app/src/main/assets/original_audio")
raw.mkdir(parents=True,exist_ok=True);assets.mkdir(parents=True,exist_ok=True)
for old in raw.glob("original_pack_*.ogg"):old.unlink()
rows=[];files={};seen=set();excluded={"music_01_main_menu","music_03_mischievous_waters","music_06_rising_tension"}
with zipfile.ZipFile(archive) as z:
    assert z.testzip() is None
    manifest=json.loads(z.read(root+"audio_manifest.json"))
    for entry in manifest["entries"]:
        sources=entry["files"].split(";")
        if all(s.startswith("audio/previews/") for s in sources):continue
        key=entry["id"]
        if key in excluded:continue
        assert re.fullmatch(r"[a-z0-9_]+",key) and key not in seen;seen.add(key)
        names=[]
        for source in sources:
            assert source.startswith("audio/") and not source.startswith("audio/previews/") and source.endswith(".ogg")
            name="original_pack_"+pathlib.PurePosixPath(source).stem
            assert re.fullmatch(r"[a-z0-9_]+",name) and name not in files
            data=z.read(root+source);assert data[:4]==b"OggS"
            (raw/(name+".ogg")).write_bytes(data);files[name]=hashlib.sha256(data).hexdigest();names.append(name)
        duration=max(float(x) for x in entry["duration_s"].split("-"))
        priority=int(entry["priority"].split()[0])
        assert 1<=priority<=5
        rows.append("\t".join((key,str(entry["recommended_volume"]),str(priority),str(duration),entry["channels"],entry["looping"],",".join(names))))
    actual={n[len(root):] for n in z.namelist() if n.startswith(root+"audio/") and n.endswith(".ogg") and "/previews/" not in n}
    expected_files={s for entry in manifest["entries"] for s in entry["files"].split(";") if not s.startswith("audio/previews/")}
    assert actual==expected_files and len(actual)==361 and len(files)==358
    (assets/"catalog.tsv").write_text("\n".join(rows)+"\n")
    (assets/"sha256.json").write_text(json.dumps(files,sort_keys=True,indent=2)+"\n")
print(f"Imported {len(files)} exact OGG resources, {len(rows)} event groups; review and generator files excluded")
