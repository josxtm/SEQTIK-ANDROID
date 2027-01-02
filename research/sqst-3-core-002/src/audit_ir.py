#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Independent LLVM IR audit of generated AST relocation.
At O0, ensure no use of original mutable object templates outside seed;
propagate address dependencies through constant objects. Dead code also checked.
"""
import argparse,re,collections,pathlib,json
p=argparse.ArgumentParser();p.add_argument("ir");p.add_argument("--out",required=True);a=p.parse_args()
lines=pathlib.Path(a.ir).read_text().splitlines();sym=re.compile(r'@[\w.$-]+')
defs={};external=set();mutable=set();aligns={}
for l in lines:
 if not l.startswith('@') or ' = ' not in l:continue
 name,val=l.split(' = ',1);defs[name]=val
 if re.match(r'external\b',val):external.add(name)
 # first storage keyword, rather than substring of string initializer.
 typ=re.search(r'\b(global|constant)\b',val)
 if typ and typ.group(1)=='global' and name not in external:
  mutable.add(name)
  al=re.search(r', align (\d+)(?:,|$)',val)
  if al:aligns[name]=int(al.group(1))
wrapper={'@c2_active','@c2_owner','@c2_serial','@c2_owner_serial','@c2_slots','@c2_fail_stage'}
templates=mutable-wrapper
assert max((aligns.get(s,1) for s in templates),default=1)<=16,'original template alignment > allocated minimum'
dependent=set(templates)
while True:
 more={n for n,v in defs.items() if n not in wrapper and n not in external and set(sym.findall(v))&dependent}
 if more<=dependent:break
 dependent|=more
# LLVM compiler metadata is not storage or a runtime variable.
dependent-={'@llvm.used','@llvm.compiler.used'}
miss=collections.Counter();ext=collections.Counter();seedrefs=collections.Counter();f=None
for l in lines:
 if l.startswith('define '):
  f=re.search(r'@([^ (]+)\(',l).group(1)
 elif l=='}':f=None
 if not f:continue
 for name in sym.findall(l):
  if name in dependent:
   if f=='c2_seed':seedrefs[name]+=1
   else:miss[(f,name)]+=1
  if name in external:ext[(f,name)]+=1
out={'mutable_template_symbols':len(templates),'context_dependent_global_symbols':len(dependent),'max_original_alignment':max((aligns.get(s,1) for s in templates),default=1),'seed_template_refs':sum(seedrefs.values()),'runtime_template_refs':[{'function':f,'symbol':s,'count':n} for (f,s),n in sorted(miss.items())],'external_global_refs':[{'function':f,'symbol':s,'count':n} for (f,s),n in sorted(ext.items())], 'wrapper_state':sorted(wrapper&mutable)}
pathlib.Path(a.out).write_text(json.dumps(out,indent=2)+'\n');print(json.dumps(out,indent=2))
if miss:raise SystemExit(1)
