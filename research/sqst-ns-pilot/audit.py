# SPDX-License-Identifier: GPL-3.0-only
from pathlib import Path
import re, json, zipfile, subprocess, hashlib
apk='SEQTIK-NATIVE-SYNTH-PILOT-R1-arm64.apk'
with zipfile.ZipFile(apk) as z:
    assert z.testzip() is None
    assert {p for p in z.namelist() if not p.startswith(('assets/licenses/','META-INF/'))}=={
        'AndroidManifest.xml','resources.arsc','classes.dex','assets/catalog.json','lib/arm64-v8a/libns.so'}
    assert z.read('lib/arm64-v8a/libns.so')==Path('out/libns.so').read_bytes()
    assert z.read('assets/catalog.json')==Path('out/catalog.json').read_bytes()
    engines=json.loads(z.read('assets/catalog.json'))['engines']
    print('APK selector',[(e['name'],len(e['presets'])) for e in engines])
    assert len(engines)==10 and sum(len(e['presets']) for e in engines)==62
    assert not {'SAMPLE','GRAIN','SLICE'} & {e['name'] for e in engines}
    methods=set(re.findall(r'native \S+ (\w+)\(',Path('out/jni.txt').read_text()))
    assert methods==set(re.findall('NativeSynth_(\\w+)@@',Path('out/elf.txt').read_text())) and len(methods)==11
    assert all(n.encode() in z.read('classes.dex') for n in methods)
    assert not re.search(r'define .*?@(sample_render|grain_render|slc_render|slice_render)\(',Path('out/host.ll').read_text())
    print('PASS CRC, library, 11 JNI names, scope and assets')
info=subprocess.check_output(['aapt','dump','badging',apk],text=True)
assert 'uses-permission' not in info
for line in ["sdkVersion:'31'","targetSdkVersion:'36'","native-code: 'arm64-v8a'"]:
    assert line in info,line
    print(line)
with zipfile.ZipFile('upstream.zip') as s,zipfile.ZipFile('tablet-tests.zip') as t:
    for dest,src in [('engines.txt','firmware/engines/tests/golden.txt'),('golden.txt','tests/golden.txt'),('cpu_baseline.txt','tests/cpu_baseline.txt')]:
        assert t.read(dest)==s.read(src)
    rows=[l for l in t.read('golden.txt').splitlines() if not l.startswith(b'#') and not re.match(b'preset/(SAMPLE|GRAIN|SLICE)/',l)]
    assert len(rows)==88 and sum(l.startswith(b'preset/') for l in rows)==62
    assert t.read('tablet.sh')==Path('tablet.sh').read_bytes()
    for line in t.read('SHA256SUMS').decode().splitlines():
        h,f=line.split()
        assert hashlib.sha256(t.read(f)).hexdigest()==h
    print('PASS CLI archive digests and intact baseline. 122 + 88 applicable. No renders run.')
