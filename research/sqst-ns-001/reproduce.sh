#!/usr/bin/env bash
# No firmware/PCM, no render execution, no sample generator, no APK.
set -euo pipefail
D="$(cd "$(dirname "$0")" && pwd)"
W="$(mktemp -d)"
NDK="${1:?Absolute location of verified Android NDK r27d}"
NDK="$(realpath "$NDK")"
grep -Fx 'Pkg.Revision = 27.3.13750724' "$NDK/source.properties"
B="$NDK/toolchains/llvm/prebuilt/linux-x86_64"
CC="$B/bin/aarch64-linux-android31-clang"
export LC_ALL=C
echo "Temporary work: $W"
python3 "$D/reproduce.py" "$W"
git clone --no-checkout --depth=1 https://github.com/hugelton/Felucca-Engines.git "$W/engine-git"
PIN=9a304aac5b2c29b14f38b8c7777f2dea5531bb92
if ! git -C "$W/engine-git" cat-file -e "$PIN^{commit}"; then git -C "$W/engine-git" fetch --depth=1 origin "$PIN"; fi
test "$(git -C "$W/engine-git" rev-parse "$PIN^{commit}")" = "$PIN"
mkdir -p "$W/engine" "$W/felucca/firmware/engines"
git -C "$W/engine-git" archive "$PIN" | tar -xf - -C "$W/engine"
cp -a "$W/engine/." "$W/felucca/firmware/engines/"
cd "$W"
mkdir -p engine/build jni-header
python3 engine/tools/gen_engine_tables.py engine/build/fe_tables.h
"$CC" --version
"$CC" -O2 -ffp-contract=off -std=c99 -fPIC -shared -fvisibility=hidden -Wl,--no-undefined -Iengine/src -Iengine/build "$D/src/mit_probe.c" -o mit-probe.so
"$CC" -O2 -ffp-contract=off -std=c99 -Iengine/build -c engine/tests/fe_host.c -o fe-host.o
"$CC" -std=c11 -O2 -fPIC -Wall -Wextra -Werror -I"$D/src" -c "$D/src/native_jni.c" -o native-jni.o
for f in mit-probe.so fe-host.o native-jni.o; do readelf -h "$f" | grep -E 'Class:|Machine:|Type:'; done
gcc -O2 -ffp-contract=off -std=c99 -Iengine/src -Iengine/build "$D/src/mit_probe.c" "$D/tests/metadata.c" -o metadata
./metadata
cp "$B/sysroot/usr/include/jni.h" jni-header/
gcc -std=c11 -Wall -Wextra -Werror -O2 -I"$D/src" -Ijni-header "$D/src/native_jni.c" "$D/tests/jni_boundary.c" -o jni-mock
./jni-mock
echo "22d606095131f642bfcddc6944b63ce32157c2eeb0defeab8efe821fe08165ac  engine/tests/golden.txt" | sha256sum -c
cd felucca
mkdir -p build/gen
python3 tools/gen_aa_font.py build/gen/ui_fonts.h --preset inter-tight
python3 tools/gen_aa_icons.py build/gen/ui_icons.h
python3 tools/gen_aa_keycaps.py build/gen/ui_keycaps.h
python3 tools/gen_ui_palettes.py build/gen/ui_palettes.h
python3 tools/gen_tables.py build/gen/felucca_tables.h
python3 tools/gen_fm6_patches.py build/gen/felucca_fm6.h
# Resource declarations ONLY: no gen_samples.py, no gen_adpcm.py; unlinked by design.
"$CC" -O2 -ffp-contract=off -std=gnu99 -fPIC -ffunction-sections -fdata-sections -fvisibility=hidden \
 -DNS_DECLARATIONS_ONLY=1 -DFELUCCA_VERSION='"v1.8.4"' -I"$D/compile-only" -Ibuild/gen \
 -Ifirmware/src -Ifirmware/hal -Ifirmware/bsp/chip -Ifirmware/bsp/boards/fm1 -I. \
 -c "$D/src/felucca_native.c" -o ../felucca-native-decl.o
readelf -h ../felucca-native-decl.o | grep -E 'Class:|Machine:|Type:'
if "$CC" -shared -Wl,--no-undefined -Wl,--version-script="$D/src/exports.map" ../felucca-native-decl.o ../native-jni.o -lm -o ../forbidden-decl.so > ../link-reject.log 2>&1; then
 echo "ERROR: incomplete resource link succeeded"; exit 1
fi
grep -q 'undefined symbol: ns_compile_only_never_link' ../link-reject.log
test ! -f ../forbidden-decl.so
echo "PASS: resource-incomplete link rejected"
sha256sum ../mit-probe.so ../fe-host.o ../native-jni.o ../felucca-native-decl.o build/gen/*.h
echo "No audio rendered. No APK. No runnable native host."
