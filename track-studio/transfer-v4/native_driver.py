"""Adapter over V0.3 wire helper; all operations execute in virtual cloned snapshots."""
import sys,pathlib,json,uuid,subprocess,shutil,hashlib
from pathlib import Path
from transaction import PROFILES,need,H,read
PINS={'felucca':'fdc33af18a8af69a5c4a490afe94e116a5b486608ebb0a17ecb6e539ee3c4ebe','skiff':'a1823a4dc42b130fb7b29272fc093610a21dca7dead790c1bfa387c8852a1d8e','sloop':'b0446effb840740a3aa5c386ce004e79334e4f833d48d82a9eb5edbfde92ae67','dxsloop':'286ef5db0b3c683b6a4994cce921d467a338b904b82fe34a94a200eadf48fc16','melodee':'8555dc54670a9e39b352e228cf5fb5ecc877fc2b702f19631f155dd85e58ba66','x0x':'bf42d520804739ce298ebbfdb13176731851b85f95c4c451ce646bc31f91d07b'}
ID={'felucca':'FELUCCA v1.8.4','skiff':'FELUCCA v2.8','sloop':'FELUCCA SLOOP 2.8.5','dxsloop':'FELUCCA sloopDX 4.0.2 BE','melodee':'MELODEE v1.6.1','x0x':'X0X 1.3.1 BETA'}
class Native:
 def __init__(self,lab,previous):
  self.lab=Path(lab).resolve();self.previous=Path(previous).resolve()
  pins={'wire.py':'4c77ece9e711c116372b23d2677be09fd2274db6281469cd2255bc74d040d3ab','x0x_panel.py':'2ed45340b1afee9bf07ef936ec08c8f49c5e6ec73395e86dbc8392a6006c05dc','../jiant/runtime/isolation.py':'e8431a580837a28556170d40876addad9192175b8c55a85d18a6f8d06026f327'}
  for name,h in pins.items():need(H(read((self.previous/name).resolve()))==h,'ADAPTER_SOURCE_SHA '+name)
  sys.path.insert(0,str(self.previous));import wire
  self.w=wire;self.w.R=self.lab;self.w.PINS=dict(PINS)
 def _run(self,k,role,events,seed=None,keys=''):
  # Original verified wire helper checks exact firmware/engine and isolation per run.
  return self.w.run(k,role,[(t,self.w.fl(c,*a)) for t,c,a,*_ in events],keys=keys,seed=seed)
 def _verify(self,k,r,w,events,grid=None):
  need(r['exit']==0,'NATIVE_EXIT')
  out=[(t,b) for t,d,b in w if d=='out' and b.startswith(b'\xf0\x7dFL')]
  inc=[(t,b) for t,d,b in w if d=='in' and b.startswith(b'\xf0\x7dFL')]
  need(len(out)==len(inc)==len(events),'MISSING_RESPONSE')
  got=[[] for _ in grid] if grid is not None else []
  for i,(t,c,a,kind,meta) in enumerate(events):
   ot,ob=out[i];rt,b=inc[i];need(ob==self.w.fl(c,*a) and b[4]==c and ot<=rt and (i+1==len(out) or rt<out[i+1][0]),'WIRE_ORDER')
   data=list(b[5:-1])
   if kind=='identity':need(bytes(data).split(b'\0')[0].decode()==ID[k],'IDENTITY')
   elif kind=='echo':need(data==a,'ECHO')
   elif kind=='desc':need(data[:2]==a and bytes(data[9:]).split(b'\0')[0].decode()==meta,'DESC')
   elif kind=='project':need(data==a+[1],'PROJECT')
   elif kind=='list':need(data[1]==0,'SKIFF_POOL')
   elif kind=='stepwrite':need(data[:9]==a[:9] and (not a[2] or data[9]==a[9]),'STEPWRITE')
   elif kind=='bpm':need(data==[1,0,126,64],'BPM')
   elif kind=='param':need(data[:2]==a and data[2]+128*data[3]-8192==meta,'PARAM')
   elif kind=='read':
    tr,idx=meta;need(data[:2]==[tr,idx] and data[2]<=4,'STEPREAD')
    got[tr].append({'notes':data[3:3+data[2]],'time':data[7],'flags':data[8],'vel':data[9] if data[2] else 0})
  if grid is not None:need(got==grid,'READBACK_GRID_MISMATCH')
  return len(inc),got
 def _events(self,k,grid=None,write=False,n=16):
  es=[];t=5500
  def add(c,*a,kind='echo',meta=None,wait=45):
   nonlocal t;es.append((t,c,list(a),kind,meta));t+=wait
  add(1,kind='identity',wait=150)
  if grid is None:return es
  for s,id_,label in [(1,0,'BPM'),(0,29,'LENGTH' if k=='skiff' else 'LEN'),(0,30,'DIV')]:add(5,s,id_,kind='desc',meta=label)
  if write:
   add(3,1,0,126,64)
   for tr,track in enumerate(grid):
    if k=='skiff':add(82,7,tr,0,kind='list',wait=150);add(82,3,tr,0,kind='list',wait=150)
    for param,val in [(29,n),(30,2)]:add(31,tr,param,val,64)
    for i,c in enumerate(track):
     ns=c['notes'];add(30,tr,i,len(ns),*ns,*([0]*(4-len(ns))),c['time'],c['flags'],c['vel'],kind='stepwrite')
    if k=='skiff':add(82,5,tr,0,1,kind='list',wait=150)
   add(9,1,0,kind='project',wait=2500)
  add(9,0,0,kind='project',wait=2000)
  if k=='skiff':
   for tr in range(len(grid)):add(82,3,tr,0,kind='list',wait=150)
  add(2,1,0,kind='bpm')
  for tr in range(len(grid)):
   for param,val in [(29,n),(30,2)]:add(31,tr,param,kind='param',meta=val)
   for i in range(n):add(30,tr,i,kind='read',meta=(tr,i))
  return es
 def probe(self,k,snapshot,out):
  out.mkdir(parents=True,exist_ok=False);h=H(read(snapshot));need(len(read(snapshot))==1048576,'NATIVE_FLASH_GEOMETRY')
  es=self._events(k)
  d,r,w=self._run(k,'probe-'+uuid.uuid4().hex,es,seed=snapshot)
  ex,_=self._verify(k,r,w,es)
  need(H(read(snapshot))==h,'SOURCE_MUTATED')
  r.update(status='PASS',profile=k,version=PROFILES[k],snapshotSha256=h,identity=ID[k],physicalTxAllowed=False,exchanges=ex)
  (out/'native-receipt.json').write_text(json.dumps(r,indent=2));return r
 def stage(self,k,backup,g,out):
  out.mkdir(parents=True,exist_ok=False);need(g['firmware']==k and g['bpm']==126,'PROFILE')
  n=g['steps'];grid=g['grid'][0];need(n in (16,32,64) and 1<=len(grid)<=2,'SCOPE')
  if k=='x0x':return self._x0x(backup,g,out)
  h=H(read(backup));es=self._events(k,grid,True,n)
  role='write-'+uuid.uuid4().hex;d,r,w=self._run(k,role,es,seed=backup);ex,got=self._verify(k,r,w,es,grid)
  stage=out/'staged.bin';shutil.copyfile(d/'flash.bin',stage)
  e2=self._events(k,grid,False,n);d2,r2,w2=self._run(k,'reopen-'+uuid.uuid4().hex,e2,seed=stage);ex2,got2=self._verify(k,r2,w2,e2,grid)
  need(H(read(backup))==h and got==got2,'STAGE_REOPEN')
  (out/'write.json').write_text(json.dumps(r,indent=2));(out/'reopen.json').write_text(json.dumps(r2,indent=2))
  receipt={'scope':'virtual clone, not physical rollback','status':'PASS','profile':k,'version':PROFILES[k],'identity':ID[k],'planSha256':g['planSha256'],'snapshotSha256':H(read(stage)),'notes':g['noteCount'],'cells':n*len(grid),'verifiedReopen':True,'physicalTxAllowed':False,'exchanges':ex+ex2,'got':got2,'writeReceiptSha256':H(read(out/'write.json')),'reopenReceiptSha256':H(read(out/'reopen.json'))}
  return stage,receipt
 def _x0x(self,backup,g,out):
  # V0.3 panel executor is admitted only from a freshly saved DEFAULT snapshot.
  # Its original source code and upstream backup reader are reused in a new private workspace.
  default=self.previous/'runs/x0x/saved-default'
  need(H(read(backup))==H(read(default/'flash.bin')),'X0X_ONLY_VERIFIED_DEFAULT')
  for name,h in {'x0x_backup.py':'6aa90ece369e64d9018e2472375763533a51d552e21464fd9f9b60008dc0e060','fm1_install.py':'5f3a98e989e6d5b0e26c5428d50c17bb7fa7c81187828f14af08548b16fe5883'}.items():need(H(read(self.previous/'x0x/tools'/name))==h,'X0X_UPSTREAM_SOURCE_SHA')
  sys.path.insert(0,str(self.previous/'x0x/tools'));import x0x_panel as x
  old_r=x.R;old_w=self.w.R
  try:
   root=out/'x0x-work';root.mkdir();(root/'originals').mkdir();shutil.copyfile(self.lab/'originals/x0x.fwsc',root/'originals/x0x.fwsc')
   b=root/'runs/x0x/saved-default';b.mkdir(parents=True)
   for name in ('source.x0b','decoded.raw'):shutil.copyfile(default/name,b/name)
   shutil.copyfile(backup,b/'flash.bin');shutil.copyfile(self.previous/'layout.json',root/'layout.json')
   x.R=root;self.w.R=root
   gp=out/'grid.json';gp.write_text(json.dumps(g));rr=out/'program.json'
   need(x.program(gp,rr),'X0X_PROGRAM')
   ds=list((root/'runs/x0x').glob('program-*'));need(len(ds)==1,'X0X_AMBIGUOUS')
   stage=out/'staged.bin';shutil.copyfile(ds[0]/'flash.bin',stage)
   d,r,w=self.w.run('x0x','reopen-'+uuid.uuid4().hex,[(2100,self.w.fl(1)),(3400,x.X.frame(x.X.BU_REQ,x.X.MAGIC))],seed=stage)
   need(any(b.startswith(self.w.fl(1)[:-1]) and b[5:].startswith(b'X0X 1.3.1 BETA\0') for _,way,b in w if way=='in'),'X0X_REOPEN_IDENTITY')
   x.receipt(d,r,w);need(read(d/'source.x0b')==read(ds[0]/'source.x0b'),'X0X_REOPEN_BACKUP')
   rec=json.loads(read(rr));need(rec['status']=='PASS','X0X_RECEIPT')
   return stage,{'status':'PASS','profile':'x0x','version':PROFILES['x0x'],'identity':ID['x0x'],'snapshotSha256':H(read(stage)),'planSha256':g['planSha256'],'notes':rec['notes'],'cells':rec['cells'],'verifiedReopen':True,'physicalTxAllowed':False,'backupSha256':rec['backupSha256'],'unchangedOtherPatterns':True,'velocity':'NOT_REPRESENTED'}
  finally:x.R=old_r;self.w.R=old_w
