"""Real virtual scenarios (isolated target per subprocess); no fault mocking here."""
import sys,json,subprocess,hashlib
from pathlib import Path
from transaction import Target,read,need,H
from driver import Driver
ROOT=Path(sys.argv[1]).resolve();Q=Path(sys.argv[2]).resolve();k=sys.argv[3]
lab=ROOT/'transfer-lab-v4';prev=ROOT/'transfer-lab-v3';wasm=ROOT/'jiant/web/emu'
seeds={'felucca':ROOT/'transfer-lab/native/felucca/flash.bin','skiff':ROOT/'transfer-lab/native/skiff/flash.bin','sloop':ROOT/'transfer-lab/native/sloop/flash.bin','dxsloop':prev/'runs/dxsloop/late-probe/flash.bin','melodee':prev/'runs/melodee/probe/flash.bin','x0x':prev/'runs/x0x/saved-default/flash.bin','jiant':lab/'jiant-init/seed.bin'}
d=Driver(lab,prev,wasm);t=Target(Q/'targets'/(sys.argv[4] if len(sys.argv)>4 else k),d)
seed_hash=H(read(seeds[k]));initial=t.init(k,seeds[k]);print(k,'init',initial['generation'],flush=True)
plan=Q/f'{k}-plan.json';grid=Q/(f'{sys.argv[4]}-strict-grid.json' if len(sys.argv)>4 else f'{k}-strict-grid.json')
subprocess.run(['node',str(Path(__file__).parent.parent/'transfer-v3/compile.mjs'),str(plan),str(grid)],check=True)
g=json.loads(read(grid));ticket=t.prepare(read(plan),g);print(k,'prepare',ticket['id'],flush=True)
j=t.commit(ticket);print(k,j['state'],j.get('reason',''),flush=True)
need(j['state']=='COMMITTED','COMMIT')
need(H(read(seeds[k]))==seed_hash,'SOURCE_CHANGED')
need(t._ptr()['generation']==1 and t._ptr()['snapshotSha256']!=initial['snapshotSha256'],'PUBLISH')
r=json.loads(read(t.tx/j['id']/'stage-receipt.json'))
# Actual rollback with verified original snapshot and fresh identity probe.
back=t.rollback(ticket);need(back['state']=='ROLLED_BACK' and t._ptr()['generation']==2 and t._ptr()['snapshotSha256']==seed_hash,'ROLLBACK')
need(H(read(seeds[k]))==seed_hash,'SOURCE_CHANGED_AFTER_ROLLBACK')
# Repeated operation must fail before stage.
try:t.commit(ticket)
except RuntimeError:pass
else:raise RuntimeError('REPLAY_ACCEPTED')
result={'profile':k,'status':'PASS','initial':initial,'commit':j,'rollback':back,'stageReceipt':r,'sourceImmutable':True,'replayRejected':True,'physicalTxAllowed':False}
(Q/(f'{sys.argv[4]}-result.json' if len(sys.argv)>4 else f'{k}-result.json')).write_text(json.dumps(result,indent=2));print(k,'PASS commit+reopen+rollback, source immutable',flush=True)
