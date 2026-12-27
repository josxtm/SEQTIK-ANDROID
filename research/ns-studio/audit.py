# SPDX-License-Identifier: GPL-3.0-only
from zipfile import ZipFile
from subprocess import check_output
import json,re,hashlib
apk="SEQTIK-STUDIO-GUI-R1-arm64.apk"
with ZipFile(apk) as z,ZipFile('../sqst-ns-pilot/SEQTIK-NATIVE-SYNTH-PILOT-R2-arm64.apk') as base:
    assert z.testzip() is None
    assert [n for n in z.namelist() if n.startswith('lib/')]==['lib/arm64-v8a/libns.so']
    assert not any(n.lower().endswith(('.wav','.fwsc','.bin','.pcm')) for n in z.namelist())
    for name in base.namelist():
        if name.startswith('assets/'):assert z.read(name)==base.read(name)
    assert z.read('lib/arm64-v8a/libns.so')==open('out/libns.so','rb').read()
    assert b'Java_org_mwave_seqtik_nativeprobe_NativeSynth_control' in z.read('lib/arm64-v8a/libns.so')
    print('PASS GUI JNI ARM64 SHA256',hashlib.sha256(z.read('lib/arm64-v8a/libns.so')).hexdigest())
    a=json.loads(z.read('assets/catalog.json'))['engines']
    assert len(a)==10 and sum(len(e['presets']) for e in a)==62 and not any(e['engineId'] in (4,8,13) for e in a)
    print('PASS 10 engines / 62 presets, assets identical, only one native library')
    for name in ('nativeprobe/NativeSynth','soundlab/Studio','soundlab/Sampler','soundlab/ScoreInput','soundlab/Window','soundlab/Multi','tik/Rational'):
        assert ('Lorg/mwave/seqtik/'+name+';').encode() in z.read('classes.dex')
    print('PASS DEX contains Studio, JNI bridge, R9 sampler, Score, Runtime, Multi and TIK')
out=check_output(['aapt','dump','xmltree',apk,'AndroidManifest.xml'],text=True)
assert 'uses-permission' not in out
for key in ('allowBackup','fullBackupContent','allowAudioPlaybackCapture','usesCleartextTraffic'):
    assert re.search(r'android:'+key+r'\(0x\w+\)=\(type 0x12\)0x0$',out,re.M)
print('PASS no Android permissions, backup, playback capture and cleartext disabled')
