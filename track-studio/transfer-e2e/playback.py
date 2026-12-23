"""Read-only rehearsal of the published virtual snapshot, actual DAC and LCD.
No physical ports, no mutation of the committed state, no synthesis proxy."""
import pathlib,sys,subprocess,hashlib,shutil,json,re,math,array,wave,time,os
from pathlib import Path
from PIL import Image
ROOT=Path(sys.argv[1]).resolve();Q=Path(sys.argv[2]).resolve()
sys.path.insert(0,str(Path(__file__).resolve().parent.parent/'transfer-v4'))
from native_driver import Native,PINS
from transaction import H,read,need
target=Q/'target-felucca';ptr=json.loads(read(target/'current.json'));need(ptr['scope']=='VIRTUAL_ONLY' and ptr['profile']=='felucca' and ptr['generation']==1,'TARGET')
src=target/'snapshots'/(ptr['snapshotSha256']+'.bin');h=H(read(src));need(h==ptr['snapshotSha256'],'SNAPSHOT_SHA')
D=Native(ROOT/'transfer-lab-v4',ROOT/'transfer-lab-v3');w=D.w;fw=ROOT/'transfer-lab-v4/originals/felucca.fwsc'
need(H(read(fw))==PINS['felucca'] and H(read(w.iso.engine))==w.ENGINE,'ORIGINAL_SHA')
p=Q/'playback';p.mkdir();shutil.copyfile(src,p/'flash.bin')
# Project 1 (slot0) load is executed on clone, then query tempo and two tracks' mix.
events=[(5500,w.fl(1)),(5750,w.fl(9,0,0)),(8000,w.fl(2,1,0)),(8250,w.fl(28,0)),(8500,w.fl(28,1))]
(p/'usb.txt').write_text(';'.join(f'{t}:{b.hex()}' for t,b in events))
play=9000;stop=16619;end=17600
(p/'events.txt').write_text(f'{play}:PLAY,{play+90}:PLAY^,{stop}:PLAY,{stop+90}:PLAY^')
def command(extra,f,usb=False):
 c=w.iso.command(p,f.fileno(),extra);c[c.index(str(w.iso.fw))]=str(fw)
 if usb:
  i=c.index('--seccomp');c[i:i]=['--setenv','FM1_USB_SEND','@/work/usb.txt','--setenv','FM1_USB_TRACE','1']
 return c
pre="""import socket,os,errno,pathlib,resource
for f in [socket.AF_INET,socket.AF_INET6,socket.AF_UNIX,socket.AF_NETLINK,socket.AF_PACKET]:
 try: socket.socket(f)
 except OSError as e: assert e.errno==errno.EPERM
 else: raise RuntimeError('socket exposed')
assert not pathlib.Path('/dev/snd').exists() and not pathlib.Path('/dev/bus/usb').exists()
try: os.open('/input.fwsc',os.O_WRONLY)
except OSError as e: assert e.errno in (errno.EROFS,errno.EACCES)
else: raise RuntimeError('original mutable')
assert int(next(x.split()[1] for x in pathlib.Path('/proc/self/status').read_text().splitlines() if x.startswith('CapEff:')),16)==0
assert all(not os.readlink('/proc/self/fd/'+str(i)).startswith('socket:') for i in [0,1,2])
print('PASS: no sockets/physical devices, RO firmware, zero capabilities')"""
with w.iso.filterpath.open('rb') as filt:
 r=subprocess.run(command(['/usr/bin/python3','-c',pre],filt),pass_fds=(filt.fileno(),),stdin=subprocess.DEVNULL,capture_output=True,text=True)
(p/'preflight.log').write_text(r.stdout+r.stderr);need(r.returncode==0,'ISOLATION')
# Stream real LCD frames; retain only six selected original PNG/PPM pairs.
head=b'P6\n240 240\n255\n';size=len(head)+240*240*3
marks={int(ms/16):name for ms,name in [(8750,'before-play'),(9250,'playing01'),(11100,'playing02'),(13000,'playing03'),(15800,'playing04'),(17100,'after-stop')]}
frames=0;selected=[]
with w.iso.filterpath.open('rb') as filt,(p/'run.log').open('wb') as log:
 c=command(['/engine','--midi','none','--fwsc','/input.fwsc','--flash','/work/flash.bin','--shot',str(end),'--usb','--lcd-only','--record','-'],filt,True)
 st=time.monotonic();proc=subprocess.Popen(c,stdin=subprocess.DEVNULL,stdout=subprocess.PIPE,stderr=log,pass_fds=(filt.fileno(),))
 try:
  while True:
   b=proc.stdout.read(size)
   if not b:break
   need(len(b)==size and b.startswith(head),'FRAME_GEOMETRY')
   if frames in marks:
    name=marks[frames];(p/(name+'.ppm')).write_bytes(b);im=Image.frombytes('RGB',(240,240),b[len(head):]);im.save(p/(name+'.png'));need(Image.open(p/(name+'.png')).tobytes()==b[len(head):],'PIXEL_MISMATCH')
    selected.append({'frame':frames,'ms':frames*16,'name':name,'ppmSha256':H(b),'pngSha256':H(read(p/(name+'.png')))})
   frames+=1;need(frames<=1300,'FRAME_LIMIT')
  rc=proc.wait(timeout=5)
 except BaseException:proc.kill();proc.wait();raise
 sec=time.monotonic()-st
