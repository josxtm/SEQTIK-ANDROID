# SPDX-License-Identifier: GPL-3.0-only
from pathlib import Path
from PIL import Image
import json
root=Path("evidence/gui-r2")
names=[f"{view}-{palette}" for view in ("studio","studio-folded","piano","drum","keys") for palette in ("dark","light")]
def need(ok,message):
    if not ok: raise RuntimeError(message)
def rgb(x):return tuple(bytes.fromhex(x))
def lum(x):
    channels=[v/255 for v in x]
    return sum(a*b for a,b in zip((.2126,.7152,.0722),[v/12.92 if v<=.04045 else ((v+.055)/1.055)**2.4 for v in channels]))
def ratio(a,b):
    x,y=sorted((lum(rgb(a)),lum(rgb(b))))
    return (y+.05)/(x+.05)
for name in names:
    im=Image.open(root/(name+".png")).convert("RGB")
    need(im.size==(1920,1200),name+" geometry")
    need(len(im.getcolors(10000000))>50,name+" nontrivial image")
for pal,grid,colors in (
  ("dark","67706b",["f0a34a","ed779b","66d3bb","b3df5e","85baff","d5a5ff"]),
  ("light","a1a5ad",["a65b07","b22e60","087964","58760e","275ea7","7954aa"])):
    im=Image.open(root/("studio-"+pal+".png")).convert("RGB")
    # Selected Lead lane; avoid notes and borders, check first interior bar boundary.
    x=round((248+1020/8)*1.5); y=round((137+3.2*(514-137)/6)*1200/720)
    need(any(im.getpixel((xx,y))==rgb(grid) for xx in range(x-3,x+4)),pal+" selected row grid")
    palette=dict((c,n) for n,c in im.getcolors(10000000))
    for c in colors:need(palette.get(rgb(c),0)>50,pal+" track color "+c)
contrast={
 "dark_text":ratio("f4f4f7","101116"),"dark_secondary":ratio("b8bac5","101116"),
 "dark_active":ratio("000000","bcff00"),"light_text":ratio("191b20","ffffff"),
 "light_secondary":ratio("4b505b","ffffff"),"light_active":ratio("ffffff","b94900")}
need(all(v>=4.5 for v in contrast.values()),"text contrast")
metrics={"captures":len(names),"size":[1920,1200],"selected_grid":"PASS","six_track_colors_each_palette":"PASS",
 "grid_height_R1_logical":201,"grid_height_R2_open":377,"grid_height_R2_folded":518,
 "relative_expanded_increase_pct":round((377/201-1)*100,2),"relative_folded_increase_pct":round((518/201-1)*100,2),
 "contrast_ratios":{k:round(v,2) for k,v in contrast.items()},
 "scope":"Actual Android Canvas raster via Robolectric, no physical tablet, no audio"}
print(json.dumps(metrics,ensure_ascii=False,indent=2))
