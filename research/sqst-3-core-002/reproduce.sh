#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Usage: bash reproduce.sh /path/to/android-ndk-r27c [SEQTIK checkout or --prepared source-inputs]
# Host clang from NDK r27c, GCC/G++, Python3+Pillow/fontTools, objcopy, readelf.
# Does not download/install packages, modify checkout, or run audio/firmware/APK.
set -euo pipefail
export LC_ALL=C
R=$(cd "$(dirname "$0")";pwd)
NDK=$(realpath "${1:?NDK r27c path}");shift
grep -Fx 'Pkg.Revision = 27.2.12479018' "$NDK/source.properties"
B="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin";CC="$B/clang";OB="$B/llvm-objcopy"
prepared=0
if [[ "${1:-}" == --prepared ]];then prepared=1;shift;fi
if [[ $# == 0 ]];then prepared=1;input="$R/source-inputs";else input=$(realpath "$1");fi
W=$(mktemp -d)
# Keep outputs only if the caller explicitly requests a private local result dir.
trap 'rm -rf "$W"' EXIT
while IFS=$'\t' read -r ref sha path;do
 mkdir -p "$W/input/$(dirname "$path")"
 if ((prepared));then cp "$input/$path" "$W/input/$path";else git -C "$input" show "$ref:$path" >"$W/input/$path";fi
 test "$(git hash-object "$W/input/$path")" = "$sha"
done <"$R/SOURCE-PINS.tsv"
cd "$W/input/research/sqst-ns-pilot"
test "$(git hash-object upstream.zip)" = f69b60697a41b4717afb2222f5b256740a864958
unzip -t upstream.zip | tail -1
mkdir -p out
bash generate.sh
s=out/source
incs=(-DFELUCCA_SLICE=0 -DFELUCCA_VERSION='"v1.8.4"' -I../sqst-ns-001/src -Iout -I"$s/build/gen" -I"$s/firmware/src" -I"$s/firmware/hal" -I"$s/firmware/bsp/chip" -I"$s/firmware/bsp/boards/fm1" -I"$s")
flags=(-std=gnu11 -fPIC -ffp-contract=off -fwrapv -fno-strict-aliasing -ffunction-sections -fdata-sections -fvisibility=hidden)
for arch in host arm;do
 target=x86_64-linux-gnu;[[ $arch == arm ]] && target=aarch64-linux-android31
 "$CC" --target="$target" -O2 "${flags[@]}" "${incs[@]}" -E -P ../sqst-3-core-001/src/felucca_control.c >"$W/$arch.i"
 "$CC" --target="$target" -std=gnu11 -fsyntax-only -Xclang -ast-dump=json "$W/$arch.i" >"$W/$arch.ast.json"
 python3 "$R/src/contextize.py" prepare --source "$W/$arch.i" --ast "$W/$arch.ast.json" --layout-source "$W/$arch-layout.i" --manifest "$W/$arch-manifest.json"
 "$CC" --target="$target" -O0 "${flags[@]}" -c "$W/$arch-layout.i" -o "$W/$arch-layout.o"
 "$OB" --dump-section .c2_layout="$W/$arch-layout.bin" "$W/$arch-layout.o"
 python3 "$R/src/contextize.py" emit --source "$W/$arch.i" --manifest "$W/$arch-manifest.json" --layout-bin "$W/$arch-layout.bin" --output "$W/$arch-context.i" --inventory "$W/$arch-state.csv" --summary "$W/$arch-state.json"
 python3 "$R/src/assemble.py" --tu "$W/$arch-context.i" --inventory "$W/$arch-state.csv" --out "$W/$arch-final.c"
 if [[ $arch == host ]];then extra=(-DC2_HOST_DIAGNOSTIC);name=libfelucca-context-host.so;page=();else extra=();name=libfelucca-context-core002.so;page=(-Wl,-z,max-page-size=16384,-soname,libfelucca-context-core002.so);fi
 "$CC" --target="$target" -O2 "${flags[@]}" -Werror "${extra[@]}" -shared -Wl,--no-undefined,--gc-sections,-z,now,-z,relro,-z,noexecstack,--version-script="$R/src/export-$arch.map" "${page[@]}" "$W/$arch-final.c" -lm -o "$W/$name"
 "$CC" --target="$target" -O0 "${flags[@]}" "${extra[@]}" -S -emit-llvm "$W/$arch-final.c" -o "$W/$arch-final.ll"
 python3 "$R/src/audit_ir.py" "$W/$arch-final.ll" --out "$W/$arch-ir-audit.json"
done
readelf -h -l -d -W --dyn-syms "$W/libfelucca-context-core002.so"
sha256sum "$W/libfelucca-context-core002.so"
python3 "$R/src/assemble.py" --tu "$W/host.i" --reference --out "$W/host-reference.c"
"$CC" --target=x86_64-linux-gnu -O2 "${flags[@]}" -shared -Wl,--no-undefined,--gc-sections,-z,now,-z,relro,-z,noexecstack "$W/host-reference.c" -lm -o "$W/libfelucca-reference.so"
gcc -std=gnu11 -O2 -Wall -Wextra -Werror -pthread "$R/tests/test_context.c" -L"$W" -lfelucca-context-host -lfelucca-reference -Wl,-rpath,'$ORIGIN' -o "$W/test-context"
"$W/test-context"
g++ -std=c++17 -O2 -Wall -Wextra -Werror -I"$W/input/research/sqst-3-core-001/src" "$R/tests/test_window_admission.cpp" -o "$W/test-admission"
"$W/test-admission"
if [[ "${C2_SANITIZE:-0}" == 1 ]];then
 mkdir -p "$W/san"
 sf=(-O1 -g1 "${flags[@]}" -fsanitize=address,undefined -fno-sanitize-recover=all -fno-omit-frame-pointer)
 "$CC" --target=x86_64-linux-gnu "${sf[@]}" -DC2_HOST_DIAGNOSTIC -c "$W/host-final.c" -o "$W/san/context.o"
 "$CC" --target=x86_64-linux-gnu "${sf[@]}" -c "$W/host-reference.c" -o "$W/san/reference.o"
 gcc -shared -fsanitize=address,undefined -Wl,--no-undefined,--gc-sections,--version-script="$R/src/export-host.map" "$W/san/context.o" -lm -o "$W/san/libfelucca-context-host.so"
 gcc -shared -fsanitize=address,undefined -Wl,--no-undefined,--gc-sections "$W/san/reference.o" -lm -o "$W/san/libfelucca-reference.so"
 gcc -O1 -g1 -std=gnu11 -Wall -Wextra -Werror -fsanitize=address,undefined -fno-sanitize-recover=all -fno-omit-frame-pointer -pthread "$R/tests/test_context.c" -L"$W/san" -lfelucca-context-host -lfelucca-reference -Wl,-rpath,'$ORIGIN' -o "$W/san/test-context"
 ASAN_OPTIONS=detect_leaks=${C2_LSAN:-1}:halt_on_error=1 UBSAN_OPTIONS=halt_on_error=1:print_stacktrace=1 "$W/san/test-context"
fi
if [[ -n "${C2_PRIVATE_OUTPUT:-}" ]];then
 mkdir -p "$C2_PRIVATE_OUTPUT";cp "$W/libfelucca-context-core002.so" "$C2_PRIVATE_OUTPUT/"
 cp "$W/"*-state.csv "$W/"*-state.json "$W/"*-ir-audit.json "$C2_PRIVATE_OUTPUT/"
fi
