#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
s=out/source
d=out/tablet
cc="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android31-clang"
flags=(-O2 -ffp-contract=off -DFELUCCA_SLICE=0 -fwrapv -fno-strict-aliasing -std=gnu11 -fPIE -pie -Wl,-z,now,-z,relro,-z,noexecstack,-z,max-page-size=16384)
mkdir -p "$d"
python3 "$s/firmware/engines/tools/gen_engine_tables.py" out/fe_tables.h
"$cc" "${flags[@]}" -Iout "$s/firmware/engines/tests/fe_host.c" -o "$d/fe_host"
# No resource jobs. Reserve the original IDs without assigning them.
sed -e '/check = chk_sample_end;/d; /check = chk_budget;/d' \
    -e 's/rnd(NENGINES)/eng_vis(rnd(NENG_SHOWN))/g' \
    -e 's/getenv("GOLDEN_UPDATE") != 0/0/g;s/getenv("BUDGET_UPDATE") != 0/0/g' "$s/tests/regress.c" >out/regression.c
"$cc" "${flags[@]}" -Iout -I. -I"$s/tests" -I"$s/build/gen" -I"$s/firmware/src" -I"$s/firmware/bsp/chip" out/regression.c -lm -o "$d/regress"
cp tablet.sh "$s/tests/"{golden.txt,cpu_baseline.txt} "$d/"
cp "$s/firmware/engines/tests/golden.txt" "$d/engines.txt"
test "$(wc -l < "$d/engines.txt")" -eq 122
test "$(grep -vc '^#' "$d/golden.txt")" -eq 98
rm -f tablet-tests.zip
(cd "$d"; sha256sum fe_host regress *.txt tablet.sh > SHA256SUMS; zip -q -X ../../tablet-tests.zip fe_host regress *.txt tablet.sh SHA256SUMS)
readelf -h "$d/fe_host" "$d/regress" |grep Machine
echo 'ARM64 CLI ready, originals 122 + 98 preserved, 122 + 88 in scope. NOT RUN.'
