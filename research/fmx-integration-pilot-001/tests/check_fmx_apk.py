import hashlib, json, pathlib, re, subprocess, zipfile, struct
from pathlib import Path
sha=lambda b:hashlib.sha256(b).hexdigest()
root=Path(__file__).resolve().parents[1]
stage=root/'base'; apk=root/'out/SEQTIK-STUDIO-2.0-FMX-PILOT-001-arm64.apk'
base=root.parent/'SEQTIK-HYBRID-GUI-R3.1-STAGING.zip'
assert sha(base.read_bytes())=='84fb52c3aa5b9c9ae1dd99b846082f0e130d057a671431fbe2e9052866c42d6d'
srcpath='sources/ns-studio/src/'
expected={'Dsp008Catalog':'a4805ef729d2f05344ed26cd4804325368157f8c','Dsp008Bus':'626a74f01f0ef5d5cb3aae67726ba9140b315c0b','Dsp008MusicPermit':'d323456da3761d4cd72e81af6fa66212e2e1ab42','Plan':'c52fd4a2380338bbf5ad160703f438a6cbdb7e05','Output':'d2c63bdf9f3dab309b4e49ee28f885306e5c0247','Studio':'87ba37304dd906cd33a99eace2d9b6ed45520c51','InstrumentIcon':'548506ffb1492cab616e364008a9cec126fe7c7c'}
with zipfile.ZipFile(base) as b,zipfile.ZipFile(apk) as z:
 assert b.testzip() is None and z.testzip() is None and len(z.namelist())==len(set(z.namelist()))
 for name,expectedsha in expected.items():
  data=b.read(srcpath+name+'.java');assert hashlib.sha1(b'blob '+str(len(data)).encode()+b'\0'+data).hexdigest()==expectedsha,name
 print('PASS 7 exact base Git blob hashes')
 libs=[n for n in z.namelist() if n.startswith('lib/')]
 assert set(libs)=={'lib/arm64-v8a/libns.so','lib/arm64-v8a/libsq_dsp008.so','lib/arm64-v8a/libseq_fmx.so'}
 for n in libs:
  raw=z.read(n);assert raw==(stage/n).read_bytes()
  if not n.endswith('libseq_fmx.so'):assert raw==b.read(n)
  assert raw[:6]==b'\x7fELF\x02\x01'
  e=struct.unpack_from('<16sHHIQQQIHHHHHH',raw)
  assert e[1:3]==(3,183)
  for off in range(e[10]):
   p=struct.unpack_from('<IIQQQQQQ',raw,e[5]+off*56)
   if p[0]==1:assert p[-1]>=16384 and (p[2]-p[3])%16384==0 and p[1]&3!=3
  print('PASS ELF',n,sha(raw))
 d=z.read('classes.dex');assert d==(root/'out/dex/classes.dex').read_bytes()
 for pin in ('b3be5876d7417a52ddba7a2691b94f1a7a0922fde2f205e704c1c975433671bb','4134df0ffa347221c7d731f4956f21b0ea599791d8945b4889e4388e69e8505c',sha(z.read(libs[-1]))):
  # select actual FMX library pin independently of ZIP order
  if pin==sha(z.read(libs[-1])):pin=sha(z.read('lib/arm64-v8a/libseq_fmx.so'))
  assert pin.encode() in d
 assert not any(n.lower().endswith(('.wav','.aot','.fmx','.fmx.json','.p12','.jks','.pcm')) for n in z.namelist())
 print('PASS DEX exact plus FMX, AOT and bridge pins; no private original, WAV or key')
 preserved=[n for n in b.namelist() if n.startswith(('res/','assets/')) and not n.endswith('/')]
 for n in preserved:assert (stage/n).read_bytes()==b.read(n),n
 print('PASS original resources/GUI assets unchanged',len(preserved))
 print('APK CRC entries',len(z.namelist()),'SHA',sha(apk.read_bytes()),'DEX',sha(d))
# Confirm compiled application wiring at DEX method level.
dump=subprocess.check_output([str(root/'tools/android-15/dexdump'),'-d',str(root/'out/dex/classes.dex')],text=True,errors='replace')
for token in ['FmxPilot;.admit:','FmxPilot;.openNative:','FmxPilot;.start:','FmxPilot;.handle:','FmxPilot;.renderNative:','FmxPilot;.commandNative:']:
 assert token in dump,token
print('PASS APK DEX FMX admission, UI import, owner open/commands/render call sites')
