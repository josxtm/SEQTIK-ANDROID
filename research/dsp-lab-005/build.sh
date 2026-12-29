#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
set -euo pipefail
export LC_ALL=C
cd "$(dirname "$0")"
: "${ANDROID_NDK_HOME:?Use r27c}" "${JAVA_HOME:?Set JDK include root}"
qemu=${QEMU:-qemu-aarch64}
bin="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
cc="$bin/aarch64-linux-android24-clang"
grep -Fx 'Pkg.Revision = 27.2.12479018' "$ANDROID_NDK_HOME/source.properties"
"$cc" --version | head -2
"$qemu" --version | head -1
gcc --version | head -1
source inputs.sh
flags=(-std=c11 -O2 -Wall -Wextra -Werror -fPIC -fvisibility=hidden -fstack-protector-strong
       -fno-fast-math -ffp-contract=off -fno-lto -Isrc -Iout -I"$lab4/src" -Iout/bass)
echo "${flags[*]}"
objects=(out/core.o)
adapters=()
for m in sloop prophet cz; do
    "$cc" "${flags[@]}" -Wno-unused-function "-D${m^^}" -c src/adapter.c -o "out/$m.adapt.o"
    objects+=("out/$m.link.o" "out/$m.adapt.o")
    gcc "${flags[@]}" -DHOST_GUARD -DCONTROL_TEST "-D${m^^}" -c src/adapter.c -o "out/$m.host.o"
    adapters+=("out/$m.host.o")
done
for m in bench admission bass; do
    "$cc" "${flags[@]}" -mno-outline-atomics -c "src/$m.c" -o "out/$m.o"
    objects+=("out/$m.o")
done
"$cc" "${flags[@]}" -c src/jni.c -o out/jni.o
so=libsq_lab005.so
link=(-shared -Wl,--version-script=exports.map,-z,defs,-z,relro,-z,now,-z,noexecstack)
for target in "out/$so" out/repeat.so; do
    "$cc" "${link[@]}" -Wl,-soname,"$so",-z,max-page-size=16384,--build-id=sha1,-Map,out/raw.map \
       "${objects[@]}" out/jni.o -o "$target"
done
cmp "out/$so" out/repeat.so
if [[ -f "arm64-v8a/$so" ]]; then cmp "arm64-v8a/$so" "out/$so"; fi
sha256sum "out/$so"
sed -E 's|[^ ]*/(crt[^/ ]+\.o)|\1|g;s/[[:space:]]+$//' out/raw.map >out/link.map
"$bin/llvm-readelf" -h -l -d -n -W --dyn-syms "out/$so" | sed 's/[[:space:]]*$//' >out/elf.txt
test "$("$bin/llvm-nm" -D --defined-only -j "out/$so")" = JNI_OnLoad
python3 tests/elf.py
wrap=(-Wl,--wrap=bass303_render,--wrap=sloop_i32,--wrap=prophet_i32,--wrap=cz_i32)
echo 'QEMU user, ARM64 NDK objects, render wrappers abort'
"$cc" "${flags[@]}" -static -fno-emulated-tls tests/control.c tests/guards.c \
   "${objects[@]}" "${wrap[@]}" -o out/control-arm
"$qemu" out/control-arm
"$cc" "${flags[@]}" -static -fno-emulated-tls tests/fake_vm.c tests/guards.c \
    "${objects[@]}" out/jni.o "${wrap[@]}" -o out/fake-arm
"$qemu" out/fake-arm
echo 'QEMU user, ARM64 UBSan traps for new bench and controls'
"$cc" "${flags[@]}" -static -fno-emulated-tls -fsanitize=undefined -fsanitize-trap=undefined \
    tests/control.c tests/guards.c src/{bench,admission,bass}.c "${objects[@]:0:7}" "${wrap[@]}" -o out/check-arm
"$qemu" out/check-arm
host=(src/bench.c src/admission.c src/bass.c out/bass/bass303.c tests/guards.c "${adapters[@]}" "${wrap[@]}" -pthread)
echo 'Linux host, UBSan fatal for bench and controls'
gcc "${flags[@]}" -fsanitize=undefined -fno-sanitize-recover=all tests/control.c "${host[@]}" -o out/control-host
out/control-host
echo 'JNI on Linux JVM, guarded host providers'
gcc "${flags[@]}" -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/linux" "${link[@]}" src/jni.c "${host[@]}" -o out/checked.so
java -m jdk.compiler/com.sun.tools.javac.Main -version
java -m jdk.compiler/com.sun.tools.javac.Main -proc:none -source 8 -target 8 -Xlint:-options -d out src/LabBridge.java tests/Controls.java
java -Xcheck:jni -cp out Controls "$PWD/out/checked.so"
