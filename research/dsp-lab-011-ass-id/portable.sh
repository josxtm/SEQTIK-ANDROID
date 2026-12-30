#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
bash build.sh
cd build
cp ../{test.py,compare.py,compare.mjs,control.c,portable_mem.c,state_test.c,exports.map} .
common=(-std=c11 -O2 -ffreestanding -fno-builtin -ffp-contract=off -fno-fast-math -fvisibility=hidden -ffunction-sections -fdata-sections -nostdlib)
clang --target=wasm32 "${common[@]}" control.c drum_voice.c portable_mem.c -Wl,--no-entry,--gc-sections,--initial-memory=1048576,--max-memory=1048576,--export=initialize,--export=minimum,--export=maximum,--export=inspect,--export=assign,--export=digest -o B01.wasm
clang --target=aarch64-linux-android31 "${common[@]}" -fPIC -shared -fuse-ld=lld -Wl,--no-undefined,--gc-sections,--version-script=exports.map,-z,relro,-z,now,-z,noexecstack,-z,max-page-size=16384 control.c drum_voice.c portable_mem.c -o libB01-aarch64-freestanding.so
python3 compare.py "$PWD/libB01-host.so"
node compare.mjs
cc -std=c11 -O2 -ffp-contract=off -fno-fast-math -fsanitize=undefined -fno-sanitize-recover=all state_test.c drum_voice.c -o state_test
./state_test
readelf -h -l -d -Ws libB01-aarch64-freestanding.so >elf-freestanding.txt
sha256sum B01.wasm libB01-aarch64-freestanding.so vectors.json
