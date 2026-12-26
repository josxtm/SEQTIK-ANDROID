#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mode=${2:-base}
case "$mode" in base|stock|map|dispatch) ;; *) exit 2;; esac
dir=generated/deep-$mode
mkdir -p "$dir"
git -C "${1:?fm1-emu checkout}" archive 6aa022580b3f264b58ff60a73896436c0775c5e8 crates/{fm1-core,fm1-soc,fm1-isa} | tar -x -C "$dir"
sed 's/,"crates\/sqst-bridge"//' ../sqst-dj-003/jni/Cargo.workspace.toml > "$dir/Cargo.toml"
printf '\n[profile.release]\nopt-level=3\nlto=true\ncodegen-units=1\ndebug=1\n' >> "$dir/Cargo.toml"
if [[ $mode != stock ]]; then
    echo 'fn main() { println!("cargo::rustc-check-cfg=cfg(native_jit)"); }' > "$dir/crates/fm1-core/build.rs"
fi
if [[ $mode != stock && $mode != base ]]; then
    patch --fuzz=0 "$dir/crates/fm1-core/src/lib.rs" < "deep/$mode.patch"
fi
mkdir -p "$dir/crates/fm1-soc/examples"
cp deep/lab.rs "$dir/crates/fm1-soc/examples/"
gcc -fPIC -O2 -Wall -Werror -c deep/sample.c -o "$dir/sample.o"
cd "$dir"
cargo generate-lockfile --offline
cargo rustc --release --locked --offline -p fm1-soc --example lab -- -C link-arg="$PWD/sample.o"
