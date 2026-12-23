"""Actual official WASM stage followed by cancellation before publication."""
import sys,json,subprocess
from pathlib import Path
from transaction import Target,read,H,need
from driver import Driver
root=Path(sys.argv[1]).resolve();q=Path(sys.argv[2]).resolve()
d=Driver(root/'transfer-lab-v4',root/'transfer-lab-v3',root/'jiant/web/emu')
t=Target(q/'targets/jiant',d);before=t._ptr()
plan=q/'jiant-cancel-plan.json';grid=q/'jiant-cancel-grid.json'
subprocess.run(['node',str(Path(__file__).parent.parent/'transfer-v3/compile.mjs'),str(plan),str(grid)],check=True)
ticket=t.prepare(read(plan),json.loads(read(grid)))
# Hook after actual isolated verification. Cancellation is registered through the same gate as normal CLI.
original=d.stage
def stage(*args):
 result=original(*args);need(t.cancel(ticket['id'])=='CANCEL_REQUESTED','CANCEL');return result
d.stage=stage
j=t.commit(ticket);need(j['state']=='CANCELLED' and t._ptr()==before,'CANCEL_PUBLISHED')
r=json.loads(read(t.tx/j['id']/'stage-receipt.json'));need(r['verifiedReopen'] is True,'NO_REAL_STAGE')
(q/'jiant-cancel-result.json').write_text(json.dumps({'status':'PASS','phase':'REAL_WASM_STAGED_CANCELLED','before':before,'after':t._ptr(),'journal':j,'stageReceipt':r,'physicalTxAllowed':False},indent=2));print('PASS: actual WASM stage verified, cancellation left published pointer unchanged')
