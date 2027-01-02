#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# Read exact private FMX container, decompress WASM only. No HTML/DSP execution.
import argparse,zipfile,json,base64,gzip,hashlib,subprocess,re,collections,pathlib,tempfile
p=argparse.ArgumentParser();p.add_argument('kit');p.add_argument('objdump');a=p.parse_args()
def u(b,i):
 x=s=0
 while True:
  c=b[i];i+=1;x|=(c&127)<<s;s+=7
  if c<128:return x,i
  if s>35:raise ValueError("ULEB")
def name(b,i):
 n,i=u(b,i);return b[i:i+n].decode(),i+n
def limits(b,i):
 fl,i=u(b,i);lo,i=u(b,i);hi=None
 if fl&1:hi,i=u(b,i)
 return (fl,lo,hi),i
def read_wasm(b):
 assert b[:8]==b'\0asm\1\0\0\0';i=8;nf=0;exports={};mem=[];ncode=None;imports=[]
 while i<len(b):
  sec=b[i];n,j=u(b,i+1);i=j+n
  if sec==2:
   count,j=u(b,j)
   for _ in range(count):
    mod,j=name(b,j);nm,j=name(b,j);k=b[j];j+=1
    if k==0:_,j=u(b,j);imports.append(mod+'.'+nm);nf+=1
    elif k==1:j+=1;_,j=limits(b,j)
    elif k==2:m,j=limits(b,j);mem.append(m)
    elif k==3:j+=2
    else:raise ValueError(k)
  if sec==5:
   count,j=u(b,j)
   for _ in range(count):m,j=limits(b,j);mem.append(m)
  if sec==7:
   count,j=u(b,j)
   for _ in range(count):
    nm,j=name(b,j);k=b[j];j+=1;index,j=u(b,j)
    if k==0:exports[nm]=index
  if sec==10:ncode,_=u(b,j)
 return nf,exports,mem,ncode,imports
def audit(b,dis):
 nf,ex,mem,ncode,imports=read_wasm(b)
 fn=nf-1;calls=collections.defaultdict(set);grow=collections.Counter();indirect=set()
 for l in dis.splitlines():
  if re.match(r'^\w+ <.*>:$',l) and '<CODE>' not in l:fn+=1;continue
  if '\tmemory.grow\t' in l:grow[fn]+=1
  if re.search(r'\t(?:call_indirect|return_call_indirect)\b',l):indirect.add(fn)
  x=re.search(r'\t(?:call|return_call)\t(\d+)\b',l)
  if x:calls[fn].add(int(x.group(1)))
 assert fn+1-nf==ncode,(fn,nf,ncode)
 def reach(x):
  seen=set();stack=[x]
  while stack:
   v=stack.pop()
   if v in seen:continue
   seen.add(v);stack+=list(calls[v]-seen)
  return {"function":x,"direct_reaches_grow":sorted(seen&set(grow)),"indirect_reachable":sorted(seen&indirect)}
 return {"memory_limits":mem,"import_functions":imports,"defined_functions":ncode,"grow_functions":dict(grow),"exports":{k:reach(v) for k,v in ex.items()}}
results=[]
with zipfile.ZipFile(a.kit) as z, tempfile.TemporaryDirectory() as td:
 for f in z.namelist():
  if not f.endswith('.fmx.json'):continue
  data=z.read(f);d=json.loads(data);b=gzip.decompress(base64.b64decode(d['wasm']))
  path=pathlib.Path(td)/"module.wasm";path.write_bytes(b)
  dis=subprocess.check_output([a.objdump,"-d",str(path)],text=True)
  result=audit(b,dis);result["name"]=d["name"];result["container_sha256"]=hashlib.sha256(data).hexdigest();result["wasm_sha256"]=hashlib.sha256(b).hexdigest()
  results.append(result)
print(json.dumps(results,indent=2))
