from pathlib import Path
import hashlib,zipfile,struct,subprocess,re
sha=lambda v:hashlib.sha256(v).hexdigest()
apk=Path('out/SEQTIK-STUDIO-2.0-FMX-PILOT-R3.2-arm64.apk')
original=Path('../SEQTIK-HYBRID-GUI-R3.2-STAGING.zip');pilot=Path('../SEQTIK-STUDIO-2.0-FMX-PILOT-001-arm64.apk')
assert sha(original.read_bytes())=='8fea17e9a8b687ed4bcf7dd9ca27acfb29fbda7eee82972e3310a90da34abfb6'
assert sha(pilot.read_bytes())=='a93035ae62caca448c2c9df99cc07229438a4f681835cb860f3e74ad1d9571a8'
with zipfile.ZipFile(apk) as z,zipfile.ZipFile(original) as b,zipfile.ZipFile(pilot) as p:
 assert z.testzip() is None and len(z.namelist())==len(set(z.namelist()))
 libnames={'lib/arm64-v8a/'+i for i in ['libns.so','libsq_dsp008.so','libseq_fmx.so']}
 assert set(n for n in z.namelist() if n.startswith('lib/'))==libnames
 for n in sorted(libnames):
  raw=z.read(n);assert raw==p.read(n)
  if not n.endswith('libseq_fmx.so'):assert raw==b.read(n)
  assert raw[:6]==b'\x7fELF\x02\x01'
  e=struct.unpack_from('<16sHHIQQQIHHHHHH',raw)
  assert e[1:3]==(3,183)
  for off in range(e[10]):
   q=struct.unpack_from('<IIQQQQQQ',raw,e[5]+off*56)
   if q[0]==1:assert q[-1]>=16384 and (q[2]-q[3])%16384==0 and q[1]&3!=3
  print('PASS byte-exact original and pilot ELF',n,sha(raw))
 d=z.read('classes.dex');assert d==Path('out/dex/classes.dex').read_bytes()
 for pin in ('b3be5876d7417a52ddba7a2691b94f1a7a0922fde2f205e704c1c975433671bb','4134df0ffa347221c7d731f4956f21b0ea599791d8945b4889e4388e69e8505c',sha(z.read('lib/arm64-v8a/libseq_fmx.so'))): assert pin.encode() in d
 assert not any(n.lower().endswith(('.wav','.aot','.fmx','.fmx.json','.p12','.jks','.pcm')) for n in z.namelist())
 print('PASS DEX exact + native/FMX/AOT pins; no original assets/audio/key')
 print('APK CRC entries',len(z.namelist()),'SHA',sha(apk.read_bytes()),'DEX',sha(d),'bytes',apk.stat().st_size)
dump=subprocess.check_output(['tools/android-15/dexdump','-d','out/dex/classes.dex'],text=True,errors='replace')
for token in ['FmxPilot;.admit:','FmxPilot;.openNative:','FmxPilot;.start:','FmxPilot;.handle:','FmxPilot;.renderNative:','FmxPilot;.commandNative:','StyleFace;']:
 assert token in dump,token
print('PASS final DEX FMX call sites and R3.2 StyleFace class')
