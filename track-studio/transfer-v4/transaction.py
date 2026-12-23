"""Virtual-only transaction journal. Linux local filesystem; no physical transport."""
import os,sys,json,hashlib,uuid,fcntl,pathlib,contextlib,stat
from pathlib import Path
PROFILES={'felucca':'1.8.4','skiff':'2.8','sloop':'2.8.5','jiant':'V10.9.61','dxsloop':'4.0.2','melodee':'1.6.1','x0x':'1.3.1'}
PENDING={'CREATED','RECONCILE_REQUIRED','PREPARED','STAGING','STAGED_VERIFIED','COMMITTING','ROLLBACK_COMMITTING'}
def need(x,msg):
 if not x:raise RuntimeError(msg)
def H(b):return hashlib.sha256(b).hexdigest()
def js(x):return (json.dumps(x,sort_keys=True,separators=(',',':'),ensure_ascii=False)+'\n').encode()
def read(p):
 p=Path(p);need(p.is_file() and not p.is_symlink(),'NOT_REGULAR');return p.read_bytes()
def obj(p):return json.loads(read(p))
def syncdir(d):
 fd=os.open(d,os.O_DIRECTORY|os.O_RDONLY)
 try:os.fsync(fd)
 finally:os.close(fd)
def atomic(p,b,exclusive=False):
 p=Path(p);tmp=p.parent/('.tmp-'+uuid.uuid4().hex)
 try:
  with tmp.open('xb') as f:f.write(b);f.flush();os.fsync(f.fileno())
  if exclusive:os.link(tmp,p);tmp.unlink()
  else:os.replace(tmp,p)
  syncdir(p.parent)
 finally:
  if tmp.exists():tmp.unlink()
def put(p,b):
 if p.exists():need(read(p)==b,'EXISTING_DIFFERENT')
 else:atomic(p,b,exclusive=True)
 need(read(p)==b,'READBACK_MISMATCH')
@contextlib.contextmanager
def lock(p,blocking=False):
 fd=os.open(p,os.O_CREAT|os.O_RDWR|os.O_NOFOLLOW,0o600)
 try:
  flags=fcntl.LOCK_EX|(0 if blocking else fcntl.LOCK_NB)
  try:fcntl.flock(fd,flags)
  except BlockingIOError:raise RuntimeError('TARGET_BUSY')
  yield
 finally:os.close(fd)
