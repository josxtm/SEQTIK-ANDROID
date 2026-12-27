#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
s=out/source
gcc -O1 -DFELUCCA_SLICE=0 -fwrapv -fno-strict-aliasing -ffunction-sections -fdata-sections -Wl,--gc-sections -I../sqst-ns-001/src -Iout -I"$s/build/gen" -I"$s/firmware/src" -I"$s/firmware/hal" -I"$s/firmware/bsp/chip" -I"$s/firmware/bsp/boards/fm1" -I"$s" metadata.c -lm -o out/metadata
out/metadata
test "$(grep -c inttoptr out/host.ll || :)" = 0
grep -q AArch64 out/elf.txt
grep -q GNU_RELRO out/elf.txt
grep -q NOW out/elf.txt
awk '/ LOAD /{n++;if ($NF!="0x4000" || /RWE/)exit 1}END{if(!n)exit 1}' out/elf.txt
test "$(grep -c Java_org_mwave_seqtik_nativeprobe_NativeSynth out/elf.txt)" = 11
echo "PASS ARM64 11 JNI exports, no inttoptr in optimized host IR, RELRO NOW LOAD 16 KiB"
sha256sum out/libns.so
