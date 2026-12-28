# SPDX-License-Identifier: GPL-3.0-only
from zipfile import ZipFile
from subprocess import check_output
from pathlib import Path
import json,re,hashlib
apk="SEQTIK-STUDIO-GUI-R7-arm64.apk"
base=Path("SEQTIK-STUDIO-GUI-R6-arm64.apk")
assert hashlib.sha256(base.read_bytes()).hexdigest()=="0003914530fbb0069d63e0f5a662268a70cbd914ba57662dd46e5b712cd353e1"
assert hashlib.sha256(Path("SEQTIK-STUDIO-GUI-R5-arm64.apk").read_bytes()).hexdigest()=="079deef7b64099d230bd496c4c33645b5e66aa2c4b777ad059578fcdb2d80ec8"
assert hashlib.sha256(Path("SEQTIK-STUDIO-GUI-R4-arm64.apk").read_bytes()).hexdigest()=="194cca590918658261220b8f323ca48850ac32a30acdb6c01e2fb30d4be9da7b"
assert hashlib.sha256(Path("SEQTIK-STUDIO-GUI-R3-arm64.apk").read_bytes()).hexdigest()=="6b94289ef2dc06fe50968d683ded98a45fef1a1d44d42ab433d519586c8299b9"
assert hashlib.sha256(Path("SEQTIK-STUDIO-GUI-R2-arm64.apk").read_bytes()).hexdigest()=="9cd6105ae58ec5fa89cdbaf5b73035824feab5756adae36701e2574a6dc49e9c"
assert hashlib.sha256(Path("SEQTIK-STUDIO-GUI-R1-arm64.apk").read_bytes()).hexdigest()=="e8d5f66b839d545a3a3b46f0f444366659cd95a81de627bdaabe84f618b0646a"
assert hashlib.sha256(Path("SEQTIK-STUDIO-NS006-arm64.apk").read_bytes()).hexdigest()=="05e314e1f96cb0504614bacaa8eb497a479b108e7cbaffcc9dbb7fec56677113"
with ZipFile(apk) as z,ZipFile(base) as r2:
    assert z.testzip() is None
    assert [n for n in z.namelist() if n.startswith('lib/')]==['lib/arm64-v8a/libns.so']
    assert not any(n.lower().endswith(('.wav','.fwsc','.bin','.pcm','.mp3','.flac','.ogg')) for n in z.namelist())
    for name in r2.namelist():
        if name.startswith('assets/'): assert z.read(name)==r2.read(name),name
    assert z.read('lib/arm64-v8a/libns.so')==r2.read('lib/arm64-v8a/libns.so')==Path('out/libns.so').read_bytes()
    for symbol in ('liveControl','mixPart','partPeak'):
        assert ('Java_org_mwave_seqtik_nativeprobe_NativeSynth_'+symbol).encode() in z.read('lib/arm64-v8a/libns.so')
    print('PASS native ARM64 SHA256',hashlib.sha256(z.read('lib/arm64-v8a/libns.so')).hexdigest())
    a=json.loads(z.read('assets/catalog.json'))['engines']
    assert len(a)==10 and sum(len(e['presets']) for e in a)==62 and not any(e['engineId'] in (4,8,13) for e in a)
    print('PASS 10 engines / 62 presets, assets identical, only one native library, no audio files')
    for name in ('nativeprobe/NativeSynth','soundlab/Studio','soundlab/Sampler','soundlab/ScoreInput','soundlab/Window','soundlab/Multi','tik/Rational','soundlab/TransportCycle','soundlab/Viewport','soundlab/LiveParams','soundlab/MeterTelemetry','soundlab/MixerPanel','soundlab/ResourcePanel','soundlab/SeqDialog','soundlab/InstrumentIcon','soundlab/Edit'):
        assert ('Lorg/mwave/seqtik/'+name+';').encode() in z.read('classes.dex'),name
    print('PASS DEX contains Studio, JNI bridge, sampler, Score, Runtime, Multi, TIK, TransportCycle, Viewport, LiveParams')
out=check_output(['aapt','dump','xmltree',apk,'AndroidManifest.xml'],text=True)
assert 'uses-permission' not in out
for key in ('allowBackup','fullBackupContent','allowAudioPlaybackCapture','usesCleartextTraffic'):
    assert re.search(r'android:'+key+r'\(0x\w+\)=\(type 0x12\)0x0$',out,re.M),key
print('PASS no Android permissions, backup, playback capture and cleartext disabled')
badging=check_output(["aapt","dump","badging",apk],text=True)
assert "name='org.mwave.seqtik.nativestudio.r7'" in badging and "versionCode='9'" in badging
assert "native-code: 'arm64-v8a'" in badging
assert 'application-icon-' in badging
assert 'android:icon' in out and 'android:roundIcon' in out
print('PASS official launcher icon reference present, adaptive + density resources')

print('PASS seven historical APKs byte-identical; new independent package R7; versionCode 9; arm64-v8a; CRC')
