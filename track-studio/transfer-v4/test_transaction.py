"""Fault controls use synthetic bytes + real filesystem/processes, not firmware."""
import unittest,tempfile,os,time,multiprocessing as mp,json
from pathlib import Path
import transaction as m
from transaction import Target,H,read,js,pointer,atomic
class Mock:
 def __init__(self):self.calls=0;self.mode='good';self.hook=None
 def probe(self,k,s,out):
  out.mkdir(parents=True,exist_ok=False)
  return {'status':'PASS','profile':k if self.mode!='wrongid' else 'skiff','version':m.PROFILES[k],'snapshotSha256':H(read(s)),'physicalTxAllowed':False}
 def stage(self,k,b,g,out):
  self.calls+=1;out.mkdir(parents=True);stage=out/'flash.bin';stage.write_bytes(read(b)+b'|new')
  if self.hook:self.hook()
  if self.mode=='raise':raise OSError('synthetic stage I/O error')
  if self.mode=='mutate':b.write_bytes(b'changed')
  r={'status':'PASS','profile':k,'version':m.PROFILES[k],'planSha256':g['planSha256'],'snapshotSha256':H(read(stage)),'notes':g['noteCount'],'cells':16,'verifiedReopen':True,'physicalTxAllowed':False}
  if self.mode=='badsha':r['snapshotSha256']='f'*64
  if self.mode=='badnotes':r['notes']+=1
  if self.mode=='noreopen':r['verifiedReopen']=False
  return stage,r
def grid(k='felucca'):
 return {'schema':'seqtik.fm1-lab-grid/v1','firmware':k,'firmwareVersion':m.PROFILES[k],'bpm':126,'grid':[[[{} for _ in range(16)]]],'noteCount':1,'planSha256':'a'*64,'physicalTxAllowed':False,'hardwareExportable':False}
