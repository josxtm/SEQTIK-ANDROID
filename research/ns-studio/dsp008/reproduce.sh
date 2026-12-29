#!/bin/bash
# SPDX-License-Identifier: GPL-3.0-only
set -euo pipefail
export LC_ALL=C
cd "$(dirname "$0")"
: "${ANDROID_NDK_HOME:?Use official NDK r27c 27.2.12479018}"
bin="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
cc="$bin/aarch64-linux-android24-clang"
grep -Fx 'Pkg.Revision = 27.2.12479018' "$ANDROID_NDK_HOME/source.properties"
mkdir -p out/inputs out/bass
base2=1317d83dc04f1ae672bdf3b1d731105c10522fd6
base4=4077345e22e81df1ecdffb13f01910368c72cd55
base6=4ef61d927d0b6d672f68bd0f89e1c3fe0169af09
# Only exact published source and manifests, never APK or samples.
git -C "$(git rev-parse --show-toplevel)" archive "$base2" research/dsp-lab-002 | tar -xf - -C out/inputs
git -C "$(git rev-parse --show-toplevel)" archive "$base4" research/dsp-lab-004 | tar -xf - -C out/inputs
git -C "$(git rev-parse --show-toplevel)" archive "$base6" research/dsp-lab-006 | tar -xf - -C out/inputs
lab2=out/inputs/research/dsp-lab-002
lab4=out/inputs/research/dsp-lab-004
lab6=out/inputs/research/dsp-lab-006
(cd "$lab2";sha256sum -c sources.sha256)
(cd "$lab4";sha256sum -c SHA256SUMS)
(cd "$lab6";sha256sum -c SHA256SUMS)
cp "$lab2"/upstream/{bass303.c,bass303.h,x0x_param.h} out/bass/
sed 's/b.i += n << 23;/b.u += (uint32_t)n << 23;/' "$lab2/upstream/fastmath.h" > out/bass/fastmath.h
python3 "$lab4/src/tables.py"
previous(){ local m=$1 log=$2;local hash
 hash=$(awk -v obj="out/$m.o" '$2==obj{print $1}' "$log")
 test -n "$hash"
 # Retain exact originally certified objects if supplied; else locally rebuild from pinned source and compare.
 if [[ -f out/$m.o ]] && [[ "$(sha256sum out/$m.o|cut -d' ' -f1)" = "$hash" ]]; then echo "reused $m.o"; else
  if [[ $m = core ]]; then
    "$cc" -std=c11 -O2 -Wall -Wextra -Werror -fno-fast-math -ffp-contract=off -fvisibility=hidden -Iout/bass -fPIC -c out/bass/bass303.c -o out/core.o
  else
    "$cc" -std=c11 -O2 -Wall -Wextra -Werror -fvisibility=hidden -fPIC -ffp-contract=off -fno-fast-math -fstack-protector-strong -I"$lab4/src" -Iout "-D${m^^}" -c "$lab4/src/provider.c" -o "out/$m.o"
  fi
 fi
 echo "$hash  out/$m.o"|sha256sum -c -
}
previous core "$lab2/evidence/verification.txt"
flags=(-std=c11 -O2 -Wall -Wextra -Werror -fPIC -fvisibility=hidden -fstack-protector-strong -fno-fast-math -ffp-contract=off -fno-lto -I. -Iout -I"$lab4/src" -Iout/bass -I"$lab6/src")
native=(out/core.o)
host=()
for m in sloop prophet cz; do
 grep "  out/${m}_tables.h$" "$lab4/evidence/$m.log" | sha256sum -c -
 previous "$m" "$lab4/evidence/$m.log"
 case "$m" in sloop) sym=sq_slds_block;;prophet) sym=sq_melp5_block;;cz) sym=sq_melcz_block;;esac
 "$bin/llvm-objcopy" --globalize-symbol private_block32 --redefine-sym "private_block32=$sym" "out/$m.o" "out/$m.link.o"
 python3 "$lab6/tests/sections.py" "out/$m.o" "out/$m.link.o"
 "$cc" "${flags[@]}" -Wno-unused-function "-D${m^^}" -c "$lab6/src/adapter.c" -o "out/$m.adapt.o"
 native+=("out/$m.link.o" "out/$m.adapt.o")
 gcc "${flags[@]}" -DHOST_GUARD -DCONTROL_TEST "-D${m^^}" -c "$lab6/src/adapter.c" -o "out/$m.host.o"
 host+=("out/$m.host.o")
done
"$cc" "${flags[@]}" -mno-outline-atomics -c "$lab6/src/bass.c" -o out/bassctl.o
"$cc" "${flags[@]}" -mno-outline-atomics -c track_bridge.c -o out/track.o
"$cc" "${flags[@]}" -c jni.c -o out/jni.o
native+=(out/bassctl.o out/track.o out/jni.o)
printf '{ global: JNI_OnLoad; local: *; };\n' > out/exports.map
for dest in out/libsq_dsp008.so out/repeat.so; do
 "$cc" -shared -Wl,--version-script=out/exports.map,-z,defs,-z,relro,-z,now,-z,noexecstack,-z,max-page-size=16384,--build-id=sha1,-soname,libsq_dsp008.so "${native[@]}" -lm -o "$dest"
done
cmp out/libsq_dsp008.so out/repeat.so
test "$("$bin/llvm-nm" -D --defined-only -j out/libsq_dsp008.so)" = JNI_OnLoad
"$bin/llvm-readelf" -h -l -d -W --dyn-syms out/libsq_dsp008.so > out/elf.txt
sha256sum out/libsq_dsp008.so
# Linux control-only: real pinned C sources, render guards. Do not execute ARM64/ART.
gcc "${flags[@]}" -fsanitize=undefined -fno-sanitize-recover=all control_test.c track_bridge.c "$lab6/src/bass.c" out/bass/bass303.c "${host[@]}" -pthread -lm -o out/control-host
out/control-host
