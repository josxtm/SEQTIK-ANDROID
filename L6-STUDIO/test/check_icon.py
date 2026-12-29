from pathlib import Path
from PIL import Image
import xml.etree.ElementTree as ET
import zipfile,sys
root=Path(__file__).resolve().parents[1]
a='{http://schemas.android.com/apk/res/android}'
manifest=ET.parse(root/'AndroidManifest.xml').getroot().find('application')
assert manifest.get(a+'icon')=='@mipmap/ic_launcher', 'Manifest missing launcher icon'
assert manifest.get(a+'roundIcon')=='@mipmap/ic_launcher_round'
for qualifier,n in [('ldpi',36),('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
 for f in ['ic_launcher','ic_launcher_round']:
  im=Image.open(root/f'res/mipmap-{qualifier}/{f}.png')
  assert im.size==(n,n), (qualifier,im.size)
  assert im.mode=='RGBA'
  assert im.getpixel((0,0))[3]<255
  assert any(r>190 and 90<g<185 and b<100 and a>200 for r,g,b,a in im.getdata()),f'orange not visible {qualifier}'
for v in [26,33]:
 for f in ['ic_launcher','ic_launcher_round']:
  node=ET.parse(root/f'res/mipmap-anydpi-v{v}/{f}.xml').getroot()
  assert node.tag=='adaptive-icon'
  assert node.find('foreground').get(a+'drawable')=='@drawable/l6_icon_foreground'
  assert node.find('background').get(a+'drawable')=='@color/l6_icon_background'
  assert (node.find('monochrome') is not None)==(v>=33)
fore=ET.parse(root/'res/drawable/l6_icon_foreground.xml').getroot()
assert fore.get(a+'viewportWidth')=='108' and fore.get(a+'viewportHeight')=='108'
assert sum(p.get(a+'name','').startswith('ring') for p in fore)==6
assert all(p.get(a+'pathData') for p in fore)
source=(root/'branding/l6-studio-icon.svg').read_text()
assert 'ZOOM' not in source.upper()
assert source.count('id="ring')==6
if len(sys.argv)>1:
 with zipfile.ZipFile(sys.argv[1]) as z:
  assert z.testzip() is None
  assert 'resources.arsc' in z.namelist()
  for f in ['ic_launcher','ic_launcher_round']:
   for q in ['ldpi','mdpi','hdpi','xhdpi','xxhdpi','xxxhdpi']:
    assert f'res/mipmap-{q}-v4/{f}.png' in z.namelist(), (q,z.namelist())
   for v in [26,33]: assert f'res/mipmap-anydpi-v{v}/{f}.xml' in z.namelist()
print('PASS: manifest, 12 PNG, 4 adaptive XML, 6 encoders, no official logotype, vector and archive if supplied.')
