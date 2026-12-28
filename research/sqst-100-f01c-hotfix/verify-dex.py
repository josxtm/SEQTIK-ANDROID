import re,sys
# Compare decoded instructions, including symbolic references and operands,
# ignoring irrelevant pool references and physical code addresses.
def get(p):
 d={}
 for c in re.split(r'^Class #\d+',open(p,encoding='utf-8',errors='replace').read(),flags=re.M):
  m=re.search(r"Class descriptor\s*: '([^']+)'",c)
  if not m: continue
  name=m[1]
  if not name.startswith('Lorg/mwave/seqtik/'):continue
  # Include field/method declarations and access flags in addition to code.
  code=[]
  for l in c.splitlines():
   if '|' in l and re.match(r'^\s*[0-9a-f]{6}:',l):
    s=l.split('|',1)[1]
    if s.startswith('['):s=re.sub(r'^\[[0-9a-f]+\] ','',s)
    else:
     s=re.sub(r'^\s*[0-9a-f]{4}:\s*','',s);s=re.sub(r'//\s*(?:method|field|string|type|proto|call_site|method_handle)@[0-9a-f]+','',s)
    code.append(s.strip())
   elif re.match(r"\s+(name|type|access|value)\s*:",l):code.append(l.strip())
  d[name]=code
 return d
a,b=map(get,sys.argv[1:3])
allowed={'Studio','ProjectManager','ProjectBackup','ProjectBackupUi'}
same=diff=0
for n in sorted(set(a)|set(b)):
 if n.split('/')[-1].split('$')[0].rstrip(';') in allowed:continue
 if a.get(n)!=b.get(n):
  print('DIFFERENT',n,len(a.get(n,[])),len(b.get(n,[])))
  for v,w in zip(a.get(n,[]),b.get(n,[])):
   if v!=w: print('first difference',v,w);break
  diff+=1
 else:same+=1
print('Non-hotfix app classes equivalent:',same,'/',same+diff)
sys.exit(bool(diff))