need(rc==0 and len(selected)==len(marks),'PLAYBACK_EXIT')
# Verify actual request/response messages.
wire=[(int(m[1]),m[2],bytes.fromhex(m[3])) for m in re.finditer(r'\[\s*(\d+) ms\] usb (out|in):\s+((?:[0-9a-f]{2} ?)+)',(p/'run.log').read_text(errors='replace'))]
wire=[(t,d,b) for t,d,b in wire if b.startswith(b'\xf0\x7dFL') and b.endswith(b'\xf7')]
sent=[(t,b) for t,d,b in wire if d=='out'];recv=[(t,b) for t,d,b in wire if d=='in']
need(len(sent)==len(recv)==len(events),'MISSING_RESPONSE')
for i,((t,a),(ot,ob),(rt,b)) in enumerate(zip(events,sent,recv)):need(ob==a and a[4]==b[4] and ot<=rt and (i+1==len(sent) or rt<sent[i+1][0]),'WIRE_ORDER')
need(recv[0][1][5:].startswith(b'FELUCCA v1.8.4\0') and recv[1][1][5:-1]==bytes([0,0,1]) and recv[2][1][5:-1]==bytes([1,0,126,64]),'IDENTITY_LOAD_TEMPO')
mix=[]
for i in [3,4]:
 x=recv[i][1][5:-1];need(x[0]==i-3 and len(x)==4,'MIX_RESPONSE')
 mix.append({'track':x[0]+1,'level':x[1]+128*x[2]-8192,'mute':x[3]})
raw=p/'audio.raw';need(raw.is_file(),'DAC_CAPTURE_MISSING');pcm=read(raw);need(len(pcm)%4==0,'PCM_GEOMETRY');rate=44118
def window(a,b):
 x=array.array('h');x.frombytes(pcm[round(a*rate/1000)*4:round(b*rate/1000)*4]);need(len(x)>0,'PCM_WINDOW');return x
def stats(x):return {'frames':len(x)//2,'peak':max(abs(i) for i in x),'rms':round(math.sqrt(sum(i*i for i in x)/len(x)),4),'clipped':sum(abs(i)>=32767 for i in x)}
before=stats(window(8500,8900));during=stats(window(play+100,stop-100));after=stats(window(stop+400,end-20));need(during['rms']>max(5,before['rms']*4) and during['clipped']==0,'AUDIO_NOT_ESTABLISHED')
clip=window(play,stop+600)
wav=p/'FELUCCA-SEQTIK-MINIMAL126.wav'
with wave.open(str(wav),'wb') as f:f.setnchannels(2);f.setsampwidth(2);f.setframerate(rate);f.writeframes(clip.tobytes())
need(H(read(src))==h and json.loads(read(target/'current.json'))==ptr,'PUBLISHED_SNAPSHOT_MUTATED')
r={'status':'PASS','scope':'ACTUAL_ORIGINAL_FELUCCA_VIRTUAL_DAC','profile':'felucca','version':'1.8.4','planSha256':json.loads(read(Q/'GUI-PLAN.json'))['sha256'],'snapshotSha256':h,'engineSha256':H(read(w.iso.engine)),'firmwareSha256':H(read(fw)),'wireExchanges':len(recv),'mixReadback':mix,'sampleRate':rate,'channels':2,'rawBytes':len(pcm),'rawSha256':H(pcm),'frames':frames,'selected':selected,'playMs':play,'stopMs':stop,'capturedClipSeconds':len(clip)/2/rate,'audioWindows':{'before':before,'playing':during,'after':after},'wavSha256':H(read(wav)),'elapsedSeconds':round(sec,3),'physicalTxAllowed':False,'publishedSnapshotUnchanged':True}
(p/'PLAYBACK.json').write_text(json.dumps(r,indent=2));print(json.dumps(r,indent=2))
