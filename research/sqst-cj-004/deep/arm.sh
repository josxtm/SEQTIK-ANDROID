#!/usr/bin/env bash
# Cross-build only the native archive. No Android app, firmware or invocation.
set -euo pipefail
cd "$(dirname "$0")/.."
ndk=${ANDROID_NDK_HOME:?NDK r27c}/toolchains/llvm/prebuilt/linux-x86_64/bin
mode=${1:?base/map/dispatch}
case "$mode" in base|map|dispatch) ;; *) exit 2;; esac
dir=generated/arm-$mode
dj=../sqst-dj-003/jni
mkdir -p "$dir/crates/sqst-bridge/src"
cp -r generated/deep-"$mode"/crates/fm1-* "$dir/crates/"
cp "$dj/Cargo.workspace.toml" "$dir/Cargo.toml"
printf '\n[profile.release]\nopt-level=3\nlto=true\ncodegen-units=1\n' >> "$dir/Cargo.toml"
cp "$dj/Cargo.lock" "$dir/"
cp "$dj/Cargo.bridge.toml" "$dir/crates/sqst-bridge/Cargo.toml"
lib="$dir/crates/sqst-bridge/src/lib.rs"
cp "$dj/bridge.rs" "$lib"
patch --fuzz=0 "$lib" < perf/bridge.patch
cat perf/pcm.rs >> "$lib"
cd "$dir"
cargo build --offline --locked --release -p sqst-bridge --lib --target aarch64-linux-android
a=target/aarch64-linux-android/release/libsqst_bridge.a
sha256sum "$a"
if [[ $mode == base ]]; then
    echo "cb58e7170f0a07e740b2c091ad9d7c506ad759cafa07011a42f7d0a257e3242f  $a" | sha256sum -c -
fi
"$ndk/llvm-nm" -S -C --defined-only "$a" 2>/dev/null | grep -E ' [Tt] (<?fm1_(soc|core).*::(run_blocks|run_fast|build_block|exec_careful_op|step_one|read32_slow)|sqst_engine_render)' | head -30
