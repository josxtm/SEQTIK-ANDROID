"""X0X only: program the virtual panel, then read the genuine backup.
No restore, no raw flash editing, no physical USB."""
from wire import *
import struct,zlib
sys.path.insert(0,str(R/'x0x/tools'))
import x0x_backup as X
WHITE=[14,16,18,20,21,23,25,26,28,30,32,33,35,37,38,40]
def receipt(d,r,w):
 need(r['exit']==0,'EXIT')
 buf=bytearray();end=False
 for t,way,b in w:
  if way!='in':continue
  p=X.parse_frame(b)
  if not p:continue
  c,body=p
  if c==X.BU_REQ:
   off=struct.unpack_from('<I',body)[0];need(off==len(buf),'OFFSET');buf+=body[4:]
  if c==X.BU_END:
   n,crc,status,flags=struct.unpack_from('<IIBB',body);need(status==0 and n==len(buf) and zlib.crc32(buf)==crc and flags==0,'END');end=True
 need(end,'BACKUP_END')
 flags,objs=X.parse(bytes(buf));need(not flags and len(objs)==6,'BACKUP')
 (d/'source.x0b').write_bytes(buf)
 print('backup',len(buf),sha(d/'source.x0b'),[(o,len(b)) for o,b in objs],flush=True)
 a=dict(objs);head=a[2];fmt,l,crc,plen=struct.unpack_from('<4I',head);need(fmt==2 and l<=65535,'STREAM_FORMAT')
 packed=head[16:]+b''.join(a[k][4:] for k in (3,5,6));need(len(packed)==plen,'PACKED_LEN')
 raw=bytearray();p=0
 while p<len(packed):
  c=packed[p];p+=1
  if c<128:
   n=c+1;need(p+n<=len(packed),'TRUNCATED');raw.extend(packed[p:p+n]);p+=n
  else:
   n=(c&127)+3;need(p+2<=len(packed),'TRUNCATED');dist=1+int.from_bytes(packed[p:p+2],'little');p+=2
   need(0<dist<=len(raw),'LZ_DISTANCE')
   for _ in range(n):raw.append(raw[-dist])
  need(len(raw)<=l,'RAW_LENGTH')
 need(len(raw)==l and zlib.crc32(raw)==crc,'RAW_CRC')
 (d/'decoded.raw').write_bytes(raw)
 print('raw',len(raw),hex(crc),flush=True)
 return a,raw
if __name__=='__main__':
 # Explicit native virtual key actions only. Press SAVE first, no edits.
 keys='2500:SAVE,2590:SAVE^'
 d,r,w=run('x0x','saved-default',[(2100,fl(1)),(4500,X.frame(X.BU_REQ,X.MAGIC))],keys=keys)
 a,raw=receipt(d,r,w)
 print('initial settings',a[0].hex(),'initial bass',raw[200:220].hex())

