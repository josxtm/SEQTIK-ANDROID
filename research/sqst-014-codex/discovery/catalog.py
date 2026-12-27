"""Static, read-only inspection of the three official v1.8.4 release assets.
Usage: python3 catalog.py SOURCE_DIRECTORY SOURCE_TARBALL APP_BIN FWSC
Use a trusted checkout of the source archive, including tools/fm1pkg_make.py.
"""
from pathlib import Path
import hashlib, json, re, struct, sys, importlib.util, tarfile
root,archive,application,package=map(Path,sys.argv[1:])
out=Path(__file__).resolve().parent
def sha(data): return hashlib.sha256(data).hexdigest()
pins=['b5cec897ef96631f3de6e68be234ab0ef8c5458d4a1c0cad2c2da62808f1f5ab','4e2bbe9349f120aa1146d434003753f8ef762d3cdcedb106e4db04fa7d2bd413','fdc33af18a8af69a5c4a490afe94e116a5b486608ebb0a17ecb6e539ee3c4ebe']
def check(ok,what):
    if not ok: raise ValueError(what)
for path,pin in zip([archive,application,package],pins): check(sha(path.read_bytes())==pin,path)
files={}
with tarfile.open(archive) as src:
    for m in src:
        p=m.name.partition('/')[2]
        if m.isfile() and (p.endswith(('.c','.h','.py','.ld','.rs','.sh','.js','.mjs','.html','.md'))):
            data=src.extractfile(m).read()
            check(data==(root/p).read_bytes(),p)
            files[p]=sha(data)
def read(p):return (root/p).read_text()
# Use the release maker in its normal forward direction on the published plaintext app.
spec=importlib.util.spec_from_file_location('release',root/'tools/fm1pkg_make.py')
pack=importlib.util.module_from_spec(spec);spec.loader.exec_module(pack)
b=application.read_bytes()
region=bytearray(0x120)+b
pack.sfc(region,0,len(region),0,pack.KEY)
start=20+0x400+0x4000+0x120
check(package.read_bytes()[start:start+len(b)]==region[0x120:],"FWSC app mismatch")
def ptr(i):
    n=struct.unpack_from('<I',b,i)[0]-0x02000120
    check(0<=n<len(b),"XIP pointer")
    return n
def text(i):
    k=ptr(i)
    return b[k:b.index(b'\0',k,k+48)].decode('ascii')
def vector(i,n):return list(struct.unpack_from('<%db'%n,b,i))
def strings(src,key):
    return re.findall(r'"([^"]*)"',src.split(key,1)[1].split('};',1)[0])
cat=read('firmware/src/category.c')
categories=strings(cat,'PRESET_CAT[16] = {')
names=strings(cat,'CAT_NAME[CAT_N] = {')
order=[0,12,2,3,4,5,6,7,8,9,11,13,10]
check(b.count(bytes(order))==1 and b'FELUCCA v1.8.4\0' in b,'order/version')
# Release-specific offsets. engine_t + 12 + 8 * sizeof(param_desc_t), preset_t stride 24.
base=0x4283c
sources='analog digital phase lofi sample formant trio wheel grain phys drum noise fm6 slice adpcm'.split()
def impl(e):
    return ('firmware/engines/src/' if e in (0,2,3,6,7,11) else 'firmware/src/')+'eng_'+sources[e]+'.c'
for e in range(15):check(impl(e) in files,'source missing')
sets={}
for i in [0,2,3]:
    at=0x4487c+i*8
    first,n=struct.unpack_from('<HH',b,at+4)
    sizes=[struct.unpack_from('<I',b,0x448a4+28*z+4)[0] for z in range(first,first+n)]
    check(n and min(sizes)>0,'empty source')
    sets[i]=dict(source=text(at),zones=n,zoneFrames=sizes)
