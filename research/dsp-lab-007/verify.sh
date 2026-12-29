#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
set -euo pipefail
export LC_ALL=C
cd "$(dirname "$0")"
: "${ANDROID_JAR:?API 35}" "${LAMBDA:?build-tools 35 core-lambda-stubs.jar}" "${JAVA_HOME:?JDK headers}"
lab=../dsp-lab-006
src=app/src/main/java/org/mwave/seqtik/lab007
sha256sum -c prior.sha256
(cd "$lab"; sha256sum -c SHA256SUMS >/dev/null)
echo 'PASS 006 manifest'
test "$(sha256sum "$ANDROID_JAR" | cut -d' ' -f1)" = 4566663c3876e022b4fa4ced8c8697c4ab1688267f090114fd92d027b32e619b
test "$(sha256sum "$LAMBDA" | cut -d' ' -f1)" = c8a21e0e653227d1fce74bd547c9e7278e17c016c405aa8e1f6c313b192ade31
mkdir -p out/{android,host,bass}
javac=(java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -source 8 -target 8 -Xlint:-options -proc:none)
"${javac[@]}" -version
"${javac[@]}" -bootclasspath "$ANDROID_JAR:$LAMBDA" -d out/android "$lab"/src/*.java "$src"/*.java
echo 'PASS Android Java type check against API 35 + lambda stubs'
# Build only a host control double, never the Android library.
lab2=../dsp-lab-002
lab4=../dsp-lab-004
(cd "$lab2"; sha256sum -c sources.sha256 >/dev/null)
(cd "$lab4"; sha256sum -c SHA256SUMS >/dev/null)
cp "$lab2"/upstream/{bass303.c,bass303.h,x0x_param.h} out/bass/
sed 's/b.i += n << 23;/b.u += (uint32_t)n << 23;/' "$lab2/upstream/fastmath.h" >out/bass/fastmath.h
python3 "$lab4/src/tables.py"
flags=(-std=c11 -O2 -Wall -Wextra -Werror -fPIC -fvisibility=hidden -fno-fast-math -ffp-contract=off
       -I"$lab/src" -Iout -I"$lab4/src" -Iout/bass -fsanitize=undefined -fno-sanitize-recover=all)
gcc --version | head -1
for m in sloop prophet cz; do
    gcc "${flags[@]}" -DHOST_GUARD -DCONTROL_TEST "-D${m^^}" -c "$lab/src/adapter.c" -o "out/$m.o"
done
gcc "${flags[@]}" -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/linux" -shared -pthread \
  -Wl,--version-script="$lab/exports.map",-z,defs,--wrap=lab_render,--wrap=bass303_render,--wrap=sloop_i32,--wrap=prophet_i32,--wrap=cz_i32 \
  "$lab"/src/{bench,admission,bass,jni}.c "$lab/tests/guards.c" out/bass/bass303.c out/{sloop,prophet,cz}.o -lm -o out/guarded.so
"${javac[@]}" -d out/host "$lab/src/LabBridge.java" "$lab/tests/TabletConsent.java" \
   "$src"/{Rack,Commands,Admission,Sequence,Touches,Metrics,OutputGate}.java tests/Dry.java
java -Xcheck:jni -cp out/host org.mwave.seqtik.lab007.Dry "$lab/arm64-v8a/libsq_lab006.so" \
   prior.sha256 "$PWD/out/guarded.so" "$lab/campaign/events.csv"
python3 tests/audit.py
