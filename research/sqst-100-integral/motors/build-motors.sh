#!/bin/bash
set -u
cd "$(dirname "$0")/.."
ndk="$PWD/tools/android-ndk-r27d/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android31-clang"
inc="$PWD/dock/firmware/dock"
for f in modules/scintilla/engine/sc_voice.c modules/scintilla/engine/sc_synth.c modules/keys/keys_module.c modules/cs1/cs1_module.c modules/obervave/obervave_module.c modules/fm106/fm106_module.c; do
 name=$(basename "$f" .c);echo "=== $f"
 if [ ! -f "dock/$f" ];then echo MISSING;continue;fi
 "$ndk" -O2 -fPIC -Wno-unused-function -Wno-unused-variable -I "$inc" -I "$PWD/dock/modules/lib" -I "$PWD/dock/$(dirname "$f")" -c "dock/$f" -o "out/motors/$name.o" 2>"out/motors/$name.stderr"
 code=$?; echo "exit=$code"
 if [ "$code" = 0 ];then sha256sum "out/motors/$name.o";readelf -h "out/motors/$name.o"|grep -E 'Class:|Machine:|Type:';else head -20 "out/motors/$name.stderr";fi
done
"$ndk" -shared -fPIC -O2 -Wl,--no-undefined,-z,max-page-size=16384 out/motors/sc_voice.o out/motors/sc_synth.o -o out/motors/libscintilla-core.so 2>out/motors/scintilla.stderr
echo "scintilla core link exit=$?";cat out/motors/scintilla.stderr
if [ -f out/motors/libscintilla-core.so ];then sha256sum out/motors/libscintilla-core.so;readelf -h out/motors/libscintilla-core.so|grep -E 'Class:|Machine:|Type:';fi
