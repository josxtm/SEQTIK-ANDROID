"""Virtual-only dispatcher native / author WASM; no physical MIDI APIs."""
from pathlib import Path
import subprocess,json
from native_driver import Native
from transaction import read,need
class Driver:
 def __init__(self,lab,previous,wasm):
  self.n=Native(lab,previous);self.wasm=Path(wasm).resolve()
 def _jiant(self,mode,snapshot,out,grid=None):
  script=Path(__file__).with_name('jiant.mjs');args=['node',str(script),mode,str(self.wasm),str(snapshot),str(out)]
  if grid is not None:
   out.mkdir(parents=True,exist_ok=False);p=out/'grid.json';p.write_text(json.dumps(grid));args.append(str(p))
  subprocess.run(args,check=True,timeout=90)
  r=json.loads(read(out/'receipt.json'));return r
 def probe(self,profile,snapshot,out):
  if profile=='jiant':return self._jiant('probe',snapshot,out)
  return self.n.probe(profile,snapshot,out)
 def stage(self,profile,snapshot,grid,out):
  if profile=='jiant':
   r=self._jiant('stage',snapshot,out,grid);return out/'staged.bin',r
  return self.n.stage(profile,snapshot,grid,out)
