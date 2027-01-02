#!/usr/bin/env python3
"""SPDX-License-Identifier: GPL-3.0-only
Mechanically relocate project storage in one preprocessed Felucca translation unit.
Compiler AST resolves actual DeclRefExpr identities (not token regex renaming).
Two passes: inventory/layout probe; emit using target-derived size/alignment.
Original declarations are initialization templates and typeof anchors only.
"""
import argparse, csv, json, pathlib, re, struct, hashlib, collections
def read(p): return pathlib.Path(p).read_text()
def wr(p,s): pathlib.Path(p).write_text(s)
def loc(n): return n.get("loc",{}).get("offset")
def rng(n):
 d=n.get("range",{});a=d.get("begin",{});b=d.get("end",{})
 return a.get("offset"),(b.get("offset",0)+b.get("tokLen",0)) if "offset" in b else None
def imm(t):
 t=re.sub(r'\[[^]]*\]','',t).strip()
 # const qualification on the actual object (not pointee)
 return ("const" in t.split("*")[-1].split()) if "*" in t else t.startswith("const ")
def ctype_decl(t,name):
 # Local mutable statics in the pinned TU are primitive/arrays only.
 m=re.fullmatch(r'([A-Za-z_][\w ]*?)(\s*(?:\[\d+\])*)',t)
 if not m: raise ValueError(f"unhandled local static type {t}")
 return m.group(1).strip()+" "+name+m.group(2).replace(" ","")
def parse_ast(ast,src):
 root=json.load(open(ast))
 var={}; all_decl={}; refs=[]; globals_compound=[]; asm=[]
 def walk(n,fn=None,static_init=None):
  k=n.get("kind")
  if k=="FunctionDecl" and any(x.get("kind")=="CompoundStmt" for x in n.get("inner",[])):fn=n.get("name")
  if k=="VarDecl":
   if n.get("id"):all_decl[n["id"]]=n.get("previousDecl")
   isstatic=(fn is None and n.get("storageClass")!="extern") or (fn is not None and n.get("storageClass")=="static")
   if isstatic and loc(n) is not None:
    a,b=rng(n);pos=loc(n);name=n.get("name")
    if a is None or b is None or not name or src[pos:pos+len(name)]!=name:raise ValueError(f"bad storage declaration {name}")
    ini=None
    if n.get("init"):
     expr=[x for x in n.get("inner",[]) if x.get("kind") not in ("AlignedAttr","SectionAttr","UsedAttr","VisibilityAttr","AnnotateAttr")]
     if not expr:raise ValueError(f"missing initializer {name}")
     ini=rng(expr[-1])
     if ini[0] is None or ini[1] is None:raise ValueError(f"bad initializer {name}")
    item=dict(id=n["id"],name=name,fn=fn,type=n["type"]["qualType"],desugared=n["type"].get("desugaredQualType",""),storage=n.get("storageClass"),old=n.get("previousDecl"),loc=pos,start=a,end=b,ini=ini)
    var[n["id"]]=item; static_init=n["id"]
  if k=="DeclRefExpr":
   d=n.get("referencedDecl",{});a,b=rng(n)
   if d.get("kind")=="VarDecl" and a is not None and b is not None:
    refs.append((d["id"],d.get("name"),a,b,fn,static_init))
  if k=="CompoundLiteralExpr" and static_init is not None:globals_compound.append((static_init,rng(n),n.get("type")))
  if k in ("GCCAsmStmt","MSAsmStmt"): asm.append((fn,rng(n)))
  for key in ("inner","array_filler","syntacticForm","semanticForm"):
   children=n.get(key,[])
   if isinstance(children,dict):children=[children]
   for c in children:
    if isinstance(c,dict):walk(c,fn,static_init)
 walk(root)
 def canonical(i):
  seen=set()
  while all_decl.get(i):
   if i in seen: raise ValueError("declaration loop")
   seen.add(i);i=all_decl[i]
  return i
 # Use initialized definition when available; aliases canonicalized.
 defs={}
 for k,v in var.items():
  c=canonical(k)
  if c not in defs or v["ini"] is not None:defs[c]=v
 # Only vars we can prove defined; external libc references separately logged.
 dependencies=collections.defaultdict(set)
 external=set()
 for i,name,a,b,fn,ini in refs:
  c=canonical(i)
  if c not in defs: # automatic variables, externs also present
   continue
  if ini:dependencies[canonical(ini)].add(c)
 chosen={c for c,v in defs.items() if not imm(v["desugared"] or v["type"])}
 changed=True
 while changed:
  n=len(chosen)
  for c,dep in dependencies.items():
   if dep&chosen:chosen.add(c)
  changed=len(chosen)!=n
 # Clang may materialize unnamed static compound literal storage. Reject
 # if a static initializer creates this; requires explicit context handling.
 compounds=[{"name":defs.get(canonical(i),{}).get("name"),"range":r,"type":t} for i,r,t in globals_compound]
 vars=sorted(defs.values(),key=lambda x:x["loc"])
 pos={canonical(v["id"]):i for i,v in enumerate(vars)}
 storage=[]
 for i,v in enumerate(vars):
  c=canonical(v["id"])
  v["index"]=i;v["context"]=c in chosen;v["deps"]=sorted(pos[d] for d in dependencies[c] if d in pos)
  v["refs"]=0;v["all_refs"]=0
  if v["fn"] and v["context"]:v["anchor"]="c2_local_"+str(i)
  else:v["anchor"]=v["name"]
  storage.append(v)
 edits=[];initrefs=collections.defaultdict(list); seen={};allseen=set()
 # Resolve exact reference token from AST source locations. No macro text rewriting
 # (preprocessed by target compiler). References in unevaluated typeof/sizeof
 # are still rewritten; anchors themselves are only referenced unevaluated.
 for i,name,a,b,fn,ini in refs:
  c=canonical(i)
  if c in pos:
   vi=pos[c];key=(a,b,vi)
   if key not in allseen:allseen.add(key);storage[vi]["all_refs"]+=1
  if c not in chosen:continue
  if src[a:b]!=name:raise ValueError(("mismatched token",name,src[a:b],a))
  vi=pos[c]
  key=(a,b)
  if key in seen:
   if seen[key]!=vi:raise ValueError("ambiguous token identity")
   continue
  seen[key]=vi;storage[vi]["refs"]+=1
  if ini is not None:
   initrefs[pos[canonical(ini)]].append([a,b,vi])
  else:edits.append([a,b,vi])
 for v in storage:
  v["initrefs"]=initrefs[v["index"]]
  if v["initrefs"] and not v["context"]:raise ValueError("immutable initializer reaches mutable context")
 manifest={"storage":storage,"edits":edits,"compound":compounds,"asm":asm,"source_sha256":hashlib.sha256(src.encode()).hexdigest()}
 return manifest