def valid_id(s):return isinstance(s,str) and len(s)==32 and all(c in '0123456789abcdef' for c in s)
def digest(s):return isinstance(s,str) and len(s)==64 and all(c in '0123456789abcdef' for c in s)
def pointer(profile,id,gen,h):return {'schema':'seqtik.virtual-target/v1','scope':'VIRTUAL_ONLY','profile':profile,'version':PROFILES[profile],'targetId':id,'generation':gen,'snapshotSha256':h}
class Target:
 def __init__(self,root,driver):
  self.root=Path(root).resolve();self.driver=driver;self.current=self.root/'current.json';self.snaps=self.root/'snapshots';self.tx=self.root/'transactions'
 def _ptr(self):
  need(self.root.is_dir() and not self.root.is_symlink() and self.snaps.is_dir() and not self.snaps.is_symlink() and self.tx.is_dir() and not self.tx.is_symlink(),'TARGET_LAYOUT');p=obj(self.current);need(p.get('profile') in PROFILES and valid_id(p.get('targetId')) and digest(p.get('snapshotSha256')) and type(p.get('generation')) is int and p['generation']>=0,'POINTER')
  need(p==pointer(p['profile'],p['targetId'],p['generation'],p['snapshotSha256']),'POINTER_FIELDS')
  self._snapshot(p['snapshotSha256']);return p
 def _snapshot(self,h):
  need(digest(h),'SHA');p=self.snaps/(h+'.bin');need(H(read(p))==h,'SNAPSHOT_SHA');return p
 def _save(self,b):
  need(type(b) is bytes and 0<len(b)<=4*1024*1024,'SNAPSHOT_SIZE')
  h=H(b);put(self.snaps/(h+'.bin'),b);return h
 def _dir(self,id):
  need(valid_id(id),'TRANSACTION_ID');d=self.tx/id;need(d.is_dir() and not d.is_symlink(),'TRANSACTION_MISSING');return d
 def _write(self,d,j,state,**kw):
  j={**j,**kw,'state':state};atomic(d/'journal.json',js(j));return j
 def _pending(self,exceptid=None):
  for d in self.tx.iterdir():
   if d.is_dir() and d.name!=exceptid and (d/'journal.json').exists():
    need(obj(d/'journal.json')['state'] not in PENDING,'PENDING_RECOVERY')
 def init(self,profile,seed):
  need(profile in PROFILES and not self.root.exists(),'TARGET_EXISTS_OR_UNKNOWN')
  self.root.mkdir(parents=True,mode=0o700);self.snaps.mkdir();self.tx.mkdir()
  with lock(self.root/'target.lock'):
   b=read(seed);h=self._save(b);p=pointer(profile,uuid.uuid4().hex,0,h)
   probe=self.driver.probe(profile,self._snapshot(h),self.root/'init-probe')
   self._probe_ok(p,probe)
   put(self.root/'init-probe.json',js(probe));atomic(self.current,js(p),exclusive=True);return p
 def _probe_ok(self,p,r):
  need(r.get('status')=='PASS' and r.get('profile')==p['profile'] and r.get('version')==p['version'] and r.get('snapshotSha256')==p['snapshotSha256'] and r.get('physicalTxAllowed') is False,'IDENTITY_OR_SNAPSHOT')
 def prepare(self,plan_bytes,grid):
  # grid is supplied by the existing strict compiler, not by a physical caller.
  need(grid.get('schema')=='seqtik.fm1-lab-grid/v1' and grid.get('physicalTxAllowed') is False and grid.get('hardwareExportable') is False and digest(grid.get('planSha256')),'GRID_SCOPE')
  with lock(self.root/'target.lock'):
   self._pending();p=self._ptr();need(grid['firmware']==p['profile'] and grid['firmwareVersion']==p['version'],'PROFILE_MISMATCH')
   need(grid['bpm']==126 and len(grid['grid'])==1 and 1<=len(grid['grid'][0])<=2,'LAB_SCOPE')
   id=uuid.uuid4().hex;d=self.tx/id;d.mkdir(mode=0o700);syncdir(self.tx)
   j={'schema':'seqtik.virtual-journal/v1','id':id,'before':p,'planSha256':grid['planSha256'],'planFileSha256':H(plan_bytes),'gridSha256':H(js(grid)),'state':'CREATED'}
   atomic(d/'journal.json',js(j),exclusive=True)
   try:
    put(d/'plan.json',plan_bytes);put(d/'grid.json',js(grid));put(d/'backup.bin',read(self._snapshot(p['snapshotSha256'])))
    need(H(read(d/'backup.bin'))==p['snapshotSha256'],'BACKUP_SHA')
    probe=self.driver.probe(p['profile'],d/'backup.bin',d/'prepare-probe');self._probe_ok(p,probe);put(d/'probe.json',js(probe))
    ticket={'schema':'seqtik.virtual-ticket/v1','id':id,'target':p,'planSha256':j['planSha256'],'planFileSha256':j['planFileSha256'],'backupSha256':p['snapshotSha256'],'scope':'VIRTUAL_ONLY_NO_PHYSICAL_TX'}
    put(d/'ticket.json',js(ticket));j=self._write(d,j,'PREPARED',ticketSha256=H(js(ticket)));return ticket
   except BaseException as e:self._write(d,j,'ABORTED',reason=str(e));raise
 def _ticket(self,ticket):
  d=self._dir(ticket.get('id'));j=obj(d/'journal.json')
  need(js(ticket)==read(d/'ticket.json') and H(js(ticket))==j['ticketSha256'],'TICKET_MISMATCH')
  need(H(read(d/'plan.json'))==j['planFileSha256'] and H(read(d/'grid.json'))==j['gridSha256'],'PLAN_TAMPER')
  need(H(read(d/'backup.bin'))==j['before']['snapshotSha256'],'BACKUP_TAMPER')
  return d,j
 def cancel(self,id):
  d=self._dir(id)
  with lock(d/'publish.lock',True):
   state=obj(d/'journal.json')['state']
   if state in ('COMMITTING','COMMITTED','RECOVERED_COMMITTED','ROLLBACK_COMMITTING','ROLLED_BACK'):return 'TOO_LATE_OR_RECONCILE'
   if state not in ('PREPARED','STAGING','STAGED_VERIFIED','CREATED'):return 'TERMINAL_'+state
   put(d/'cancel',b'cancel\n');return 'CANCEL_REQUESTED'
 def commit(self,ticket,crash=None):
  with lock(self.root/'target.lock'):
   d,j=self._ticket(ticket);self._pending(j['id']);need(j['state']=='PREPARED','NOT_PREPARED_NO_RETRY')
   before=self._ptr();need(before==j['before'],'STALE_GENERATION')
   if (d/'cancel').exists():return self._write(d,j,'CANCELLED')
   try:
    j=self._write(d,j,'STAGING')
    g=obj(d/'grid.json')
    # stage_fn receives only a private backed-up snapshot, never current mutable state.
    stage,r=self.driver.stage(before['profile'],d/'backup.bin',g,d/'stage')
    need(r.get('status')=='PASS' and r.get('profile')==before['profile'] and r.get('version')==before['version'] and r.get('planSha256')==j['planSha256'] and r.get('notes')==g['noteCount'] and r.get('cells')==sum(len(t) for s in g['grid'] for t in s) and r.get('verifiedReopen') is True and r.get('physicalTxAllowed') is False,'STAGE_RECEIPT')
    need(H(read(d/'backup.bin'))==before['snapshotSha256'] and self._ptr()==before,'BASELINE_CHANGED')
    b=read(stage);need(H(b)==r.get('snapshotSha256'),'STAGE_SHA');h=self._save(b);put(d/'stage-receipt.json',js(r))
    after=pointer(before['profile'],before['targetId'],before['generation']+1,h)
    j=self._write(d,j,'STAGED_VERIFIED',after=after,stageReceiptSha256=H(js(r)))
    if crash=='before-publish':os._exit(91)  # test-only subprocess interruption
    with lock(d/'publish.lock',True):
     if (d/'cancel').exists():return self._write(d,j,'CANCELLED')
     need(self._ptr()==before,'STALE_GENERATION')
     j=self._write(d,j,'COMMITTING');atomic(self.current,js(after))
     if crash=='after-publish':os._exit(92)
     need(self._ptr()==after,'POST_PUBLICATION_READBACK')
     return self._write(d,j,'COMMITTED')
   except Exception as e:
    # Never label cancelled/failed if pointer may have advanced.
    if j['state']=='COMMITTING':return self._write(d,j,'COMMITTING',error=str(e))
    return self._write(d,j,'ABORTED',reason=str(e))
 def recover(self,id):
  with lock(self.root/'target.lock'):
   d=self._dir(id);j=obj(d/'journal.json');p=self._ptr()
   if j['state']=='COMMITTING':
    if p==j.get('after'):return self._write(d,j,'RECOVERED_COMMITTED')
    if p==j['before']:return self._write(d,j,'ABORTED_NO_PUBLICATION')
    return self._write(d,j,'RECONCILE_REQUIRED')
   if j['state']=='ROLLBACK_COMMITTING':
    if p==j.get('rollback'):return self._write(d,j,'ROLLED_BACK')
    if p==j['after']:return self._write(d,j,'COMMITTED',rollbackAttempt='NOT_PUBLISHED')
    return self._write(d,j,'RECONCILE_REQUIRED')
   if j['state'] in ('STAGING','STAGED_VERIFIED','CREATED'):
    return self._write(d,j,'ABORTED_NO_PUBLICATION' if p==j['before'] else 'RECONCILE_REQUIRED')
   return j
 def rollback(self,ticket,crash=None):
  with lock(self.root/'target.lock'):
   d,j=self._ticket(ticket);self._pending(j['id']);need(j['state'] in ('COMMITTED','RECOVERED_COMMITTED'),'NOT_COMMITTED')
   p=self._ptr();need(p==j['after'],'ROLLBACK_STALE')
   r=self.driver.probe(p['profile'],d/'backup.bin',d/'rollback-probe');self._probe_ok(j['before'],r);put(d/'rollback-probe.json',js(r))
   old=self._save(read(d/'backup.bin'));after=pointer(p['profile'],p['targetId'],p['generation']+1,old)
   j=self._write(d,j,'ROLLBACK_COMMITTING',rollback=after);atomic(self.current,js(after))
   if crash=='after-rollback':os._exit(93)
   need(self._ptr()==after,'ROLLBACK_READBACK');return self._write(d,j,'ROLLED_BACK')
