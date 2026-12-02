#!/usr/bin/env python3
"""Verify the compiled Android raw resource mapping and actual signed APK audio."""
import array, math, os, pathlib, re, subprocess, sys, tempfile, zipfile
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
    for i in range(6):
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
print("APK_AUDIO six compiled music resources decode with audible signal; 54 required effects mapped")
