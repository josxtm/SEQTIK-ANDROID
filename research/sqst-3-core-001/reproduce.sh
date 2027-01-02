#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Read-only checkout: exact source commits must be present already. No APK, no
# render, no downloads or installs, no modification of existing checkout.
set -euo pipefail
export LC_ALL=C
R=$(cd "$(dirname "$0")";pwd)
prepared=0
if [[ "${1:-}" == --prepared ]]; then prepared=1; shift; fi
repo=$(realpath "${1:?Pass existing SEQTIK-ANDROID checkout or --prepared input root}")
W=$(mktemp -d)
trap 'rm -rf "$W"' EXIT
while IFS=$'\t' read -r ref sha path; do
 mkdir -p "$W/input/$(dirname "$path")"
 if ((prepared)); then cp "$repo/$path" "$W/input/$path"; else git -C "$repo" show "$ref:$path" > "$W/input/$path"; fi
 test "$(git hash-object "$W/input/$path")" = "$sha"
done <"$R/SOURCE-PINS.tsv"
cd "$W/input/research/sqst-ns-pilot"
test "$(git hash-object upstream.zip)" = f69b60697a41b4717afb2222f5b256740a864958
unzip -t upstream.zip | tail -1
mkdir -p out
bash generate.sh
s=out/source
gcc -O2 -ffp-contract=off -DFELUCCA_SLICE=0 -fwrapv -fno-strict-aliasing -std=gnu11 -fPIC -ffunction-sections -fdata-sections -fvisibility=hidden -DFELUCCA_VERSION='"v1.8.4"' -I../sqst-ns-001/src -Iout -I"$s/build/gen" -I"$s/firmware/src" -I"$s/firmware/hal" -I"$s/firmware/bsp/chip" -I"$s/firmware/bsp/boards/fm1" -I"$s" -shared -Wl,--no-undefined,--gc-sections,-z,now,-z,relro,-z,noexecstack "$R/src/felucca_control.c" -lm -o "$W/felucca-control.so"
gcc -O2 -Wall -Wextra -Werror -pthread "$R/tests/test_felucca.c" -ldl -o "$W/test-felucca"
"$W/test-felucca" "$W/felucca-control.so"
gcc -O2 -Wall -Wextra -Werror "$R/tests/test_capacity.c" -ldl -o "$W/test-capacity"
for n in 1 2 4 8 16; do "$W/test-capacity" "$W/felucca-control.so" "$n"; done
mkdir -p "$W/dsp/out/bass"; cd "$W/dsp"
L2="$W/input/research/dsp-lab-002"; L4="$W/input/research/dsp-lab-004"; L6="$W/input/research/dsp-lab-006"
cp "$L2"/upstream/{bass303.c,bass303.h,x0x_param.h} out/bass/
sed 's/b.i += n << 23;/b.u += (uint32_t)n << 23;/' "$L2/upstream/fastmath.h" > out/bass/fastmath.h
python3 "$L4/src/tables.py"
sha256sum -c <<'HASH'
e01f383edf7f4cdc0455e837f2f17e6182458014b4a0e280bb57b66c6efea875  out/sloop_tables.h
34313125edcb10219319f6f6d13fc9e6e4a0942a7711858597e151f159c4ebc7  out/prophet_tables.h
e41473d6bb8258676aa575f80daab61996a17db5e722598d543f9a4355fa2203  out/cz_tables.h
HASH
flags=(-std=c11 -O2 -Wall -Wextra -Wno-unused-function -fno-fast-math -ffp-contract=off -fvisibility=hidden -ffunction-sections -fdata-sections -Iout -Iout/bass -I"$L4/src" -I"$L6/src" -include stdlib.h)
gcc "${flags[@]}" -c out/bass/bass303.c -o out/core.o
gcc "${flags[@]}" -c "$L6/src/bass.c" -o out/bassctl.o
for m in SLOOP PROPHET CZ; do gcc "${flags[@]}" -D"$m" -DHOST_GUARD -c "$L6/src/adapter.c" -o "out/$m.o"; done
gcc "${flags[@]}" "$R/tests/test_dsp_contexts.c" out/*.o -Wl,--gc-sections -pthread -lm -o "$W/test-dsp"
"$W/test-dsp"
g++ -std=c++17 -O2 -Wall -Wextra -Werror -I"$L4/src" -I"$L6/src" "$R/tests/test_workers.cpp" out/core.o out/bassctl.o -Wl,--gc-sections -pthread -lm -o "$W/test-workers"
"$W/test-workers"
g++ -std=c++17 -O2 -Wall -Wextra -Werror -pthread "$R/tests/test_window.cpp" -o "$W/test-window"
"$W/test-window"
g++ -std=c++17 -O2 -Wall -Wextra -Werror "$R/tests/test_metrics.cpp" -o "$W/test-metrics"
"$W/test-metrics"
