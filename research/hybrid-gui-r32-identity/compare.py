from PIL import Image,ImageDraw
from pathlib import Path
import csv,hashlib,zipfile,os
D=Path(os.environ['D'])
z=zipfile.ZipFile('../ref.zip')
inv=(D.parent/'hybrid-gui-r3/reference-inventory.txt').read_text()
assert z.testzip()==None and len(z.read('SEQTIK-disenos/F-Papel.html'))==27229
files=[n for n in z.namelist() if n.endswith(('.html','.png'))]
assert len(files)==20 and all(hashlib.sha256(z.read(n)).hexdigest() in inv for n in files)
print('20/20 references CRC SHA')
styles=['HYBRID DARK','GROOVEBOX','NEON DARK','VINTAGE AMBER','ORGANIC','INDUSTRIAL','MONOCHROME','CYBER NEON','RETRO STUDIO']
with open(D/'matrix.csv','w') as f:
 w=csv.writer(f);w.writerow(['id','style','view','color_sha256','grayscale_pixel_sha256','host'])
 for view in 'Tracks Piano Drums Keys Mixer Pad DSP Styles Dock'.split():
  page=Image.new('RGB',(1920,1284),'#262626');draw=ImageDraw.Draw(page);seen=set()
  for i,name in enumerate(styles):
   p=Path('shots')/(str(i)+view+'.png')
   im=Image.open(p).convert('RGB');assert im.size==(1920,1200)
   gray=hashlib.sha256(im.convert('L').tobytes()).hexdigest();seen.add(gray)
   x=i%3*640;y=i//3*428
   draw.text((x+10,y+6),name+'   /   '+view+'   /   Robolectric API 34',fill='white')
   page.paste(im.resize((640,400),Image.Resampling.LANCZOS),(x,y+28))
   w.writerow([i,name,view,hashlib.sha256(p.read_bytes()).hexdigest(),gray,'Robolectric native 34'])
  assert len(seen)==9
  page.save(D/(view+'.webp'),quality=92);page.convert('L').save(D/(view+'-gray.webp'),quality=90)
  print(view,'9 renders, 9 distinct grayscale hashes')
