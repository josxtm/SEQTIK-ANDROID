#!/bin/bash
set -euo pipefail
dst=$PWD/out
cd ../sqst-ns-pilot
s=out/source
gcc -O1 -fwrapv -fno-strict-aliasing -DFELUCCA_SLICE=0 -ffunction-sections -fdata-sections -Wl,--gc-sections -I../sqst-ns-001/src -Iout -I"$s/build/gen" -I"$s/firmware/src" -I"$s/firmware/hal" -I"$s/firmware/bsp/chip" -I"$s/firmware/bsp/boards/fm1" -I"$s" ../ns-studio/defaults.c -lm -o "$dst/defaults"
"$dst/defaults" >"$dst/Factory.java"