def program(plan,out):
 """X0X monophonic profile: one section on fresh virtual 303A.
 Retain rests, reject unsupported pitches; no accent/slide/velocity mapping."""
 x=json.loads(pathlib.Path(plan).read_text());n=x['steps'];g=x['grid'];need(x['schema']=='seqtik.fm1-lab-grid/v1' and x['firmware']=='x0x' and x['physicalTxAllowed'] is False and x['hardwareExportable'] is False and x['bpm']==126 and n in (16,32,64) and len(g)==len(g[0])==1 and len(g[0][0])==n,'SCOPE')
 steps=g[0][0]
 need(all(len(c['notes'])<=1 and all(12<=v<=108 for v in c['notes']) and c['flags']==0 and c['time']==(0 if c['notes'] else 2) for c in steps),'GRID')
 # initial genuine default project from saved-default backup, fresh new virtual flash
 base=R/'runs/x0x/saved-default'
 raw0=(base/'decoded.raw').read_bytes()
 layout=json.loads((R/'layout.json').read_text());need(layout=={'pattern':528,'bassOffset':200,'bassSize':144,'noteOffset':0,'flagsOffset':1,'lenOffset':128,'rateOffset':129,'dirOffset':130,'transposeOffset':131},'LAYOUT')
 b0=layout['bassOffset'];need(raw0[b0+128:b0+132]==bytes([16,0,0,24]) and all(raw0[b0+2*i+1]==0 for i in range(64)),'DEFAULT_BASS')
 ev=[];t=2600
 def add(t,s):ev.append((t,s))
 def tap(s,dt=300):
  nonlocal t
  add(t,s);add(t+90,s+'^');t+=dt
 # HOME+SELECT changes tempo by one from 125; 303A = two ALGORITHM detents, then SEQ.
 add(t,'HOME');add(t+110,'e0:1');add(t+220,'HOME^');t+=500
 add(t,'e1:1');t+=300;add(t,'e1:1');t+=300;tap('SEQ')
 if n>16:
  # Slow individual detents avoid UI acceleration on LENGTH.
  for _ in range(n-16):add(t,'e2:1');t+=260
 for i,c in enumerate(steps):
  if i and i%16==0:tap('1') # OCT+ pages, no held step.
  if not c['notes']:continue
  key=str(WHITE[i%16]);pitch=c['notes'][0];delta=pitch-raw0[b0+i*2]
  add(t,key)
  if delta:add(t+100,'e2:'+str(delta))
  hold=300+abs(delta)*30
  add(t+hold,key+'^');t+=hold+160
 tap('SAVE',600);t+=1800
 keys=','.join(f'{a}:{b}' for a,b in ev)
 role='program-'+str(n)+'-'+__import__('uuid').uuid4().hex[:6]
 d,r,w=run('x0x',role,[(2100,fl(1)),(t,X.frame(X.BU_REQ,X.MAGIC))],keys=keys,seed=base/'flash.bin')
 try:
  need(any(b.startswith(fl(1)[:-1]) and b[5:].startswith(b'X0X 1.3.1 BETA\0') for _,way,b in w if way=='in'),'IDENTITY')
  a,raw=receipt(d,r,w)
  tempo=int.from_bytes(a[0][16:18],'little');need(tempo==1260,f'TEMPO {tempo}')
  need(raw[b0+128:b0+132]==bytes([n,0,0,24]),f'LENGTH/RATE {raw[b0+128:b0+132].hex()}')
  actual=[];expected_raw=bytearray(raw0);expected_raw[b0+128]=n
  for i,c in enumerate(steps):
   pitch,flags=raw[b0+i*2:b0+i*2+2];actual.append({'pitch':pitch if flags&3==1 else None,'flags':flags})
   if c['notes']:
    expected_raw[b0+i*2]=c['notes'][0];expected_raw[b0+i*2+1]=1
   need((flags==1 and c['notes']==[pitch]) or (flags==0 and not c['notes']),f'STEP {i} pitch={pitch} flags={flags} expected={c["notes"]}')
  need(raw==expected_raw,'UNRELATED_PROJECT_DATA_CHANGED')
  flags,initial=X.parse((base/'source.x0b').read_bytes());before=dict(initial)
  need(a[1]==before[1],'SOUND_CHANGED')
  v=bytearray(before[0]);v[16:18]=int(1260).to_bytes(2,'little');need(a[0]==v,'SETTINGS_OTHER_CHANGED')
  r.update(status='PASS',planSha256=x['planSha256'],notes=x['noteCount'],cells=n,bpm=126,velocity='NOT_REPRESENTED',actual=actual,backupSha256=sha(d/'source.x0b'),unchanged_other_patterns=True,rawSha256=sha(d/'decoded.raw'))
 except Exception as e:r.update(status='FAIL',error=str(e),planSha256=x['planSha256'])
 (d/'result.json').write_text(json.dumps(r,indent=2));pathlib.Path(out).write_text(json.dumps(r,indent=2));print('X0X',n,r['status'],r.get('error',''),flush=True)
 return r['status']=='PASS'
