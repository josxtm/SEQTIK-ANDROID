#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build
python3 extract.py
cp upstream/larynx_mul.h build/
flags=(-std=c11 -O2 -fPIC -shared -fvisibility=hidden -ffunction-sections -fdata-sections -Wl,--gc-sections,--version-script=exports.map -Ibuild)
cc "${flags[@]}" control.c -o build/libB02-host.so
python3 test.py "$PWD/build/libB02-host.so"
cc "${flags[@]}" -fsanitize=undefined -fno-sanitize-recover=all control.c -o build/libB02-ubsan.so
python3 test.py "$PWD/build/libB02-ubsan.so"
