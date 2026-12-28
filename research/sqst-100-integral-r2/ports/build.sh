#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
ndk="$PWD/tools/android-ndk-r27d/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android31-clang"
"$ndk" -O2 -fPIC -ffp-contract=off -DSC_VOICES=4 -shared -Wl,--no-undefined,-z,max-page-size=16384 ports/scintilla/{sc_voice,sc_synth,host}.c -o out/libscintilla-r2.so
"$ndk" -O2 -fPIC -ffp-contract=off -shared -Wl,--no-undefined,-z,max-page-size=16384 ports/keys/host.c -o out/libkeys-r2.so
# CS1 original module only: compile and inspect mutable globals, no host substitution.
"$ndk" -O2 -fPIC -I dock/firmware/dock -I dock/modules/lib -I dock/modules/cs1 -c dock/modules/cs1/cs1_module.c -o out/cs1-r2.o
for f in out/libscintilla-r2.so out/libkeys-r2.so out/cs1-r2.o;do sha256sum "$f";readelf -h "$f"|grep -E 'Type:|Machine:';readelf -Ws "$f"|grep -E 'OBJECT.*LOCAL'|head -15 || true;done
