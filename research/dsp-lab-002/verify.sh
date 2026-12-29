#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
set -euo pipefail
cd "$(dirname "$0")"
export LC_ALL=C
: "${ANDROID_NDK_HOME:?Use NDK r27c}" "${JAVA_HOME:?JDK headers required}"
bin=$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin
cc=$bin/aarch64-linux-android24-clang
nm=$bin/llvm-nm
readelf=$bin/llvm-readelf
qemu=${QEMU:-qemu-aarch64}
grep -Fx 'Pkg.Revision = 27.2.12479018' "$ANDROID_NDK_HOME/source.properties"
sha256sum -c sources.sha256
mkdir -p out/dsp
# Portability fix for signed left shift in fm_exp2_nf. Preserve pinned originals.
cp upstream/{bass303.c,bass303.h,x0x_param.h} out/dsp/
sed 's/b.i += n << 23;/b.u += (uint32_t)n << 23;/' upstream/fastmath.h >out/dsp/fastmath.h
grep -Fq 'b.u += (uint32_t)n << 23;' out/dsp/fastmath.h
"$cc" --version | head -2
"$qemu" --version | head -1
java -m jdk.compiler/com.sun.tools.javac.Main -version
java -m jdk.compiler/com.sun.tools.javac.Main -h out -d out src/NativeSynth.java tests/Controls.java
header=out/org_mwave_seqtik_nativeprobe_NativeSynth.h
flags=(-std=c11 -O2 -Wall -Wextra -Werror -fno-fast-math -ffp-contract=off -fvisibility=hidden -Isrc -Iout/dsp)
bridge=(-include "$header" src/native_jni.c src/bass303_native.c)
guard=(tests/guard.c -Wl,--wrap=bass303_render,--wrap=ns_render)
so=out/libns_bass303.so
"$cc" "${flags[@]}" -fPIC -c out/dsp/bass303.c -o out/core.o
"$cc" "${flags[@]}" -fPIC -c upstream/bass303.c -o out/original.o
cmp out/original.o out/core.o
echo "ARM64 original.o and core.o identical"
sha256sum out/original.o out/core.o
# No mutable data or BSS in the DSP. Relocatable descriptors are read-only after relocation.
"$nm" -S out/core.o >out/core.nm
"$readelf" -SW out/core.o >out/sections.txt
if grep ' WA ' out/sections.txt | grep -v ' \.data.rel.ro '; then exit 1; fi
for target in "$so" out/repeat.so; do
    "$cc" "${flags[@]}" -shared -fPIC -fstack-protector-strong "${bridge[@]}" out/core.o \
        -Wl,-soname,libns_bass303.so,-z,defs,-z,relro,-z,now,-z,noexecstack,-z,max-page-size=16384,--build-id=sha1 \
        -o "$target"
done
cmp "$so" out/repeat.so
sha256sum "$so"
if [[ -f evidence/libns_bass303.so ]]; then
    cmp evidence/libns_bass303.so "$so"
    echo "Two links match archived DSO"
fi
"$readelf" -h -l -d -n -W --dyn-syms "$so" >out/elf.txt
"$nm" -D --defined-only -j "$so" | sort >out/exports
awk '/^JNIEXPORT / {print $4}' "$header" | sort >out/expected
test "$(wc -l <out/expected)" -eq 9
diff -u out/expected out/exports
cat out/exports
python3 tests/elf.py
"$cc" "${flags[@]}" -static -fno-emulated-tls -include "$header" src/native_jni.c tests/controls.c out/core.o "${guard[@]}" -o out/controls-arm64
echo "Static Android arm64 controls under qemu-user"
"$qemu" out/controls-arm64
gcc "${flags[@]}" -fsanitize=undefined -fno-sanitize-recover=all tests/controls.c out/dsp/bass303.c "${guard[@]}" -o out/controls-host
echo "Linux x86_64 controls with UBSan"
out/controls-host
gcc "${flags[@]}" -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/linux" -shared -fPIC \
    "${bridge[@]}" out/dsp/bass303.c "${guard[@]}" -o out/host-jni.so
java -Xcheck:jni -cp out Controls "$PWD/out/host-jni.so"
