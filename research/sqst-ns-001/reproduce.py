#!/usr/bin/env python3
"""Retrieve pinned upstream source *only*; never fetch samples, firmware, or run audio."""
import argparse, concurrent.futures, hashlib, json, pathlib, urllib.parse, urllib.request
from time import sleep
ap=argparse.ArgumentParser()
ap.add_argument("work",type=pathlib.Path)
args=ap.parse_args()
here=pathlib.Path(__file__).resolve().parent
pins=json.loads((here/"source-pins.json").read_text())
hashes=json.loads((here/"evidence/source-sha256.json").read_text())
root=args.work.resolve()/"felucca"
def get(r):
    p=root/r["dst"]
    p.parent.mkdir(parents=True,exist_ok=True)
    url=f'https://raw.githubusercontent.com/{r["repo"]}/{r["ref"]}/'+urllib.parse.quote(r["path"])
    for n in range(3):
        try:
            data=urllib.request.urlopen(url,timeout=25).read()
            git=hashlib.sha1(f'blob {len(data)}\0'.encode()+data).hexdigest()
            if git!=r["sha"] or hashlib.sha256(data).hexdigest()!=hashes[r["dst"]]:
                raise ValueError(f'Pin mismatch: {r["dst"]}')
            p.write_bytes(data)
            return r["dst"]
        except Exception:
            if n==2: raise
            sleep(.5)
with concurrent.futures.ThreadPoolExecutor(max_workers=8) as ex:
    result=list(ex.map(get,pins))
print(f"Verified {len(result)} upstream blobs")
