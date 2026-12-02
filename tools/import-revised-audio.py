#!/usr/bin/env python3
"""Import exact v0.24 candidates; never execute generators or package review previews."""
import hashlib,json,pathlib,zipfile
root=pathlib.Path(__file__).resolve().parents[1]
archive=root/'audio-packs/Wriggle_Blast_SFX_Revision_024.zip'
assert hashlib.sha256(archive.read_bytes()).hexdigest()=='670f4063c974675ee74cade4c3161cd993f4ad104d6a1cc7ab163bf8bd1cbbfb'
with zipfile.ZipFile(archive) as z:
    manifest=json.loads(z.read('manifest.json'))
    assert manifest['source_archive_sha256']=='313d48ba21604d14a3379a892cc233fac3cee68a4b73f4f876f8f3449771200b'
    entries=manifest['entries'];assert len(entries)==25
    raw=root/'app/src/main/res/raw';raw.mkdir(parents=True,exist_ok=True)
    assets=root/'app/src/main/assets/revised_audio';assets.mkdir(parents=True,exist_ok=True)
    hashes={};groups={}
    for e in entries:
        name=pathlib.PurePosixPath(e['file']).stem
        assert e['file']=='sfx/'+name+'.ogg' and name.startswith('patch024_')
        data=z.read(e['file']);assert hashlib.sha256(data).hexdigest()==e['sha256']
        (raw/(name+'.ogg')).write_bytes(data);hashes[name]=e['sha256'];groups.setdefault(e['event'],[]).append(name)
    for name in ['manifest.json','README.md']:(assets/name).write_bytes(z.read(name))
    (assets/'sha256.json').write_text(json.dumps(hashes,sort_keys=True,indent=2))
    (assets/'catalog.tsv').write_text('\n'.join(event+'\t0.8\t2\t1.0\tmono\tno\t'+','.join(names) for event,names in groups.items()))
    print('Verified and imported 25 revised runtime candidates; preview excluded')
