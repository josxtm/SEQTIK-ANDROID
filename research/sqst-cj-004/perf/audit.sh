#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
bin=$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin
lib=generated/libs/arm64-v8a/libsqst.so
rustc -Vv
rustc --target aarch64-linux-android --print cfg | grep target_feature
"$bin/aarch64-linux-android31-clang" --version | head -1
sed "s/else return -2;/else return valid<0?valid:-2;/" ../sqst-dj-003/jni/bridge_jni.c > generated/ref.c
cp generated/ref.c generated/lto.c
cp generated/bridge_jni.c generated/perf.c
for mode in ref lto perf; do
    echo "$mode"
    a=generated/$mode/target/aarch64-linux-android/release/libsqst_bridge.a
    sha256sum "$a"
    if [[ $mode == ref ]]; then
        echo "6771b107d0683eff681bdc18152eeacfc28c0d1625adea4efb25f43cba368d6b  $a" | sha256sum -c -
    fi
    grep 'crate-name sqst_bridge' generated/$mode/flags.log | grep -oE -- '-C [^ ]+'
    "$bin/aarch64-linux-android31-clang" -shared -fPIC -O2 -Wall -Wextra -Werror \
      -I../sqst-dj-003/jni -include ../sqst-dj-003/jni/generated/org_mwave_seqtik_lab_Bridge.h \
      -Wl,--version-script=generated/exports.map,-soname,libsqst.so,--gc-sections,-z,defs,-z,relro,-z,now,-z,noexecstack,-z,max-page-size=16384 \
      generated/$mode.c "$a" -ldl -llog -lm -o generated/$mode.so
    "$bin/llvm-strip" --strip-unneeded generated/$mode.so
    sha256sum generated/$mode.so
    "$bin/llvm-size" generated/$mode.so
done
cmp generated/perf.so "$lib"
echo '56bc73fa1b3fdb16def03b3167bcb1e5fa15e8b4ff93de8361cc42ca753bf4e0  generated/ref.so' | sha256sum -c -
"$bin/llvm-objdump" -d --start-address=0x1bfc20 --stop-address=0x1bfc40 "$lib"