def prep(args):
 src=read(args.source)
 if not src.isascii():raise ValueError("preprocessed source not ASCII; byte offset mapping requires explicit adaptation")
 m=parse_ast(args.ast,src)
 if m["compound"]:raise ValueError(f"static compound literals require audit {m['compound']}")
 for fn,(a,b) in m["asm"]:
  if src[a:b] != '__asm__ volatile("" ::: "memory")':raise ValueError(f"unreviewed assembly {fn}")
 # source AST includes system header declarations, but only defined objects are
 # captured; verify there are no external definitions assigned to arena.
 context=[v for v in m["storage"] if v["context"]]
 clones=[]
 for v in context:
  if v["fn"]:
   init=(" = "+src[slice(*v["ini"])]) if v["ini"] else ""
   # local static initializers in pinned TU do not have contextual refs.
   if v["initrefs"]:raise ValueError("local static dependent initializer not supported")
   clones.append("static "+ctype_decl(v["type"],v["anchor"])+init+";")
 probe="\n".join(clones)+"\n__attribute__((used,section(\".c2_layout\"))) static const unsigned long long c2_layout[]={\n"
 probe+=",\n".join(f"sizeof({v['anchor']}), __alignof__({v['anchor']})" for v in context)+"\n};\n"
 wr(args.layout_source,src+"\n"+probe)
 wr(args.manifest,json.dumps(m,indent=2))
 print(f"defined objects={len(m['storage'])}, context={len(context)}, static_local={sum(bool(v['fn']) for v in context)}, runtime_refs={len(m['edits'])}, context_init_refs={sum(len(v['initrefs']) for v in context)}, asm={len(m['asm'])}")
