#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
set -euo pipefail
export LC_ALL=C
cd "$(dirname "$0")"
: "${ANDROID_NDK_HOME:?Android NDK r27c}"
bin="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
cc="$bin/aarch64-linux-android24-clang"
qemu=${QEMU:-qemu-aarch64}
mkdir -p out
grep -Fx 'Pkg.Revision = 27.2.12479018' "$ANDROID_NDK_HOME/source.properties"
python3 src/tables.py
flags=(-std=c11 -O2 -Wall -Wextra -Werror -fvisibility=hidden -fPIC -ffp-contract=off -fno-fast-math -fstack-protector-strong -Isrc -Iout)
build() {
    local engine=$1 symbol=$2 obj="out/$1.o" soname="libsq_$1.so"
    local so="out/$soname"
    local opts=("${flags[@]}" "-D${engine^^}")
    echo "DSP-LAB-004 $engine, Android arm64-v8a API24, NDK r27c"
    "$cc" --version | head -2
    "$qemu" --version | head -1
    gcc --version | head -1
    echo "${opts[*]}"
    sha256sum "out/${engine}_tables.h"
    "$cc" "${opts[@]}" -MMD -MF "out/$engine.d" -c src/provider.c -o "$obj"
    cat "out/$engine.d"
    "$bin/llvm-readelf" -SW "$obj" > "out/$engine.sections"
    if grep ' WA ' "out/$engine.sections" | grep -v ' \.data.rel.ro '; then exit 1; fi
    for target in "$so" "out/repeat-$engine.so"; do
        "$cc" -shared -Wl,-soname,"$soname",-z,defs,-z,now,-z,relro,-z,noexecstack,-z,max-page-size=16384,--build-id=sha1 \
           -Wl,-Map,"out/$engine.rawmap" "$obj" -o "$target"
    done
    cmp "$so" "out/repeat-$engine.so"
    sed -E 's|[^ ]*/(crt[^/ ]+\.o)|\1|g;s/[[:space:]]+$//' "out/$engine.rawmap" > "out/$engine.map"
    "$bin/llvm-readelf" -h -l -d -n -W --dyn-syms "$so" | sed 's/[[:space:]]*$//' > "out/$engine.elf"
    "$bin/llvm-nm" -D --defined-only -j "$so" > "out/$engine.exports"
    test "$(cat "out/$engine.exports")" = "$symbol"
    python3 tests/elf.py "$engine" "$soname" "$symbol"
    sha256sum "$obj" "$so"
    echo "AArch64 qemu-user: ABI with the same object as the shared library"
    "$cc" "${opts[@]}" -static -fno-emulated-tls -Wno-unused-function tests/controls.c "$obj" -o "out/$engine-prod"
    "$qemu" "out/$engine-prod"
    echo "AArch64 qemu-user: guarded UBSan (trap mode)"
    "$cc" "${opts[@]}" -static -fno-emulated-tls -DCONTROL_TEST -fsanitize=undefined -fsanitize-trap=undefined tests/controls.c -o "out/$engine-guard"
    "$qemu" "out/$engine-guard"
    echo "Linux x86_64: guarded GCC UBSan (fatal)"
    gcc "${opts[@]}" -DCONTROL_TEST -fsanitize=undefined -fno-sanitize-recover=all tests/controls.c -o "out/$engine-host"
    "out/$engine-host"
    if [[ -f "arm64-v8a/$soname" ]]; then cmp "arm64-v8a/$soname" "$so"; fi
}
for spec in 'sloop sq_slds_f04' 'prophet sq_melp5_f04' 'cz sq_melcz_f04'; do
    read -r engine symbol <<<"$spec"
    build "$engine" "$symbol" 2>&1 | tee "out/$engine.log"
done
