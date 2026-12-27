#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
grep -Fx 'Pkg.Revision = 27.3.13750724' "$NDK/source.properties"
cc="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android31-clang"
ns=../sqst-ns-001/src
s=out/source
flags=(-O2 -ffp-contract=off -DFELUCCA_SLICE=0 -fwrapv -fno-strict-aliasing -std=gnu11 -fPIC -ffunction-sections -fdata-sections -fvisibility=hidden -Werror -DFELUCCA_VERSION='"v1.8.4"' -I"$ns" -Iout -I"$s/build/gen" -I"$s/firmware/src" -I"$s/firmware/hal" -I"$s/firmware/bsp/chip" -I"$s/firmware/bsp/boards/fm1" -I"$s")
link=(-Wl,--no-undefined,--gc-sections,-z,now,-z,relro,-z,noexecstack,-z,max-page-size=16384)
"$cc" "${flags[@]}" -S -emit-llvm host.c -o out/host.ll
if grep -E 'inttoptr \(i(32|64) [1-9][0-9]* to ptr\)|inttoptr i(32|64) [1-9]' out/host.ll; then exit 1;fi
"$cc" "${flags[@]}" "${link[@]}" -shared host.c "$ns/native_jni.c" -Wl,--version-script="$ns/exports.map",-soname,libns.so -lm -o out/libns.so
readelf -W -hdl --dyn-syms out/libns.so >out/elf.txt
