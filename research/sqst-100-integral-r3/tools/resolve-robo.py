import urllib.request,urllib.error,xml.etree.ElementTree as ET,re,pathlib,concurrent.futures,collections,zipfile,hashlib
ROOT=pathlib.Path('robo');(ROOT/'deps').mkdir(exist_ok=True);(ROOT/'sdk').mkdir(exist_ok=True);(ROOT/'poms').mkdir(exist_ok=True)
CENT='https://repo.maven.apache.org/maven2/';GOOG='https://dl.google.com/dl/android/maven2/'
def get(g,a,v,ext):
 rel=f'{g.replace(".","/")}/{a}/{v}/{a}-{v}.{ext}'
 p=ROOT/'poms'/f'{g}-{a}-{v}.{ext}'
 if ext!='pom':p=ROOT/'deps'/f'{g}-{a}-{v}.{ext}'
 if p.exists():return p
 urls=[GOOG,CENT] if g.startswith(('androidx.','com.android.')) else [CENT,GOOG]
 for base in urls:
  try:
   with urllib.request.urlopen(base+rel,timeout=60) as r: b=r.read()
   p.write_bytes(b);return p
  except urllib.error.HTTPError as e:
   if e.code not in (404,403):raise
 raise FileNotFoundError(rel)
def parse(p):
 root=ET.fromstring(p.read_bytes())
 for z in root.iter():z.tag=z.tag.split('}')[-1]
 return root
def tx(n,k,default=None):
 return n.findtext(k,default) if n is not None else default
models={}
def model(g,a,v):
 key=(g,a,v)
 if key in models:return models[key]
 root=parse(get(g,a,v,'pom'));parent=root.find('parent');prop={};managed={};deps=[]
 if parent is not None:
  pg,pa,pv=[tx(parent,k) for k in ('groupId','artifactId','version')]
  try: pp,mm,dd=model(pg,pa,pv);prop.update(pp);managed.update(mm)
  except Exception as e: print('PARENT WARN',pg,pa,pv,e,flush=True)
 prop.update({'project.groupId':g,'pom.groupId':g,'project.artifactId':a,'pom.artifactId':a,'project.version':v,'pom.version':v})
 for z in root.findall('properties/*'):prop[z.tag]=z.text or ''
 def sub(s):
  if s is None:return s
  for _ in range(12):
   t=re.sub(r'\$\{([^}]+)\}',lambda m:prop.get(m[1],m[0]),s)
   if t==s:break
   s=t
  return s
 for z in root.findall('dependencyManagement/dependencies/dependency'):
  gg,aa,vv=[sub(tx(z,k)) for k in ('groupId','artifactId','version')]
  if tx(z,'scope')=='import' and tx(z,'type')=='pom' and vv:
   try:managed.update(model(gg,aa,vv)[1])
   except Exception as e:print('BOM WARN',gg,aa,vv,e,flush=True)
  elif vv:managed[gg,aa]=vv
 for z in root.findall('dependencies/dependency'):
  scope=sub(tx(z,'scope','compile'));optional=tx(z,'optional','false')
  if scope not in ('compile','runtime') or optional=='true':continue
  gg,aa,vv=[sub(tx(z,k)) for k in ('groupId','artifactId','version')];vv=vv or managed.get((gg,aa))
  typ=tx(z,'type','jar');ex={(tx(e,'groupId'),tx(e,'artifactId')) for e in z.findall('exclusions/exclusion')}
  if gg and aa and vv and '$' not in vv:
   if vv.startswith('[') or vv.startswith('('):vv=re.split('[,\\]]',vv[1:])[0]
   deps.append((gg,aa,vv,typ,ex))
  else: print('VERSION WARN',gg,aa,vv,flush=True)
 models[key]=(prop,managed,deps);return models[key]
queue=collections.deque([('org.robolectric','robolectric','4.16.1','jar',set()),('junit','junit','4.13.2','jar',set())]);seen={};missing=[]
while queue:
 g,a,v,typ,ex=queue.popleft()
 if (g,a) in seen:continue
 seen[g,a]=(v,typ);print('RESOLVE',g,a,v,typ,flush=True)
 if ('*','*') in ex:continue
 try:
  for gg,aa,vv,tt,ee in model(g,a,v)[2]:
   if (gg,aa) not in ex and (gg,'*') not in ex and ('*',aa) not in ex:queue.append((gg,aa,vv,tt,ex|ee))
 except Exception as e:missing.append((g,a,v,str(e)));print('POM ERROR',g,a,v,e,flush=True)
def artifact(row):
 (g,a),(v,t)=row
 if t=='pom':return
 p=get(g,a,v,'aar' if t=='aar' else 'jar')
 if t=='aar':
  with zipfile.ZipFile(p) as z:(ROOT/'deps'/f'{g}-{a}-{v}.jar').write_bytes(z.read('classes.jar'))
 print('ARTIFACT',p.name,p.stat().st_size,hashlib.sha256(p.read_bytes()).hexdigest(),flush=True)
with concurrent.futures.ThreadPoolExecutor(max_workers=8) as ex:
 fs=[ex.submit(artifact,row) for row in seen.items()]
 # SDK is the same version as R2
 sdk=ex.submit(get,'org.robolectric','android-all','16-robolectric-13921718','jar')
 for f in fs:
  try:f.result()
  except Exception as e:missing.append(str(e));print('ARTIFACT ERROR',e,flush=True)
 try:
  p=sdk.result();p.rename(ROOT/'sdk'/'android-all-16-robolectric-13921718.jar')
 except Exception as e:missing.append(str(e));print('SDK ERROR',e,flush=True)
print('COMPLETE',len(seen),'missing',missing,flush=True)
