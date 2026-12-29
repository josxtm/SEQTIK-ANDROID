#!/usr/bin/env bash
set -euo pipefail
# Usage: STAGE ABS_WORKDIR ECJ_JAR SDK36_ANDROID_JAR JSON_JAR; ANDROID_NDK_HOME r27c.
S=$(realpath "$1"); W=$(realpath "$2"); ECJ=$(realpath "$3"); A=$(realpath "$4"); JSON=$(realpath "$5")
P=$(cd "$(dirname "$0")" && pwd); C="$S/sources"; T="$P/tests"
N="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/sysroot/usr/include"
mkdir -p "$W/classes"
cp "$P/sections.py" "$W/"
bash "$P/relink.sh" "$C" "$W"
cmp "$W/out/libsq_dsp008.so" "$S/lib/arm64-v8a/libsq_dsp008.so"
cp "$N/jni.h" "$W/"
flags=(-std=c11 -D_POSIX_C_SOURCE=200809L -I"$W" -I"$C/dsp008" -I"$C/dsp-lab-004/src")
cc "${flags[@]}" -Wall -Wextra -Werror -fsanitize=undefined -fno-sanitize-recover=all "$T/test_scale.c" "$C/dsp008/track_bridge.c" -pthread -lm -o "$W/test-scale"
"$W/test-scale"
cc "${flags[@]}" -Wall -Wextra -Werror -fsanitize=undefined -fno-sanitize-recover=all "$T/qa_gate_fix.c" "$C/dsp008/track_bridge.c" -pthread -lm -o "$W/qa_gate"
"$W/qa_gate"
cc "${flags[@]}" -DFAKE_JNI -fPIC -shared -fvisibility=hidden "$T/qa_gate_fix.c" "$C/dsp008/"{jni,track_bridge}.c -pthread -lm -o "$W/fake-jni.so"
cc "${flags[@]}" -fPIC -shared -fvisibility=hidden "$T/numeric_jni.c" "$C/dsp008/"{jni,track_bridge}.c -pthread -lm -o "$W/numeric-jni.so"
rflags=("${flags[@]}" -O2 -Wall -Wextra -Werror -fno-fast-math -ffp-contract=off -fsanitize=undefined -fno-sanitize-recover=all -I"$W/out" -I"$W/out/bass" -I"$C/dsp-lab-006/src")
for m in sloop prophet cz; do
 cc "${rflags[@]}" -Wno-unused-function -DHOST_GUARD -DCONTROL_TEST "-D${m^^}" -c "$C/dsp-lab-006/src/adapter.c" -o "$W/out/$m.host.o"
done
R="$S/report/R2/tests"
cc "${rflags[@]}" "$R/real_controls.c" "$C/dsp008/track_bridge.c" "$C/dsp-lab-006/src/bass.c" "$W/out/bass/bass303.c" "$W/out/"{sloop,prophet,cz}.host.o -Wl,--wrap=bass_float -pthread -lm -o "$W/real-controls"
"$W/real-controls"
python3 - "$A" "$W/android-stubs.jar" <<'PY'
import sys
from zipfile import ZipFile
with ZipFile(sys.argv[1]) as z,ZipFile(sys.argv[2],'w') as o:
 for n in z.namelist():
  if n.startswith(('android/','dalvik/','org/json/','org/xmlpull/')) and n.endswith('.class'):o.writestr(n,z.read(n))
PY
CP="$W/classes:$S/classes:$S/stdlib.jar:$JSON:$W/android-stubs.jar"
java -jar "$ECJ" -17 -proc:none -nowarn -cp "$CP" -d "$W/classes" "$C/ns-studio/src/"{Dsp008Bus,Output,Dsp008Admission}.java "$T/"{TestQaMixFix,TestQaBusFix,TestNumericJni}.java "$R/"{TestDsp008Qa,TestQaOutput,TestQaJni,TestDsp008,TestFocusedBus}.java "$S/report/tests/"{TestDsp008Admission,TestFinalStagedLibraries}.java
for t in TestQaMixFix TestQaBusFix TestDsp008Qa TestQaOutput TestDsp008Admission TestFocusedBus; do java -cp "$CP" "org.mwave.seqtik.soundlab.$t";done
java -cp "$CP" org.mwave.seqtik.soundlab.TestQaJni "$W/fake-jni.so"
java -cp "$CP" org.mwave.seqtik.soundlab.TestNumericJni "$W/numeric-jni.so"
java -cp "$CP" org.mwave.seqtik.soundlab.TestFinalStagedLibraries "$S/lib/arm64-v8a"
