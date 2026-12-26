#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
apk=build/outputs/apk/debug/InstrumentLab-debug.apk
lib=generated/libs/arm64-v8a/libsqst.so
tools=${ANDROID_HOME:?}/build-tools/35.0.0
unzip -tq "$apk"
"$tools/apksigner" verify --verbose --print-certs --min-sdk-version 31 "$apk"
"$tools/zipalign" -c -P 16 4 "$apk"
"$tools/aapt" dump badging "$apk" | grep -E "^(package:|sdkVersion|targetSdkVersion|native-code)"
"$tools/aapt" dump badging "$apk" | grep -F "package: name='org.mwave.seqtik.instrumentlab.perf011'" >/dev/null
test "$("$tools/aapt" dump permissions "$apk" | wc -l)" = 1
"$tools/aapt" dump permissions "$apk"
python3 - "$apk" "$lib" "${1:-}" <<'PY'
import sys, zipfile, pathlib, hashlib, re
apk, native, fw = sys.argv[1:]
elf = pathlib.Path(native).read_bytes()
assert elf[:6] == b'\x7fELF\x02\x01' and elf[16:20] == b'\x03\x00\xb7\x00'
data = pathlib.Path(fw).read_bytes() if fw else None
if data:
    assert len(data)==610286
    assert hashlib.sha256(data).hexdigest()=='fdc33af18a8af69a5c4a490afe94e116a5b486608ebb0a17ecb6e539ee3c4ebe'
with zipfile.ZipFile(apk) as z:
    name = 'lib/arm64-v8a/libsqst.so'
    assert [n for n in z.namelist() if n.startswith('lib/')] == [name]
    assert z.read(name)==elf
    assert z.read('assets/FM1-EMU-LICENSE.txt') == pathlib.Path('src/main/assets/FM1-EMU-LICENSE.txt').read_bytes()
    for n in z.namelist():
        assert not n.lower().endswith(('.fwsc','.wasm','.a','.wav','.sf2'))
        if data: assert data not in z.read(n)
    dex = b''.join(z.read(n) for n in z.namelist() if n.endswith('.dex'))
    for s in (b'LabActivity;', b'Bridge;', b'loadLibrary', hashlib.sha256(elf).hexdigest().encode()):
        assert s in dex
symbols=pathlib.Path('generated/elf.txt').read_text()
assert sorted(re.findall('Java_org_mwave_seqtik_lab_Bridge_(\\w+)',symbols))==['nClose','nCreate','nDiag','nMidi','nRender']
assert set(re.findall(r'Shared library: \[(.*?)\]', symbols))=={'libdl.so','liblog.so','libm.so','libc.so'}
assert 'mprotect@' not in symbols and 'dlopen@' not in symbols
assert 'GNU_RELRO' in symbols and 'BIND_NOW' in symbols
assert not any('W' in l and 'E' in l.split('0x')[-2] for l in symbols.splitlines() if l.strip().startswith(('LOAD ', 'GNU_STACK ')))
print('PASS ELF + APK ABI + JNI + DEX + payload', 'including original firmware exclusion' if data else '(no reference bytes supplied)')
PY
sha256sum "$apk" "$lib"
