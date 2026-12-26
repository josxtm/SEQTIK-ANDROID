"""Offline inspection of an exact Android candidate. Never loads the guest."""
import argparse
import hashlib
import json
import os
import re
import subprocess
import tempfile
import zipfile
from pathlib import Path

FW = 'fdc33af18a8af69a5c4a490afe94e116a5b486608ebb0a17ecb6e539ee3c4ebe'


def check(ok, detail):
    if not ok:
        raise ValueError(detail)


def sha(data):
    return hashlib.sha256(data).hexdigest()


def run(*cmd):
    return subprocess.check_output(cmd, text=True, timeout=60)


def inspect(apk, expected_apk, expected_so, firmware=None):
    raw = apk.read_bytes()
    check(sha(raw) == expected_apk, 'APK digest')
    signed = run('apksigner', 'verify', '--min-sdk-version', '31', '--print-certs', apk)
    run('zipalign', '-c', '-P', '16', '4', apk)
    dump = run('dexdump', apk)
    bridges = [entry for entry in dump.split('Class descriptor')
               if entry.lstrip().startswith(": 'Lorg/mwave/seqtik/lab/Bridge;'")]
    check(len(bridges) == 1, 'DEX bridge class')
    methods = re.findall(r"name +: '(n\w+)'\s+type +: '([^']+)'\s+access +: 0x010a ", bridges[0])
    check(len(methods) == 5 and dict(methods) == {
        'nCreate': '([B)J', 'nClose': '(J)V', 'nMidi': '(JIII)I',
        'nDiag': '(J[J)I', 'nRender': '(JI[F)I'}, 'DEX JNI methods')
    manifest = run('aapt', 'dump', 'badging', apk)
    check("sdkVersion:'31'" in manifest, 'minSdk')
    permissions = run('aapt', 'dump', 'permissions', apk)
    check('uses-permission' not in permissions, 'permission review')
    with zipfile.ZipFile(apk) as z:
        names = z.namelist()
        check(len(names) == len(set(names)) and z.testzip() is None, 'duplicate or CRC')
        libs = [n for n in names if n.startswith('lib/') and n.endswith('.so')]
        check(len(libs) == 1 and libs[0].startswith('lib/arm64-v8a/'), 'ABI')
        so = z.read(libs[0])
        check(sha(so) == expected_so, 'SO digest')
        dex = b''.join(z.read(n) for n in names if re.fullmatch(r'classes[0-9]*\.dex', n))
        check(expected_so.encode() in dex and FW.encode() in dex, 'compiled identity pins')
        for n in names:
            entry = z.read(n)
            check(sha(entry) != FW, 'firmware entry')
            if firmware is not None:
                check(firmware not in entry, 'embedded firmware')
            check(not n.lower().endswith(('.wav', '.sf2', '.fwsc')), 'asset review')
    with tempfile.TemporaryDirectory() as tmp:
        binary = Path(tmp) / 'candidate.so'
        binary.write_bytes(so)
        elf = run('readelf', '-hldW', binary)
        symbols = run('readelf', '--dyn-syms', '-W', binary)
    check(so[:6] == b'\x7fELF\x02\x01' and so[16:20] == b'\x03\x00\xb7\x00',
          'expected LE ELF64 DYN AArch64')
    check('TEXTREL' not in elf and 'GNU_RELRO' in elf and 'GNU_STACK' in elf, 'segments')
    check(not re.search(r'(?:LOAD|GNU_STACK).*W *E', elf), 'writable executable')
    needed = re.findall(r'\(NEEDED\).*?\[(.*?)\]', elf)
    check(set(needed) <= {'libc.so', 'libm.so', 'libdl.so', 'liblog.so', 'libandroid.so'},
          'dynamic dependencies need review')
    loads = [int(l.split()[-1], 0) for l in elf.splitlines() if l.strip().startswith('LOAD ')]
    check(loads and min(loads) >= 16384, '16KiB page support')
    sysroot = Path(os.environ['ANDROID_NDK_HOME']) / (
        'toolchains/llvm/prebuilt/linux-x86_64/sysroot/usr/lib/aarch64-linux-android/31')
    imports = {f[7] for line in symbols.splitlines()
               if len(f := line.split()) >= 8 and f[6] == 'UND' and f[4] == 'GLOBAL'}
    available = set()
    for name in needed:
        stubs = run('readelf', '--dyn-syms', '-W', sysroot / name)
        available.update(f[7].replace('@@', '@') for l in stubs.splitlines()
                         if len(f := l.split()) >= 8 and f[6] != 'UND')
    check(imports and not imports - available, f'unresolved API 31 imports {imports - available}')
    jni = sorted(line.split()[-1] for line in symbols.splitlines()
                 if 'Java_' in line and ' UND ' not in line)
    required = sorted('Java_org_mwave_seqtik_lab_Bridge_n' + s
                      for s in ('Create', 'Midi', 'Render', 'Diag', 'Close'))
    check(jni == required, 'JNI export mismatch')
    return dict(static='PASS', execution='NOT_TESTED', apk=expected_apk, so=expected_so,
                library=libs[0], jni=jni, dex=dict(methods), needed=needed, minSdk=31, permissions=[],
                imports_api31=len(imports), load_alignment=min(loads),
                signer=next(l for l in signed.splitlines() if 'SHA-256' in l),
                package=manifest.splitlines()[0],
                firmware_scan='exact bytes and entry SHA' if firmware else 'entry SHA only')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('apk', type=Path)
    parser.add_argument('apk_sha')
    parser.add_argument('so_sha')
    parser.add_argument('--firmware', type=Path)
    a = parser.parse_args()
    fw = a.firmware.read_bytes() if a.firmware else None
    if fw is not None:
        check(len(fw) == 610286 and sha(fw) == FW, 'firmware identity')
    print(json.dumps(inspect(a.apk, a.apk_sha, a.so_sha, fw), indent=2))
