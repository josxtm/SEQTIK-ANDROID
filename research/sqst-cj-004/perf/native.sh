#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
src=${1:?fm1-emu git checkout}
mode=${2:-perf}
work=generated/$mode
rev=6aa022580b3f264b58ff60a73896436c0775c5e8
dj=../sqst-dj-003/jni
mkdir -p "$work/crates/sqst-bridge/src/bin"
git -C "$src" archive "$rev" crates/{fm1-core,fm1-isa,fm1-soc} | tar -x -C "$work"
cp "$dj/Cargo.workspace.toml" "$work/Cargo.toml"
cp "$dj/Cargo.lock" "$work/"
cp "$dj/Cargo.bridge.toml" "$work/crates/sqst-bridge/Cargo.toml"
cp "$dj/bridge.rs" "$work/crates/sqst-bridge/src/lib.rs"
cp perf/probe.rs "$work/crates/sqst-bridge/src/bin/"
case "$mode" in
  ref) ;;
  lto|perf)
    printf '\n[profile.release]\nopt-level=3\nlto=true\ncodegen-units=1\n' >> "$work/Cargo.toml"
    if [[ $mode == perf ]]; then
      lib="$work/crates/sqst-bridge/src/lib.rs"
      patch --fuzz=0 "$lib" < perf/bridge.patch
      cat perf/pcm.rs >> "$lib"
      # Use STOCK interpreter-only cfg, including on hosts with a native backend.
      echo 'fn main() { println!("cargo::rustc-check-cfg=cfg(native_jit)"); }' > "$work/crates/fm1-core/build.rs"
    fi ;;
  *) exit 2 ;;
esac
cd "$work"
cargo build --offline --locked --release -p sqst-bridge --bin probe
cargo build -vv --offline --locked --release -p sqst-bridge --lib --target aarch64-linux-android 2>build.log || { cat build.log >&2; exit 1; }
if grep -q "crate-name sqst_bridge" build.log; then cp build.log flags.log; fi
