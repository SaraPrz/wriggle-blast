#!/usr/bin/env python3
"""Verify exact public sources; waveform-guided candidate editing. Never marks audio approved."""
import array, concurrent.futures, hashlib, json, math, os, pathlib, re, subprocess, sys
from html.parser import HTMLParser
from urllib.parse import urljoin
from urllib.parse import urlparse, unquote, quote
from urllib.request import urlopen, Request
ROOT=pathlib.Path("audio-packs/foley031")
OUT=pathlib.Path("app/src/main/res/raw")
ASSETS=pathlib.Path("app/src/main/assets/foley031")
EVID=pathlib.Path("foley-evidence")
CACHE=pathlib.Path(os.environ.get("FOLEY_CACHE",".foley-cache"))
RATE=44100
for d in (OUT,ASSETS,EVID,CACHE):d.mkdir(parents=True,exist_ok=True)
manifest=json.loads((ROOT/"Wriggle_Blast_v031_audio_acquisition.json").read_text())
extra=json.loads((ROOT/"additional.json").read_text())
design=json.loads((ROOT/"candidate-map.json").read_text())
sources=manifest["assets"]+extra
assert len(manifest["assets"])==15
assert len({s["id"] for s in sources})==len(sources)
def hashbytes(b):return hashlib.sha256(b).hexdigest()
def get(url,limit=35_000_000):
    assert urlparse(url).scheme=="https"
    with urlopen(Request(url,headers={"User-Agent":"WriggleBlast/0.31 Foley audit (public CC0 sound files)"}),timeout=40) as f:
        assert urlparse(f.geturl()).scheme=="https"
        data=f.read(limit+1)
        if len(data)>limit:raise ValueError("download exceeds budget")
        return data,f.geturl()
def cached(url,expected):
    name=hashbytes(url.encode())
    p=CACHE/name
    if p.exists():
        b=p.read_bytes()
        if len(b)==int(expected["size"]) and hashlib.md5(b).hexdigest()==expected["md5"] and (not expected.get("sha1") or hashlib.sha1(b).hexdigest()==expected["sha1"]):return b,url
        p.unlink()
    b,final=get(url)
    assert len(b)==int(expected["size"]),"size mismatch"
    assert hashlib.md5(b).hexdigest()==expected["md5"],"MD5 mismatch"
    if expected.get("sha1"):assert hashlib.sha1(b).hexdigest()==expected["sha1"],"SHA1 mismatch"
    p.write_bytes(b)
    return b,final
def probe(p):
    data=json.loads(subprocess.check_output(["ffprobe","-v","error","-select_streams","a:0","-show_streams","-show_format","-of","json",str(p)],timeout=30))
    a=data["streams"][0];return dict(codec=a["codec_name"],sample_rate=int(a["sample_rate"]),channels=a["channels"],duration=float(data["format"]["duration"]))
def decode(p,af=None,rate=RATE):
    cmd=["ffmpeg","-v","error","-i",str(p)]
    if af:cmd+=["-af",af]
    b=subprocess.check_output(cmd+["-ac","1","-ar",str(rate),"-f","f32le","-"],timeout=60)
    a=array.array("f");a.frombytes(b);return a
def metrics(a):
    assert len(a)>0
    return dict(peak=max(abs(v) for v in a),rms=math.sqrt(sum(v*v for v in a)/len(a)),clipped=sum(abs(v)>=.999 for v in a))
class Links(HTMLParser):
    def __init__(self):super().__init__();self.links=[]
    def handle_starttag(self,tag,attrs):
        if tag=="a":
            href=dict(attrs).get("href")
            if href:self.links.append(href)
