# SPDX-License-Identifier: GPL-3.0-only
from pathlib import Path
from PIL import Image, ImageChops
import hashlib
root=Path("evidence/gui-r4")
pairs=("studio","studio-folded","piano","drum","keys","r4-pistas","r4-piano","r4-drum","r4-mixer","r4-zoom-min","r4-zoom-max","piano-keyboard-vel","drum-vel","mixer","resources")
extra=("piano-vel-folded-light","piano-vel-resized-dark","mixer-scrolled-light")
expected={base+"-"+tone+".png" for base in pairs for tone in ("dark","light")}|{x+".png" for x in extra}
found={p.name for p in root.glob("*.png")}
assert found==expected, (sorted(expected-found),sorted(found-expected))
for name in sorted(found):
    p=root/name
    with Image.open(p) as img:
        assert img.format=="PNG" and img.size==(1920,1200),name
        img.verify()
    print("PASS PNG",name,1920,1200,hashlib.sha256(p.read_bytes()).hexdigest())
for base in pairs:
    with Image.open(root/(base+"-dark.png")) as a, Image.open(root/(base+"-light.png")) as b:
        assert ImageChops.difference(a.convert("RGB"),b.convert("RGB")).getbbox() is not None,base
print(f"PASS {len(found)} virtual PNG, {len(pairs)} palette pairs; Android Canvas; no real tablet or acoustic evidence")
