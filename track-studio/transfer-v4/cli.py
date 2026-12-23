"""User-facing virtual laboratory commands; no physical connector or arbitrary plugin loading."""
import argparse,json,subprocess,tempfile,sys
from pathlib import Path
from transaction import Target,read,js,need
from driver import Driver
def main(argv=None):
 p=argparse.ArgumentParser()
 p.add_argument('--lab',required=True);p.add_argument('--previous-lab',required=True);p.add_argument('--jiant',required=True);p.add_argument('--target',required=True)
 s=p.add_subparsers(dest='op',required=True)
 a=s.add_parser('init');a.add_argument('profile');a.add_argument('seed')
 a=s.add_parser('prepare');a.add_argument('plan')
 for op in ('commit','rollback'):a=s.add_parser(op);a.add_argument('ticket')
 for op in ('recover','cancel'):a=s.add_parser(op);a.add_argument('id')
 a=p.parse_args(argv);d=Driver(a.lab,a.previous_lab,a.jiant);t=Target(a.target,d)
 if a.op=='init':r=t.init(a.profile,a.seed)
 elif a.op=='prepare':
  plan=Path(a.plan).resolve()
  with tempfile.TemporaryDirectory(prefix='seqtik-virtual-grid-') as tmp:
   grid=Path(tmp)/'grid.json'
   compilepath=Path(__file__).parent.parent/'transfer-v3/compile.mjs'
   subprocess.run(['node',str(compilepath),str(plan),str(grid)],check=True,stdout=subprocess.DEVNULL)
   r=t.prepare(read(plan),json.loads(read(grid)))
 elif a.op in ('commit','rollback'):r=getattr(t,a.op)(json.loads(read(a.ticket)))
 else:r=getattr(t,a.op)(a.id)
 print(json.dumps(r,indent=2,ensure_ascii=False))
if __name__=='__main__':main()
