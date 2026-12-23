"""Fresh virtual boot from pinned original, then V0.4 target init."""
from pathlib import Path
import sys
ROOT=Path(sys.argv[1]).resolve();Q=Path(sys.argv[2]).resolve()
sys.path.insert(0,str(Path(__file__).resolve().parent.parent/'transfer-v4'))
from native_driver import Native
from transaction import Target,read,H
d=Native(ROOT/'transfer-lab-v4',ROOT/'transfer-lab-v3')
events=d._events('felucca')
p,r,w=d._run('felucca','e2e-fresh-seed',events)
d._verify('felucca',r,w,events)
seed=p/'flash.bin'
print('NEW_VIRTUAL_SEED',H(read(seed)),len(read(seed)))
t=Target(Q/'target-felucca',d);print('INIT',t.init('felucca',seed))
