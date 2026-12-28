#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p out
dst=$PWD/out
cd ../sqst-ns-pilot
if [[ ! -f out/host.c.gen ]]; then bash generate.sh; fi
# Use R2 flags and include graph. Change the translation unit and destination only.
sed -e 's@^cd .*@:@' -e 's@ host.c @ -I. ../ns-studio/controls.c @g' -e "s@out/host.ll@$dst/host.ll@g;s@out/libns.so@$dst/libns.so@g;s@out/elf.txt@$dst/elf.txt@g" native.sh >"$dst/link.sh"
source "$dst/link.sh"
test "$(grep -c Java_org_mwave_seqtik_nativeprobe_NativeSynth "$dst/elf.txt")" -eq 13
if grep -q inttoptr "$dst/host.ll"; then exit 1; fi
j=$(dirname "$(dirname "$(readlink -f "$(which javac)")")")
gcc -DGUI_METADATA -I"$j/include" -I"$j/include/linux" -I. "${flags[@]}" -Wno-error -Wl,--gc-sections ../ns-studio/controls.c -lm -o "$dst/check"
"$dst/check"
sha256sum "$dst/libns.so"|sed 's@  .*/@  @'