def emit(args):
 src=read(args.source);m=json.load(open(args.manifest));assert hashlib.sha256(src.encode()).hexdigest()==m["source_sha256"]
 raw=pathlib.Path(args.layout_bin).read_bytes()
 context=[v for v in m["storage"] if v["context"]];assert len(raw)==16*len(context)
 cursor=0;al=1
 for v,(size,align) in zip(context,struct.iter_unpack("<QQ",raw)):
  assert size>0 and align>0 and not align&(align-1)
  # Preserve compiler preferred alignment (all original writable IR
  # object alignments <=16 on these targets) even if type-required less.
  actual=max(16,align);cursor=(cursor+actual-1)&~(actual-1);v.update(size=size,align=align,offset=cursor,placed_align=actual);cursor+=size;al=max(al,actual)
 total=(cursor+al-1)&~(al-1)
 def reference(vi):
  v=m["storage"][vi];assert v["context"]
  # Use original lexical variable as type anchor inside its own scope.
  return f"(*((__typeof__({v['name']}) *)(void *)(c2_active + {v['offset']}ULL)))"
 def rewrite(text,edits,base=0):
  for a,b,i in sorted(edits,reverse=True):text=text[:a-base]+reference(i)+text[b-base:]
  return text
 # Original storage remains only as initial value templates and typeof anchors.
 work=rewrite(src,m["edits"])
 clones=[];initializer=[]
 for v in context:
  a=v["anchor"]
  if v["fn"]:
   init=(" = "+src[slice(*v["ini"])]) if v["ini"] else ""
   clones.append("static "+ctype_decl(v["type"],a)+init+";")
  if v["initrefs"]:
   # Rebuild pointer/aggregate initial expression using the new context,
   # not a copy of an original pointer into another context.
   if not v["ini"]:raise ValueError("dependent object has no initializer")
   start,end=v["ini"];ini=rewrite(src[start:end],v["initrefs"],start)
   initializer.append(f"{{ __typeof__({a}) initial = {ini}; __builtin_memcpy(c2_active+{v['offset']}ULL,(const void *)&initial,sizeof(initial)); }}")
  else:
   initializer.append(f"__builtin_memcpy(c2_active+{v['offset']}ULL,(const void *)&{a},sizeof({a}));")
  initializer.append(f"_Static_assert(sizeof({a})=={v['size']}ULL && __alignof__({a})=={v['align']}ULL,\"layout drift {v['index']}\");")
 pre="/* Generated from exact pinned preprocessed source. TLS binds borrowed arena only. */\nstatic _Thread_local unsigned char *c2_active;\n"
 post="\n"+"\n".join(clones)+f"\n#define C2_ARENA_BYTES {total}ULL\n#define C2_ARENA_ALIGN {al}ULL\nstatic void c2_seed(void){{\n"+"\n".join(initializer)+"\n}\n"
 wr(args.output,pre+work+post)
 with open(args.inventory,"w",newline="") as f:
  w=csv.writer(f);w.writerow(["object","scope","type","classification","size","type_alignment","placed_alignment","arena_offset","source_offset","all_decl_refs","rewritten_context_refs","initializer_dependencies"])
  for v in m["storage"]:
   w.writerow([v["name"],v["fn"] or "TU",re.sub(r" at [^:)]+(?=:\d+:\d+\))"," at PREPROCESSED",v["type"]),"context" if v["context"] else "immutable",v.get("size",""),v.get("align",""),v.get("placed_align",""),v.get("offset",""),v["loc"],v["all_refs"],v["refs"],";".join(m["storage"][i]["name"] for i in v["deps"])])
 wr(args.summary,json.dumps(dict(defined=len(m["storage"]),context=len(context),local_context=sum(bool(v["fn"]) for v in context),immutable=len(m["storage"])-len(context),runtime_refs=len(m["edits"]),init_refs=sum(len(v["initrefs"]) for v in context),arena_bytes=total,alignment=al,source_sha256=m["source_sha256"]),indent=2)+"\n")
 print(read(args.summary))
def main():
 p=argparse.ArgumentParser();sub=p.add_subparsers(dest="cmd",required=True)
 q=sub.add_parser("prepare")
 for k in ["source","ast","layout-source","manifest"]:q.add_argument("--"+k,required=True)
 q=sub.add_parser("emit")
 for k in ["source","manifest","layout-bin","output","inventory","summary"]:q.add_argument("--"+k,required=True)
 a=p.parse_args();(prep if a.cmd=="prepare" else emit)(a)
if __name__=="__main__":main()