class QA(unittest.TestCase):
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory();self.root=Path(self.tmp.name);self.seed=self.root/'seed';self.seed.write_bytes(b'original');self.driver=Mock();self.t=Target(self.root/'t',self.driver);self.initial=self.t.init('felucca',self.seed)
 def tearDown(self):self.tmp.cleanup()
 def prep(self):return self.t.prepare(b'synthetic plan',grid())
 def ptr(self):return self.t._ptr()
 def jdir(self,tk):return self.t.tx/tk['id']
 def test_01_commit_rollback(self):
  tk=self.prep();j=self.t.commit(tk);self.assertEqual(j['state'],'COMMITTED');self.assertEqual(self.ptr()['generation'],1)
  self.assertEqual(self.t.rollback(tk)['state'],'ROLLED_BACK');self.assertEqual(self.ptr()['snapshotSha256'],self.initial['snapshotSha256']);self.assertEqual(self.ptr()['generation'],2)
 def test_02_wrong_profile(self):
  with self.assertRaisesRegex(RuntimeError,'PROFILE_MISMATCH'):self.t.prepare(b'p',grid('skiff'))
  self.assertEqual(self.ptr(),self.initial)
 def test_03_plan_tamper(self):
  tk=self.prep();(self.jdir(tk)/'plan.json').write_bytes(b'tamper')
  with self.assertRaisesRegex(RuntimeError,'PLAN_TAMPER'):self.t.commit(tk)
  self.assertEqual(self.driver.calls,0)
 def test_04_backup_tamper(self):
  tk=self.prep();(self.jdir(tk)/'backup.bin').write_bytes(b'tamper')
  with self.assertRaisesRegex(RuntimeError,'BACKUP_TAMPER'):self.t.commit(tk)
  self.assertEqual(self.ptr(),self.initial)
 def test_05_replay(self):
  tk=self.prep();self.t.commit(tk)
  with self.assertRaisesRegex(RuntimeError,'NOT_PREPARED'):self.t.commit(tk)
  self.assertEqual(self.driver.calls,1)
 def test_06_stale(self):
  tk=self.prep();p=dict(self.initial,generation=1);atomic(self.t.current,js(p))
  with self.assertRaisesRegex(RuntimeError,'STALE_GENERATION'):self.t.commit(tk)
  self.assertEqual(self.driver.calls,0)
 def test_07_cancel_before(self):
  tk=self.prep();self.assertEqual(self.t.cancel(tk['id']),'CANCEL_REQUESTED');self.assertEqual(self.t.commit(tk)['state'],'CANCELLED');self.assertEqual(self.driver.calls,0);self.assertEqual(self.ptr(),self.initial)
 def test_08_cancel_during(self):
  tk=self.prep();self.driver.hook=lambda:self.t.cancel(tk['id'])
  self.assertEqual(self.t.commit(tk)['state'],'CANCELLED');self.assertEqual(self.ptr(),self.initial)
 def test_09_stage_exception(self):
  tk=self.prep();self.driver.mode='raise';self.assertEqual(self.t.commit(tk)['state'],'ABORTED');self.assertEqual(self.ptr(),self.initial)
 def test_10_bad_notes(self):
  tk=self.prep();self.driver.mode='badnotes';self.assertEqual(self.t.commit(tk)['state'],'ABORTED');self.assertEqual(self.ptr(),self.initial)
 def test_11_missing_reopen(self):
  tk=self.prep();self.driver.mode='noreopen';self.assertEqual(self.t.commit(tk)['state'],'ABORTED');self.assertEqual(self.ptr(),self.initial)
 def test_12_bad_sha(self):
  tk=self.prep();self.driver.mode='badsha';self.assertEqual(self.t.commit(tk)['state'],'ABORTED');self.assertEqual(self.ptr(),self.initial)
 def test_13_wrong_identity(self):
  self.driver.mode='wrongid'
  with self.assertRaisesRegex(RuntimeError,'IDENTITY_OR_SNAPSHOT'):self.prep()
  self.assertEqual(self.ptr(),self.initial)
 def test_14_backup_mutation(self):
  tk=self.prep();self.driver.mode='mutate';self.assertEqual(self.t.commit(tk)['state'],'ABORTED');self.assertEqual(self.ptr(),self.initial)
 def test_15_concurrency(self):
  tk=self.prep();ready=mp.Event();release=mp.Event()
  self.driver.hook=lambda:(ready.set(),release.wait(5))
  p=mp.Process(target=self.t.commit,args=(tk,));p.start()
  self.assertTrue(ready.wait(5))
  with self.assertRaisesRegex(RuntimeError,'TARGET_BUSY'):self.t.commit(tk)
  release.set();p.join(5);self.assertEqual(p.exitcode,0);self.assertEqual(self.ptr()['generation'],1)
 def crash(self,tk,where,method='commit'):
  proc=mp.Process(target=getattr(self.t,method),args=(tk,where));proc.start();proc.join(10);return proc.exitcode
 def test_16_crash_before(self):
  tk=self.prep();self.assertEqual(self.crash(tk,'before-publish'),91);self.assertEqual(self.ptr(),self.initial);self.assertEqual(self.t.recover(tk['id'])['state'],'ABORTED_NO_PUBLICATION')
 def test_17_crash_after(self):
  tk=self.prep();self.assertEqual(self.crash(tk,'after-publish'),92);self.assertEqual(self.ptr()['generation'],1);self.assertEqual(self.t.recover(tk['id'])['state'],'RECOVERED_COMMITTED')
  with self.assertRaisesRegex(RuntimeError,'NOT_PREPARED'):self.t.commit(tk)
 def test_18_stale_rollback(self):
  tk=self.prep();self.t.commit(tk);p=dict(self.ptr(),generation=2);atomic(self.t.current,js(p))
  with self.assertRaisesRegex(RuntimeError,'ROLLBACK_STALE'):self.t.rollback(tk)
 def test_19_crash_rollback(self):
  tk=self.prep();self.t.commit(tk);self.assertEqual(self.crash(tk,'after-rollback','rollback'),93)
  self.assertEqual(self.t.recover(tk['id'])['state'],'ROLLED_BACK');self.assertEqual(self.ptr()['snapshotSha256'],self.initial['snapshotSha256'])
 def test_20_snapshot_corruption(self):
  self.t._snapshot(self.initial['snapshotSha256']).write_bytes(b'corrupt')
  with self.assertRaisesRegex(RuntimeError,'SNAPSHOT_SHA'):self.prep()
 def test_21_ticket_tamper(self):
  tk=self.prep();tk['planSha256']='b'*64
  with self.assertRaisesRegex(RuntimeError,'TICKET_MISMATCH'):self.t.commit(tk)
 def test_22_pending_blocks(self):
  tk=self.prep()
  with self.assertRaisesRegex(RuntimeError,'PENDING_RECOVERY'):self.prep()
  self.t.cancel(tk['id']);self.t.commit(tk);self.assertEqual(self.prep()['target'],self.initial)
 def test_23_no_physical(self):
  g=grid();g['physicalTxAllowed']=True
  with self.assertRaisesRegex(RuntimeError,'GRID_SCOPE'):self.t.prepare(b'p',g)
 def test_24_atomic_io_before(self):
  tk=self.prep();fn=m.atomic
  def fail(p,b,exclusive=False):
   if p==self.t.current:raise OSError('synthetic EIO before replace')
   return fn(p,b,exclusive)
  m.atomic=fail
  try:self.assertEqual(self.t.commit(tk)['state'],'COMMITTING')
  finally:m.atomic=fn
  self.assertEqual(self.ptr(),self.initial);self.assertEqual(self.t.recover(tk['id'])['state'],'ABORTED_NO_PUBLICATION')
 def test_25_atomic_io_after(self):
  tk=self.prep();fn=m.atomic
  def fail(p,b,exclusive=False):
   r=fn(p,b,exclusive)
   if p==self.t.current:raise OSError('synthetic EIO after replace')
   return r
  m.atomic=fail
  try:self.assertEqual(self.t.commit(tk)['state'],'COMMITTING')
  finally:m.atomic=fn
  self.assertEqual(self.t.recover(tk['id'])['state'],'RECOVERED_COMMITTED');self.assertEqual(self.ptr()['generation'],1)
 def test_26_reconcile_blocks(self):
  tk=self.prep();self.crash(tk,'after-publish')
  atomic(self.t.current,js(dict(self.ptr(),generation=8)))
  self.assertEqual(self.t.recover(tk['id'])['state'],'RECONCILE_REQUIRED')
  with self.assertRaisesRegex(RuntimeError,'PENDING_RECOVERY'):self.prep()
if __name__=='__main__':unittest.main(verbosity=2)
