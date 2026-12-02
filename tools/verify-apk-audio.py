#!/usr/bin/env python3
"""Verify exactly the resources packaged inside the signed APK, not source files."""
import array, math, pathlib, subprocess, sys, tempfile, zipfile
with zipfile.ZipFile(sys.argv[1]) as apk:
    for i in range(6):
        name=f"res/raw/harbor_theme_{i}.ogg"
        info=apk.getinfo(name)
        with tempfile.TemporaryDirectory() as tmp:
            file=pathlib.Path(tmp)/"track.ogg";file.write_bytes(apk.read(info))
            raw=subprocess.check_output(["ffmpeg","-v","error","-i",str(file),"-ac","1","-ar","8000","-f","s16le","-"])
            samples=array.array("h");samples.frombytes(raw)
            duration=len(samples)/8000
            rms=math.sqrt(sum(x*x for x in samples)/max(1,len(samples)))/32768
            assert duration>5 and rms>.001, (name,duration,rms)
            print(f"APK_AUDIO {name} duration={duration:.2f}s rms={rms:.5f} compression={info.compress_type}")
    for i in range(27):
        for prefix in ("fx_","original_"):
            name=f"res/raw/{prefix}{i}.ogg"
            assert apk.getinfo(name).file_size>1000,name
print("APK_AUDIO all six advertised music resources decode with audible signal; 54 required effects present")
