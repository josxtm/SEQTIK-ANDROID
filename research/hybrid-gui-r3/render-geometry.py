from PIL import Image,ImageDraw,ImageFont
import csv
from pathlib import Path
rows=list(csv.DictReader(open('report/geometry-45.csv')))
names=['HYBRID DARK','GROOVEBOX','NEON DARK','VINTAGE AMBER','ORGANIC','INDUSTRIAL','MONOCHROME','CYBER NEON','RETRO STUDIO']
def num(r,k):return float(r[k])
def thumb(r):
 s=int(r['style']);v=r['view'];im=Image.new('RGB',(640,400),r['background']);d=ImageDraw.Draw(im);fg=r['text'];ac=r['accent'];panel=r['surface'];x=num(r,'x')/2;w=num(r,'width')/2;scale=400/720
 def rect(a,b,c,e,fill,outline=None,rad=0):
  a,b,c,e=map(int,(a,b,c,e));d.rounded_rectangle((a,b,c,e),radius=int(rad),fill=fill,outline=outline)
 def label(x,y,t,col=fg,size=11):d.text((int(x),int(y)),t,fill=col,font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',size))
 def band(part):
  y=num(r,part+'_y')*scale;h=num(r,part+'_h')*scale;return y,h
 for part,title in [('nav','Pistas    Piano roll    Drum grid    Teclado    Mixer'),('tools','EDICIÓN · SNAP · ZOOM · PISTA · SONIDO'),('play','FX   PAD    |    BPM    STOP   PLAY    LOOP    PANIC')]:
  y,h=band(part);rect(x+3,y+1,x+w-3,y+h-1,panel,ac if part=='play' else None,num(r,'corner')/2);label(x+12,y+max(2,h/2-6),title,size=10)
 y,h=band('body');l=x+5;rr=x+w-5;top=y+5;bot=y+h-7;outline=fg
 if v=='PISTAS':
  ltime=x+num(r,'lane')*w/1280;right=rr
  if s in [1,3,8]:right=x+1002*w/1280;rect(right+3,top,rr,bot,panel,ac,4);label(right+6,top+5,'FX · lateral',size=9)
  for j,name in enumerate(['DRUMS','Bass','Lead','Pad','Vox','Extra']):
   a=top+j*(bot-top)/6;b=top+(j+1)*(bot-top)/6
   rect(l,a+2,right,b-2,panel,None,num(r,'corner')/2);label(l+3,a+8,name,size=9)
   for k in range(9):d.line((ltime+(right-ltime)*k/8,a+2,ltime+(right-ltime)*k/8,b-2),fill=fg,width=1)
 elif v in ['PIANO','DRUM']:
  ltime=x+134*w/1280;count=12 if v=='PIANO' else 8
  for j in range(count):
   a=top+j*(bot-top)/count;b=top+(j+1)*(bot-top)/count
   rect(l,a,ltime-2,b-1,panel,None,2);label(l+4,a+2,str(j+1),size=9)
   for k in range(17 if v=='DRUM' else 9):
    pos=ltime+(rr-ltime)*k/(16 if v=='DRUM' else 8);d.line((pos,a,pos,b),fill=panel,width=1)
   d.line((ltime,b,rr,b),fill=panel,width=1)
 elif v=='TECLADO':
  for j in range(14):
   a=l+j*(rr-l)/14;rect(a,top+42,a+(rr-l)/14-1,bot,'#f1f1f1',None,num(r,'corner')/2)
  for j in [1,2,4,5,6,8,9,11,12,13]:
   a=l+j*(rr-l)/14;rect(a-8,top+42,a+8,top+(bot-top)*.68,'#232323',None,2)
  label(l+5,top+8,'ESCALA · ESCUCHA · INSERTAR')
 else:
  width=[168,180,168,184,190,192,168,176,186][s]*w/1280
  for j in range(7):
   if j*width>=w*.80:break
   a=l+j*width;right=min(a+width-4,x+w*.8)
   rect(a,top,right,bot,panel,None,num(r,'corner')/2)
   label(a+3,top+5,str(j+1),size=10)
   mid=(a+right)/2;d.ellipse((mid-9,top+32,mid+9,top+50),outline=ac,width=2)
   d.line((mid-10,top+70,mid-10,bot-20),fill=fg,width=2);rect(mid-16,(top+bot)/2,mid-4,(top+bot)/2+7,ac)
   rect(mid+8,top+70,mid+14,bot-20,r['background'])
  rect(x+w*.81,top,rr,bot,panel,ac,3);label(x+w*.82,top+5,'MASTER',size=10);label(x+w*.82,bot-19,'N/D',size=10)
 count=4 if v=='MIXER' else 11;side=int(r['side'])
 if side==2:
  yy,hh=band('rail');ww=min(64,1240/count)/2;start=(640-count*ww)/2
  for k in range(count):rect(start+k*ww+2,yy+2,start+(k+1)*ww-2,yy+hh-2,panel,ac if k==0 else None,num(r,'corner')/2)
 else:
  rw=640-w;xx=0 if side==0 else w;yy=(720-count*50)/2*scale
  for k in range(count):rect(xx+3,yy+k*50*scale+2,xx+rw-3,yy+(k+1)*50*scale-2,panel,ac if k==0 else None,num(r,'corner')/2)
 return im
for view in ['PISTAS','PIANO','DRUM','TECLADO','MIXER']:
 selected=[r for r in rows if r['view']==view];sheet=Image.new('RGB',(3*640,3*426+34),'#171b20');d=ImageDraw.Draw(sheet)
 d.text((12,8),view+' | 9 perfiles, mismo proyecto vacío | ESQUEMA HOST · NO CAPTURA ANDROID',fill='white',font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',18))
 for i,r in enumerate(selected):
  x=i%3*640;y=34+i//3*426;d.text((x+8,y+3),names[int(r['style'])],fill='white',font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',16));sheet.paste(thumb(r),(x,y+26))
 sheet.save('report/host-'+view+'.png')
