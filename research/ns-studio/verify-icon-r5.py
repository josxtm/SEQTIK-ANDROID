from pathlib import Path
import hashlib,zipfile
from PIL import Image,ImageChops
base=Path('.')
orig=base/'packaging/icon-original/SEQTIK-STUDIO.png'
assert hashlib.sha256(orig.read_bytes()).hexdigest()=='a0bfacc6910038858045d19f2e1137d1d205488aae0586f1ce0a00a43ef4eae1'
im=Image.open(orig).convert('RGB'); assert im.size==(1920,1200)
square=im.crop((360,0,1560,1200))
# Crop only removes black margins; no actual artwork lies outside crop.
for crop in [im.crop((0,0,360,1200)),im.crop((1560,0,1920,1200))]:
    assert max(max(v) for v in crop.getextrema())<=3
for d,n in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    folder=base/'res'/('mipmap-'+d)
    legacy=Image.open(folder/'ic_launcher.png')
    assert legacy.size==(n,n)
    assert ImageChops.difference(legacy,square.resize((n,n),Image.Resampling.LANCZOS)).getbbox() is None
    size=round(n*108/48); edge=round(size*46/108); at=(size-edge)//2
    expected=Image.new('RGB',(size,size));expected.paste(square.resize((edge,edge),Image.Resampling.LANCZOS),(at,at))
    adaptive=Image.open(folder/'ic_launcher_foreground.png')
    assert adaptive.size==(size,size)
    assert ImageChops.difference(adaptive,expected).getbbox() is None
    print('PASS',d,n,size,'exact resample and adaptive zone')
print('PASS original SHA-256, five densities, no re-design')
