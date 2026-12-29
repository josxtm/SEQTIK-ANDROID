#!/bin/bash
set -euo pipefail
# From an isolated directory containing ports/, tests/, tools/android-ndk-r27d.
# Official sources only; no ROM table, .dock, binary firmware, samples or audio.
mkdir -p out
python - <<'PY'
from pathlib import Path
import urllib.request,hashlib
root='https://raw.githubusercontent.com/joakimeriksson/fm1-dock/859f94a8efa8e7261e910ccb53dc173446d187ea/'
for line in Path('ports/SOURCE-PINS').read_text().splitlines():
 expected,p=line.split('  ',1);q=Path(p);q.parent.mkdir(parents=True,exist_ok=True)
 b=urllib.request.urlopen(root+p.removeprefix('dock/'),timeout=30).read();assert hashlib.sha256(b).hexdigest()==expected; q.write_bytes(b)
PY
cp dock/modules/keys/{keys_dsp.h,keys_mi.h} ports/keys/
for f in dock/modules/scintilla/engine/*;do cp "$f" ports/scintilla/;done
(cd ports/scintilla;patch -p1 <scratch.patch)
python ports/cs1/prepare.py
n=tools/android-ndk-r27d/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android31-clang
fl=(-O2 -fPIC -ffp-contract=off -shared -Wl,--no-undefined,-z,max-page-size=16384)
"$n" "${fl[@]}" ports/keys/host.c -o out/libkeys-r3.so
"$n" "${fl[@]}" -fwrapv ports/cs1/host.c -o out/libcs1-r3.so
"$n" "${fl[@]}" -DSC_VOICES=4 ports/scintilla/{sc_voice,sc_synth,host}.c -o out/libscintilla-r3.so
"$n" "${fl[@]}" -fwrapv ports/bridge.c ports/keys/host.c ports/cs1/host.c -o out/libnative_candidates_r3.so
# Control-only host tests: never call audio render.
gcc -Iports tests/test_rate.c -o out/test-rate
gcc -O2 -pthread ports/keys/host.c tests/test_keys_host.c -lm -o out/test-keys
gcc -O2 -pthread -fwrapv ports/cs1/host.c tests/test_cs1_host.c -o out/test-cs1
gcc -O2 -pthread -DSC_VOICES=4 ports/scintilla/{sc_voice,sc_synth,host}.c tests/test_sc_gate.c -o out/test-sc
for t in rate keys cs1 sc;do out/test-$t;done
sha256sum out/lib*-r3.so
