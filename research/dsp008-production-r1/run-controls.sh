#!/bin/bash
set -euo pipefail
# STAGE WORK ECJ ANDROID_STUBS JSON ; NDK r27c pinned beforehand
S=$(realpath "$1"); W=$(realpath "$2"); E=$(realpath "$3"); A=$(realpath "$4"); J=$(realpath "$5")
P="$S/report/PRODUCTION-R1"; C="$S/sources"; D="$C/dsp008"; L4="$C/dsp-lab-004"; L6="$C/dsp-lab-006"
: "${ANDROID_NDK_HOME:?NDK r27c}"
mkdir -p "$W/classes"
cp "$P/sections.py" "$W/"
bash "$P/relink.sh" "$C" "$W"
cmp "$W/out/libsq_dsp008.so" "$S/lib/arm64-v8a/libsq_dsp008.so"
flags=(-std=c11 -D_POSIX_C_SOURCE=200809L -O2 -Wall -Wextra -Werror -fno-fast-math -ffp-contract=off -I"$D" -I"$L4/src" -I"$W/out" -I"$W/out/bass" -I"$L6/src" -I"$W")
for m in sloop prophet cz; do
 cc "${flags[@]}" -fsanitize=undefined -fno-sanitize-recover=all -Wno-unused-function -DHOST_GUARD -DCONTROL_TEST "-D${m^^}" -c "$L6/src/adapter.c" -o "$W/out/$m.host.o"
 cc "${flags[@]}" -fPIC -Wno-unused-function -DHOST_GUARD -DCONTROL_TEST "-D${m^^}" -c "$L6/src/adapter.c" -o "$W/out/$m.jni-host.o"
done
cc "${flags[@]}" -fsanitize=undefined -fno-sanitize-recover=all "$P/tests/music_controls.c" "$D/track_bridge.c" "$L6/src/bass.c" "$W/out/bass/bass303.c" "$W/out/"{sloop,prophet,cz}.host.o -Wl,--wrap=bass_float -pthread -lm -o "$W/music-controls"
"$W/music-controls"
cp "$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/sysroot/usr/include/jni.h" "$W/"
printf '#include <stdlib.h>\nvoid __wrap_bass_float(void *c,float *o,unsigned n){(void)c;(void)o;(void)n;abort();}\n' >"$W/no_render.c"
cc "${flags[@]}" -fPIC -shared "$W/no_render.c" "$D/"{jni,track_bridge}.c "$L6/src/bass.c" "$W/out/bass/bass303.c" "$W/out/"{sloop,prophet,cz}.jni-host.o -Wl,--wrap=bass_float -pthread -lm -o "$W/music-jni-host.so"
CP="$S/classes:$S/stdlib.jar:$J:$A"
java -jar "$E" -17 -proc:none -nowarn -cp "$CP" -d "$W/classes" "$P/tests/"{TestProduction,TestMusicJni}.java
java -cp "$W/classes:$CP" org.mwave.seqtik.soundlab.TestProduction "$S/lib/arm64-v8a"
java -cp "$W/classes:$CP" org.mwave.seqtik.soundlab.TestMusicJni "$W/music-jni-host.so" "$S/lib/arm64-v8a"
