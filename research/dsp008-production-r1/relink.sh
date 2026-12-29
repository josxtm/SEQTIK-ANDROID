#!/bin/bash
set -euo pipefail
export LC_ALL=C
: "${ANDROID_NDK_HOME:?Use NDK r27c 27.2.12479018}"
S=$(realpath "$1"); W=$(realpath "$2")
B="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
CC="$B/aarch64-linux-android24-clang"
grep -Fx 'Pkg.Revision = 27.2.12479018' "$ANDROID_NDK_HOME/source.properties"
mkdir -p "$W/out/bass"
cd "$W"
L2="$S/dsp-lab-002"; L4="$S/dsp-lab-004"; L6="$S/dsp-lab-006"; D="$S/dsp008"
cp "$L2"/upstream/{bass303.c,bass303.h,x0x_param.h} out/bass/
sed 's/b.i += n << 23;/b.u += (uint32_t)n << 23;/' "$L2/upstream/fastmath.h" > out/bass/fastmath.h
python3 "$L4/src/tables.py"
sha256sum -c <<'HASH'
e01f383edf7f4cdc0455e837f2f17e6182458014b4a0e280bb57b66c6efea875  out/sloop_tables.h
34313125edcb10219319f6f6d13fc9e6e4a0942a7711858597e151f159c4ebc7  out/prophet_tables.h
e41473d6bb8258676aa575f80daab61996a17db5e722598d543f9a4355fa2203  out/cz_tables.h
HASH
"$CC" -std=c11 -O2 -Wall -Wextra -Werror -fno-fast-math -ffp-contract=off -fvisibility=hidden -Iout/bass -fPIC -c out/bass/bass303.c -o out/core.o
flags=(-std=c11 -O2 -Wall -Wextra -Werror -fPIC -fvisibility=hidden -fstack-protector-strong -fno-fast-math -ffp-contract=off -fno-lto -I"$D" -Iout -I"$L4/src" -Iout/bass -I"$L6/src")
native=(out/core.o)
for m in sloop prophet cz; do
 "$CC" -std=c11 -O2 -Wall -Wextra -Werror -fvisibility=hidden -fPIC -ffp-contract=off -fno-fast-math -fstack-protector-strong -I"$L4/src" -Iout "-D${m^^}" -c "$L4/src/provider.c" -o "out/$m.o"
 case "$m" in sloop) sym=sq_slds_block;;prophet) sym=sq_melp5_block;;cz) sym=sq_melcz_block;;esac
 "$B/llvm-objcopy" --globalize-symbol private_block32 --redefine-sym "private_block32=$sym" "out/$m.o" "out/$m.link.o"
 python3 "$W/sections.py" "out/$m.o" "out/$m.link.o"
 "$CC" "${flags[@]}" -Wno-unused-function "-D${m^^}" -c "$L6/src/adapter.c" -o "out/$m.adapt.o"
 native+=("out/$m.link.o" "out/$m.adapt.o")
done
sha256sum -c <<'HASH'
a447253123a269a6ac07fdccb18e4a7c7147c71af6534ce4ab5e2b9e23f6fa59  out/core.o
4fb2ebbdad347e4b75c7d5cadc0e9ec3d5b0a8df568d1a8d390b3e1c815610bd  out/sloop.o
eba566585922b60e908617b2be84821a5092688aa25457d2059278e84bbcf229  out/prophet.o
b6bd88f2ee2906099e86586a59dc92326726d4c8619a81f7ed694360e4c0758c  out/cz.o
HASH
"$CC" "${flags[@]}" -mno-outline-atomics -c "$L6/src/bass.c" -o out/bassctl.o
"$CC" "${flags[@]}" -mno-outline-atomics -c "$D/track_bridge.c" -o out/track.o
"$CC" "${flags[@]}" -c "$D/jni.c" -o out/jni.o
native+=(out/bassctl.o out/track.o out/jni.o)
printf '{ global: JNI_OnLoad; local: *; };\n' > out/exports.map
for dest in out/libsq_dsp008.so out/repeat.so; do
 "$CC" -shared -Wl,--version-script=out/exports.map,-z,defs,-z,relro,-z,now,-z,noexecstack,-z,max-page-size=16384,--build-id=sha1,-soname,libsq_dsp008.so "${native[@]}" -lm -o "$dest"
done
cmp out/libsq_dsp008.so out/repeat.so
test "$("$B/llvm-nm" -D --defined-only -j out/libsq_dsp008.so)" = JNI_OnLoad
"$B/llvm-readelf" -h -l -d -W --dyn-syms out/libsq_dsp008.so > out/elf.txt
sha256sum out/libsq_dsp008.so
