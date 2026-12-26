#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
archive=${1:?Pass verified DJ003 libsqst_bridge.a}
ndk=${ANDROID_NDK_HOME:?Use official NDK r27c}
grep -Fxq 'Pkg.Revision = 27.2.12479018' "$ndk/source.properties"
echo "6771b107d0683eff681bdc18152eeacfc28c0d1625adea4efb25f43cba368d6b  $archive" | sha256sum -c -
test "$(stat -c %s "$archive")" = 31958718
cj=b56de23c445e8ea62d856882b1abe1ed15654f84
dj=../sqst-dj-003/jni
bin=$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin
lib=generated/libs/arm64-v8a/libsqst.so
mkdir -p generated/java "$(dirname "$lib")"
# Import the unchanged contract declarations only, excluding unrelated project models.
git show "$cj:research/sqst/Core.kt" | sed -n '1p;/^data class FirmwareRef/p;/^data class SnapshotRef/p;/^data class Budget/,$p' > generated/java/Contract.kt
git show "$cj:research/multi/Runtime.kt" > generated/java/Runtime.kt
git show "$cj:tik-core/src/main/kotlin/org/mwave/seqtik/tik/Rational.kt" > generated/java/Rational.kt
cp "$dj/Bridge.java" generated/java/
# Keep the six negative Rust error cases distinct from JNI validation failures.
sed 's/else return -2;/else return valid<0?valid:-2;/' "$dj/bridge_jni.c" > generated/bridge_jni.c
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
