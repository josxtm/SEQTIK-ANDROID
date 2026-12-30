#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
while read -r sha path url; do test "$(git hash-object "$path")" = "$sha"; done <PINS.txt
mkdir -p build
cp upstream/dsp.{c,h} build/
python3 - <<'PY'
from pathlib import Path
p=Path('upstream/fastmath.h').read_bytes()
old=b'b.i += n << 23;'
assert p.count(old)==1
Path('build/fastmath.h').write_bytes(p.replace(old,b'b.u += (uint32_t)n << 23;'))
PY
diff -u upstream/fastmath.h build/fastmath.h >build/fastmath.diff || test "$?" = 1
flags=(-std=c11 -O2 -ffp-contract=off -fno-fast-math -fvisibility=hidden -ffunction-sections -fdata-sections -Ibuild -fPIC -shared -Wl,--gc-sections,--version-script=exports.map)
cc "${flags[@]}" control.c build/dsp.c -o build/libA01-hit-host.so
python3 test.py "$PWD/build/libA01-hit-host.so"
cc "${flags[@]}" -fsanitize=undefined,float-cast-overflow -fno-sanitize-recover=all control.c build/dsp.c -o build/libA01-hit-ubsan.so
python3 test.py "$PWD/build/libA01-hit-ubsan.so"
cc -std=c11 -O2 -ffp-contract=off -fno-fast-math -Ibuild -fsanitize=undefined,float-cast-overflow -fno-sanitize-recover=all state_test.c build/dsp.c -o build/state_test
./build/state_test
if [[ -n "${ANDROID_NDK_HOME:-}" ]]; then
  grep -Fx 'Pkg.Revision = 27.2.12479018' "$ANDROID_NDK_HOME/source.properties"
  ndk="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
  "$ndk/aarch64-linux-android31-clang" "${flags[@]}" -Wl,-z,relro,-z,now,-z,noexecstack,-z,max-page-size=16384 control.c build/dsp.c -o build/libA01-hit-direct.so
  "$ndk/llvm-readelf" -h -l -d -Ws build/libA01-hit-direct.so >build/elf.txt
  sha256sum build/libA01-hit-direct.so
else echo 'ANDROID_NDK_HOME missing: ARM64 NOT_RUN';fi
