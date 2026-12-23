"""Invoke the already audited private native_roundtrip library (no new transport).
Requires previous MULTIFIRMWARE-PILOT workspace and fresh isolation preflight."""
import sys,pathlib,json,concurrent.futures,hashlib,subprocess,uuid
ROOT=pathlib.Path(sys.argv[1]).resolve();OUT=pathlib.Path(sys.argv[2]).resolve()
sys.path.insert(0,str(ROOT))
from native_roundtrip import Plan,require,R
class Extended(Plan):
 def program(self,canon,n):
  self.add(1,check='identity',wait=100);self.add(3,1,0,126,64,check='exact')
  for t,track in enumerate(canon):
   if self.k=='skiff':self.sk(7,t,0);self.sk(3,t,0)
   for id,v in [(29,n),(30,2)]:self.add(31,t,id,v,64,check='exact')
   for i,step in enumerate(track):
    a=step['notes'];self.add(30,t,i,len(a),*a,*([0]*(4-len(a))),step['time'],step['flags'],step['vel'],check='stepwrite')
   if self.k=='skiff':self.sk(5,t,0,1)
  self.project(1,0)
 def read_steps(self,n,count):
  self.project(0,0)
  if self.k=='skiff':
   for t in range(count):self.sk(3,t,0)
  self.add(2,1,0,check='bpm')
  for t in range(count):
   for id,v in [(29,n),(30,2)]:self.add(31,t,id,check='param',meta=v)
   for i in range(n):self.add(30,t,i,check='stepread',meta=[0,t,i])
def run(arg):
 k,n,plan=arg
 gridfile=OUT/(plan.stem+'-compiled-'+uuid.uuid4().hex+'.json')
 subprocess.run(['node',str(pathlib.Path(__file__).with_name('compile.mjs')),str(plan),str(gridfile)],check=True)
 x=json.loads(gridfile.read_text())
 require(x['schema']=='seqtik.fm1-lab-grid/v1' and x['firmware']==k and x['steps']==n and x['bpm']==126 and x['physicalTxAllowed'] is False and x['hardwareExportable'] is False,'profile')
 g=x['grid'];require(len(g) in (1,2) and 1<=len(g[0])<=2 and all(len(s)==len(g[0]) and all(len(t)==n for t in s) for s in g),'geometry')
 require(len(g)==1 or (n==16 and len(g[0])==2),'two section scope')
 role='ts-v02-'+plan.stem+'-'+uuid.uuid4().hex[:8]
 if len(g)==2:
  p=Plan(k,role);p.program(g);p.read()
 else:
  p=Extended(k,role);p.program(g[0],n);p.read_steps(n,len(g[0]))
 r=p.run()
 ok=r['status']=='PASS_NATIVE' and all(r['got'][z][:len(g[0])]==g[z] for z in range(len(g)))
 receipt={'status':'PASS' if ok else 'FAIL','planSha256':x['planSha256'],'cells':n*len(g[0])*len(g),'noteCount':x['noteCount'],'receipt':r}
 (OUT/(plan.stem+'-receipt.json')).write_text(json.dumps(receipt,indent=2))
 print(k,n,ok,flush=True);return ok
if __name__=='__main__':
 if len(sys.argv)!=4:raise SystemExit('usage: run-native.py <private previous pilot root> <output> <plan.json>')
 plan=pathlib.Path(sys.argv[3]).resolve()
 raw=json.loads(plan.read_text());p=raw['plan']['preview'];k=p['firmware'];n=p['steps']
 require(k in ['felucca','skiff','sloop'] and n in [16,32,64],'supported target')
 sys.exit(0 if run((k,n,plan)) else 1)
