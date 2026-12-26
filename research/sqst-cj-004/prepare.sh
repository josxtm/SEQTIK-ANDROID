#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
bash perf/native.sh "${1:?Pass fm1-emu git checkout}" perf
archive=generated/perf/target/aarch64-linux-android/release/libsqst_bridge.a
ndk=${ANDROID_NDK_HOME:?Use official NDK r27c}
grep -Fxq 'Pkg.Revision = 27.2.12479018' "$ndk/source.properties"
echo "cb58e7170f0a07e740b2c091ad9d7c506ad759cafa07011a42f7d0a257e3242f  $archive" | sha256sum -c -
cj=b56de23c445e8ea62d856882b1abe1ed15654f84
dj=../sqst-dj-003/jni
bin=$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin
lib=generated/libs/arm64-v8a/libsqst.so
mkdir -p generated/java "$(dirname "$lib")"
# Import the unchanged contract declarations only, excluding unrelated project models.
git show "$cj:research/sqst/Core.kt" | sed -n '1p;/^data class FirmwareRef/p;/^data class SnapshotRef/p;/^data class Budget/,$p' > generated/java/Contract.kt
git show "$cj:research/multi/Runtime.kt" > generated/java/Runtime.kt
git show "$cj:tik-core/src/main/kotlin/org/mwave/seqtik/tik/Rational.kt" > generated/java/Rational.kt
sed -e 's/long\[\] d=new long\[3\];//' \
    -e '/private long handle;/a\ private final long[] d=new long[6];' \
    "$dj/Bridge.java" > generated/java/Bridge.java
# Keep negative Rust render errors distinct from JNI validation failures.
sed -e 's/else return -2;/else return valid<0?valid:-2;/' \
    -e 's/float p\[2048\]={0}/float p[2048]/' \
    -e '/NAME(nDiag)/,$d' "$dj/bridge_jni.c" > generated/bridge_jni.c
cat perf/diag.c >> generated/bridge_jni.c
grep 'NAME(nClose)' "$dj/bridge_jni.c" >> generated/bridge_jni.c
echo '{ global: Java_org_mwave_seqtik_lab_Bridge_*; local: *; };' > generated/exports.map
"$bin/aarch64-linux-android31-clang" -shared -fPIC -O2 -Wall -Wextra -Werror \
  -I"$dj" -include "$dj/generated/org_mwave_seqtik_lab_Bridge.h" \
  -Wl,--version-script=generated/exports.map,-soname,libsqst.so,--gc-sections,-z,defs,-z,relro,-z,now,-z,noexecstack,-z,max-page-size=16384 \
  generated/bridge_jni.c "$archive" -ldl -llog -lm -o "$lib"
"$bin/llvm-strip" --strip-unneeded "$lib"
sha256sum "$lib"
"$bin/llvm-readelf" -h -d -l --dyn-syms "$lib" > generated/elf.txt
grep -E 'Machine:|NEEDED|Java_|GNU_STACK|GNU_RELRO| LOAD ' generated/elf.txt
hash=$(sha256sum "$lib" | cut -d' ' -f1)
echo "package org.mwave.seqtik.lab; internal const val ENGINE_SHA = \"$hash\"" > generated/java/Identity.kt
