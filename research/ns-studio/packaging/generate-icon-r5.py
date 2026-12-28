"""Resample the owner's approved PNG only. No drawing or generative substitute."""
from pathlib import Path
from PIL import Image
import hashlib
root=Path(__file__).resolve().parents[1]
src=root/'packaging/icon-original/SEQTIK-STUDIO.png'
assert hashlib.sha256(src.read_bytes()).hexdigest()=='a0bfacc6910038858045d19f2e1137d1d205488aae0586f1ce0a00a43ef4eae1'
im=Image.open(src).convert('RGB')
assert im.size==(1920,1200)
# Original has uniform black horizontal margins; centered square preserves entire mark.
square=im.crop((360,0,1560,1200))
for density,n in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    folder=root/'res'/('mipmap-'+density)
    folder.mkdir(parents=True,exist_ok=True)
    square.resize((n,n),Image.Resampling.LANCZOS).save(folder/'ic_launcher.png')
    size=round(n*108/48)
    # A 64dp square has a diagonal of ~90dp; fit all drawn artwork inside
    # adaptive mask's guaranteed 66dp circle using a 46dp square (65.1dp diagonal).
    edge=round(size*46/108)
    foreground=Image.new('RGB',(size,size),(0,0,0))
    foreground.paste(square.resize((edge,edge),Image.Resampling.LANCZOS),((size-edge)//2,(size-edge)//2))
    foreground.save(folder/'ic_launcher_foreground.png')
out=root/'res/mipmap-anydpi-v26';out.mkdir(parents=True,exist_ok=True)
(out/'ic_launcher.xml').write_text('<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android"><background android:drawable="@android:color/black"/><foreground android:drawable="@mipmap/ic_launcher_foreground"/></adaptive-icon>\n')
