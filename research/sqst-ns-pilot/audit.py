# SPDX-License-Identifier: GPL-3.0-only
"""Release gate for the visual-only R2 update. No Android execution."""
import re, json, zipfile, subprocess, hashlib

base='SEQTIK-NATIVE-SYNTH-PILOT-R1-arm64.apk'
apk='SEQTIK-NATIVE-SYNTH-PILOT-R2-arm64.apk'

def output(*args):
    return subprocess.check_output(args,text=True)

def signer(path):
    report=output('apksigner','verify','--print-certs',path)
    return re.findall('certificate SHA-256 digest: ([0-9a-f]{64})',report)

assert signer(base)==signer(apk)==['23b06e3da1b4ed1043e079e49d161591883730f75c21d36561df6f3efa84a218']
subprocess.run(['zipalign','-c','-P','16','4',apk],check=True)
print('PASS APK signatures, same R1 signer and zipalign -P 16')
with zipfile.ZipFile(base) as old, zipfile.ZipFile(apk) as z:
    assert z.testzip() is None
    assert len(z.namelist())==len(set(z.namelist()))
    assert set(z.namelist())==set(old.namelist())
    changed={p for p in z.namelist() if p not in {'META-INF/PILOT.RSA','META-INF/PILOT.SF','META-INF/MANIFEST.MF'} and z.read(p)!=old.read(p)}
    assert changed=={'AndroidManifest.xml','classes.dex'},changed
    print('PASS CRC, only manifest, DEX and signing metadata changed')
    for path in ('lib/arm64-v8a/libns.so','assets/catalog.json'):
        print(path,hashlib.sha256(z.read(path)).hexdigest())
    engines=json.loads(z.read('assets/catalog.json'))['engines']
    print('APK selector',[(e['name'],len(e['presets'])) for e in engines])
    assert len(engines)==10 and sum(len(e['presets']) for e in engines)==62
    assert not {'SAMPLE','GRAIN','SLICE'} & {e['name'] for e in engines}

info=output('aapt','dump','badging',apk)
assert 'uses-permission' not in info
for line in ["name='org.mwave.seqtik.nativeprobe' versionCode='2'","sdkVersion:'31'","targetSdkVersion:'36'","native-code: 'arm64-v8a'"]:
    assert line in info,line
    print(line)
manifest=output('aapt','dump','xmltree',apk,'AndroidManifest.xml')
for key in ('allowBackup','fullBackupContent','allowAudioPlaybackCapture','usesCleartextTraffic'):
    assert re.search(r'android:'+key+r'\(0x\w+\)=\(type 0x12\)0x0$',manifest,re.M),key
print('PASS no permissions, backup, cleartext and playback capture disabled')
dex=output('dexdump','-d',apk)
assert not re.search(r';\.(addFlags|setFlags|setSecure|setContentSensitivity|setRecentsScreenshotEnabled):',dex)
assert dex.count('.setAllowedCapturePolicy:')==1
assert re.search(r'const/4 (v\d+), #int 3 .*\n.*invoke-virtual \{v\d+, \1\}, Landroid/media/AudioAttributes\$Builder;\.setAllowedCapturePolicy:',dex)
print('PASS DEX no visual capture block calls, ALLOW_CAPTURE_BY_NONE (3)')
