"""New FL family profiles use same documented editor wire semantics, pinned releases only."""
from wire import *
import uuid
def decode(b):return b[0]+128*b[1]-8192
ID={'dxsloop':b'FELUCCA sloopDX 4.0.2 BE','melodee':b'MELODEE v1.6.1'}
def transfer(k,g,n,plan_sha,role=None):
 need(k in ID and n in (16,32,64) and 1<=len(g)<=2 and all(len(t)==n for t in g),'SCOPE')
 events=[];t=5500
 def add(c,*a,kind='echo',meta=None,wait=45):
  nonlocal t
  events.append((t,fl(c,*a),kind,meta));t+=wait
 add(1,kind='identity',wait=150)
 add(5,1,0,kind='desc',meta='BPM');add(5,0,29,kind='desc',meta='LEN');add(5,0,30,kind='desc',meta='DIV')
 add(3,1,0,126,64);add(2,1,0,kind='bpm')
 for tr,track in enumerate(g):
  for param,val in [(29,n),(30,2)]:add(31,tr,param,val,64);add(31,tr,param,kind='param',meta=val)
  for i,s in enumerate(track):
   ns=s['notes'];add(30,tr,i,len(ns),*ns,*([0]*(4-len(ns))),s['time'],s['flags'],s['vel'],kind='step_write')
 add(9,1,0,kind='project',wait=2500)
 # Mutate first working cell after saving. Read verifies it changed before restoring.
 mutation=76 if g[0][0]['notes']==[77] else 77
 add(30,0,0,1,mutation,0,0,0,0,0,87,kind='step_write')
 add(30,0,0,kind='mutation',meta=mutation)
 add(9,0,0,kind='project',wait=2000)
 add(2,1,0,kind='bpm')
 for tr,track in enumerate(g):
  for param,val in [(29,n),(30,2)]:add(31,tr,param,kind='param',meta=val)
  for i,s in enumerate(track):add(30,tr,i,kind='step_read',meta=(tr,i))
 d,r,w=run(k,role or ('transfer-'+str(n)+'-'+uuid.uuid4().hex[:6]),[(t,b) for t,b,_,_ in events])
 try:
  need(r['exit']==0,'EXIT')
  out=[(t,b) for t,d,b in w if d=='out' and b.startswith(b'\xf0\x7dFL')]
  inc=[(t,b) for t,d,b in w if d=='in' and b.startswith(b'\xf0\x7dFL')]
  need(len(out)==len(inc)==len(events),f'COUNTS planned={len(events)} sent={len(out)} received={len(inc)}')
  got=[[] for _ in g]
  for i,(_,a,kind,meta) in enumerate(events):
   ot,ob=out[i];rt,b=inc[i];need(ob==a and a[4]==b[4] and ot<=rt and (i+1==len(out) or rt<out[i+1][0]),f'ORDER {i}')
   a=a[5:-1];b=b[5:-1]
   if kind=='identity':need(b.split(b'\0')[0]==ID[k],'IDENTITY')
   elif kind=='desc':need(b[:2]==a and b[9:].split(b'\0')[0].decode()==meta,'DESC')
   elif kind=='echo':need(a==b,f'ECHO {i} {a.hex()} {b.hex()}')
   elif kind=='bpm':need(b==bytes([1,0,126,64]),'BPM')
   elif kind=='param':need(b[:2]==a and decode(b[2:4])==meta,'PARAM')
   elif kind=='project':need(b==a+b'\x01',f'PROJECT {b.hex()}')
   elif kind=='step_write':need(b[:9]==a[:9] and (not a[2] or b[9]==a[9]),f'STEPWRITE {i}')
   elif kind=='mutation':need(b[:2]==a and b[2]==1 and b[3]==meta,'MUTATION')
   elif kind=='step_read':
    tr,i=meta;nnotes=b[2];need(b[:2]==bytes((tr,i)) and nnotes<=4,'STEPREAD')
    got[tr].append({'notes':list(b[3:3+nnotes]),'time':b[7],'flags':b[8],'vel':b[9] if nnotes else 0})
  need(got==g,'IDENTITY_GRID_MISMATCH')
  r.update(status='PASS',identity=ID[k].decode(),length=n,bpm=126,notes=sum(len(c['notes']) for tr in got for c in tr),cells=n*len(g),exchanges=len(inc),planSha256=plan_sha,got=got,mutate_load_verified=True)
 except Exception as e:r.update(status='FAIL',error=str(e),planSha256=plan_sha)
 (d/'result.json').write_text(json.dumps(r,indent=2));print(k,n,r['status'],r.get('error',''),flush=True);return r
if __name__=='__main__':
 from concurrent.futures import ThreadPoolExecutor
 out=pathlib.Path(sys.argv[1])
 def job(kn):
  k,n=kn;x=json.loads((out/f'{k}-{n}-grid.json').read_text())
  need(x['physicalTxAllowed'] is False and x['firmware']==k and x['bpm']==126,'PLAN')
  r=transfer(k,x['grid'][0],n,x['planSha256']);(out/f'{k}-{n}-result.json').write_text(json.dumps(r,indent=2));return r['status']=='PASS'
 with ThreadPoolExecutor(max_workers=2) as ex:ok=all(list(ex.map(job,[(k,n) for k in ID for n in (16,32,64)])))
 sys.exit(0 if ok else 1)