def oga_source(src):
    # Source-page CC0 declaration and exact linked filename must both be present.
    page,_=get(src["source_item_page"],4_000_000)
    parser=Links();parser.feed(page.decode("utf-8","replace"))
    licences=[urljoin(src["source_item_page"],v) for v in parser.links if "creativecommons.org/publicdomain/zero/1.0" in v]
    assert licences,"No explicit CC0 1.0 link on source page"
    urls=sorted(set(urljoin(src["source_item_page"],v) for v in parser.links if unquote(urlparse(v).path).rsplit("/",1)[-1]==src["exact_filename"]))
    assert len(urls)==1,"Exact download link missing or ambiguous"
    url=urls[0];assert urlparse(url).scheme=="https" and urlparse(url).netloc=="opengameart.org"
    # Provider has no published per-file checksum. Repeat independent retrieval;
    # explicitly distinguish agreement from a source-published digest.
    b,final=get(url);b2,_=get(url)
    assert b and hashbytes(b)==hashbytes(b2),"Repeated downloads differ"
    return b,final,url
def inspect(src):
    rec={k:src[k] for k in ("id","title","creator","source_item_page","download_url","license")}
    rec["approval"]="UNREVIEWED";rec["listening_status"]="NOT AUDITIONED"
    try:
        if src.get("provider")=="opengameart":
            b,final,url=oga_source(src);name=src["exact_filename"]
            rec.update(download_url=url,license_url=src["license_url"],archive_filename=name,bytes=len(b),sha256=hashbytes(b),resolved_url=final,integrity_method="two byte-identical independent HTTPS downloads; no source-published checksum")
        else:
            url=src["download_url"];u=urlparse(url);pieces=u.path.split("/",3)
            assert u.netloc=="archive.org" and pieces[1]=="download","unsupported host"
            item=pieces[2];name=unquote(pieces[3])
            assert src["source_item_page"]=="https://archive.org/details/"+item
            meta=json.loads(get("https://archive.org/metadata/"+item,12_000_000)[0])
            lic=meta["metadata"].get("licenseurl","")
            assert isinstance(lic,str) and lic.rstrip("/").replace("http://","https://")=="https://creativecommons.org/publicdomain/zero/1.0","license mismatch"
            exact=[f for f in meta["files"] if f["name"]==name]
            assert len(exact)==1,"exact filename missing"
            f=exact[0];assert f.get("md5") and f.get("size"),"missing archive integrity fields"
            b,final=cached(url,f)
            rec.update(license_url=lic,archive_filename=name,archive_md5=f["md5"],archive_sha1=f.get("sha1"),bytes=len(b),sha256=hashbytes(b),resolved_url=final)
            rec["integrity_method"]="Archive metadata size and MD5, SHA1 when provided; SHA256 computed"
        path=CACHE/(src["id"]+pathlib.Path(name).suffix);path.write_bytes(b)
        props=probe(path);assert 0<props["duration"]<=600
        # Decode complete source, not a short metadata-only sample. Low-rate envelope is for analysis.
        a=decode(path,rate=8000);rec["audio"]=props;rec["waveform"]=metrics(a)
        hop=160
        env=[math.sqrt(sum(x*x for x in a[i:i+hop])/max(1,len(a[i:i+hop]))) for i in range(0,len(a),hop)]
        floor=sorted(env)[max(0,len(env)//10)];mx=max(env)
        rec["waveform"].update(frame_seconds=.02,noise_floor_rms=floor,active_peak_rms=mx)
        # Keep a complete envelope and a real waveform image for review.
        (EVID/(src["id"]+"-envelope.json")).write_text(json.dumps(env))
        subprocess.run(["ffmpeg","-v","error","-y","-i",str(path),"-filter_complex","showwavespic=s=1000x240:colors=white","-frames:v","1",str(EVID/(src["id"]+".png"))],timeout=45,check=True)
        rec["status"]="verified_bytes_and_decoded";rec["outputs"]=[]
        # Score measured windows by signal/noise contrast, onset and quiet boundaries.
        # This is not a claim of clean or semantically correct audio by ear.
        used=[]
        for event,seconds,speed,hp in design.get(src["id"],[]):
            n=max(4,round(seconds*speed/.02))
            if len(env)<n:n=len(env)
            threshold=max(floor*2.7,mx*.045,.0007)
            starts=[i for i in range(max(1,len(env)-n+1)) if i==0 or (env[i]>=threshold and env[i-1]<threshold)]
            starts=sorted(set(starts+[max(0,i-2) for i in sorted(range(len(env)),key=lambda i:env[i],reverse=True)[:45] if i+n-2<=len(env)]))
            def score(i):
                w=env[i:i+n];r=math.sqrt(sum(x*x for x in w)/max(1,len(w)))
                edges=(w[0]+w[-1])/(max(w)+1e-8)
                overlap=sum(1 for j in used if abs(j-i)<n*.6)
                return r/(floor+.0007)-.45*edges-overlap*2.5
            i=max(starts,key=score);used.append(i)
            start=max(0,i*.02-.012);length=min(seconds*speed+.02,props["duration"]-start)
            if length<.055:continue
            # Refuse poor signal/noise or nearly silent windows, preserve transient with short fade.
            if max(env[i:i+n])<max(.002,floor*2):continue
            filters=f"atrim=start={start:.4f}:duration={length:.4f},asetpts=PTS-STARTPTS,highpass=f={hp},aresample=44100,asetrate={round(RATE*speed)},aresample=44100"
            seg=decode(path,filters)
            m=metrics(seg)
            if m["peak"]<.002 or m["clipped"]>len(seg)*.005:continue
            scale=min(.125/max(m["rms"],1e-9),.77/m["peak"],8.0)
            clip=array.array("f",(v*scale*min(1,i/110,(len(seg)-i)/min(750,max(110,len(seg)//9))) for i,v in enumerate(seg)))
            resource="foley031_"+event+"_"+src["id"]
            target=OUT/(resource+".ogg")
            subprocess.run(["ffmpeg","-v","error","-y","-f","f32le","-ar",str(RATE),"-ac","1","-i","pipe:0","-c:a","libvorbis","-q:a","5",str(target)],input=clip.tobytes(),check=True,timeout=30)
            finalprops=probe(target);finalmetrics=metrics(decode(target))
            if finalprops["duration"]>1.5 or finalprops["codec"]!="vorbis" or finalprops["channels"]!=1 or finalprops["sample_rate"]!=RATE or finalmetrics["peak"]>=.999 or finalmetrics["rms"]<.002:
                target.unlink();continue
            rec["outputs"].append(dict(resource=resource,event=event,source_start=start,source_duration=length,filter=filters,gain=scale,fade="2.5ms attack, up to 17ms tail",sha256=hashbytes(target.read_bytes()),audio=finalprops,waveform=finalmetrics,status="technical candidate; not auditioned"))
        print("FOLEY031",src["id"],props,"outputs",len(rec["outputs"]),flush=True)
    except Exception as e:
        for output in OUT.glob("foley031_*_"+src["id"]+".ogg"):output.unlink(missing_ok=True)
        rec["status"]="rejected_or_unavailable";rec["error"]=str(e);print("FOLEY031 BLOCKED",src["id"],str(e),flush=True)
    return rec
# Bound concurrency so the archive isn't hammered; report each source even if some fail.
with concurrent.futures.ThreadPoolExecutor(max_workers=3) as pool:records=list(pool.map(inspect,sources))
# Only outputs from successful source verification are eligible for inclusion.
verified=[r for r in records if r["status"]=="verified_bytes_and_decoded"]
rows=[]
for r in verified:
    for x in r["outputs"]:
        rows.append((x["event"],x["resource"],r["id"],r["source_item_page"],r["license_url"],x["sha256"]))
report={"status":"technical audit only; no human listening or player approval","supplied_sources":len(manifest["assets"]),"verified_sources":len(verified),"total_sources":len(records),"candidate_count":len(rows),"sources":records}
(EVID/"report.json").write_text(json.dumps(report,indent=2))
(ASSETS/"provenance.json").write_text(json.dumps(report,indent=2))
(ASSETS/"candidates.tsv").write_text("".join("\t".join(row)+"\n" for row in rows))
# Category previews use only the generated candidates; never replace the current defaults.
print("FOLEY031 SUMMARY",len(verified),"/",len(records),"verified",len(rows),"candidates",flush=True)
# Fail closed on zero useful acquired material; the locked build remains unpublished.
assert rows,"No verified usable recorded-material candidates"