slc=struct.unpack_from('<IIII',b,0x66934)
check(slc[0]>0 and slc[2]>0 and struct.unpack_from('<I',b,0x66934+24)[0]==slc[0],'BREAK')
kits=strings(read(impl(10)),'N_DRUM_KIT[] = {')
kitIds=[0,4,5,6,7,8,9,10,11]
kitAlias={1:6,2:5,3:8}
check(all(kits[k]==kits[v] for k,v in kitAlias.items()),'KIT aliases')
check(text(ptr(base+4))=='-' and b[ptr(base+4)+176]==0,'DIGITAL')
engines=[]
for e in order:
    p=ptr(base+4*e)
    n=b[p+176];t=ptr(p+172)
    check(n==len(categories[e]),'category table')
    check(0<=ptr(p+192)<base,'render entry')
    en=dict(engineId=e,name=text(p),source=impl(e),descriptorOffset=p,tableOffset=t,
            pages=[text(p+4),text(p+8)],rawCount=n,presets=[])
    visible=0
    for k in range(n):
        pos=t+k*24
        label=text(pos);values=vector(pos+4,8)
        alias=e==4 and k==1
        deps=[]
        if e in (4,8): deps.append('embedded:'+sets[values[0]]['source'])
        if e==13:deps.append('embedded:BREAK')
        if e==12:deps.append('factory:FM6/F'+str(values[7]+1))
        if e==10:deps.append('kit:'+kits[values[0]])
        row=dict(presetId=k,name=label,category=names['?BLPUKDFO'.index(categories[e][k])],
            offset=pos,engineValues=values,dependencies=deps,aliasOf=0 if alias else None,
            selection=None if alias else dict(editorCommand=8,args=[e,k],browseIndex=visible,
                programChangeIfEngineActive=visible if e!=10 else None),
            verification='TRACK_DUMP' if not alias else 'canonical:4/0',
            status='ALIAS' if alias else 'BINARY_VERIFIED_DEVICE_PENDING')
        en['presets'].append(row)
        if not alias:visible+=1
    if e==4:
        cc0=read('tools/gen_samples.py').split('CC0_SETS = [',1)[1].split(']',1)[0]
        labels=re.findall(r'\("([^"]+)"',cc0)[:4]
    else:
        section=read(impl(e)).split('preset_t ')[-1].split('};')[0]
        labels=re.findall(r'\{\s*"([^"]+)"',section)
    check(labels==[r['name'] for r in en['presets']],impl(e))
    en['selectableCount']=visible
    engines.append(en)
check(b[0x44804:0x44804+24]==b[0x44804+24:0x44804+48],'SAMPLE alias')
old=read('firmware/src/fm4_convert.c')
digital=strings(old,'DIGITAL_PRESETS[] = {')
mapping=list(map(int,re.search(r'FM4_TO_FM6\[FM4_NPRESETS\] = \{([^}]+)',old)[1].split(',')))
legacy=[dict(id=k,name=s,fm6Reference=mapping[k]) for k,s in enumerate(digital)]
raw=sum(e['rawCount'] for e in engines)
total=sum(e['selectableCount'] for e in engines)
catalog=dict(schema='seqtik.discovery/felucca-v1',firmware='Felucca',version='1.8.4',
    sourceRevision='a099e112dafc1654127ad5c9e560257dd0d31159',enginesRevision='9a304aac5b2c29b14f38b8c7777f2dea5531bb92',
    sourceArchiveSha256=pins[0],appSha256=pins[1],fwscSha256=pins[2],fwscSize=package.stat().st_size,
    appBytesCompared=len(b),fwscAppOffset=start,engineVectorOffset=base,orderOffset=b.index(bytes(order)),
    engineSlots=14,activeEngines=len(order),rawPresets=raw,selectablePresets=total,
    build=dict(FELUCCA_FM4=False,FELUCCA_SLICE=True,FELUCCA_ADPCM=False),
    method='USB-MIDI editor INFO, NAMES, TRACK, PRESET, TRACK_DUMP engine/preset and E0..E7. IDs zero-based.',
    engines=engines,sampleSets=sets,breakFrames=slc[0],
    drumKits=[dict(value=k,name=kits[k],pc=i) for i,k in enumerate(kitIds)],drumAliases=kitAlias,
    retired=dict(digital=dict(engineId=1,convertedTo='FM6 OWN',legacy=legacy),
        sampleAliases={'1':'TRANH -> PIANO','4':'PERC preset -> DRUM, SET/SRC 4 -> PIANO'},
        phys='legacy MODEL DRUM -> DRUM',adpcm=dict(engineId=14,available=False)),
    localOnly=dict(userPresetSlots=32,userListCommand=16,userLoadCommand=20,userSampleSlots=3,
        fm6OwnValue=8,fm6BankSlots=32,fm6BankProgramRange=[8,39],contents='unknown until read locally; excluded'))
def write(p,obj):(out/p).write_text(json.dumps(obj,indent=2,ensure_ascii=False)+'\n')
write('felucca-1.8.4.json',catalog)
write('evidence/source-sha256.json',dict(sorted(files.items())))
print('Source files matched:',len(files),'| matched FWSC region:',start,len(b))
for e in engines:print(e['engineId'],e['name'],e['rawCount'],e['selectableCount'])
print('TOTAL',len(engines),raw,total,sha((out/'felucca-1.8.4.json').read_bytes()))
